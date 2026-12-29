package com.onefilm.android.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import com.onefilm.android.tv.R
import com.onefilm.android.tv.mobileui.live.MobileLivePlaybackRegistry

/**
 * Mobile 竖屏直播独立前台媒体服务（只存在于 mobile sourceSet，不改 LITE shim 原件 PlaybackService）。
 * 包装当前竖屏直播的独立 player 为独立 MediaSession，让锁屏/蓝牙/通知栏可上下台、暂停继续；
 * 退出直播页面由 Registry.unregister 停止本服务并释放 MediaSession。
 */
class MobileLiveMediaService : Service() {

    private var mediaSession: MediaSession? = null
    private var currentHandle: MobileLivePlaybackRegistry.Handle? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREV -> currentHandle?.previousChannel()
            ACTION_NEXT -> currentHandle?.nextChannel()
            ACTION_TOGGLE -> currentHandle?.togglePlayPause()
            ACTION_STOP -> {
                stopSessionAndSelf()
                return START_NOT_STICKY
            }
        }
        val handle = MobileLivePlaybackRegistry.active
        if (handle == null) {
            stopSessionAndSelf()
            return START_NOT_STICKY
        }
        currentHandle = handle
        startForegroundWithNotification(handle)
        ensureMediaSession(handle)
        return START_NOT_STICKY
    }

    private fun ensureMediaSession(handle: MobileLivePlaybackRegistry.Handle) {
        val basePlayer = handle.player ?: return
        val existing = mediaSession
        if (existing != null) return
        runCatching {
            val forwarding = object : ForwardingPlayer(basePlayer) {
                override fun getMediaMetadata(): MediaMetadata =
                    MediaMetadata.Builder()
                        .setTitle(handle.channelTitle.ifBlank { getString(R.string.app_name) })
                        .setArtist(getString(R.string.app_name))
                        .build()

                override fun hasNextMediaItem(): Boolean = true
                override fun hasPreviousMediaItem(): Boolean = true
                override fun seekToNext() { handle.nextChannel() }
                override fun seekToNextMediaItem() { handle.nextChannel() }
                override fun seekToPrevious() { handle.previousChannel() }
                override fun seekToPreviousMediaItem() { handle.previousChannel() }
            }
            mediaSession = MediaSession.Builder(this, forwarding)
                .setId("onefilm_mobile_live_portrait")
                .build()
        }
    }

    private fun startForegroundWithNotification(handle: MobileLivePlaybackRegistry.Handle) {
        ensureChannel()
        val notification = buildNotification(handle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                startForeground(NOTI_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            }.onFailure { runCatching { startForeground(NOTI_ID, notification) } }
        } else {
            runCatching { startForeground(NOTI_ID, notification) }
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "直播后台播放", NotificationManager.IMPORTANCE_LOW),
                )
            }
        }
    }

    private fun buildNotification(handle: MobileLivePlaybackRegistry.Handle): Notification {
        fun pi(action: String, req: Int): PendingIntent = PendingIntent.getService(
            this,
            req,
            Intent(this, MobileLiveMediaService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val launchPi = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(handle.channelTitle.ifBlank { getString(R.string.app_name) })
            .setContentText("壹影直播 · 后台播放中")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(launchPi)
            .addAction(0, "上一台", pi(ACTION_PREV, 1))
            .addAction(0, if (handle.isPlaying) "暂停" else "播放", pi(ACTION_TOGGLE, 2))
            .addAction(0, "下一台", pi(ACTION_NEXT, 3))
            .build()
    }

    private fun stopSessionAndSelf() {
        runCatching { mediaSession?.release() }
        mediaSession = null
        currentHandle = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        runCatching { mediaSession?.release() }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "mobile_live_media"
        private const val NOTI_ID = 42017
        const val ACTION_PREV = "com.onefilm.android.tv.mobile.live.PREV"
        const val ACTION_NEXT = "com.onefilm.android.tv.mobile.live.NEXT"
        const val ACTION_TOGGLE = "com.onefilm.android.tv.mobile.live.TOGGLE"
        const val ACTION_STOP = "com.onefilm.android.tv.mobile.live.STOP"

        fun startOrRefresh(handle: MobileLivePlaybackRegistry.Handle) {
            if (handle.player == null) return
            val ctx = com.onefilm.android.tv.App.get() ?: return
            runCatching {
                val intent = Intent(ctx, MobileLiveMediaService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(intent) else ctx.startService(intent)
            }
        }

        fun stop() {
            val ctx = com.onefilm.android.tv.App.get() ?: return
            runCatching {
                ctx.startService(Intent(ctx, MobileLiveMediaService::class.java).setAction(ACTION_STOP))
            }.onFailure {
                runCatching { ctx.stopService(Intent(ctx, MobileLiveMediaService::class.java)) }
            }
        }
    }
}
