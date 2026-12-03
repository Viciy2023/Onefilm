package com.onefilm.android.tv.api.parser;

import android.util.Log;

import com.onefilm.android.tv.bean.Channel;
import com.onefilm.android.tv.bean.Epg;
import com.onefilm.android.tv.bean.EpgData;
import com.onefilm.android.tv.bean.Group;
import com.onefilm.android.tv.bean.Live;
import com.onefilm.android.tv.bean.Tv;
import com.onefilm.android.tv.utils.Download;
import com.onefilm.android.tv.utils.FileUtil;
import com.onefilm.android.tv.utils.Formatters;
import com.onefilm.android.tv.utils.UrlUtil;
import com.github.catvod.utils.Path;

import org.simpleframework.xml.core.Persister;

import com.google.gson.Gson;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class EpgParser {

    private static final String TAG = EpgParser.class.getSimpleName();

    private static OffsetDateTime parseFull(String source, ZoneId zoneId) {
        String s = source.trim();
        try {
            String time = s.length() > 14 ? s.substring(0, 14) : s;
            String offset = s.length() > 14 ? s.substring(14).trim() : "";
            if (!offset.isEmpty()) return parseOffset(time + " " + offset);
            return LocalDateTime.parse(time, Formatters.EPG_FULL_NO_TZ).atZone(zoneId).toOffsetDateTime();
        } catch (Exception e) {
            Log.w(TAG, "parseFull failed: " + s + " -> " + e.getMessage());
            return OffsetDateTime.ofInstant(Instant.EPOCH, ZoneOffset.UTC);
        }
    }

    private static OffsetDateTime parseOffset(String source) {
        try {
            return OffsetDateTime.parse(source, Formatters.EPG_FULL);
        } catch (Exception ignored) {
            return OffsetDateTime.parse(source, Formatters.EPG_FULL_COLON);
        }
    }

    public static void start(Live live, String url) throws Exception {
        long t0 = System.currentTimeMillis();
        File file = Path.epg(UrlUtil.path(url));
        String reason = refreshReason(file);
        boolean refresh = reason != null;
        Log.i(TAG, "start url=" + url + " file=" + file.getName() + " refresh=" + refresh + (refresh ? " reason=" + reason : ""));
        if (refresh) Download.create(url, file).get();
        boolean gzip = isGzip(file);
        if (gzip) readGzip(live, file, refresh);
        else readXml(live, file);
        Log.i(TAG, "start done elapsed=" + (System.currentTimeMillis() - t0) + "ms");
    }

    public static Epg getEpg(String xml, String key, ZoneId zoneId) {
        try {
            Tv tv = new Persister().read(Tv.class, xml, false);
            String rawDate = tv.getDate();
            String date = rawDate.isEmpty() ? LocalDate.now(zoneId).format(Formatters.DATE) : parseFull(rawDate, zoneId).atZoneSameInstant(zoneId).format(Formatters.DATE);
            Epg epg = Epg.create(key, date);
            tv.getProgramme().forEach(programme -> epg.getList().add(getEpgData(programme, zoneId)));
            return epg;
        } catch (Exception e) {
            Log.w(TAG, "getEpg parse failed key=" + key + ": " + e.getMessage());
            return new Epg();
        }
    }

    private static String refreshReason(File file) {
        if (!Path.exists(file)) return "file-missing";
        if (!isToday(file.lastModified())) return "not-today";
        if (System.currentTimeMillis() - file.lastModified() > TimeUnit.HOURS.toMillis(6)) return "older-than-6h";
        return null;
    }

    private static boolean isGzip(File file) {
        try (FileInputStream fis = new FileInputStream(file)) {
            return (fis.read() | (fis.read() << 8)) == 0x8B1F;
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean isToday(long millis) {
        return LocalDate.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).equals(LocalDate.now());
    }

    private static void readGzip(Live live, File file, boolean refresh) throws Exception {
        File xml = Path.epg(file.getName() + ".xml");
        boolean needsDecompression = refresh || !Path.exists(xml);
        if (needsDecompression && !FileUtil.gzipDecompress(file, xml)) Log.w(TAG, "gzip decompress failed file=" + file);
        readXml(live, xml);
    }

    private static void readXml(Live live, File file) throws Exception {
        EpgCache cached = loadCache(file);
        if (cached != null) {
            bindCache(live, cached);
            return;
        }
        ZoneId zoneId = live.getZoneId();
        Map<String, Channel> liveChannelMap = prepareLiveChannels(live);
        XmlData xmlData = parseXmlData(file);
        ProgrammeResult result = processProgramme(xmlData, liveChannelMap, zoneId);
        bindResultsToLive(live, result);
        saveCache(file, result);
    }

    /** 解析结果缓存（跨天或源文件变化时失效），避免每次进直播都重新解析整份 XML。 */
    private static final Gson GSON = new Gson();

    // 注意：字段必须用数组而不是 List<泛型>。release 构建里 R8 会去掉泛型签名，
    // Gson 无法还原元素类型，会反序列化成 LinkedTreeMap 并抛 ClassCastException。
    private static final class EpgCache {
        String date;
        long mtime;
        CacheChannel[] channels = new CacheChannel[0];
    }

    private static final class CacheChannel {
        String key;
        CacheDay[] days = new CacheDay[0];
    }

    private static final class CacheDay {
        String date;
        CacheProgramme[] list = new CacheProgramme[0];
    }

    private static final class CacheProgramme {
        long start;
        long end;
        String title;
    }

    private static File cacheFile(File xmlFile) {
        // v4：增加前缀匹配（CCTV2超清 ↔ CCTV2财经），旧缓存自动失效
        return Path.epg(xmlFile.getName() + ".v4.json");
    }

    private static String today() {
        return LocalDate.now().format(Formatters.DATE);
    }

    private static EpgCache loadCache(File xmlFile) {
        try {
            File cache = cacheFile(xmlFile);
            if (!Path.exists(cache)) return null;
            String json = Path.read(cache);
            if (json == null || json.isEmpty()) return null;
            EpgCache data = GSON.fromJson(json, EpgCache.class);
            if (data == null || data.channels == null || data.channels.length == 0) return null;
            if (!today().equals(data.date)) return null;
            if (data.mtime != xmlFile.lastModified()) return null;
            return data;
        } catch (Throwable e) {
            return null;
        }
    }

    private static void saveCache(File xmlFile, ProgrammeResult result) {
        try {
            EpgCache cache = new EpgCache();
            cache.date = today();
            cache.mtime = xmlFile.lastModified();
            List<CacheChannel> channels = new ArrayList<>();
            for (Map.Entry<String, Map<String, Epg>> entry : result.epgMap.entrySet()) {
                CacheChannel channel = new CacheChannel();
                channel.key = entry.getKey();
                List<CacheDay> days = new ArrayList<>();
                for (Map.Entry<String, Epg> day : entry.getValue().entrySet()) {
                    CacheDay cacheDay = new CacheDay();
                    cacheDay.date = day.getKey();
                    List<CacheProgramme> programmes = new ArrayList<>();
                    for (EpgData item : day.getValue().getList()) {
                        CacheProgramme programme = new CacheProgramme();
                        programme.start = item.getStartTime();
                        programme.end = item.getEndTime();
                        programme.title = item.getTitle();
                        programmes.add(programme);
                    }
                    cacheDay.list = programmes.toArray(new CacheProgramme[0]);
                    days.add(cacheDay);
                }
                channel.days = days.toArray(new CacheDay[0]);
                channels.add(channel);
            }
            cache.channels = channels.toArray(new CacheChannel[0]);
            FileUtil.writeAtomically(GSON.toJson(cache).getBytes(StandardCharsets.UTF_8), cacheFile(xmlFile));
            Log.i(TAG, "cache saved channels=" + cache.channels.length);
        } catch (Throwable e) {
            Log.w(TAG, "cache save failed: " + e.getMessage());
        }
    }

    private static void bindCache(Live live, EpgCache cache) {
        Map<String, CacheChannel> map = new HashMap<>();
        for (CacheChannel channel : cache.channels) map.put(channel.key, channel);
        ZoneId zoneId = live.getZoneId();
        int hit = 0;
        int miss = 0;
        List<String> missing = new ArrayList<>();
        for (Group group : live.getGroups()) {
            if (group.getChannel() == null) continue;
            for (Channel channel : group.getChannel()) {
                String key = epgKey(channel);
                CacheChannel cached = map.get(key);
                if (cached == null || cached.days == null || cached.days.length == 0) {
                    // 旧缓存可能只有「CCTV2财经」这类 XML 键，用前缀兜底命中
                    cached = findCacheByPrefix(key, map);
                }
                if (cached == null || cached.days == null || cached.days.length == 0) {
                    miss++;
                    if (missing.size() < 20
                            && (channel.getName().contains("超清") || channel.getName().contains("高清"))) {
                        missing.add(channel.getName() + "→" + key);
                    }
                    continue;
                }
                List<Epg> list = new ArrayList<>();
                for (CacheDay day : cached.days) {
                    Epg epg = Epg.create(key, day.date);
                    if (day.list != null) {
                        for (CacheProgramme programme : day.list) {
                            EpgData data = new EpgData();
                            data.setTitle(programme.title);
                            data.setStart(Instant.ofEpochMilli(programme.start).atZone(zoneId).format(Formatters.TIME));
                            data.setEnd(Instant.ofEpochMilli(programme.end).atZone(zoneId).format(Formatters.TIME));
                            data.setStartTime(programme.start);
                            data.setEndTime(programme.end);
                            epg.getList().add(data);
                        }
                    }
                    list.add(epg);
                }
                channel.setDataList(list);
                hit++;
            }
        }
        Log.i(TAG, "cache hit=" + hit + " miss=" + miss);
        if (!missing.isEmpty()) Log.i(TAG, "cache missing: " + String.join(", ", missing));
    }

    private static Map<String, Channel> prepareLiveChannels(Live live) {
        Map<String, Channel> map = new HashMap<>();
        List<Channel> channels = live.getGroups().stream()
                .flatMap(group -> group.getChannel().stream())
                .collect(Collectors.toList());
        // 先放精确键，避免某个频道的“归一化键”抢占另一频道的精确键
        for (Channel channel : channels) {
            if (!channel.getTvgId().isEmpty()) map.putIfAbsent(channel.getTvgId(), channel);
            if (!channel.getTvgName().isEmpty()) map.putIfAbsent(channel.getTvgName(), channel);
            if (!channel.getName().isEmpty()) map.putIfAbsent(channel.getName(), channel);
        }
        for (Channel channel : channels) {
            putNormalized(map, channel.getTvgId(), channel);
            putNormalized(map, channel.getTvgName(), channel);
            putNormalized(map, channel.getName(), channel);
        }
        return map;
    }

    /** EPG 存取统一用归一化 key：CCTV1 / CCTV1超清 / CCTV1高清 共享同一份节目单。 */
    private static String epgKey(Channel channel) {
        String raw = channel.getTvgId().isEmpty() ? channel.getName() : channel.getTvgId();
        String normalized = normalize(raw);
        return normalized.isEmpty() ? raw : normalized;
    }

    private static void putNormalized(Map<String, Channel> map, String key, Channel channel) {
        String normalized = normalize(key);
        if (!normalized.isEmpty() && !normalized.equals(key)) map.putIfAbsent(normalized, channel);
    }

    /**
     * 去掉清晰度与频道后缀，让 EPG 源的命名与频道列表对齐。
     * 例如 XML 的 "CCTV1综合" 与列表的 "CCTV1"、"湖南卫视高清" 与 "湖南卫视"。
     */
    private static String normalize(String key) {
        if (key == null) return "";
        String value = key.trim();
        if (value.isEmpty()) return "";
        // 统一去掉空格、短横线、中点等分隔符（CCTV-1 / CCTV 1 / CCTV·1 → CCTV1）
        value = value.replaceAll("[\\s\\-_·•.]", "");
        // 循环剥离，处理「CCTV1高清综合」这类叠加后缀
        String previous;
        do {
            previous = value;
            value = value.replaceAll("(?i)(超高清|高清|标清|超清|蓝光|4K|8K|UHD|HD|SD)$", "");
            value = value.replaceAll("(综合|频道|台)$", "");
        } while (!value.equals(previous));
        return value.trim().toUpperCase(java.util.Locale.US);
    }

    private static XmlData parseXmlData(File file) throws Exception {
        Tv tv = new Persister().read(Tv.class, file, false);
        Map<String, List<Tv.Channel>> map = tv.getChannel().stream().collect(Collectors.groupingBy(Tv.Channel::getId));
        return new XmlData(tv, map);
    }

    private static ProgrammeResult processProgramme(XmlData data, Map<String, Channel> liveChannelMap, ZoneId zoneId) {
        Map<String, Map<String, Epg>> epgMap = new HashMap<>();
        Map<String, String> srcMap = new HashMap<>();
        Map<String, Channel> channelCache = new HashMap<>();
        Set<String> channelMiss = new HashSet<>();
        int skipped = 0;
        for (Tv.Programme programme : data.tv.getProgramme()) {
            String xmlChannelId = programme.getChannel();
            Channel targetChannel;
            if (channelCache.containsKey(xmlChannelId)) {
                targetChannel = channelCache.get(xmlChannelId);
            } else if (channelMiss.contains(xmlChannelId)) {
                targetChannel = null;
            } else {
                targetChannel = findTargetChannel(xmlChannelId, liveChannelMap, data.map);
                if (targetChannel != null) channelCache.put(xmlChannelId, targetChannel);
                else channelMiss.add(xmlChannelId);
            }
            if (targetChannel == null) {
                skipped++;
                continue;
            }
            OffsetDateTime startDate = parseFull(programme.getStart(), zoneId);
            OffsetDateTime endDate = parseFull(programme.getStop(), zoneId);
            String liveTvgId = epgKey(targetChannel);
            String programmeDate = startDate.atZoneSameInstant(zoneId).format(Formatters.DATE);
            epgMap.computeIfAbsent(liveTvgId, k -> new HashMap<>())
                    .computeIfAbsent(programmeDate, d -> Epg.create(liveTvgId, d))
                    .getList().add(getEpgData(startDate, endDate, zoneId, programme));
            if (!srcMap.containsKey(liveTvgId)) {
                List<Tv.Channel> xmlChannels = data.map.get(xmlChannelId);
                if (xmlChannels != null) {
                    for (Tv.Channel ch : xmlChannels) {
                        if (ch.hasSrc()) {
                            srcMap.put(liveTvgId, ch.getSrc());
                            break;
                        }
                    }
                }
            }
        }
        Log.i(TAG, "processProgramme skipped(no match)=" + skipped + " matched channels=" + epgMap.size());
        return new ProgrammeResult(epgMap, srcMap);
    }

    private static Channel findTargetChannel(String xmlChannelId, Map<String, Channel> liveChannelMap, Map<String, List<Tv.Channel>> xmlChannelIdMap) {
        Channel targetChannel = liveChannelMap.get(xmlChannelId);
        if (targetChannel != null) return targetChannel;
        targetChannel = liveChannelMap.get(normalize(xmlChannelId));
        if (targetChannel != null) return targetChannel;
        // 前缀匹配：CCTV2超清 → CCTV2，而 XML 是 CCTV2财经，归一化后仍不等，用前缀兜底
        targetChannel = findByPrefix(xmlChannelId, liveChannelMap);
        if (targetChannel != null) return targetChannel;
        List<Tv.Channel> channels = xmlChannelIdMap.get(xmlChannelId);
        if (channels == null) return null;
        return channels.stream()
                .flatMap(xmlChannel -> xmlChannel.getDisplayName().stream())
                .map(Tv.DisplayName::getText)
                .filter(name -> !name.isEmpty())
                .map(name -> {
                    Channel byName = liveChannelMap.get(name);
                    if (byName != null) return byName;
                    Channel byNormalized = liveChannelMap.get(normalize(name));
                    return byNormalized != null ? byNormalized : findByPrefix(name, liveChannelMap);
                })
                .filter(channel -> channel != null)
                .findFirst().orElse(null);
    }

    private static CacheChannel findCacheByPrefix(String key, Map<String, CacheChannel> map) {
        if (key == null || key.isEmpty()) return null;
        CacheChannel best = null;
        int bestLength = -1;
        for (Map.Entry<String, CacheChannel> entry : map.entrySet()) {
            String candidate = entry.getKey();
            if (candidate == null || candidate.isEmpty()) continue;
            String shorter;
            String longer;
            if (key.startsWith(candidate)) {
                shorter = candidate;
                longer = key;
            } else if (candidate.startsWith(key)) {
                shorter = key;
                longer = candidate;
            } else {
                continue;
            }
            if (longer.length() > shorter.length() && Character.isDigit(longer.charAt(shorter.length()))) continue;
            if (candidate.length() > bestLength) {
                bestLength = candidate.length();
                best = entry.getValue();
            }
        }
        return best;
    }

    private static Channel findByPrefix(String xmlChannelId, Map<String, Channel> map) {        String want = normalize(xmlChannelId);
        if (want.isEmpty()) return null;
        Channel best = null;
        int bestLength = -1;
        for (Map.Entry<String, Channel> entry : map.entrySet()) {
            String key = entry.getKey();
            if (key.isEmpty()) continue;
            String shorter;
            String longer;
            if (want.startsWith(key)) {
                shorter = key;
                longer = want;
            } else if (key.startsWith(want)) {
                shorter = want;
                longer = key;
            } else {
                continue;
            }
            // 数字边界：CCTV1 不能匹配 CCTV10
            if (longer.length() > shorter.length() && Character.isDigit(longer.charAt(shorter.length()))) continue;
            if (key.length() > bestLength) {
                bestLength = key.length();
                best = entry.getValue();
            }
        }
        return best;
    }

    private static void bindResultsToLive(Live live, ProgrammeResult result) {
        int[] counts = {0, 0};
        List<String> missing = new ArrayList<>();
        live.getGroups().stream()
                .flatMap(group -> group.getChannel().stream())
                .forEach(channel -> {
                    String tvgId = epgKey(channel);
                    Map<String, Epg> dateMap = result.epgMap.get(tvgId);
                    if (dateMap != null) {
                        channel.setDataList(new ArrayList<>(dateMap.values()));
                        counts[0]++;
                    } else {
                        counts[1]++;
                        // 只记录“超清/高清”这类常见变体，方便核对匹配缺口
                        if (missing.size() < 20
                                && (channel.getName().contains("超清") || channel.getName().contains("高清"))) {
                            missing.add(channel.getName() + "→" + tvgId);
                        }
                    }
                    if (channel.getLogo().isEmpty()) {
                        String src = result.srcMap.get(tvgId);
                        if (src != null) channel.setLogo(src);
                    }
                });
        Log.i(TAG, "bindResultsToLive with-epg=" + counts[0] + " without-epg=" + counts[1]);
        if (!missing.isEmpty()) Log.i(TAG, "epg missing: " + String.join(", ", missing));
    }

    private static EpgData getEpgData(Tv.Programme programme, ZoneId zoneId) {
        OffsetDateTime startDate = parseFull(programme.getStart(), zoneId);
        OffsetDateTime endDate = parseFull(programme.getStop(), zoneId);
        return getEpgData(startDate, endDate, zoneId, programme);
    }

    private static EpgData getEpgData(OffsetDateTime startDate, OffsetDateTime endDate, ZoneId zoneId, Tv.Programme programme) {
        try {
            EpgData epgData = new EpgData();
            epgData.setTitle(programme.getTitle());
            epgData.setStart(startDate.atZoneSameInstant(zoneId).format(Formatters.TIME));
            epgData.setEnd(endDate.atZoneSameInstant(zoneId).format(Formatters.TIME));
            epgData.setStartTime(startDate.toInstant().toEpochMilli());
            epgData.setEndTime(endDate.toInstant().toEpochMilli());
            epgData.trans();
            return epgData;
        } catch (Exception e) {
            return new EpgData();
        }
    }

    private static class XmlData {

        Tv tv;
        Map<String, List<Tv.Channel>> map;

        public XmlData(Tv tv, Map<String, List<Tv.Channel>> map) {
            this.tv = tv;
            this.map = map;
        }
    }

    private static class ProgrammeResult {

        Map<String, Map<String, Epg>> epgMap;
        Map<String, String> srcMap;

        public ProgrammeResult(Map<String, Map<String, Epg>> epgMap, Map<String, String> srcMap) {
            this.epgMap = epgMap;
            this.srcMap = srcMap;
        }
    }
}
