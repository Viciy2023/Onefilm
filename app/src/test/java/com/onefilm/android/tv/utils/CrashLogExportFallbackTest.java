package com.onefilm.android.tv.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** R2D-088：CrashLog 导出候选目录逐个独立尝试，公共目录失败可靠落私有目录并返回真实绝对路径。 */
public class CrashLogExportFallbackTest {

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void fallsBackToNextDirectoryWhenFirstIsNotWritableDirectory() throws Exception {
        // 用普通文件冒充目录，写入时必然抛 FileNotFoundException（模拟公共 Download 不可用/抛异常）
        File blockingFile = temp.newFile("not-a-dir");
        File privateDir = new File(temp.getRoot(), "external-files/Download");
        String path = CrashLog.writeFirstAvailable(
                Arrays.asList(blockingFile, privateDir), "diag.txt", "hello-diagnostic");
        assertTrue(path.endsWith(File.separator + "diag.txt"));
        assertEquals(privateDir.getCanonicalPath() + File.separator + "diag.txt", new File(path).getCanonicalPath());
        assertTrue(new File(path).isFile());
        assertEquals("hello-diagnostic", new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void skipsNullCandidateAndCreatesMissingDirectory() {
        File nested = new File(new File(temp.getRoot(), "files"), "diagnostics");
        String path = CrashLog.writeFirstAvailable(
                Arrays.asList(null, nested), "d.txt", "abc");
        assertEquals(new File(nested, "d.txt").getAbsolutePath(), path);
        assertTrue(new File(path).isFile());
    }

    @Test
    public void returnsEmptyStringWhenAllCandidatesFailInsteadOfThrowing() throws Exception {
        File block1 = temp.newFile("b1");
        File block2 = temp.newFile("b2");
        String path = CrashLog.writeFirstAvailable(Arrays.asList(block1, null, block2), "d.txt", "abc");
        assertEquals("", path);
        assertEquals("", CrashLog.writeFirstAvailable(null, "d.txt", "abc"));
        assertEquals("", CrashLog.writeFirstAvailable(Arrays.asList(block1), null, "abc"));
    }
}
