package com.onefilm.android.tv.mobileui

import android.content.ContentUris
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import com.onefilm.android.tv.mobileui.design.MobileButton
import com.onefilm.android.tv.mobileui.design.MobileButtonStyle
import com.onefilm.android.tv.mobileui.design.rememberMobileColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

/**
 * 手机本地视频浏览（仅 Mobile）：MediaStore 按相册文件夹聚合展示，点视频将同文件夹视频映射为
 * content:// Uri 队列交原生 playEpisode（支持上下集/选集/进度记录），TV/LITE 零改动。
 */
data class LocalVideoItem(
    val id: Long,
    val name: String,
    val bucketId: String,
    val bucketName: String,
    val uriString: String,
    val durationMs: Long,
    val sizeBytes: Long,
)

data class LocalVideoBucket(
    val bucketId: String,
    val name: String,
    val videos: List<LocalVideoItem>,
)

@Composable
fun MobileLocalVideoScreen(onPlayStarted: () -> Unit) {
    val context = LocalContext.current
    val colors = rememberMobileColors()
    val scope = rememberCoroutineScope()
    val permission = if (Build.VERSION.SDK_INT >= 33) "android.permission.READ_MEDIA_VIDEO" else "android.permission.READ_EXTERNAL_STORAGE"

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(hasPermission()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var buckets by remember { mutableStateOf<List<LocalVideoBucket>>(emptyList()) }
    var selectedBucketId by remember { mutableStateOf<String?>(null) }
    var reloadTick by remember { mutableStateOf(0) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (ok) reloadTick++
    }

    LaunchedEffect(granted, reloadTick) {
        if (!granted) return@LaunchedEffect
        loading = true
        error = null
        val loaded = runCatching {
            withContextIO { queryLocalVideos(context) }
        }
        loaded.onSuccess { list ->
            buckets = list.groupBy { it.bucketId }.map { (bid, items) ->
                LocalVideoBucket(bid, items.first().bucketName.ifBlank { "本地目录" }, items)
            }.sortedByDescending { it.videos.size }
        }.onFailure { error = it.message ?: "读取本地视频失败" }
        loading = false
    }

    val activeBucket = buckets.firstOrNull { it.bucketId == selectedBucketId }
    BackHandler(enabled = activeBucket != null) { selectedBucketId = null }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (activeBucket != null) {
                Text(
                    "‹",
                    fontSize = 22.sp,
                    color = colors.text,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedBucketId = null }
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Text(
                text = activeBucket?.name ?: "本地视频",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (granted) {
                Text(
                    "刷新",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { reloadTick++ }
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        when {
            !granted -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("需要相册/存储权限才能浏览手机中的本地视频", color = colors.text2, fontSize = 14.sp)
                    MobileButton(text = "授权并扫描本地视频", onClick = { launcher.launch(permission) })
                }
            }
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(error.orEmpty(), color = colors.danger, fontSize = 13.sp)
                    MobileButton(text = "重试", onClick = { reloadTick++ })
                }
            }
            activeBucket == null -> {
                if (buckets.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("未发现本地视频文件", color = colors.text2, fontSize = 14.sp)
                    }
                } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(buckets, key = { it.bucketId }) { b ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.card)
                                .clickable { selectedBucketId = b.bucketId }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("📁", fontSize = 20.sp)
                            Text(
                                b.name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.text,
                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text("${b.videos.size} 个", fontSize = 12.sp, color = colors.text2)
                        }
                    }
                }
            }
            else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(activeBucket.videos, key = { it.id }) { v ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.card)
                            .clickable {
                                val folder = activeBucket.videos
                                val idx = folder.indexOfFirst { it.id == v.id }.coerceAtLeast(0)
                                PlaybackSession.setQueue(
                                    key = "local_media",
                                    id = v.uriString,
                                    vodTitle = v.name,
                                    vodPoster = null,
                                    flag = "local",
                                    episodes = folder.map { PlaybackEpisode(it.name, it.uriString) },
                                    index = idx,
                                )
                                PlaybackSession.playEpisode(
                                    context,
                                    idx,
                                    ComposeDependencies.playbackResolver,
                                )
                                onPlayStarted()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(v.name, fontSize = 14.sp, color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(
                                formatVideoDuration(v.durationMs),
                                formatVideoSize(v.sizeBytes),
                            ).filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = 12.sp,
                            color = colors.text2,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private suspend fun withContextIO(block: suspend () -> List<LocalVideoItem>): List<LocalVideoItem> =
    kotlinx.coroutines.withContext(Dispatchers.IO) { block() }

private fun queryLocalVideos(context: android.content.Context): List<LocalVideoItem> {
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        "bucket_id",
        "bucket_display_name",
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE,
    )
    val out = ArrayList<LocalVideoItem>()
    val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
    runCatching {
        context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
            val idxId = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val idxName = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val idxBucketId = cursor.getColumnIndex("bucket_id")
            val idxBucketName = cursor.getColumnIndex("bucket_display_name")
            val idxDur = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
            val idxSize = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idxId)
                val name = if (idxName >= 0) cursor.getString(idxName).orEmpty() else "视频"
                val bid = if (idxBucketId >= 0) cursor.getString(idxBucketId).orEmpty() else ""
                val bname = if (idxBucketName >= 0) cursor.getString(idxBucketName).orEmpty() else ""
                val dur = if (idxDur >= 0) cursor.getLong(idxDur) else 0L
                val size = if (idxSize >= 0) cursor.getLong(idxSize) else 0L
                val uri = ContentUris.withAppendedId(collection, id).toString()
                out.add(LocalVideoItem(id, name, bid.ifBlank { bname }, bname, uri, dur, size))
            }
        }
    }
    return out
}

private fun formatVideoDuration(ms: Long): String {
    if (ms <= 0L) return ""
    val sec = ms / 1000L
    val h = sec / 3600L
    val m = (sec % 3600L) / 60L
    val s = sec % 60L
    return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private fun formatVideoSize(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
