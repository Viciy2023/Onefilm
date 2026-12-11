package com.onefilm.android.tv.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.api.config.LiveConfig;
import com.onefilm.android.tv.bean.Keep;
import com.onefilm.android.tv.bean.Live;
import com.onefilm.android.tv.db.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * 直播频道收藏（Keep type=1）。
 *
 * <p>收藏按「直播源」隔离：key = {@code 源名称@@@频道名}，切换直播源后互不可见。
 * 源名称取 {@link Live#getName()}，为空时退回接口地址 {@link Live#getUrl()}。
 *
 * <p>历史数据（裸频道名、不含分隔符）在首次解析直播源时一次性加上当前源前缀。
 */
public class LiveFavoriteStore {

    private static final String PREFS = "live_favorite";
    private static final String KEY_SCOPED = "scoped_v1";

    /** 当前生效的直播源标识。 */
    public static String sourceKey() {
        return sourceKeyOf(LiveConfig.get().getHome());
    }

    /** 指定直播源的标识：名称优先，为空时退回接口地址。 */
    public static String sourceKeyOf(Live live) {
        if (live == null) return "";
        String name = live.getName();
        if (name != null && !name.isEmpty()) return name;
        String url = live.getUrl();
        return url == null ? "" : url;
    }

    public static String keyOf(String source, String channelName) {
        return source + AppDatabase.SYMBOL + channelName;
    }

    public static boolean isFavorite(String channelName) {
        return isFavorite(sourceKey(), channelName);
    }

    public static boolean isFavorite(String source, String channelName) {
        if (source == null || source.isEmpty() || channelName == null || channelName.isEmpty()) return false;
        return Keep.exist(keyOf(source, channelName));
    }

    /**
     * 收藏 / 取消收藏当前源下的频道。
     *
     * @return 操作后的收藏状态
     */
    public static boolean toggle(String channelName) {
        String source = sourceKey();
        if (source.isEmpty() || channelName == null || channelName.isEmpty()) return false;
        String key = keyOf(source, channelName);
        if (Keep.exist(key)) {
            Keep.delete(key);
            return false;
        }
        Keep keep = new Keep();
        keep.setKey(key);
        keep.setType(1);
        keep.setVodName(channelName);
        keep.setSiteName(source);
        keep.setCreateTime(System.currentTimeMillis());
        keep.save();
        return true;
    }

    /** 指定直播源已收藏的频道名，按收藏时间倒序。 */
    public static List<String> names(String source) {
        List<String> result = new ArrayList<>();
        if (source == null || source.isEmpty()) return result;
        String prefix = source + AppDatabase.SYMBOL;
        for (Keep keep : Keep.getLive()) {
            String key = keep.getKey();
            if (key != null && key.startsWith(prefix) && key.length() > prefix.length()) {
                result.add(key.substring(prefix.length()));
            }
        }
        return result;
    }

    /** 当前直播源已收藏的频道名。 */
    public static List<String> names() {
        return names(sourceKey());
    }

    /**
     * 历史收藏（裸频道名）一次性归入当前直播源。
     *
     * <p>只执行一次；多源用户的老数据会全部归到执行时的当前源，属可接受的近似。
     */
    public static void migrateLegacy(Live source) {
        String sourceKey = sourceKeyOf(source);
        if (sourceKey.isEmpty()) return;
        SharedPreferences prefs = App.get().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_SCOPED, false)) return;
        String prefix = sourceKey + AppDatabase.SYMBOL;
        for (Keep keep : Keep.getLive()) {
            String key = keep.getKey();
            if (key == null || key.contains(AppDatabase.SYMBOL)) continue;
            Keep.delete(key);
            String newKey = prefix + key;
            if (!Keep.exist(newKey)) {
                keep.setKey(newKey);
                keep.setSiteName(sourceKey);
                keep.save();
            }
        }
        prefs.edit().putBoolean(KEY_SCOPED, true).apply();
    }
}
