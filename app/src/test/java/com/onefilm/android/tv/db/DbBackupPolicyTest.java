package com.onefilm.android.tv.db;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** D03：验证数据库升级交给 Room Migration，不再提前移走旧库导致数据清空。 */
public class DbBackupPolicyTest {

    @Test
    public void upgradableVersionsDoNotTriggerSnapshotOrMove() {
        assertFalse(DbBackupPolicy.needsSnapshot(36, 36));
        assertFalse(DbBackupPolicy.needsSnapshot(35, 36));
        assertFalse(DbBackupPolicy.needsSnapshot(30, 36));
    }

    @Test
    public void unmigratableOrDowngradeVersionsNeedSnapshot() {
        assertTrue(DbBackupPolicy.needsSnapshot(29, 36));
        assertTrue(DbBackupPolicy.needsSnapshot(10, 36));
        assertTrue(DbBackupPolicy.needsSnapshot(40, 36)); // 降级无回退迁移
    }

    @Test
    public void snapshotCopiesFilesButKeepsOriginalDatabaseInPlace() throws Exception {
        File dir = Files.createTempDirectory("db-backup-test").toFile();
        try {
            File db = new File(dir, "tv");
            writeBytes(db, "main-db");
            writeBytes(new File(dir, "tv-wal"), "wal-data");

            List<File> backups = DbBackupPolicy.copyDatabaseFiles(db, "20261228-120000");
            assertEquals(2, backups.size());
            // 关键断言：原库与 WAL 文件必须保留在原路径（供 Room 读取 user_version 并执行迁移），不得被移走！
            assertTrue(db.exists());
            assertTrue(new File(dir, "tv-wal").exists());
            assertEquals("main-db", new String(Files.readAllBytes(db.toPath()), StandardCharsets.UTF_8));
            for (File b : backups) assertTrue(b.exists() && b.getName().startsWith("tv.bak.20261228-120000"));
        } finally {
            for (File f : dir.listFiles()) f.delete();
            dir.delete();
        }
    }

    private static void writeBytes(File f, String text) throws Exception {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }
}
