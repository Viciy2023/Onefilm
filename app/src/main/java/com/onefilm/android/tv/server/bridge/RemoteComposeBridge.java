package com.onefilm.android.tv.server.bridge;

/**
 * 9978 服务端与 Compose 宿主之间的纯 Java 桥接（server 包内定义，避免服务端直接依赖播放器会话实现细节）。
 *
 * <p>宿主在 App 启动/主壳就绪时调用 {@link #register(Handler)} 注册实现，退出时调用 {@link #unregister()} 或
 * {@link #unregister(Handler)}。调用方（如 Action）负责在主线程（App.post）执行 Handler 方法并等待回执，
 * 因此 Handler 方法内直接操作 Compose 会话/播放器即可，不要在本接口内再阻塞等待主线程。
 */
public final class RemoteComposeBridge {

    private RemoteComposeBridge() {
    }

    /** 统一操作结果：ok=true 时 httpStatus 建议 200；ok=false 时携带非 0 HTTP 状态码与具体原因。 */
    public static final class BridgeResult {
        private final boolean ok;
        private final int httpStatus;
        private final String message;

        private BridgeResult(boolean ok, int httpStatus, String message) {
            this.ok = ok;
            this.httpStatus = httpStatus;
            this.message = message == null ? "" : message;
        }

        public static BridgeResult ok() {
            return new BridgeResult(true, 200, "ok");
        }

        public static BridgeResult error(int httpStatus, String message) {
            return new BridgeResult(false, httpStatus > 0 ? httpStatus : 400, message == null ? "操作失败" : message);
        }

        public boolean isOk() {
            return ok;
        }

        public int getHttpStatus() {
            return httpStatus;
        }

        public String getMessage() {
            return message;
        }
    }

    /** 可选的 Compose 播放状态快照（供未走 PlaybackService 的独立播放器场景补充查询）。 */
    public static final class PlaybackState {
        private final boolean active;
        private final boolean playing;
        private final long positionMs;
        private final long durationMs;
        private final float speed;
        private final String title;

        public PlaybackState(boolean active, boolean playing, long positionMs, long durationMs, float speed, String title) {
            this.active = active;
            this.playing = playing;
            this.positionMs = Math.max(0L, positionMs);
            this.durationMs = Math.max(0L, durationMs);
            this.speed = speed;
            this.title = title == null ? "" : title;
        }

        public boolean isActive() {
            return active;
        }

        public boolean isPlaying() {
            return playing;
        }

        public long getPositionMs() {
            return positionMs;
        }

        public long getDurationMs() {
            return durationMs;
        }

        public float getSpeed() {
            return speed;
        }

        public String getTitle() {
            return title;
        }
    }

    public interface Handler {
        /**
         * 起播共享根目录内的本地视频/音频文件（主线程调用）。
         * @param absoluteOrUriPath file:/// 形式 URI 字符串
         * @return 非 null 结果；返回 null 表示宿主未接管，由服务端回退 ExternalPlaybackRequest 投递
         */
        BridgeResult playLocalFile(String absoluteOrUriPath);

        /**
         * 挂载本地字幕到当前活跃 Compose 播放会话（主线程调用）。
         * @param filePath 已校验位于共享根目录内的字幕绝对路径（.srt/.ssa/.ass）
         * @return 已挂载返回 BridgeResult.ok()；未在播放/无活跃会话必须返回 ok=false 的具体错误，不可假成功
         */
        BridgeResult addLocalSubtitle(String filePath);

        /**
         * 可选：远程弹幕投递（主线程调用）。返回非 null 时优先采用该结果；
         * 返回 null 时服务端使用内置 DanmakuController 投递逻辑（会检查弹幕开关与弹幕视图）。
         */
        default BridgeResult sendDanmaku(String text) {
            return null;
        }

        /**
         * 可选：查询 Compose 当前播放状态快照。无活跃播放返回 active=false 的快照或 null。
         */
        default PlaybackState getPlaybackState() {
            return null;
        }
    }

    private static volatile Handler handler;

    public static void register(Handler h) {
        handler = h;
    }

    public static void unregister() {
        handler = null;
    }

    public static void unregister(Handler h) {
        if (handler == h) handler = null;
    }

    public static Handler getHandler() {
        return handler;
    }

    public static boolean isRegistered() {
        return handler != null;
    }
}
