package com.onefilm.android.tv.api;

import androidx.annotation.NonNull;

import android.util.Log;

import com.onefilm.android.tv.R;
import com.onefilm.android.tv.api.config.LiveConfig;
import com.onefilm.android.tv.api.parser.EpgParser;
import com.onefilm.android.tv.api.parser.LiveParser;
import com.onefilm.android.tv.bean.Channel;
import com.onefilm.android.tv.bean.Epg;
import com.onefilm.android.tv.bean.EpgData;
import com.onefilm.android.tv.bean.Group;
import com.onefilm.android.tv.bean.Live;
import com.onefilm.android.tv.bean.Result;
import com.onefilm.android.tv.player.extractor.Source;
import com.onefilm.android.tv.utils.Formatters;
import com.github.catvod.net.OkHttp;

import java.time.LocalDate;
import java.time.ZoneId;

public class LiveApi {

    public static void parse(@NonNull Live item) throws Exception {
        LiveParser.start(item.recent());
        item.getGroups().removeIf(Group::isEmpty);
        if (item.getGroups().isEmpty() || item.getGroups().get(0).isKeep()) return;
        item.getGroups().add(0, Group.create(R.string.keep));
        LiveConfig.get().applyKeepsToGroups(item.getGroups());
    }

    public static boolean parseXml(@NonNull Live item) {
        return item.getEpgXml().stream().map(url -> startXml(item, url)).reduce(false, Boolean::logicalOr);
    }

    /** 指定 EPG 地址（用户配置优先于播放列表的 x-tvg-url）。 */
    public static boolean parseXml(@NonNull Live item, @NonNull String url) {
        if (url.isEmpty()) return parseXml(item);
        return startXml(item, url);
    }

    @NonNull
    public static Epg getEpg(@NonNull Channel item, @NonNull ZoneId zoneId) {
        String today = LocalDate.now(zoneId).format(Formatters.DATE);
        for (int offset : new int[]{-1, 0, 1}) fetchEpgDay(item, zoneId, offset);
        return item.getDataList().stream().filter(epg -> epg.equal(today)).findFirst().orElseGet(Epg::new).selected();
    }

    @NonNull
    public static Result getUrl(@NonNull Channel item) throws Exception {
        long startedAt = System.nanoTime();
        Source.get().stop();
        Result result = item.result();
        result.setUrl(Source.get().fetch(result));
        Log.i("LiveUrl", "channel=" + item.getName()
                + " url=" + result.getUrl().v()
                + " cost=" + (System.nanoTime() - startedAt) / 1_000_000 + "ms");
        return result;
    }

    @NonNull
    public static Result getUrl(@NonNull Channel item, @NonNull EpgData data) throws Exception {
        Result result = getUrl(item);
        result.setUrl(item.getCatchup().format(result.getRealUrl(), data));
        if (item.isRtsp()) result.getHeader().put("rtsp_range", data.getRange());
        return result;
    }

    private static boolean startXml(Live item, String url) {
        try {
            EpgParser.start(item, url);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static void fetchEpgDay(@NonNull Channel item, @NonNull ZoneId zoneId, int offset) {
        String date = LocalDate.now(zoneId).plusDays(offset).format(Formatters.DATE);
        String url = item.getEpg().replace("{date}", date);
        boolean need = url.startsWith("http") && item.getDataList().stream().noneMatch(epg -> epg.equal(date));
        if (need) item.setData(Epg.objectFrom(OkHttp.string(url), item.getTvgId(), zoneId));
    }
}
