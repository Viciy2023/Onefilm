package com.onefilm.android.tv.api.config;

import android.text.TextUtils;

import com.onefilm.android.tv.api.Decoder;
import com.onefilm.android.tv.api.LiveApi;
import com.onefilm.android.tv.api.loader.BaseLoader;
import com.onefilm.android.tv.api.parser.LiveParser;
import com.onefilm.android.tv.bean.Channel;
import com.onefilm.android.tv.bean.Config;
import com.onefilm.android.tv.bean.Depot;
import com.onefilm.android.tv.bean.Group;
import com.onefilm.android.tv.bean.Live;
import com.onefilm.android.tv.bean.Rule;
import com.onefilm.android.tv.db.AppDatabase;
import com.onefilm.android.tv.event.ConfigEvent;
import com.onefilm.android.tv.impl.Callback;
import com.onefilm.android.tv.setting.LiveSetting;
import com.onefilm.android.tv.setting.Setting;
import com.onefilm.android.tv.utils.LiveFavoriteStore;
import com.onefilm.android.tv.utils.UrlUtil;
import com.github.catvod.bean.Header;
import com.github.catvod.bean.Proxy;
import com.github.catvod.utils.Json;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

public class LiveConfig extends BaseConfig {

    private static final String TAG = LiveConfig.class.getSimpleName();
    private static volatile LiveConfig pendingLoad;
    private static final AtomicInteger pendingGeneration = new AtomicInteger(0);
    private int loadGeneration;

    private Live home;
    private List<Live> lives;
    private List<Rule> rules;
    private List<String> ads;

    public static LiveConfig get() {
        return Loader.INSTANCE;
    }

    public static String getUrl() {
        return get().getConfig().getUrl();
    }

    public static String getDesc() {
        return get().getConfig().getDesc();
    }

    public static String getResp() {
        return get().getHome().getCore().getResp();
    }

    public static int getHomeIndex() {
        return get().getLives().indexOf(get().getHome());
    }

    public static boolean isOnly() {
        return get().getLives().size() == 1;
    }

    public static boolean isEmpty() {
        return get().getHome().isEmpty();
    }

    public static boolean hasUrl() {
        return !TextUtils.isEmpty(getUrl());
    }

    public static void load(Config config, Callback callback) {
        int generation = pendingGeneration.incrementAndGet();
        LiveConfig previous = pendingLoad;
        pendingLoad = null;
        if (previous != null) previous.cancelLoadTask();

        LiveConfig candidate = new LiveConfig();
        candidate.config(config);
        candidate.loadGeneration = generation;
        pendingLoad = candidate;

        candidate.load(new Callback() {
            @Override
            public void start() {
                callback.start();
            }

            @Override
            public void success() {
                if (pendingGeneration.get() != generation) return;
                callback.success();
            }

            @Override
            public void error(String msg) {
                if (pendingLoad == candidate) pendingLoad = null;
                if (pendingGeneration.get() != generation) return;
                callback.error(msg);
            }
        });
    }

    public static void cancelLoad() {
        pendingGeneration.incrementAndGet();
        LiveConfig previous = pendingLoad;
        pendingLoad = null;
        if (previous != null) previous.cancelLoadTask();
    }

    @Override
    protected boolean commitLoad() {
        if (loadGeneration == 0) return true;
        if (pendingLoad != this || pendingGeneration.get() != loadGeneration) return false;
        pendingLoad = null;
        Loader.INSTANCE = this;
        return true;
    }

    public LiveConfig init() {
        return config(Config.live());
    }

    public LiveConfig config(Config config) {
        this.config = config;
        if (config.isEmpty()) return this;
        this.sync = config.getUrl().equals(VodConfig.getUrl());
        return this;
    }

    public LiveConfig clear() {
        ads = null;
        home = null;
        lives = null;
        rules = null;
        RuleConfig.get().invalidate();
        return this;
    }

    /**
     * 直播配置是否要跟着点播配置走。
     * 原实现只看内存里的 config：进程刚启动时它是 null，于是每次启动加载点播配置都会把
     * 用户手动选的直播线路改写成点播接口。这里改成读数据库里已保存的直播配置。
     */
    @Override
    public boolean needSync(String url) {
        Config current = getConfig();
        return sync || current == null || TextUtils.isEmpty(current.getUrl()) || url.equals(current.getUrl());
    }

    @Override
    protected String getTag() {
        return TAG;
    }

    @Override
    protected Config defaultConfig() {
        return Config.live();
    }

    @Override
    protected void postEvent() {
        super.postEvent();
        ConfigEvent.live();
    }

    @Override
    protected void load(Config config) throws Throwable {
        String json = Decoder.getJson(UrlUtil.convert(config.getUrl()), TAG);
        if (Json.isObj(json)) checkJson(config, Json.parse(json).getAsJsonObject());
        else parseText(config, json);
    }

    @Override
    protected boolean isLoaded() {
        return !getLives().isEmpty() && !getHome().getGroups().isEmpty();
    }

    @Override
    public synchronized void ensureLoaded() {
        try {
            if (isLoaded()) return;
            super.ensureLoaded();
            LiveApi.parse(getHome());
            LiveApi.parseXml(getHome());
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }

    public void load() {
        if (sync) return;
        load(new Callback());
    }

    private void parseText(Config config, String text) {
        Live live = new Live(UrlUtil.getName(config.getUrl()), config.getUrl()).sync();
        lives = new ArrayList<>(List.of(live));
        LiveParser.text(live, text);
        setHome(config, live, false);
    }

    private void checkJson(Config config, JsonObject object) throws Throwable {
        if (object.has("msg")) {
            throw new Exception(object.get("msg").getAsString());
        } else if (object.has("urls")) {
            parseDepot(config, object);
        } else {
            parseConfig(config, object);
        }
    }

    private void parseDepot(Config config, JsonObject object) throws Throwable {
        if (Config.isLiveImportDisabled()) return;
        List<Depot> items = Depot.arrayFrom(object.getAsJsonArray("urls").toString());
        List<Config> configs = new ArrayList<>();
        for (Depot item : items) configs.add(Config.find(item, LIVE));
        if (configs.isEmpty()) throw new Exception("Depot urls is empty");
        load(this.config = configs.get(0));
        Config.delete(config.getUrl());
    }

    private void parseConfig(Config config, JsonObject object) {
        initList(object);
        initLive(config, object);
    }

    public void parse(JsonObject object) {
        initLive(getConfig(), object);
    }

    private void initList(JsonObject object) {
        setHeaders(Header.arrayFrom(fetchArray(object, "headers")));
        setProxy(Proxy.arrayFrom(fetchArray(object, "proxy")));
        setRules(Rule.arrayFrom(fetchArray(object, "rules")));
        setHosts(Json.safeListString(object, "hosts"));
        setAds(Json.safeListString(object, "ads"));
    }

    private void initLive(Config config, JsonObject object) {
        String spider = Json.safeString(object, "spider");
        BaseLoader.get().parseJar(spider, false);
        setLives(Json.safeListElement(object, "lives").stream().map(e -> Live.objectFrom(e, spider)).distinct().collect(Collectors.toCollection(ArrayList::new)));
        Map<String, Live> items = Live.findAll().stream().collect(Collectors.toMap(Live::getName, Function.identity()));
        getLives().forEach(live -> live.sync(items.get(live.getName())));
        setHome(config, getLives().isEmpty() ? new Live() : getLives().stream().filter(item -> item.getName().equals(config.getHome())).findFirst().orElse(getLives().get(0)), false);
    }

    public void setKeep(Channel channel) {
        // channel 可能还没绑定 Group（例如直接取列表第一项），此处判空避免 NPE
        if (home != null && channel.getGroup() != null && !channel.getGroup().isHidden()) home.keep(channel).save();
    }

    public void applyKeepsToGroups(List<Group> items) {
        applyKeepsToGroups(items, LiveFavoriteStore.sourceKey());
    }

    public void applyKeepsToGroups(List<Group> items, String source) {
        if (items == null || items.isEmpty()) return;
        Group keep = items.get(0);
        if (!keep.isKeep()) return;
        // 收藏组每次重建：只保留「当前直播源」的收藏，取消收藏后重新解析也能正确消失
        keep.getChannel().clear();
        if (!Setting.isLiveFavorite()) return;
        Set<String> names = new HashSet<>(LiveFavoriteStore.names(source));
        if (names.isEmpty()) return;
        items.stream().filter(group -> !group.isKeep())
                .flatMap(group -> group.getChannel().stream())
                .filter(channel -> names.contains(channel.getName()))
                .forEach(channel -> keep.add(channel));
    }

    public int[] findKeepPosition(List<Group> items) {
        String[] splits = getHome().getKeep().split(AppDatabase.SYMBOL);
        if (splits.length < 3) return new int[]{1, 0};
        for (int i = 0; i < items.size(); i++) {
            Group group = items.get(i);
            if (group.getName().equals(splits[0])) {
                int j = group.find(splits[1]);
                if (j != -1) {
                    group.getChannel().get(j).setIndex(splits[2]);
                    return new int[]{i, j};
                }
            }
        }
        return new int[]{1, 0};
    }

    public int[] findByChannelNumber(String number, List<Group> items) {
        int num = Integer.parseInt(number);
        for (int i = 0; i < items.size(); i++) {
            int j = items.get(i).find(num);
            if (j != -1) return new int[]{i, j};
        }
        return new int[]{-1, -1};
    }

    public List<Live> getLives() {
        return lives == null ? lives = new ArrayList<>() : lives;
    }

    private void setLives(List<Live> lives) {
        this.lives = lives;
    }

    public List<Rule> getRules() {
        return rules == null ? Collections.emptyList() : rules;
    }

    private void setRules(List<Rule> rules) {
        this.rules = rules;
        RuleConfig.get().invalidate();
    }

    public List<String> getAds() {
        return ads == null ? Collections.emptyList() : ads;
    }

    private void setAds(List<String> ads) {
        this.ads = ads;
        RuleConfig.get().invalidate();
    }

    public Live getHome() {
        return home == null ? new Live() : home;
    }

    public void setHome(Live home) {
        setHome(getConfig(), home, true);
    }

    public Live getLive(String key) {
        return getLives().stream().filter(item -> item.getName().equals(key)).findFirst().orElse(new Live());
    }

    private void setHome(Config config, Live live, boolean save) {
        home = live;
        home.setSelected(true);
        config.setHome(home.getName());
        if (save) config.save();
        getLives().forEach(item -> item.setSelected(home));
        if (!save && (home.isBoot() || LiveSetting.isBoot())) ConfigEvent.boot();
    }

    private static class Loader {
        static volatile LiveConfig INSTANCE = new LiveConfig();
    }
}
