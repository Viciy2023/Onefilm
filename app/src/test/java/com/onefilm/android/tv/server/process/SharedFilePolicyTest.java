package com.onefilm.android.tv.server.process;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** D02：Android 9978 本地文件接口的安全策略（禁止回环越权、禁止 GET 触发写删、防 Zip Slip/炸弹）。 */
public class SharedFilePolicyTest {

    @Test
    public void writeEndpointsRejectGetAndAllowPost() {
        assertTrue(SharedFilePolicy.isMethodAllowed("/file", "GET"));
        assertTrue(SharedFilePolicy.isMethodAllowed("/file/sub/a.mp4", "GET"));
        assertFalse(SharedFilePolicy.isMethodAllowed("/upload", "GET"));
        assertFalse(SharedFilePolicy.isMethodAllowed("/newFolder", "GET"));
        assertFalse(SharedFilePolicy.isMethodAllowed("/delFile", "GET"));
        assertFalse(SharedFilePolicy.isMethodAllowed("/delFolder", "HEAD"));
        assertTrue(SharedFilePolicy.isMethodAllowed("/upload", "POST"));
        assertTrue(SharedFilePolicy.isMethodAllowed("/newFolder", "POST"));
        assertTrue(SharedFilePolicy.isMethodAllowed("/delFile", "POST"));
        assertTrue(SharedFilePolicy.isMethodAllowed("/delFolder", "POST"));
    }

    @Test
    public void loopbackCannotEscapeSharedRootToPrivateDataDir() throws Exception {
        File root = Files.createTempDirectory("shared-root").toFile();
        try {
            File sub = new File(root, "TV");
            assertTrue(sub.mkdirs());
            File ok = SharedFilePolicy.resolveInsideRoot(root, sub.getAbsolutePath());
            assertEquals(sub.getCanonicalFile(), ok);

            // 相对穿越与绝对私有路径一律拒绝（不再给 127.0.0.1 特权）
            assertBlocked(root, root.getAbsolutePath() + "/../../data/data/com.onefilm.android.tv/shared_prefs/prefs.xml");
            assertBlocked(root, "file://../../data/data/com.onefilm.android.tv/files/onefilm-pan.json");
            assertBlocked(root, new File(root, "../../data/data").getAbsolutePath());
        } finally {
            deleteTree(root);
        }
    }

    @Test
    public void uploadArchiveLimitsAreBounded() {
        assertTrue(SharedFilePolicy.MAX_ZIP_ENTRIES <= 2000);
        assertTrue(SharedFilePolicy.MAX_ZIP_BYTES <= 4L * 1024 * 1024 * 1024L);
    }

    @Test
    public void writeAllowedEnforcesPostAndOriginRules() {
        String host = "192.168.1.8:9978";
        // 非 POST 一律拒绝（含跨站 GET 上传/删除）
        assertFalse(SharedFilePolicy.isWriteAllowed("GET", null, null, host));
        assertFalse(SharedFilePolicy.isWriteAllowed("HEAD", "http://192.168.1.8:9978", null, host));
        assertFalse(SharedFilePolicy.isWriteAllowed(null, null, null, host));

        // 同源 Origin 的浏览器 POST 放行；跨源 / "null" Origin 拒绝
        assertTrue(SharedFilePolicy.isWriteAllowed("POST", "http://192.168.1.8:9978", null, host));
        assertFalse(SharedFilePolicy.isWriteAllowed("POST", "http://evil.example", null, host));
        assertFalse(SharedFilePolicy.isWriteAllowed("POST", "null", null, host));
        assertFalse(SharedFilePolicy.isWriteAllowed("POST", "http://192.168.1.8:8080", null, host));

        // 无 Origin 看 Referer；两者皆无放行本机脚本 POST
        assertTrue(SharedFilePolicy.isWriteAllowed("POST", null, "http://192.168.1.8:9978/index.html", host));
        assertFalse(SharedFilePolicy.isWriteAllowed("POST", null, "http://evil.example/page", host));
        assertTrue(SharedFilePolicy.isWriteAllowed("POST", null, null, host));
        assertTrue(SharedFilePolicy.isWriteAllowed("POST", null, null, "127.0.0.1:9978"));
    }

    @Test
    public void fileUriFormsResolveInsideSharedRoot() throws Exception {
        File root = Files.createTempDirectory("shared-uri-root").toFile();
        try {
            File tv = new File(root, "TV");
            assertTrue(tv.mkdirs());
            File video = new File(tv, "a video.mp4");
            assertTrue(video.createNewFile());

            assertEquals(video.getCanonicalFile(), SharedFilePolicy.resolveInsideRoot(root, "file:/TV/a video.mp4"));
            assertEquals(video.getCanonicalFile(), SharedFilePolicy.resolveInsideRoot(root, "file:///TV/a video.mp4"));
            assertEquals(video.getCanonicalFile(), SharedFilePolicy.resolveInsideRoot(root, "/TV/a video.mp4"));
            assertEquals(video.getCanonicalFile(), SharedFilePolicy.resolveInsideRoot(root, video.getAbsolutePath()));
            assertEquals(video.getCanonicalFile(), SharedFilePolicy.resolveInsideRoot(root, "file://" + video.getAbsolutePath()));
            assertBlocked(root, "file:///../../data/data/com.onefilm.android.tv/shared_prefs/x.xml");
        } finally {
            deleteTree(root);
        }
    }

    private static void deleteTree(File file) {
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }

    private static void assertBlocked(File root, String path) {
        try {
            SharedFilePolicy.resolveInsideRoot(root, path);
            fail("Expected SecurityException for " + path);
        } catch (SecurityException | java.io.IOException expected) {
            // SecurityException 或 IO 拒绝均为拦截
        }
    }
}
