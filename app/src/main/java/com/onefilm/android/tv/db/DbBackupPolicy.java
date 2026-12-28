package com.onefilm.android.tv.db;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 数据库版本不一致时的备份策略。
 *
 * 历史缺陷：旧实现对所有 user_version != VERSION 的库都先 renameTo 移走，Room 随后只能新建空库，
 * 导致已注册的 MIGRATION_30_31~35_36 全部失效、播放历史与收藏清空。
 *
 * 正确规则：
 * - 处于连续迁移链（>= {@link #MIN_MIGRATED_VERSION} 且向上升级）内的版本：不做任何文件搬移，交给 Room 执行迁移；
 * - 低于最低迁移起点或降级（无迁移路径，会走 fallbackToDestructiveMigration）的版本：仅【复制】.bak 快照留档，
 *   原库文件保留在原地由 Room 正常打开。
 */
public final class DbBackupPolicy {

    /** 与 AppDatabase 注册的最早 Migration（30 -> 31）起点保持一致。 */
    public static final int MIN_MIGRATED_VERSION = 30;

    private DbBackupPolicy() {
    }

    public static boolean needsSnapshot(int userVersion, int targetVersion) {
        if (userVersion == targetVersion) return false;
        return !(userVersion >= MIN_MIGRATED_VERSION && userVersion < targetVersion);
    }

    public static List<File> copyDatabaseFiles(File dbFile, String stamp) throws IOException {
        List<File> copies = new ArrayList<>();
        for (String suffix : new String[]{"", "-wal", "-shm"}) {
            File src = new File(dbFile.getPath() + suffix);
            if (!src.exists() || !src.isFile()) continue;
            File dst = new File(dbFile.getParentFile(), dbFile.getName() + ".bak." + stamp + suffix);
            copyFile(src, dst);
            copies.add(dst);
        }
        return copies;
    }

    private static void copyFile(File src, File dst) throws IOException {
        byte[] buffer = new byte[8192];
        try (FileInputStream in = new FileInputStream(src); FileOutputStream out = new FileOutputStream(dst)) {
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
            }
            out.getFD().sync();
        }
    }
}
