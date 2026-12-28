package com.onefilm.android.tv.utils;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

/** D08：更新挑包严格区分 TV / Mobile / LITE，绝不跨端兜底装成第二个 App。 */
public class UpdateManifestPickTest {

    private static final List<String> ALL4 = Arrays.asList(
            "OneFilm-TV-v0.1.80-armeabi-v7a.apk",
            "OneFilm-TV-v0.1.80-arm64-v8a.apk",
            "OneFilm-Mobile-v0.1.80-armeabi-v7a.apk",
            "OneFilm-Mobile-v0.1.80-arm64-v8a.apk"
    );

    private static List<String> httpsUrls(List<String> names) {
        java.util.ArrayList<String> urls = new java.util.ArrayList<>();
        for (String n : names) urls.add("https://r2.example.com/" + n);
        return urls;
    }

    @Test
    public void tvAndMobilePickTheirOwnFlavorAndAbi() {
        List<String> urls = httpsUrls(ALL4);
        assertEquals(urls.get(1), UpdateManifest.pickBestUrl(ALL4, urls, "tv", "arm64"));
        assertEquals(urls.get(0), UpdateManifest.pickBestUrl(ALL4, urls, "tv", "armeabi"));
        assertEquals(urls.get(3), UpdateManifest.pickBestUrl(ALL4, urls, "mobile", "arm64"));
        assertEquals(urls.get(2), UpdateManifest.pickBestUrl(ALL4, urls, "mobile", "armeabi"));
    }

    @Test
    public void mobileMissingPackageNeverFallsBackToTvPackage() {
        List<String> onlyTv = Arrays.asList(ALL4.get(0), ALL4.get(1));
        // 旧实现兜底会挑 TV 包装成第二个 App；新实现必须返回空串
        assertEquals("", UpdateManifest.pickBestUrl(onlyTv, httpsUrls(onlyTv), "mobile", "arm64"));
        assertEquals("", UpdateManifest.pickBestUrl(onlyTv, httpsUrls(onlyTv), "lite", "armeabi"));
    }

    @Test
    public void sameFlavorOtherAbiIsAllowedAsCompatibleFallback() {
        // arm64 设备缺 arm64 包时允许装同 flavor 的 armeabi-v7a（同包名覆盖升级），不能挑到别的端
        List<String> onlyTv32 = Collections.singletonList(ALL4.get(0));
        assertEquals(httpsUrls(onlyTv32).get(0),
                UpdateManifest.pickBestUrl(onlyTv32, httpsUrls(onlyTv32), "tv", "arm64"));
    }

    @Test
    public void liteExplicitlyMatchesLiteAssetNotTv() {
        List<String> assets = Arrays.asList(ALL4.get(0), "OneFilm-LITE-v0.1.80-armeabi-v7a.apk");
        // 即使 LITE 的 abi 被误判为 arm64，也应优先在同 flavor(lite) 内找其它 ABI，而不是选 TV 包
        assertEquals("https://r2.example.com/OneFilm-LITE-v0.1.80-armeabi-v7a.apk",
                UpdateManifest.pickBestUrl(assets, httpsUrls(assets), "lite", "arm64"));
        assertEquals("https://r2.example.com/OneFilm-LITE-v0.1.80-armeabi-v7a.apk",
                UpdateManifest.pickBestUrl(assets, httpsUrls(assets), "lite", "armeabi"));
    }

    @Test
    public void nonHttpsOrNullUrlsAreIgnored() {
        List<String> names = Collections.singletonList("OneFilm-TV-v0.1.80-arm64-v8a.apk");
        assertEquals("", UpdateManifest.pickBestUrl(names, Collections.singletonList("http://insecure/x.apk"), "tv", "arm64"));
        assertEquals("", UpdateManifest.pickBestUrl(Collections.<String>emptyList(), Collections.<String>emptyList(), "tv", "arm64"));
    }
}
