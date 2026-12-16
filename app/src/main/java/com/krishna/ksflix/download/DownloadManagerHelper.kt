package com.krishna.ksflix.download

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.dash.offline.DashDownloader
import com.krishna.ksflix.data.local.LocalDatabaseHelper
import com.krishna.ksflix.data.model.DownloadEntry
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class DownloadManagerHelper(
    private val context: Context,
    private val db: LocalDatabaseHelper
) {
    private val cleanupExecutor = Executors.newSingleThreadExecutor()

    val downloads: StateFlow<List<DownloadEntry>> = DownloadStateBus.downloads
    val speeds: StateFlow<SpeedMap> = DownloadStateBus.speeds

    init {
        refresh()
    }

    fun refresh() {
        DownloadStateBus.publishList(db.getDownloads())
    }

    fun buildDownloadId(subjectId: String, season: Int, episode: Int): String =
        "${subjectId}_s${season}_e${episode}"

    fun startDownload(
        subjectId: String,
        title: String,
        poster: String,
        season: Int = 1,
        episode: Int = 1,
        quality: String = "720p",
        resourceId: String? = null
    ) {
        val id = buildDownloadId(subjectId, season, episode)
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_START
            putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, id)
            putExtra(DownloadForegroundService.EXTRA_SUBJECT_ID, subjectId)
            putExtra(DownloadForegroundService.EXTRA_TITLE, title)
            putExtra(DownloadForegroundService.EXTRA_POSTER, poster)
            putExtra(DownloadForegroundService.EXTRA_SEASON, season)
            putExtra(DownloadForegroundService.EXTRA_EPISODE, episode)
            putExtra(DownloadForegroundService.EXTRA_QUALITY, quality)
            if (!resourceId.isNullOrBlank()) {
                putExtra(DownloadForegroundService.EXTRA_RESOURCE_ID, resourceId)
            }
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun startBatchDownload(
        subjectId: String,
        title: String,
        poster: String,
        episodes: List<Pair<Int, Int>>,
        quality: String = "720p",
        resourceId: String? = null
    ) {
        episodes.forEach { (season, episode) ->
            startDownload(
                subjectId = subjectId,
                title = title,
                poster = poster,
                season = season,
                episode = episode,
                quality = quality,
                resourceId = resourceId
            )
        }
    }

    fun pauseDownload(downloadId: String) {
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_PAUSE
            putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, downloadId)
        }
        context.startService(intent)
    }

    fun resumeDownload(downloadId: String) {
        val intent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_RESUME
            putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, downloadId)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun cancelOrDeleteDownload(downloadId: String) {
        val existing = db.getDownloads().firstOrNull { it.id == downloadId }
        if (existing != null && (existing.status == "DOWNLOADING" || existing.status == "QUEUED")) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = DownloadForegroundService.ACTION_CANCEL
                putExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, downloadId)
            }
            context.startService(intent)
        } else {
            if (existing != null) {
                if (Media3OfflineCache.isMedia3DashPath(existing.filePath)) {
                    val dashUrl = Media3OfflineCache.extractDashUrl(existing.filePath)
                    cleanupExecutor.execute {
                        runCatching {
                            val cf = CacheDataSource.Factory()
                                .setCache(Media3OfflineCache.getCache(context))
                            val mi = MediaItem.Builder()
                                .setUri(Uri.parse(dashUrl))
                                .setMimeType(MimeTypes.APPLICATION_MPD)
                                .build()
                            DashDownloader(mi, cf).remove()
                        }
                    }
                } else {
                    runCatching { File(existing.filePath).delete() }
                    runCatching { File("${existing.filePath}.meta").delete() }
                }
            }
            db.deleteDownload(downloadId)
            refresh()
        }
    }
}
