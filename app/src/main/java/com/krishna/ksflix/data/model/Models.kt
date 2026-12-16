package com.krishna.ksflix.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class MediaItem(
    val subjectId: String,
    val title: String,
    val poster: String,
    val score: String = "N/A",
    val releaseYear: String = "N/A",
    val subjectType: Int = 1, // 1 = Movie, 2 = Series/Anime
    val runtime: String = "",
    val description: String = "",
    val actionType: String = "movie",
    val categoryId: String? = null,
    val isFavorite: Boolean = false
) {
    val isSeries: Boolean get() = subjectType == 2
}

@Immutable
data class HomeSection(
    val title: String,
    val type: String = "SUBJECTS_MOVIE",
    val items: List<MediaItem> = emptyList()
)

@Immutable
data class CastMember(
    val name: String,
    val role: String,
    val avatar: String
)

@Immutable
data class LanguageOption(
    val resourceId: String?,
    val subjectId: String,
    val name: String,
    val type: String // "dub" or "resource"
)

@Immutable
data class EpisodeItem(
    val season: Int,
    val episode: Int,
    val title: String,
    val id: String,
    val thumbnail: String = ""
)

@Immutable
data class SeasonGroup(
    val seasonNumber: Int,
    val episodes: List<EpisodeItem>
)

@Immutable
data class MediaDetail(
    val item: MediaItem,
    val cast: List<CastMember> = emptyList(),
    val languages: List<LanguageOption> = emptyList(),
    val seasons: List<SeasonGroup> = emptyList(),
    val recommendations: List<MediaItem> = emptyList()
)

@Immutable
data class StreamQualityOption(
    val url: String,
    val quality: String,
    val signCookie: String = "",
    val codec: String = "",
    val resourceId: String = "",
    val durationSec: Int = 0
)

@Immutable
data class SubtitleTrack(
    val url: String,
    val language: String,
    val langCode: String = ""
)

@Immutable
data class ResolvedStream(
    val url: String,
    val cookie: String,
    val referer: String,
    val userAgent: String,
    val headers: Map<String, String>,
    val isHls: Boolean,
    val isDash: Boolean,
    val durationSec: Int,
    val qualities: List<StreamQualityOption>,
    val subtitles: List<SubtitleTrack>,
    val streamId: String,
    val season: Int,
    val episode: Int
)

@Immutable
data class WatchHistoryEntry(
    val subjectId: String,
    val title: String,
    val poster: String,
    val subjectType: Int,
    val season: Int,
    val episode: Int,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class WatchlistEntry(
    val subjectId: String,
    val title: String,
    val poster: String,
    val score: String,
    val releaseYear: String,
    val subjectType: Int,
    val addedAt: Long
)

@Immutable
data class DownloadEntry(
    val id: String,
    val subjectId: String,
    val title: String,
    val poster: String,
    val season: Int,
    val episode: Int,
    val quality: String,
    val filePath: String,
    val status: String, // QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED
    val progress: Int,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val streamUrl: String,
    val cookie: String,
    val referer: String,
    val createdAt: Long
)

@Immutable
data class AuthResult(
    val success: Boolean,
    val message: String,
    val token: String = "",
    val userId: String = ""
)
