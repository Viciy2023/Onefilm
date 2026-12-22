package com.onefilm.android.tv.api.config;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.onefilm.android.tv.App;
import com.onefilm.android.tv.bean.Config;
import com.onefilm.android.tv.event.ConfigEvent;
import com.onefilm.android.tv.impl.Callback;
import com.onefilm.android.tv.setting.Setting;
import com.onefilm.android.tv.utils.Download;
import com.onefilm.android.tv.utils.FileUtil;
import com.onefilm.android.tv.utils.ResUtil;
import com.onefilm.android.tv.utils.UrlUtil;
import com.github.catvod.utils.Path;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.util.concurrent.atomic.AtomicInteger;

public class WallConfig extends BaseConfig {

    private static final String TAG = WallConfig.class.getSimpleName();
    private static volatile WallConfig pendingLoad;
    private static final AtomicInteger pendingGeneration = new AtomicInteger(0);
    private int loadGeneration;
    public static final String DEFAULT_WALL_URL = "https://t.alcy.cc/pic/pc/480.webp";

    public static WallConfig get() {
        return Loader.INSTANCE;
    }

    public static String getUrl() {
        String url = get().getConfig().getUrl();
        return url == null || url.isEmpty() ? DEFAULT_WALL_URL : url;
    }

    public static String getDesc() {
        return get().getConfig().getDesc();
    }

    public static void load(Config config, Callback callback) {
        int generation = pendingGeneration.incrementAndGet();
        WallConfig previous = pendingLoad;
        pendingLoad = null;
        if (previous != null) previous.cancelLoadTask();

        WallConfig candidate = new WallConfig();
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
        WallConfig previous = pendingLoad;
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

    public WallConfig init() {
        return config(Config.wall());
    }

    public WallConfig config(Config config) {
        this.config = config;
        if (config.isEmpty()) return this;
        this.sync = config.getUrl().equals(VodConfig.get().getWall());
        return this;
    }

    public void load() {
        if (sync) return;
        load(new Callback());
    }

    @Override
    protected String getTag() {
        return TAG;
    }

    @Override
    protected Config defaultConfig() {
        return Config.wall();
    }

    @Override
    protected void postEvent() {
        super.postEvent();
        ConfigEvent.wall();
    }

    @Override
    protected void load(Config config) throws Throwable {
        File file = Path.wall(0);
        checkUrl(config.getUrl(), file);
        setWallType(file);
        setSnapshot(file);
    }

    @Override
    protected boolean isLoaded() {
        return false;
    }

    private void checkUrl(String url, File file) throws Throwable {
        if (url.startsWith("file")) FileUtil.copyAtomically(Path.local(url), file);
        else Download.create(UrlUtil.convert(url), file).tag(TAG).get();
        if (!Path.exists(file)) throw new FileNotFoundException();
    }

    private void setWallType(File file) {
        int type = 0;
        if (isGif(file)) type = 1;
        else if (isVideo(file)) type = 2;
        Setting.putWallType(type);
        Setting.putExternalWallType(type);
    }

    private void setSnapshot(File file) throws Throwable {
        Bitmap bitmap = Glide.with(App.get()).asBitmap().frame(0).load(file).override(ResUtil.getScreenWidth(), ResUtil.getScreenHeight()).skipMemoryCache(true).diskCacheStrategy(DiskCacheStrategy.NONE).submit().get();
        try (FileOutputStream fos = new FileOutputStream(Path.wallCache())) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, fos);
        } finally {
            bitmap.recycle();
        }
    }

    private boolean isVideo(File file) {
        try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
            retriever.setDataSource(file.getAbsolutePath());
            return "yes".equalsIgnoreCase(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO));
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isGif(File file) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            return "image/gif".equals(options.outMimeType);
        } catch (Exception e) {
            return false;
        }
    }

    private static class Loader {
        static volatile WallConfig INSTANCE = new WallConfig();
    }
}
