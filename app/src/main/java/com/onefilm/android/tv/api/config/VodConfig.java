package com.onefilm.android.tv.api.config;

import android.text.TextUtils;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.api.Decoder;
import com.onefilm.android.tv.api.loader.BaseLoader;
import com.onefilm.android.tv.bean.Config;
import com.onefilm.android.tv.bean.Depot;
import com.onefilm.android.tv.bean.DepotStore;
import com.onefilm.android.tv.bean.Parse;
import com.onefilm.android.tv.bean.Rule;
import com.onefilm.android.tv.bean.Site;
import com.onefilm.android.tv.db.AppDatabase;
import com.onefilm.android.tv.event.ConfigEvent;
import com.onefilm.android.tv.event.RefreshEvent;
import com.onefilm.android.tv.impl.Callback;
import com.onefilm.android.tv.utils.UrlUtil;
import com.github.catvod.bean.Doh;
import com.github.catvod.bean.Header;
import com.github.catvod.bean.Proxy;
import com.github.catvod.utils.Json;
import com.github.catvod.utils.Path;
import com.google.gson.JsonObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

public class VodConfig extends BaseConfig {

    private static final String TAG = VodConfig.class.getSimpleName();
    private static volatile VodConfig pendingLoad;
    private static final AtomicInteger pendingGeneration = new AtomicInteger(0);
    private int loadGeneration;

    private Site home;
    private String wall;
    private Parse parse;
    private List<Doh> doh;
    private List<Rule> rules;
    private List<Site> sites;
    private List<String> ads;
    private List<String> flags;
    private List<Parse> parses;
    private boolean forceRefresh;

    public static VodConfig get() {
        return Loader.INSTANCE;
    }

    public static int getCid() {
        return get().getConfig().getId();
    }

    public static String getUrl() {
        return get().getConfig().getUrl();
    }

    public static String getDesc() {
        return get().getConfig().getDesc();
    }

    public static int getHomeIndex() {
        return get().getSites().indexOf(get().getHome());
    }

    public static boolean hasParse() {
        return !get().getParses().isEmpty();
    }

    public static void load(Config config, Callback callback) {
        int generation = pendingGeneration.incrementAndGet();
        VodConfig previous = pendingLoad;
        pendingLoad = null;
        if (previous != null) previous.cancelLoadTask();

        VodConfig candidate = new VodConfig();
        candidate.forceRefresh = true;
        candidate.clear();
        candidate.config = config;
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
        VodConfig previous = pendingLoad;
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

    public VodConfig init() {
        // 若上次是从多仓里选的线路，优先加载那条线路
        String line = DepotStore.selectedLine();
        if (!line.isEmpty()) {
            Config item = AppDatabase.get().getConfigDao().find(line, VOD);
            return config(item != null ? item : Config.transientConfig(VOD, line, ""));
        }
        return config(Config.vod());
    }

    public VodConfig config(Config config) {
        this.config = config;
        return this;
    }

    public VodConfig clear() {
        ads = null;
        doh = null;
        home = null;
        wall = null;
        parse = null;
        sites = null;
        flags = null;
        rules = null;
        parses = null;
        BaseLoader.get().clear();
        RuleConfig.get().invalidate();
        return this;
    }

    @Override
    protected String getTag() {
        return TAG;
    }

    @Override
    protected Config defaultConfig() {
        return Config.vod();
    }

    @Override
    protected void postEvent() {
        super.postEvent();
        ConfigEvent.vod();
    }

    @Override
    protected void load(Config config) throws Throwable {
        String url = UrlUtil.convert(config.getUrl());
        File cache = Path.files("vod_config_" + Integer.toHexString(url.hashCode()) + ".json");
        boolean force = forceRefresh;
        forceRefresh = false;
        String json = null;
        if (!force && cache.exists() && System.currentTimeMillis() - cache.lastModified() < 10 * 60_000L) {
            try {
                json = Path.read(cache);
            } catch (Throwable ignored) {
                json = null;
            }
        }
        if (json == null || json.isEmpty()) {
            json = Decoder.getJson(url, TAG);
            try {
                Path.write(cache, json.getBytes(StandardCharsets.UTF_8));
            } catch (Throwable ignored) {
            }
        }
        checkJson(config, Json.parse(json).getAsJsonObject());
    }

    @Override
    protected boolean isLoaded() {
        return !getSites().isEmpty();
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
        List<Depot> items = Depot.arrayFrom(object.getAsJsonArray("urls").toString());
        if (items.isEmpty()) throw new Exception("Depot urls is empty");
        // 只保存「仓库」本身；仓库里的线路不写进配置表，避免「配置」里出现一大堆线路
        DepotStore.selectDepot(config.getName(), config.getUrl(), items);
        DepotStore.markDepot(config.getUrl());
        // 清掉旧版本误存进来的“线路”记录（升级用户也能恢复干净的配置列表）
        for (Depot item : items) {
            Config.delete(item.getUrl(), VOD);
            Config.delete(item.getUrl(), LIVE);
        }
        config.update();
        Depot first = items.get(0);
        DepotStore.selectLine(first.getUrl());
        load(this.config = Config.transientConfig(VOD, first.getUrl(), first.getName()));
    }

    private void parseConfig(Config config, JsonObject object) {
        DepotStore.markSingle(config.getUrl());
        initList(object);
        initLive(config, object);
        initWall(config, object);
        initSite(config, object);
        initParse(config, object);
        config.setLogo(Json.safeString(object, "logo"));
        config.setAssrt(Json.safeString(object, "assrt"));
        config.setNotice(Json.safeString(object, "notice"));
        config.setDanmaku(Json.safeString(object, "danmaku"));
    }

    private void initList(JsonObject object) {
        setHeaders(Header.arrayFrom(fetchArray(object, "headers")));
        setProxy(Proxy.arrayFrom(fetchArray(object, "proxy")));
        setRules(Rule.arrayFrom(fetchArray(object, "rules")));
        setDoh(Doh.arrayFrom(fetchArray(object, "doh")));
        setFlags(Json.safeListString(object, "flags"));
        setHosts(Json.safeListString(object, "hosts"));
        setAds(Json.safeListString(object, "ads"));
    }

    private void initLive(Config config, JsonObject object) {
        if (Json.isEmpty(object, "lives")) return;
        if (Config.isLiveImportDisabled()) return;
        Config temp = Config.find(config, LIVE).save();
        boolean sync = LiveConfig.get().needSync(config.getUrl());
        if (sync) LiveConfig.get().config(temp.update()).parse(object);
    }

    private void initWall(Config config, JsonObject object) {
        if (Json.isEmpty(object, "wallpaper")) return;
        this.wall = Json.safeString(object, "wallpaper");
        Config temp = Config.find(wall, config.getName(), WALL).save();
        boolean sync = WallConfig.get().needSync(wall);
        if (sync) WallConfig.get().config(temp.update());
    }

    private void initSite(Config config, JsonObject object) {
        String spider = Json.safeString(object, "spider");
        BaseLoader.get().parseJar(spider, true);
        setSites(Json.safeListElement(object, "sites").stream().map(e -> Site.objectFrom(e, spider)).distinct().collect(Collectors.toCollection(ArrayList::new)));
        Map<String, Site> items = Site.findAll().stream().collect(Collectors.toMap(Site::getKey, Function.identity()));
        getSites().forEach(site -> site.sync(items.get(site.getKey())));
        Site declared = getSites().isEmpty() ? new Site() : getSites().stream().filter(item -> item.getKey().equals(config.getHome())).findFirst().orElse(getSites().get(0));
        // 接口 JSON 自己声明的主页源：优先 JSON 的 home，未声明时用第一个站点。
        // 不能用 config.getHome()，它会被用户切换站点覆盖。
        String jsonHome = Json.safeString(object, "home");
        String pinnedKey = !jsonHome.isEmpty() ? jsonHome : (getSites().isEmpty() ? "" : getSites().get(0).getKey());
        com.onefilm.android.tv.composebridge.ConfigHomeStore.INSTANCE.capture(config.getUrl(), pinnedKey);
        setHome(config, declared, false);
    }

    private void initParse(Config config, JsonObject object) {
        setParses(Json.safeListElement(object, "parses").stream().map(Parse::objectFrom).distinct().collect(Collectors.toCollection(ArrayList::new)));
        setParse(config, getParses().isEmpty() ? new Parse() : getParses().stream().filter(item -> item.getName().equals(config.getParse())).findFirst().orElse(getParses().get(0)), false);
    }

    public List<Site> getSites() {
        return sites == null ? Collections.emptyList() : sites;
    }

    private void setSites(List<Site> sites) {
        this.sites = sites;
    }

    public List<Parse> getParses() {
        return parses == null ? Collections.emptyList() : parses;
    }

    private void setParses(List<Parse> parses) {
        if (!parses.isEmpty()) parses.add(0, Parse.god());
        this.parses = parses;
    }

    public List<Doh> getDoh() {
        List<Doh> items = Doh.get(App.get());
        if (doh == null) return items;
        items.removeAll(doh);
        items.addAll(doh);
        return items;
    }

    private void setDoh(List<Doh> doh) {
        this.doh = doh;
    }

    public List<Rule> getRules() {
        return rules == null ? Collections.emptyList() : rules;
    }

    private void setRules(List<Rule> rules) {
        this.rules = rules;
        RuleConfig.get().invalidate();
    }

    public List<Parse> getParses(int type) {
        return getParses().stream().filter(item -> item.getType() == type).toList();
    }

    public List<Parse> getParses(int type, String flag) {
        List<Parse> items = getParses(type);
        List<Parse> filter = items.stream().filter(item -> item.getExt().getFlag().contains(flag)).toList();
        return filter.isEmpty() ? items : filter;
    }

    public List<String> getFlags() {
        return flags == null ? Collections.emptyList() : flags;
    }

    private void setFlags(List<String> flags) {
        this.flags = flags;
    }

    public List<String> getAds() {
        return ads == null ? Collections.emptyList() : ads;
    }

    private void setAds(List<String> ads) {
        this.ads = ads;
        RuleConfig.get().invalidate();
    }

    public Parse getParse() {
        return parse == null ? new Parse() : parse;
    }

    public void setParse(Parse parse) {
        setParse(getConfig(), parse, true);
    }

    public Site getHome() {
        return home == null ? new Site() : home;
    }

    public void setHome(Site site) {
        setHome(getConfig(), site, true);
        RefreshEvent.home();
    }

    public String getWall() {
        return TextUtils.isEmpty(wall) ? "" : wall;
    }

    public Parse getParse(String name) {
        return getParses().stream().filter(item -> item.getName().equals(name)).findFirst().orElse(new Parse());
    }

    public Site getSite(String key) {
        return getSites().stream().filter(item -> item.getKey().equals(key)).findFirst().orElse(new Site());
    }

    private void setParse(Config config, Parse parse, boolean save) {
        this.parse = parse;
        this.parse.setSelected(true);
        config.setParse(parse.getName());
        getParses().forEach(item -> item.setSelected(parse));
        if (save) config.save();
    }

    private void setHome(Config config, Site site, boolean save) {
        home = site;
        home.setSelected(true);
        config.setHome(home.getKey());
        if (save) config.save();
        getSites().forEach(item -> item.setSelected(home));
    }

    private static class Loader {
        static volatile VodConfig INSTANCE = new VodConfig();
    }
}
