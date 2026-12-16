package com.krishna.ksflix.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.dash.offline.DashDownloader
import com.krishna.ksflix.MainActivity
import com.krishna.ksflix.KSFlixApp
import com.krishna.ksflix.data.model.DownloadEntry
import com.krishna.ksflix.data.model.StreamQualityOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class SpeedMap(val values: Map<String, String> = emptyMap())

object DownloadStateBus {
    private val _downloads = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val downloads: StateFlow<List<DownloadEntry>> = _downloads.asStateFlow()

    private val _speeds = MutableStateFlow(SpeedMap())
    val speeds: StateFlow<SpeedMap> = _speeds.asStateFlow()

    fun publishList(list: List<DownloadEntry>) {
        _downloads.value = list
    }

    fun updateSpeed(id: String, speedText: String) {
        val next = HashMap(_speeds.value.values)
        if (speedText.isBlank()) next.remove(id) else next[id] = speedText
        _speeds.value = SpeedMap(next)
    }
}

@OptIn(UnstableApi::class)
class DownloadForegroundService : Service() {

    companion object {
        const val ACTION_START = "com.krishna.ksflix.download.START"
        const val ACTION_PAUSE = "com.krishna.ksflix.download.PAUSE"
        const val ACTION_RESUME = "com.krishna.ksflix.download.RESUME"
        const val ACTION_CANCEL = "com.krishna.ksflix.download.CANCEL"

        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
        const val EXTRA_SUBJECT_ID = "extra_subject_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_POSTER = "extra_poster"
        const val EXTRA_SEASON = "extra_season"
        const val EXTRA_EPISODE = "extra_episode"
        const val EXTRA_QUALITY = "extra_quality"
        const val EXTRA_RESOURCE_ID = "extra_resource_id"

        private const val CHANNEL_ID = "ksflix_downloads"
        private const val FOREGROUND_NOTIF_ID = 4001
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeDashDownloaders = ConcurrentHashMap<String, DashDownloader>()
    private val pausedIds = ConcurrentHashMap.newKeySet<String>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY
        val downloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID).orEmpty()
        if (downloadId.isBlank()) return START_NOT_STICKY

        when (action) {
            ACTION_START -> {
                val subjectId = intent.getStringExtra(EXTRA_SUBJECT_ID).orEmpty()
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Episode" }
                val poster = intent.getStringExtra(EXTRA_POSTER).orEmpty()
                val season = intent.getIntExtra(EXTRA_SEASON, 1).coerceAtLeast(1)
                val episode = intent.getIntExtra(EXTRA_EPISODE, 1).coerceAtLeast(1)
                val quality = intent.getStringExtra(EXTRA_QUALITY).orEmpty().ifBlank { "720p" }
                val resourceId = intent.getStringExtra(EXTRA_RESOURCE_ID)

                pausedIds.remove(downloadId)
                cancelledIds.remove(downloadId)
                promoteForeground("Preparing $title...", 0, downloadId, false)
                enqueueNewDownload(downloadId, subjectId, title, poster, season, episode, quality, resourceId)
            }
            ACTION_PAUSE -> {
                pausedIds.add(downloadId)
                activeDashDownloaders.remove(downloadId)?.cancel()
                activeJobs.remove(downloadId)?.cancel()
                val db = (application as KSFlixApp).container.databaseHelper
                val existing = db.getDownloads().firstOrNull { it.id == downloadId }
                if (existing != null) {
                    db.updateDownloadProgress(downloadId, "PAUSED", existing.progress, existing.downloadedBytes, existing.totalBytes)
                    DownloadStateBus.updateSpeed(downloadId, "")
                    refreshBus()
                    updateNotification(
                        title = "${existing.title} (Paused)",
                        detail = "${existing.progress}% • Tap Resume to continue",
                        progress = existing.progress,
                        downloadId = downloadId,
                        isPaused = true,
                        ongoing = false
                    )
                }
                stopIfIdle()
            }
            ACTION_RESUME -> {
                pausedIds.remove(downloadId)
                cancelledIds.remove(downloadId)
                val db = (application as KSFlixApp).container.databaseHelper
                val existing = db.getDownloads().firstOrNull { it.id == downloadId }
                if (existing != null) {
                    promoteForeground("Resuming ${existing.title}...", existing.progress, downloadId, false)
                    startDownloadJob(existing, resourceId = null)
                }
            }
            ACTION_CANCEL -> {
                cancelledIds.add(downloadId)
                pausedIds.remove(downloadId)
                val activeDash = activeDashDownloaders.remove(downloadId)
                activeDash?.cancel()
                activeJobs.remove(downloadId)?.cancel()

                val db = (application as KSFlixApp).container.databaseHelper
                val existing = db.getDownloads().firstOrNull { it.id == downloadId }
                if (existing != null) {
                    if (Media3OfflineCache.isMedia3DashPath(existing.filePath)) {
                        val dashUrl = Media3OfflineCache.extractDashUrl(existing.filePath)
                        serviceScope.launch {
                            runCatching { removeDashCache(dashUrl) }
                        }
                    } else {
                        runCatching { File(existing.filePath).delete() }
                        runCatching { File("${existing.filePath}.meta").delete() }
                    }
                }
                db.deleteDownload(downloadId)
                DownloadStateBus.updateSpeed(downloadId, "")
                refreshBus()
                notificationManager.cancel(notifIdFor(downloadId))
                stopIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private fun enqueueNewDownload(
        downloadId: String,
        subjectId: String,
        title: String,
        poster: String,
        season: Int,
        episode: Int,
        quality: String,
        resourceId: String?
    ) {
        val db = (application as KSFlixApp).container.databaseHelper
        val outDir = File(getExternalFilesDir(null) ?: filesDir, "downloads").apply { mkdirs() }
        val safeTitle = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(36)
        val placeholderFile = File(outDir, "${safeTitle}_S${season}E${episode}.mp4")

        val entry = DownloadEntry(
            id = downloadId,
            subjectId = subjectId,
            title = title,
            poster = poster,
            season = season,
            episode = episode,
            quality = quality,
            filePath = placeholderFile.absolutePath,
            status = "QUEUED",
            progress = 0,
            totalBytes = 0L,
            downloadedBytes = 0L,
            streamUrl = "",
            cookie = "",
            referer = "",
            createdAt = System.currentTimeMillis()
        )
        db.upsertDownload(entry)
        refreshBus()
        startDownloadJob(entry, resourceId)
    }

    private fun startDownloadJob(initialEntry: DownloadEntry, resourceId: String?) {
        if (activeJobs[initialEntry.id]?.isActive == true) return
        val container = (application as KSFlixApp).container
        val repo = container.repository
        val db = container.databaseHelper

        val job = serviceScope.launch {
            var entry = initialEntry
            try {
                db.updateDownloadProgress(entry.id, "DOWNLOADING", entry.progress, entry.downloadedBytes, entry.totalBytes)
                refreshBus()

                val resolved = repo.resolveStream(
                    subjectId = entry.subjectId,
                    season = entry.season,
                    episode = entry.episode,
                    preferredQuality = entry.quality,
                    resourceId = resourceId
                )

                val qDigit = entry.quality.filter { it.isDigit() }
                var targetOpt = resolved.qualities.firstOrNull {
                    it.url.lowercase().contains(".mp4") && (qDigit.isEmpty() || it.quality.contains(qDigit))
                }
                    ?: resolved.qualities.firstOrNull { it.url.lowercase().contains(".mp4") }
                    ?: resolved.qualities.firstOrNull {
                        it.url.lowercase().contains(".m3u8") && (qDigit.isEmpty() || it.quality.contains(qDigit))
                    }
                    ?: resolved.qualities.firstOrNull { it.url.lowercase().contains(".m3u8") }
                    ?: resolved.qualities.firstOrNull()

                if (targetOpt == null) {
                    throw IllegalStateException("No downloadable mirror available")
                }

                val streamUrl = targetOpt.url
                val lowerUrl = streamUrl.lowercase()
                val isHls = lowerUrl.contains(".m3u8")
                val isDash = lowerUrl.contains(".mpd")

                val cookieRaw = targetOpt.signCookie.ifBlank { resolved.cookie }
                val cookieHdr = if (streamUrl.contains("sign=", ignoreCase = true) || cookieRaw.isBlank()) {
                    ""
                } else if (cookieRaw.contains("signCookie=") || cookieRaw.contains("CloudFront-Policy")) {
                    cookieRaw
                } else {
                    "signCookie=$cookieRaw"
                }
                val refererHdr = resolved.referer

                val targetFile = if (isHls && entry.filePath.endsWith(".mp4")) {
                    File(entry.filePath.removeSuffix(".mp4") + ".ts")
                } else {
                    File(entry.filePath)
                }

                val savedPath = if (isDash) {
                    Media3OfflineCache.DASH_PREFIX + streamUrl
                } else {
                    targetFile.absolutePath
                }

                entry = entry.copy(
                    filePath = savedPath,
                    streamUrl = streamUrl,
                    cookie = cookieHdr,
                    referer = refererHdr,
                    quality = targetOpt.quality.ifBlank { entry.quality },
                    status = "DOWNLOADING"
                )
                db.upsertDownload(entry)
                refreshBus()

                val finalSize: Long = when {
                    isHls -> {
                        downloadHlsStream(entry, targetFile)
                        targetFile.length()
                    }
                    isDash -> {
                        downloadMedia3DashStream(entry)
                    }
                    else -> {
                        downloadMp4Stream(entry, targetFile)
                        targetFile.length()
                    }
                }

                if (!isActive || pausedIds.contains(entry.id) || cancelledIds.contains(entry.id)) {
                    return@launch
                }

                db.updateDownloadProgress(entry.id, "COMPLETED", 100, finalSize, finalSize)
                DownloadStateBus.updateSpeed(entry.id, "")
                refreshBus()
                showCompletedNotification(entry, finalSize)
            } catch (_: CancellationException) {
                // Handled by PAUSE or CANCEL
            } catch (_: InterruptedException) {
                // Handled by Media3 DashDownloader cancel
            } catch (e: Exception) {
                if (!pausedIds.contains(entry.id) && !cancelledIds.contains(entry.id)) {
                    db.updateDownloadProgress(entry.id, "FAILED", entry.progress, entry.downloadedBytes, entry.totalBytes)
                    DownloadStateBus.updateSpeed(entry.id, "")
                    refreshBus()
                    updateNotification(
                        title = "Download failed: ${entry.title}",
                        detail = e.message ?: "Network error",
                        progress = 0,
                        downloadId = entry.id,
                        isPaused = true,
                        ongoing = false
                    )
                }
            } finally {
                activeDashDownloaders.remove(entry.id)
                activeJobs.remove(entry.id)
                stopIfIdle()
            }
        }
        activeJobs[initialEntry.id] = job
    }

    private fun downloadMedia3DashStream(entry: DownloadEntry): Long {
        val client = (application as KSFlixApp).container.apiClient.okHttpClient
        val db = (application as KSFlixApp).container.databaseHelper

        val headers = LinkedHashMap<String, String>().apply {
            put("User-Agent", "ExoPlayerLib/2.19.1")
            if (entry.cookie.isNotBlank() && !entry.streamUrl.contains("sign=", ignoreCase = true)) {
                put("Cookie", entry.cookie)
            }
            if (entry.referer.isNotBlank()) {
                put("Referer", entry.referer)
            }
        }

        val okHttpFactory = OkHttpDataSource.Factory(client)
            .setUserAgent("ExoPlayerLib/2.19.1")
            .setDefaultRequestProperties(headers)

        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(Media3OfflineCache.getCache(applicationContext))
            .setUpstreamDataSourceFactory(okHttpFactory)

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(entry.streamUrl))
            .setMimeType(MimeTypes.APPLICATION_MPD)
            .build()

        val downloader = DashDownloader(mediaItem, cacheDataSourceFactory)
        activeDashDownloaders[entry.id] = downloader

        var lastTickMs = System.currentTimeMillis()
        var lastBytes = 0L
        var latestBytes = 0L

        downloader.download { contentLength, bytesDownloaded, percentDownloaded ->
            latestBytes = bytesDownloaded
            val now = System.currentTimeMillis()
            if (now - lastTickMs >= 650L || percentDownloaded >= 99.5f) {
                val deltaBytes = (bytesDownloaded - lastBytes).coerceAtLeast(0L)
                val elapsedSec = ((now - lastTickMs) / 1000.0).coerceAtLeast(0.1)
                val speedStr = formatSpeed(deltaBytes / elapsedSec)
                val pct = if (percentDownloaded >= 0f) {
                    percentDownloaded.toInt().coerceIn(0, 99)
                } else if (contentLength > 0L) {
                    ((bytesDownloaded * 100L) / contentLength).toInt().coerceIn(0, 99)
                } else 0

                db.updateDownloadProgress(
                    entry.id,
                    "DOWNLOADING",
                    pct,
                    bytesDownloaded,
                    contentLength.coerceAtLeast(0L)
                )
                DownloadStateBus.updateSpeed(entry.id, speedStr)
                refreshBus()
                updateNotification(
                    title = "${entry.title} (S${entry.season}E${entry.episode})",
                    detail = "$pct% • $speedStr • ${formatBytes(bytesDownloaded)}",
                    progress = pct,
                    downloadId = entry.id,
                    isPaused = false,
                    ongoing = true
                )
                lastTickMs = now
                lastBytes = bytesDownloaded
            }
        }
        return latestBytes
    }

    private fun removeDashCache(dashUrl: String) {
        val cacheFactory = CacheDataSource.Factory()
            .setCache(Media3OfflineCache.getCache(applicationContext))
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(dashUrl))
            .setMimeType(MimeTypes.APPLICATION_MPD)
            .build()
        DashDownloader(mediaItem, cacheFactory).remove()
    }

    private suspend fun downloadMp4Stream(entry: DownloadEntry, targetFile: File) {
        val client = (application as KSFlixApp).container.apiClient.okHttpClient
        val db = (application as KSFlixApp).container.databaseHelper

        val existingBytes = if (targetFile.exists()) targetFile.length() else 0L
        val reqBuilder = Request.Builder()
            .url(entry.streamUrl)
            .header("User-Agent", "ExoPlayerLib/2.19.1")
        if (entry.cookie.isNotBlank()) reqBuilder.header("Cookie", entry.cookie)
        if (entry.referer.isNotBlank()) reqBuilder.header("Referer", entry.referer)
        if (existingBytes > 0L) reqBuilder.header("Range", "bytes=$existingBytes-")

        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 206) {
                throw IllegalStateException("CDN HTTP ${resp.code}")
            }

            val isResume = (resp.code == 206 && existingBytes > 0L)
            val contentLength = resp.body?.contentLength() ?: -1L
            val totalBytes = when {
                isResume && contentLength > 0L -> existingBytes + contentLength
                contentLength > 0L -> contentLength
                else -> entry.totalBytes
            }
            var downloaded = if (isResume) existingBytes else 0L

            val bodyStream = resp.body?.byteStream() ?: throw IllegalStateException("Empty download body")
            FileOutputStream(targetFile, isResume).use { fos ->
                val buffer = ByteArray(64 * 1024)
                var lastTickMs = System.currentTimeMillis()
                var bytesSinceTick = 0L

                while (serviceScope.isActive && !pausedIds.contains(entry.id) && !cancelledIds.contains(entry.id)) {
                    val read = bodyStream.read(buffer)
                    if (read <= 0) break
                    fos.write(buffer, 0, read)
                    downloaded += read
                    bytesSinceTick += read

                    val now = System.currentTimeMillis()
                    if (now - lastTickMs >= 650L) {
                        val elapsedSec = ((now - lastTickMs) / 1000.0).coerceAtLeast(0.1)
                        val speedStr = formatSpeed(bytesSinceTick / elapsedSec)
                        val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99) else 0

                        db.updateDownloadProgress(entry.id, "DOWNLOADING", pct, downloaded, totalBytes)
                        DownloadStateBus.updateSpeed(entry.id, speedStr)
                        refreshBus()
                        updateNotification(
                            title = "${entry.title} (S${entry.season}E${entry.episode})",
                            detail = "$pct% • $speedStr • ${formatBytes(downloaded)} / ${formatBytes(totalBytes)}",
                            progress = pct,
                            downloadId = entry.id,
                            isPaused = false,
                            ongoing = true
                        )
                        lastTickMs = now
                        bytesSinceTick = 0L
                    }
                }
                fos.flush()
            }
        }
    }

    private suspend fun downloadHlsStream(entry: DownloadEntry, targetFile: File) {
        val client = (application as KSFlixApp).container.apiClient.okHttpClient
        val db = (application as KSFlixApp).container.databaseHelper

        fun buildReq(url: String): Request {
            val b = Request.Builder().url(url).header("User-Agent", "ExoPlayerLib/2.19.1")
            if (entry.cookie.isNotBlank() && !url.contains("sign=", ignoreCase = true)) b.header("Cookie", entry.cookie)
            if (entry.referer.isNotBlank()) b.header("Referer", entry.referer)
            return b.build()
        }

        fun fetchText(url: String): Pair<String, String> {
            client.newCall(buildReq(url)).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HLS playlist HTTP ${resp.code}")
                return resp.request.url.toString() to resp.body?.string().orEmpty()
            }
        }

        var (playlistUrl, playlistText) = fetchText(entry.streamUrl)

        if (playlistText.contains("#EXT-X-STREAM-INF")) {
            val baseUri = URI(playlistUrl)
            val lines = playlistText.lines()
            var bestUrl: String? = null
            var bestBw = -1L
            for (i in lines.indices) {
                val line = lines[i].trim()
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    val bw = Regex("BANDWIDTH=([0-9]+)").find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                    val nextUrl = lines.drop(i + 1).firstOrNull { it.trim().isNotEmpty() && !it.trim().startsWith("#") }?.trim()
                    if (!nextUrl.isNullOrBlank() && bw >= bestBw) {
                        bestBw = bw
                        bestUrl = if (nextUrl.startsWith("http")) nextUrl else baseUri.resolve(nextUrl).toString()
                    }
                }
            }
            if (!bestUrl.isNullOrBlank()) {
                val fetched = fetchText(bestUrl)
                playlistUrl = fetched.first
                playlistText = fetched.second
            }
        }

        val mediaBaseUri = URI(playlistUrl)
        var aesKeyBytes: ByteArray? = null
        var mediaSeq = 0
        val segments = mutableListOf<String>()

        playlistText.lines().forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSeq = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
                line.startsWith("#EXT-X-KEY:") && line.contains("METHOD=AES-128") -> {
                    val keyUriRaw = Regex("""URI="([^"]+)"""").find(line)?.groupValues?.getOrNull(1)
                    if (!keyUriRaw.isNullOrBlank()) {
                        val keyUrl = if (keyUriRaw.startsWith("http")) keyUriRaw else mediaBaseUri.resolve(keyUriRaw).toString()
                        client.newCall(buildReq(keyUrl)).execute().use { kr ->
                            if (kr.isSuccessful) aesKeyBytes = kr.body?.bytes()
                        }
                    }
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    val segUrl = if (line.startsWith("http")) line else mediaBaseUri.resolve(line).toString()
                    segments.add(segUrl)
                }
            }
        }

        if (segments.isEmpty()) throw IllegalStateException("HLS playlist contains no media segments")

        val metaFile = File("${targetFile.absolutePath}.meta")
        val startIndex = if (targetFile.exists() && metaFile.exists()) {
            metaFile.readText().trim().toIntOrNull()?.coerceIn(0, segments.size) ?: 0
        } else 0

        var downloadedBytes = if (startIndex > 0 && targetFile.exists()) targetFile.length() else 0L
        var lastTickMs = System.currentTimeMillis()
        var bytesSinceTick = 0L

        FileOutputStream(targetFile, startIndex > 0).use { fos ->
            for (idx in startIndex until segments.size) {
                if (!serviceScope.isActive || pausedIds.contains(entry.id) || cancelledIds.contains(entry.id)) {
                    metaFile.writeText(idx.toString())
                    return
                }

                val segUrl = segments[idx]
                var segBytes = client.newCall(buildReq(segUrl)).execute().use { sr ->
                    if (!sr.isSuccessful) throw IllegalStateException("Segment $idx HTTP ${sr.code}")
                    sr.body?.bytes() ?: ByteArray(0)
                }

                val key = aesKeyBytes
                if (key != null && key.size == 16 && segBytes.isNotEmpty()) {
                    val seqNum = mediaSeq + idx
                    val iv = ByteArray(16)
                    iv[12] = ((seqNum shr 24) and 0xFF).toByte()
                    iv[13] = ((seqNum shr 16) and 0xFF).toByte()
                    iv[14] = ((seqNum shr 8) and 0xFF).toByte()
                    iv[15] = (seqNum and 0xFF).toByte()
                    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
                    segBytes = cipher.doFinal(segBytes)
                }

                fos.write(segBytes)
                downloadedBytes += segBytes.size
                bytesSinceTick += segBytes.size
                metaFile.writeText((idx + 1).toString())

                val now = System.currentTimeMillis()
                if (now - lastTickMs >= 650L || idx == segments.lastIndex) {
                    val elapsedSec = ((now - lastTickMs) / 1000.0).coerceAtLeast(0.1)
                    val speedStr = formatSpeed(bytesSinceTick / elapsedSec)
                    val pct = (((idx + 1) * 100) / segments.size).coerceIn(0, 99)
                    val estTotal = if (idx > 0) (downloadedBytes * segments.size) / (idx + 1) else 0L

                    db.updateDownloadProgress(entry.id, "DOWNLOADING", pct, downloadedBytes, estTotal)
                    DownloadStateBus.updateSpeed(entry.id, speedStr)
                    refreshBus()
                    updateNotification(
                        title = "${entry.title} (S${entry.season}E${entry.episode})",
                        detail = "$pct% • $speedStr • ${formatBytes(downloadedBytes)}",
                        progress = pct,
                        downloadId = entry.id,
                        isPaused = false,
                        ongoing = true
                    )
                    lastTickMs = now
                    bytesSinceTick = 0L
                }
            }
            fos.flush()
        }
        runCatching { metaFile.delete() }
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Offline Downloads",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows progress for KSFlix offline video downloads"
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun promoteForeground(title: String, progress: Int, downloadId: String, isPaused: Boolean) {
        val notif = buildNotification(title, "Connecting...", progress, downloadId, isPaused, ongoing = true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(FOREGROUND_NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(FOREGROUND_NOTIF_ID, notif)
        }
    }

    private fun updateNotification(
        title: String,
        detail: String,
        progress: Int,
        downloadId: String,
        isPaused: Boolean,
        ongoing: Boolean
    ) {
        val notif = buildNotification(title, detail, progress, downloadId, isPaused, ongoing)
        notificationManager.notify(if (ongoing) FOREGROUND_NOTIF_ID else notifIdFor(downloadId), notif)
    }

    private fun buildNotification(
        title: String,
        detail: String,
        progress: Int,
        downloadId: String,
        isPaused: Boolean,
        ongoing: Boolean
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleAction = if (isPaused) ACTION_RESUME else ACTION_PAUSE
        val toggleLabel = if (isPaused) "Resume" else "Pause"
        val toggleIntent = PendingIntent.getService(
            this,
            downloadId.hashCode() + 1,
            Intent(this, DownloadForegroundService::class.java).apply {
                action = toggleAction
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = PendingIntent.getService(
            this,
            downloadId.hashCode() + 2,
            Intent(this, DownloadForegroundService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(detail)
            .setContentIntent(openIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(ongoing)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, "Cancel", cancelIntent)

        if (ongoing) {
            builder.setProgress(100, progress, progress == 0)
        }
        return builder.build()
    }

    private fun showCompletedNotification(entry: DownloadEntry, totalBytes: Long) {
        val openIntent = PendingIntent.getActivity(
            this,
            entry.id.hashCode(),
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Downloaded: ${entry.title}")
            .setContentText("S${entry.season} E${entry.episode} • ${formatBytes(totalBytes)} • Ready offline")
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(notifIdFor(entry.id), notif)
    }

    private fun notifIdFor(downloadId: String): Int = 5000 + (downloadId.hashCode() and 0x0FFF)

    private fun refreshBus() {
        val db = (application as KSFlixApp).container.databaseHelper
        DownloadStateBus.publishList(db.getDownloads())
    }

    private fun stopIfIdle() {
        if (activeJobs.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        activeDashDownloaders.values.forEach { runCatching { it.cancel() } }
        activeDashDownloaders.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun formatSpeed(bytesPerSec: Double): String {
        val mb = bytesPerSec / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB/s", mb)
        else String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) String.format(Locale.US, "%.2f GB", mb / 1024.0)
        else String.format(Locale.US, "%.1f MB", mb)
    }
}
