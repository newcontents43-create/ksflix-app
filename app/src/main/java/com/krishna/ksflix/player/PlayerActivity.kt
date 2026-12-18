package com.krishna.ksflix.player

import com.krishna.ksflix.ui.theme.liquidGlass
import com.krishna.ksflix.ui.theme.liquidGlassChip
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon as AndroidIcon
import android.media.AudioManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Bundle
import android.util.Rational
import android.util.TypedValue
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import android.view.KeyEvent
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.krishna.ksflix.KSFlixApp
import com.krishna.ksflix.download.Media3OfflineCache
import com.krishna.ksflix.data.model.MediaDetail
import com.krishna.ksflix.data.model.ResolvedStream
import com.krishna.ksflix.data.model.StreamQualityOption
import com.krishna.ksflix.data.model.SubtitleTrack
import com.krishna.ksflix.data.model.WatchHistoryEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private enum class ActiveSheet { NONE, QUALITY, SUBTITLE, SPEED }

private data class AdaptiveTrackOption(
    val label: String,
    val height: Int,
    val trackGroup: TrackGroup,
    val trackIndex: Int
)

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SUBJECT_ID = "extra_subject_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_POSTER = "extra_poster"
        const val EXTRA_SUBJECT_TYPE = "extra_subject_type"
        const val EXTRA_SEASON = "extra_season"
        const val EXTRA_EPISODE = "extra_episode"
        const val EXTRA_TOTAL_EPISODES = "extra_total_episodes"
        const val EXTRA_RESOURCE_ID = "extra_resource_id"
        const val EXTRA_LOCAL_FILE_PATH = "extra_local_file_path"

        private const val ACTION_PIP_CONTROL = "com.krishna.ksflix.PIP_CONTROL"
        private const val EXTRA_PIP_CMD = "pip_cmd"
        private const val CMD_TOGGLE_PLAY = 1
        private const val CMD_NEXT_EP = 2

        fun createIntent(
            context: Context,
            subjectId: String,
            title: String,
            poster: String = "",
            subjectType: Int = 1,
            season: Int = 1,
            episode: Int = 1,
            totalEpisodes: Int = 1,
            resourceId: String? = null,
            localFilePath: String? = null
        ): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_SUBJECT_ID, subjectId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_POSTER, poster)
                putExtra(EXTRA_SUBJECT_TYPE, subjectType)
                putExtra(EXTRA_SEASON, season)
                putExtra(EXTRA_EPISODE, episode)
                putExtra(EXTRA_TOTAL_EPISODES, totalEpisodes)
                if (!resourceId.isNullOrBlank()) putExtra(EXTRA_RESOURCE_ID, resourceId)
                if (!localFilePath.isNullOrBlank()) putExtra(EXTRA_LOCAL_FILE_PATH, localFilePath)
            }
        }
    }

    private lateinit var localProxy: LocalMediaProxy
    private lateinit var audioManager: AudioManager
    private var activeExoPlayer: ExoPlayer? = null
    private var activeMediaSession: MediaSession? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentBoostPercent: Int = 100

    private fun releaseLoudnessEnhancer() {
        runCatching {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        }
        loudnessEnhancer = null
    }

    private fun applyVolumeBoost(audioSessionId: Int, boostPct: Int) {
        currentBoostPercent = boostPct.coerceIn(100, 200)
        if (currentBoostPercent <= 100) {
            runCatching {
                loudnessEnhancer?.setTargetGain(0)
                loudnessEnhancer?.enabled = false
            }
            return
        }
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        runCatching {
            if (loudnessEnhancer == null) {
                loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            }
            val gainMb = ((currentBoostPercent - 100) * 15).coerceIn(0, 1500)
            loudnessEnhancer?.setTargetGain(gainMb)
            loudnessEnhancer?.enabled = true
        }.onFailure {
            releaseLoudnessEnhancer()
        }
    }

    private var subjectIdState by mutableStateOf("")
    private var titleState by mutableStateOf("")
    private var posterState by mutableStateOf("")
    private var subjectTypeState by mutableIntStateOf(1)
    private var seasonState by mutableIntStateOf(1)
    private var episodeState by mutableIntStateOf(1)
    private var totalEpisodesState by mutableIntStateOf(1)
    private var resourceIdState by mutableStateOf<String?>(null)
    private var localFilePathState by mutableStateOf<String?>(null)

    private var inPipModeState by mutableStateOf(false)
    private var isPlayingRef by mutableStateOf(false)
    private var reloadTrigger by mutableIntStateOf(0)

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_PIP_CONTROL) return
            when (intent.getIntExtra(EXTRA_PIP_CMD, 0)) {
                CMD_TOGGLE_PLAY -> {
                    activeExoPlayer?.let { p ->
                        if (p.isPlaying) p.pause() else p.play()
                        updatePipActions(p.isPlaying)
                    }
                }
                CMD_NEXT_EP -> {
                    if (subjectTypeState == 2 && episodeState < totalEpisodesState) {
                        saveCurrentProgress()
                        episodeState += 1
                        localFilePathState = null
                        reloadTrigger += 1
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        val appContainer = (application as KSFlixApp).container
        localProxy = LocalMediaProxy(appContainer.apiClient.okHttpClient)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        readIntentExtras(intent)

        ContextCompat.registerReceiver(
            this,
            pipReceiver,
            IntentFilter(ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFE50914),
                    onPrimary = Color.White,
                    background = Color(0xFF000000),
                    surface = Color(0xFF0E0E0E),
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF000000)) {
                    PlayerScreenContent()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        saveCurrentProgress()
        setIntent(intent)
        readIntentExtras(intent)
        reloadTrigger += 1
    }

    private fun readIntentExtras(intent: Intent) {
        subjectIdState = intent.getStringExtra(EXTRA_SUBJECT_ID).orEmpty()
        titleState = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "KSFlix" }
        posterState = intent.getStringExtra(EXTRA_POSTER).orEmpty()
        subjectTypeState = intent.getIntExtra(EXTRA_SUBJECT_TYPE, 1)
        seasonState = intent.getIntExtra(EXTRA_SEASON, 1).coerceAtLeast(1)
        episodeState = intent.getIntExtra(EXTRA_EPISODE, 1).coerceAtLeast(1)
        totalEpisodesState = intent.getIntExtra(EXTRA_TOTAL_EPISODES, 1).coerceAtLeast(episodeState)
        resourceIdState = intent.getStringExtra(EXTRA_RESOURCE_ID)
        localFilePathState = intent.getStringExtra(EXTRA_LOCAL_FILE_PATH)
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !inPipModeState) hideSystemBars()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isPlayingRef && !inPipModeState) enterPipModeNow()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipModeState = isInPictureInPictureMode
        if (!isInPictureInPictureMode) hideSystemBars()
    }

    private fun buildPipParams(playing: Boolean): PictureInPictureParams {
        val actions = mutableListOf<RemoteAction>()

        val toggleIntent = PendingIntent.getBroadcast(
            this,
            CMD_TOGGLE_PLAY,
            Intent(ACTION_PIP_CONTROL).setPackage(packageName).putExtra(EXTRA_PIP_CMD, CMD_TOGGLE_PLAY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playPauseIcon = AndroidIcon.createWithResource(
            this,
            if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        )
        actions.add(
            RemoteAction(
                playPauseIcon,
                if (playing) "Pause" else "Play",
                if (playing) "Pause playback" else "Resume playback",
                toggleIntent
            )
        )

        if (subjectTypeState == 2 && episodeState < totalEpisodesState) {
            val nextIntent = PendingIntent.getBroadcast(
                this,
                CMD_NEXT_EP,
                Intent(ACTION_PIP_CONTROL).setPackage(packageName).putExtra(EXTRA_PIP_CMD, CMD_NEXT_EP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            actions.add(
                RemoteAction(
                    AndroidIcon.createWithResource(this, android.R.drawable.ic_media_next),
                    "Next",
                    "Next episode",
                    nextIntent
                )
            )
        }

        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(actions)
            .build()
    }

    private fun enterPipModeNow() {
        runCatching { enterPictureInPictureMode(buildPipParams(isPlayingRef)) }
    }

    private fun updatePipActions(playing: Boolean) {
        if (inPipModeState) {
            runCatching { setPictureInPictureParams(buildPipParams(playing)) }
        }
    }

    private fun saveCurrentProgress() {
        val player = activeExoPlayer ?: return
        val sid = subjectIdState
        if (sid.isBlank()) return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        if (pos < 2_000L) return

        val db = (application as KSFlixApp).container.databaseHelper
        db.upsertHistory(
            WatchHistoryEntry(
                subjectId = sid,
                title = titleState,
                poster = posterState,
                subjectType = subjectTypeState,
                season = seasonState,
                episode = episodeState,
                positionMs = pos,
                durationMs = dur,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    override fun onPause() {
        super.onPause()
        saveCurrentProgress()
        if (!inPipModeState) activeExoPlayer?.pause()
    }

    override fun onDestroy() {
        saveCurrentProgress()
        runCatching { unregisterReceiver(pipReceiver) }
        runCatching { activeMediaSession?.release() }
        activeMediaSession = null
        releaseLoudnessEnhancer()
        activeExoPlayer?.release()
        activeExoPlayer = null
        localProxy.stop()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val player = activeExoPlayer
        if (player != null) {
            when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_HEADSETHOOK -> {
                    if (player.isPlaying) player.pause() else player.play()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    player.play()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    player.pause()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    @Composable
    private fun PlayerScreenContent() {
        val container = (application as KSFlixApp).container
        val repo = container.repository
        val cache = container.catalogCache
        val config = container.configManager
        val db = container.databaseHelper
        val scope = rememberCoroutineScope()

        var isResolving by remember { mutableStateOf(true) }
        var pendingResumeMs by remember { mutableStateOf<Long?>(null) }
        var isBuffering by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        var resolvedStream by remember { mutableStateOf<ResolvedStream?>(null) }
        var mediaDetail by remember { mutableStateOf<MediaDetail?>(null) }
        var selectedQualityIdx by remember { mutableIntStateOf(0) }
        var adaptiveTracks by remember { mutableStateOf<List<AdaptiveTrackOption>>(emptyList()) }
        var selectedAdaptiveHeight by remember { mutableIntStateOf(0) } // 0 = Auto
        var activeVideoHeight by remember { mutableIntStateOf(0) }

        var activeSubtitle by remember { mutableStateOf<SubtitleTrack?>(null) }
        var subSearchQuery by remember { mutableStateOf("") }
        var subSearchLoading by remember { mutableStateOf(false) }
        var searchedSubtitles by remember { mutableStateOf<List<SubtitleTrack>>(emptyList()) }

        var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
        var volumeBoostPct by remember { mutableIntStateOf(100) }
                var showRemainingTime by remember { mutableStateOf(false) }
        var hudProgress by remember { mutableStateOf<Float?>(null) }
        var hudIsBoost by remember { mutableStateOf(false) }
        var knownFullDurationMs by remember { mutableLongStateOf(0L) }
        var lastGoodQualityIdx by remember { mutableIntStateOf(0) }
        var pendingRestoreQualityIdx by remember { mutableStateOf<Int?>(null) }
        var truncatedQualityIndices by remember { mutableStateOf(setOf<Int>()) }
        var isHoldBoostActive by remember { mutableStateOf(false) }
        var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
        var subtitleSizeSp by remember { mutableFloatStateOf(config.subtitleFontSizeSp) }

        var showControls by remember { mutableStateOf(true) }
        var isLocked by remember { mutableStateOf(false) }
        var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
        var showDrawer by remember { mutableStateOf(false) }
        var drawerTab by remember { mutableIntStateOf(0) } // 0 = Episodes, 1 = Audio/Dubs
        var drawerSeasonIdx by remember { mutableIntStateOf(0) }
        var nextEpDismissed by remember { mutableStateOf(false) }
        var controlsPing by remember { mutableIntStateOf(0) }

        var isPlaying by remember { mutableStateOf(false) }
        var currentPosMs by remember { mutableLongStateOf(0L) }
        var durationMs by remember { mutableLongStateOf(0L) }
        var isSeeking by remember { mutableStateOf(false) }
        var seekSliderValue by remember { mutableFloatStateOf(0f) }

        var hudLabel by remember { mutableStateOf<String?>(null) }
        var hudIcon by remember { mutableStateOf<ImageVector?>(null) }
        var hudTick by remember { mutableIntStateOf(0) }

        var exoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

        fun showHud(label: String, icon: ImageVector, progress: Float? = null, isBoost: Boolean = false) {
            hudProgress = progress
            hudIsBoost = isBoost
            hudLabel = label
            hudIcon = icon
            hudTick += 1
        }

        // Load episodes & dubs metadata in background for in-player drawer + real episode count
        LaunchedEffect(subjectIdState) {
            if (subjectIdState.isBlank()) return@LaunchedEffect
            subSearchQuery = titleState.replace(Regex("\\[.*?\\]"), "").trim()
            val cached = cache.getDetail(subjectIdState)
            val fetched = cached ?: runCatching { repo.getDetail(subjectIdState) }.getOrNull()
            if (fetched != null) {
                if (cached == null) cache.putDetail(subjectIdState, fetched)
                mediaDetail = fetched
                val sIdx = fetched.seasons.indexOfFirst { it.seasonNumber == seasonState }.coerceAtLeast(0)
                drawerSeasonIdx = sIdx
                val realCount = fetched.seasons.getOrNull(sIdx)?.episodes?.size ?: 0
                if (realCount > 0) {
                    totalEpisodesState = realCount
                    if (fetched.seasons.isNotEmpty()) subjectTypeState = 2
                }
            }
        }

        fun buildAndPreparePlayer(
            mediaUrl: String,
            headers: Map<String, String>,
            isHls: Boolean,
            subtitle: SubtitleTrack?,
            seekToMs: Long,
            isOfflineDash: Boolean = false
        ) {
            runCatching { activeMediaSession?.release() }
            activeMediaSession = null
            releaseLoudnessEnhancer()
            activeExoPlayer?.release()
            adaptiveTracks = emptyList()
            selectedAdaptiveHeight = 0
            activeVideoHeight = 0

            val dataSourceFactory = if (isOfflineDash) {
                CacheDataSource.Factory()
                    .setCache(Media3OfflineCache.getCache(this@PlayerActivity))
                    .setUpstreamDataSourceFactory(null)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            } else {
                val okHttpFactory = OkHttpDataSource.Factory(container.apiClient.okHttpClient)
                    .setUserAgent(headers["User-Agent"] ?: "ExoPlayerLib/2.19.1")
                    .setDefaultRequestProperties(headers)
                DefaultDataSource.Factory(this@PlayerActivity, okHttpFactory)
            }
            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

            val audioAttrs = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()

            val player = ExoPlayer.Builder(this@PlayerActivity)
                .setMediaSourceFactory(mediaSourceFactory)
                .setAudioAttributes(audioAttrs, true)
                .setHandleAudioBecomingNoisy(true)
                .build()

            val effectiveUrl = if (isHls && !mediaUrl.startsWith("file://")) {
                val sid = localProxy.registerSession(headers)
                localProxy.buildHlsProxyUrl(sid, mediaUrl)
            } else {
                mediaUrl
            }

            val itemBuilder = MediaItem.Builder().setUri(Uri.parse(effectiveUrl))
            if (isHls) {
                itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            } else if (mediaUrl.lowercase().contains(".mpd")) {
                itemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            }

            if (subtitle != null && subtitle.url.isNotBlank()) {
                val proxiedSubUrl = localProxy.buildSubtitleProxyUrl(subtitle.url, headers)
                val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(proxiedSubUrl))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage(subtitle.langCode.ifBlank { "en" })
                    .setLabel(subtitle.language)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                itemBuilder.setSubtitleConfigurations(listOf(subConfig))
            }

            player.addListener(object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    releaseLoudnessEnhancer()
                    if (currentBoostPercent > 100) {
                        applyVolumeBoost(audioSessionId, currentBoostPercent)
                    }
                }
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                    isPlayingRef = playing
                    updatePipActions(playing)
                }

                override fun onTracksChanged(tracks: Tracks) {
                    val found = mutableListOf<AdaptiveTrackOption>()
                    var currentHeight = 0
                    for (group in tracks.groups) {
                        if (group.type == C.TRACK_TYPE_VIDEO) {
                            for (i in 0 until group.length) {
                                if (!group.isTrackSupported(i)) continue
                                val fmt = group.getTrackFormat(i)
                                if (fmt.height > 0) {
                                    if (group.isTrackSelected(i)) currentHeight = fmt.height
                                    found.add(
                                        AdaptiveTrackOption(
                                            label = "${fmt.height}p",
                                            height = fmt.height,
                                            trackGroup = group.mediaTrackGroup,
                                            trackIndex = i
                                        )
                                    )
                                }
                            }
                        }
                    }
                    adaptiveTracks = found.distinctBy { it.height }.sortedByDescending { it.height }
                    if (currentHeight > 0) activeVideoHeight = currentHeight
                }

                override fun onPlaybackStateChanged(state: Int) {
                    isBuffering = (state == Player.STATE_BUFFERING)
                    if (state == Player.STATE_READY) {
                        val d = player.duration
                        if (d != C.TIME_UNSET && d > 0L) {
                            durationMs = d
                            val streamQuals = resolvedStream?.qualities.orEmpty()
                            val isFifteenMinCap = localFilePathState.isNullOrBlank() &&
                                streamQuals.size > 1 &&
                                d in 885_000L..915_000L
                            val isShorterThanKnown = knownFullDurationMs >= 1_000_000L &&
                                d < (knownFullDurationMs * 0.78).toLong()
                            if (isShorterThanKnown || isFifteenMinCap) {
                                val updatedTrunc = truncatedQualityIndices + selectedQualityIdx
                                val fallbackIdx = when {
                                    knownFullDurationMs > 960_000L &&
                                        lastGoodQualityIdx != selectedQualityIdx &&
                                        lastGoodQualityIdx !in updatedTrunc &&
                                        lastGoodQualityIdx in streamQuals.indices -> lastGoodQualityIdx
                                    else -> streamQuals.indices
                                        .filter { it !in updatedTrunc }
                                        .minByOrNull { idx ->
                                            val q = streamQuals[idx]
                                            val u = q.url.lowercase()
                                            val c = q.codec.lowercase()
                                            val ql = q.quality.lowercase()
                                            val isHevc = c.contains("hevc") || c.contains("265") || u.contains("hevc") || u.contains("265")
                                            val isMp4 = u.contains(".mp4")
                                            when {
                                                isMp4 && !isHevc && ql.contains("480") -> 0
                                                isMp4 && !isHevc && ql.contains("360") -> 1
                                                isMp4 && !isHevc -> 2
                                                isMp4 -> 3
                                                else -> 4
                                            }
                                        }
                                }
                                if (fallbackIdx != null && fallbackIdx != selectedQualityIdx) {
                                    truncatedQualityIndices = updatedTrunc
                                    showHud("Restored full episode", Icons.Rounded.HighQuality)
                                    pendingRestoreQualityIdx = fallbackIdx
                                } else if (knownFullDurationMs == 0L || d >= knownFullDurationMs) {
                                    knownFullDurationMs = d
                                    lastGoodQualityIdx = selectedQualityIdx
                                }
                            } else if (knownFullDurationMs == 0L || d >= knownFullDurationMs) {
                                knownFullDurationMs = d
                                lastGoodQualityIdx = selectedQualityIdx
                            }
                        }
                        val vh = player.videoFormat?.height ?: 0
                        if (vh > 0) activeVideoHeight = vh
                    } else if (state == Player.STATE_ENDED) {
                        saveCurrentProgress()
                        if (subjectTypeState == 2 && episodeState < totalEpisodesState && !nextEpDismissed) {
                            episodeState += 1
                            localFilePathState = null
                            reloadTrigger += 1
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    errorMessage = "Playback error (${error.errorCodeName}): ${error.localizedMessage ?: "Stream failed"}"
                }
            })

            player.setMediaItem(itemBuilder.build())
            player.playbackParameters = PlaybackParameters(playbackSpeed)
            if (seekToMs > 0L) player.seekTo(seekToMs)
            player.prepare()
            player.playWhenReady = true

            activeExoPlayer = player
            runCatching { activeMediaSession?.release() }
            activeMediaSession = runCatching {
                MediaSession.Builder(this@PlayerActivity, player)
                    .setId("uk_player_${System.currentTimeMillis()}")
                    .build()
            }.getOrNull()
            exoPlayer = player
            if (currentBoostPercent > 100) {
                applyVolumeBoost(player.audioSessionId, currentBoostPercent)
            }
        }

        fun loadCurrentEpisode(overrideResumeMs: Long? = null) {
            scope.launch {
                knownFullDurationMs = 0L
                truncatedQualityIndices = emptySet()
                isResolving = true
                errorMessage = null
                nextEpDismissed = false

                val savedHistory = db.getHistoryItem(subjectIdState)
                val forcedResume = overrideResumeMs ?: pendingResumeMs
                pendingResumeMs = null
                val resumePos = forcedResume ?: if (
                    savedHistory != null &&
                    savedHistory.season == seasonState &&
                    savedHistory.episode == episodeState &&
                    savedHistory.positionMs > 5_000L &&
                    (savedHistory.durationMs == 0L || savedHistory.positionMs < (savedHistory.durationMs * 0.95).toLong())
                ) {
                    savedHistory.positionMs
                } else {
                    0L
                }

                val offlinePath = localFilePathState
                if (Media3OfflineCache.isMedia3DashPath(offlinePath)) {
                    val dashUrl = Media3OfflineCache.extractDashUrl(offlinePath!!)
                    resolvedStream = null
                    activeSubtitle = null
                    isResolving = false
                    buildAndPreparePlayer(
                        mediaUrl = dashUrl,
                        headers = emptyMap(),
                        isHls = false,
                        subtitle = null,
                        seekToMs = resumePos,
                        isOfflineDash = true
                    )
                    return@launch
                }
                if (!offlinePath.isNullOrBlank() && File(offlinePath).exists()) {
                    resolvedStream = null
                    activeSubtitle = null
                    isResolving = false
                    buildAndPreparePlayer(
                        mediaUrl = Uri.fromFile(File(offlinePath)).toString(),
                        headers = emptyMap(),
                        isHls = false,
                        subtitle = null,
                        seekToMs = resumePos
                    )
                    return@launch
                }

                val reqSeason = if (subjectTypeState == 1) 0 else seasonState
                val reqEpisode = if (subjectTypeState == 1) 0 else episodeState
                runCatching {
                    repo.resolveStream(
                        subjectId = subjectIdState,
                        season = reqSeason,
                        episode = reqEpisode,
                        preferredQuality = config.defaultQuality,
                        resourceId = resourceIdState
                    )
                }.onSuccess { stream ->
                    resolvedStream = stream
                    selectedQualityIdx = stream.qualities
                        .indexOfFirst { it.url == stream.url }
                        .coerceAtLeast(0)
                        lastGoodQualityIdx = selectedQualityIdx

                    val enSub = stream.subtitles.firstOrNull {
                        it.langCode.equals("en", ignoreCase = true) ||
                            it.language.contains("english", ignoreCase = true)
                    }
                    activeSubtitle = enSub

                    isResolving = false
                    buildAndPreparePlayer(
                        mediaUrl = stream.url,
                        headers = stream.headers,
                        isHls = stream.isHls,
                        subtitle = enSub,
                        seekToMs = resumePos
                    )
                }.onFailure { err ->
                    isResolving = false
                    errorMessage = err.message ?: "Failed to resolve stream"
                }
            }
        }

        fun switchQualityOrSubtitle(newQualityIdx: Int, newSub: SubtitleTrack?) {
            val stream = resolvedStream ?: return
            val opt: StreamQualityOption = stream.qualities.getOrNull(newQualityIdx) ?: return
            val resumePos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: currentPosMs
            selectedQualityIdx = newQualityIdx
            activeSubtitle = newSub

            val lowerUrl = opt.url.lowercase()
            val isHls = lowerUrl.contains(".m3u8")
            val isDash = lowerUrl.contains(".mpd")
            val headers = LinkedHashMap<String, String>().apply {
                put("User-Agent", stream.userAgent)
                val rawCookie = opt.signCookie.ifBlank { stream.cookie }
                if (rawCookie.isNotBlank() && !opt.url.contains("sign=", ignoreCase = true)) {
                    val norm = if (rawCookie.contains("signCookie=") || rawCookie.contains("CloudFront-Policy")) {
                        rawCookie
                    } else {
                        "signCookie=$rawCookie"
                    }
                    put("Cookie", norm)
                }
                if (stream.referer.isNotBlank()) put("Referer", stream.referer)
            }

            errorMessage = null
            buildAndPreparePlayer(
                mediaUrl = opt.url,
                headers = headers,
                isHls = isHls,
                subtitle = newSub,
                seekToMs = resumePos
            )
        }

        fun skipIntro85s() {
            exoPlayer?.let { p ->
                val maxD = p.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
                p.seekTo((p.currentPosition + 85_000L).coerceAtMost(maxD))
                showHud("+85s Intro Skipped", Icons.Rounded.FastForward)
                controlsPing += 1
            }
        }

        fun openInExternalPlayer() {
            val offlinePath = localFilePathState
            if (Media3OfflineCache.isMedia3DashPath(offlinePath)) {
                Toast.makeText(this@PlayerActivity, "Offline DASH plays only in built-in player", Toast.LENGTH_SHORT).show()
                return
            }
            exoPlayer?.pause()
            runCatching {
                val playIntent = Intent(Intent.ACTION_VIEW).apply {
                    putExtra("title", titleState)
                }
                if (!offlinePath.isNullOrBlank() && File(offlinePath).exists()) {
                    val uri = FileProvider.getUriForFile(
                        this@PlayerActivity,
                        "${packageName}.fileprovider",
                        File(offlinePath)
                    )
                    playIntent.setDataAndType(uri, "video/*")
                    playIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else {
                    val st = resolvedStream ?: run {
                        Toast.makeText(this@PlayerActivity, "Stream not ready yet", Toast.LENGTH_SHORT).show()
                        return
                    }
                    val chosenOpt = st.qualities.getOrNull(selectedQualityIdx)
                    val targetUrl = chosenOpt?.url ?: st.url
                    val isHlsUrl = targetUrl.lowercase().contains(".m3u8")
                    val extUrl = if (isHlsUrl) {
                        val sid = localProxy.registerSession(st.headers)
                        localProxy.buildHlsProxyUrl(sid, targetUrl)
                    } else {
                        targetUrl
                    }
                    playIntent.setDataAndType(Uri.parse(extUrl), "video/*")
                    val hdrList = mutableListOf<String>()
                    st.headers.forEach { (k, v) ->
                        hdrList.add(k)
                        hdrList.add(v)
                    }
                    if (hdrList.isNotEmpty()) {
                        playIntent.putExtra("headers", hdrList.toTypedArray())
                    }
                }
                startActivity(Intent.createChooser(playIntent, "Open in MX Player / VLC"))
            }.onFailure {
                Toast.makeText(this@PlayerActivity, "No external video player found", Toast.LENGTH_SHORT).show()
            }
        }

        LaunchedEffect(subjectIdState, seasonState, episodeState, reloadTrigger) {
            loadCurrentEpisode()
        }

        LaunchedEffect(pendingRestoreQualityIdx) {
            val targetIdx = pendingRestoreQualityIdx ?: return@LaunchedEffect
            pendingRestoreQualityIdx = null
            switchQualityOrSubtitle(targetIdx, activeSubtitle)
        }
        LaunchedEffect(exoPlayer) {
            var saveCounter = 0
            while (true) {
                val p = exoPlayer
                if (p != null) {
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    val dur = p.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: durationMs
                    currentPosMs = pos
                    durationMs = dur
                    if (!isSeeking && dur > 0L) {
                        seekSliderValue = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    }
                    saveCounter++
                    if (saveCounter >= 10 && p.isPlaying) {
                        saveCounter = 0
                        saveCurrentProgress()
                    }
                }
                delay(500L)
            }
        }

        LaunchedEffect(showControls, isPlaying, activeSheet, showDrawer, controlsPing) {
            if (showControls && isPlaying && activeSheet == ActiveSheet.NONE && !showDrawer) {
                delay(4_000L)
                showControls = false
            }
        }

        LaunchedEffect(hudTick) {
            if (hudLabel != null) {
                delay(1_100L)
                hudLabel = null
                hudIcon = null
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                runCatching { activeMediaSession?.release() }
                activeMediaSession = null
                releaseLoudnessEnhancer()
                activeExoPlayer?.release()
                activeExoPlayer = null
            }
        }

        val currentQualityLabel = when {
            selectedAdaptiveHeight > 0 -> "${selectedAdaptiveHeight}p"
            activeVideoHeight > 0 -> "${activeVideoHeight}p"
            else -> {
                val raw = resolvedStream?.qualities?.getOrNull(selectedQualityIdx)?.quality.orEmpty()
                if (raw.contains(",") || raw.isBlank()) "Auto HD" else raw
            }
        }

        val remainingSec = if (durationMs > 30_000L && currentPosMs > 0L) {
            ((durationMs - currentPosMs) / 1000L).toInt()
        } else -1

        val showNextUpCard = subjectTypeState == 2 &&
            episodeState < totalEpisodesState &&
            remainingSec in 1..12 &&
            !nextEpDismissed &&
            !inPipModeState && !isLocked && errorMessage == null && !isResolving && !showDrawer

        val showFloatingSkipIntro = showControls && subjectTypeState == 2 &&
            currentPosMs in 5_000L..135_000L &&
            !showNextUpCard &&
            !inPipModeState && !isLocked && errorMessage == null && !isResolving &&
            activeSheet == ActiveSheet.NONE && !showDrawer

        val hasDrawerContent = (mediaDetail?.seasons?.isNotEmpty() == true) || (mediaDetail?.languages?.isNotEmpty() == true)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF000000))
                .pointerInput(isLocked) {
                    detectTapGestures(
                        onPress = {
                            tryAwaitRelease()
                            if (isHoldBoostActive) {
                                isHoldBoostActive = false
                                exoPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
                            }
                        },
                        onLongPress = {
                            if (!isLocked && exoPlayer?.isPlaying == true) {
                                isHoldBoostActive = true
                                exoPlayer?.playbackParameters = PlaybackParameters(2.0f)
                            }
                        },
                        onTap = {
                            if (showDrawer) {
                                showDrawer = false
                            } else {
                                showControls = !showControls
                                controlsPing += 1
                            }
                        },
                        onDoubleTap = { offset ->
                            if (isLocked) return@detectTapGestures
                            val p = exoPlayer ?: return@detectTapGestures
                            val width = size.width.toFloat()
                            if (offset.x < width * 0.42f) {
                                p.seekTo((p.currentPosition - 10_000L).coerceAtLeast(0L))
                                showHud("-10s", Icons.Rounded.Replay10)
                            } else if (offset.x > width * 0.58f) {
                                val maxDur = p.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
                                p.seekTo((p.currentPosition + 10_000L).coerceAtMost(maxDur))
                                showHud("+10s", Icons.Rounded.Forward10)
                            } else {
                                if (p.isPlaying) p.pause() else p.play()
                            }
                        }
                    )
                }
                .pointerInput(isLocked) {
                    var startSideIsLeft = true
                    var startBrightness = 0.5f
                    var startVolume = 0
                    var startTotalVolPct = 100f
                    var dragDeltaY = 0f

                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            if (isLocked || showDrawer) return@detectVerticalDragGestures
                            startSideIsLeft = offset.x < (size.width / 2f)
                            dragDeltaY = 0f
                            val lp = window.attributes
                            startBrightness = if (lp.screenBrightness in 0f..1f) lp.screenBrightness else 0.5f
                            startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val curSysPct = (startVolume.toFloat() / maxV.toFloat()) * 100f
                            startTotalVolPct = if (curSysPct >= 99f && volumeBoostPct > 100) volumeBoostPct.toFloat() else curSysPct
                        },
                        onVerticalDrag = { change, dragAmount ->
                            if (isLocked || showDrawer) return@detectVerticalDragGestures
                            change.consume()
                            dragDeltaY -= dragAmount
                            val fraction = dragDeltaY / (size.height * 0.65f)

                            if (startSideIsLeft) {
                                val newB = (startBrightness + fraction).coerceIn(0.05f, 1.0f)
                                val lp = window.attributes
                                lp.screenBrightness = newB
                                window.attributes = lp
                                showHud("Brightness ${(newB * 100).toInt()}%", Icons.Rounded.Brightness6, progress = newB, isBoost = false)
                            } else {
                                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                val totalPct = (startTotalVolPct + (fraction * 160f)).toInt().coerceIn(0, 200)
                                if (totalPct <= 100) {
                                    val newVol = ((totalPct / 100f) * maxVol).toInt().coerceIn(0, maxVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                                    volumeBoostPct = 100
                                    activeExoPlayer?.let { applyVolumeBoost(it.audioSessionId, 100) }
                                    showHud(
                                        "Volume $totalPct%",
                                        if (newVol == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                        progress = totalPct / 100f,
                                        isBoost = false
                                    )
                                } else {
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0)
                                    volumeBoostPct = totalPct
                                    activeExoPlayer?.let { applyVolumeBoost(it.audioSessionId, totalPct) }
                                    showHud(
                                        "Boost $totalPct%",
                                        Icons.Rounded.VolumeUp,
                                        progress = (totalPct - 100) / 100f,
                                        isBoost = true
                                    )
                                }
                            }
                        }
                    )
                }
        ) {
            // 1. Media3 Player Surface
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        subtitleView?.setStyle(
                            CaptionStyleCompat(
                                android.graphics.Color.WHITE,
                                android.graphics.Color.argb(145, 0, 0, 0),
                                android.graphics.Color.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                android.graphics.Color.BLACK,
                                null
                            )
                        )
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) view.player = exoPlayer
                    view.resizeMode = resizeMode
                    view.subtitleView?.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSizeSp)
                }
            )

            // 2. Loading / Buffering Overlay
            if (isResolving || isBuffering) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier
                            .liquidGlass(radius = 22.dp, elevated = true)
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFFE50914),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(44.dp)
                        )
                        if (isResolving) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Resolving HD stream...", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // 3. Hold-to-2x Speed Pill (Top Center)
            AnimatedVisibility(
                visible = isHoldBoostActive && !inPipModeState,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .liquidGlassChip(selected = true, radius = 22.dp)
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("2.0x Speed", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            // 4. Error Overlay
            if (errorMessage != null) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xDD000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .liquidGlass(radius = 24.dp, elevated = true)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFE50914), modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(errorMessage.orEmpty(), color = Color.White, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { finish() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xCC242938)),
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("Back", color = Color.White) }
                            Button(
                                onClick = { loadCurrentEpisode() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 5. Gesture Feedback HUD Pill
            AnimatedVisibility(
                visible = hudLabel != null && !inPipModeState,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp)
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xD91F232F), Color(0xEC0C0E14))))
                        .border(1.dp, Brush.verticalGradient(listOf(if (hudIsBoost) Color(0xBBFFB300) else Color(0x55FFFFFF), Color(0x16FFFFFF))), RoundedCornerShape(22.dp))
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        hudIcon?.let {
                            Icon(it, contentDescription = null, tint = if (hudIsBoost) Color(0xFFFFB300) else Color(0xFFE50914), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(hudLabel.orEmpty(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    hudProgress?.let { prog ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .width(136.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x38FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(prog.coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (hudIsBoost) Brush.horizontalGradient(listOf(Color(0xFFFFB300), Color(0xFFE50914)))
                                        else Brush.horizontalGradient(listOf(Color(0xFFE50914), Color(0xFFFF4D57)))
                                    )
                            )
                        }
                    }
                }
            }

            // 6. Floating "Skip Intro +85s" Button (first 4.5 mins of anime/series)
            AnimatedVisibility(
                visible = showFloatingSkipIntro,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = if (showControls) 96.dp else 28.dp)
            ) {
                Row(
                    modifier = Modifier
                        .liquidGlass(radius = 22.dp, elevated = true, accentRed = true)
                        .clickable { skipIntro85s() }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FastForward, contentDescription = null, tint = Color(0xFFE50914), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Skip Intro +85s", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            // 7. Auto-Next Episode Countdown Card
            AnimatedVisibility(
                visible = showNextUpCard,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = if (showControls) 96.dp else 28.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(262.dp)
                            .liquidGlass(radius = 22.dp, elevated = true, accentRed = true)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "UP NEXT IN ${remainingSec}s",
                            color = Color(0xFFE50914),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel",
                            tint = Color(0xFFA3A3A3),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { nextEpDismissed = true }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Season $seasonState • Episode ${episodeState + 1}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            saveCurrentProgress()
                            episodeState += 1
                            localFilePathState = null
                            reloadTrigger += 1
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        modifier = Modifier.fillMaxWidth().height(36.dp)
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Play Next Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 8. Main Player Controls Overlay (Unified Liquid Glass)
            AnimatedVisibility(
                visible = showControls && !inPipModeState && errorMessage == null && !showDrawer,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                if (isLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        GlassCircleAction(
                            sizeDp = 50.dp,
                            highlighted = true,
                            onClick = { isLocked = false; controlsPing += 1 }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Unlock",
                                tint = Color(0xFFFF5C65),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else {
                    val displayPosMs = if (isSeeking) (seekSliderValue * durationMs).toLong() else currentPosMs
                    val bufferedFrac = ((exoPlayer?.bufferedPercentage ?: 0) / 100f).coerceIn(0f, 1f)
                    val hasPrev = subjectTypeState == 2 && episodeState > 1
                    val hasNext = subjectTypeState == 2 && episodeState < totalEpisodesState
                    val hasSkipIntro = subjectTypeState == 2
                    val hasLeftNav = hasPrev || hasNext || hasSkipIntro
                    val hasQualities = adaptiveTracks.size > 1 || (resolvedStream?.qualities?.size ?: 0) > 1
                    val hasSubtitles = resolvedStream != null

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color(0xC2000000),
                                    0.24f to Color(0x18000000),
                                    0.68f to Color(0x14000000),
                                    1.0f to Color(0xEB000000)
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        // Top Bar: Back + Clean Metadata | Unified Right Glass Capsule
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassCircleAction(
                                sizeDp = 40.dp,
                                onClick = { saveCurrentProgress(); finish() }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = titleState,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (subjectTypeState == 2) "S$seasonState · E$episodeState" else "Movie",
                                        color = Color(0xFFD0D5E2),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0x28FFFFFF))
                                            .border(0.6.dp, Color(0x38FFFFFF), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                    ) {
                                        Text(
                                            text = currentQualityLabel,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (!localFilePathState.isNullOrBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x33E50914))
                                                .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                        ) {
                                            Text(
                                                text = "OFFLINE",
                                                color = Color(0xFFFF8A90),
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            GlassCapsule {
                                if (hasDrawerContent) {
                                    GlassCapsuleItem(
                                        icon = Icons.Rounded.FormatListBulleted,
                                        label = "Ep / Audio",
                                        onClick = {
                                            showDrawer = true
                                            showControls = false
                                        }
                                    )
                                    GlassCapsuleDivider()
                                }
                                GlassCapsuleItem(
                                    icon = Icons.Rounded.OpenInNew,
                                    contentDescription = "External Player",
                                    onClick = { openInExternalPlayer() }
                                )
                                GlassCapsuleDivider()
                                GlassCapsuleItem(
                                    icon = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = "PiP",
                                    onClick = { enterPipModeNow() }
                                )
                                GlassCapsuleDivider()
                                GlassCapsuleItem(
                                    icon = Icons.Rounded.LockOpen,
                                    contentDescription = "Lock Screen",
                                    onClick = { isLocked = true; controlsPing += 1 }
                                )
                            }
                        }

                        // Center Playback Controls: Minimalist Frosted Glass Orbs
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(38.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassCircleAction(
                                sizeDp = 50.dp,
                                onClick = {
                                    exoPlayer?.let { p ->
                                        p.seekTo((p.currentPosition - 10_000L).coerceAtLeast(0L))
                                        controlsPing += 1
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = "Rewind 10s",
                                    tint = Color.White,
                                    modifier = Modifier.size(27.dp)
                                )
                            }
                            GlassCircleAction(
                                sizeDp = 70.dp,
                                highlighted = true,
                                onClick = {
                                    exoPlayer?.let { p ->
                                        if (p.isPlaying) p.pause() else p.play()
                                        controlsPing += 1
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                            GlassCircleAction(
                                sizeDp = 50.dp,
                                onClick = {
                                    exoPlayer?.let { p ->
                                        val maxD = p.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
                                        p.seekTo((p.currentPosition + 10_000L).coerceAtMost(maxD))
                                        controlsPing += 1
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward10,
                                    contentDescription = "Forward 10s",
                                    tint = Color.White,
                                    modifier = Modifier.size(27.dp)
                                )
                            }
                        }

                        // Bottom Area: No Giant Box — Custom Pro Seekbar + 2 Unified Glass Capsules
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        ) {
                            AnimatedVisibility(
                                visible = isSeeking,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(bottom = 6.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.verticalGradient(listOf(Color(0xB3222736), Color(0xD90B0D13))))
                                        .border(0.8.dp, Color(0x4DFFFFFF), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${formatTimeMs(displayPosMs)} / ${formatTimeMs(durationMs)}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatTimeMs(displayPosMs),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                LiquidGlassSeekBar(
                                    fraction = seekSliderValue,
                                    bufferedFraction = bufferedFrac,
                                    isSeeking = isSeeking,
                                    onSeekChange = { frac ->
                                        isSeeking = true
                                        seekSliderValue = frac
                                        controlsPing += 1
                                    },
                                    onSeekCommit = { frac ->
                                        seekSliderValue = frac
                                        exoPlayer?.seekTo((frac * durationMs).toLong())
                                        isSeeking = false
                                        controlsPing += 1
                                    },
                                    onSeekCancel = { isSeeking = false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp)
                                )
                                Text(
                                    text = if (showRemainingTime && durationMs > 0L) {
                                        "-${formatTimeMs((durationMs - displayPosMs).coerceAtLeast(0L))}"
                                    } else {
                                        formatTimeMs(durationMs)
                                    },
                                    color = Color(0xFFC8CDD8),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.clickable {
                                        showRemainingTime = !showRemainingTime
                                        controlsPing += 1
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hasLeftNav) {
                                    GlassCapsule {
                                        var added = false
                                        if (hasPrev) {
                                            GlassCapsuleItem(
                                                icon = Icons.Rounded.SkipPrevious,
                                                label = "Prev",
                                                onClick = {
                                                    saveCurrentProgress()
                                                    episodeState -= 1
                                                    localFilePathState = null
                                                    reloadTrigger += 1
                                                }
                                            )
                                            added = true
                                        }
                                        if (hasNext) {
                                            if (added) GlassCapsuleDivider()
                                            GlassCapsuleItem(
                                                icon = Icons.Rounded.SkipNext,
                                                label = "Next",
                                                onClick = {
                                                    saveCurrentProgress()
                                                    episodeState += 1
                                                    localFilePathState = null
                                                    reloadTrigger += 1
                                                }
                                            )
                                            added = true
                                        }
                                        if (hasSkipIntro) {
                                            if (added) GlassCapsuleDivider()
                                            GlassCapsuleItem(
                                                icon = Icons.Rounded.FastForward,
                                                label = "+85s",
                                                onClick = { skipIntro85s() }
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(1.dp))
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                GlassCapsule(
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    if (hasQualities) {
                                        GlassCapsuleItem(
                                            icon = Icons.Rounded.HighQuality,
                                            label = currentQualityLabel,
                                            onClick = { activeSheet = ActiveSheet.QUALITY }
                                        )
                                        GlassCapsuleDivider()
                                    }
                                    if (hasSubtitles) {
                                        GlassCapsuleItem(
                                            icon = Icons.Rounded.Subtitles,
                                            label = if (activeSubtitle != null) "CC" else "CC Off",
                                            active = activeSubtitle != null,
                                            accentColor = Color.White,
                                            onClick = { activeSheet = ActiveSheet.SUBTITLE }
                                        )
                                        GlassCapsuleDivider()
                                    }
                                    GlassCapsuleItem(
                                        icon = Icons.Rounded.Speed,
                                        label = "${playbackSpeed}x",
                                        active = playbackSpeed != 1.0f,
                                        accentColor = Color.White,
                                        onClick = { activeSheet = ActiveSheet.SPEED }
                                    )
                                    GlassCapsuleDivider()
                                    GlassCapsuleItem(
                                        icon = Icons.Rounded.VolumeUp,
                                        label = if (volumeBoostPct > 100) "${volumeBoostPct}%" else "Boost",
                                        active = volumeBoostPct > 100,
                                        accentColor = Color(0xFFFFD54F),
                                        onClick = {
                                            val nextBoost = when {
                                                volumeBoostPct < 125 -> 125
                                                volumeBoostPct < 150 -> 150
                                                volumeBoostPct < 175 -> 175
                                                volumeBoostPct < 200 -> 200
                                                else -> 100
                                            }
                                            if (nextBoost > 100) {
                                                val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxV, 0)
                                            }
                                            volumeBoostPct = nextBoost
                                            activeExoPlayer?.let { applyVolumeBoost(it.audioSessionId, nextBoost) }
                                            showHud(
                                                if (nextBoost > 100) "Boost ${nextBoost}%" else "Boost Off (100%)",
                                                Icons.Rounded.VolumeUp,
                                                progress = if (nextBoost > 100) (nextBoost - 100) / 100f else 1f,
                                                isBoost = nextBoost > 100
                                            )
                                            controlsPing += 1
                                        }
                                    )
                                    GlassCapsuleDivider()
                                    GlassCapsuleItem(
                                        icon = Icons.Rounded.AspectRatio,
                                        label = when (resizeMode) {
                                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"
                                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
                                            else -> "Fit"
                                        },
                                        onClick = {
                                            resizeMode = when (resizeMode) {
                                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                            }
                                            controlsPing += 1
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 9. Right-Side Slide-Out Drawer (Episodes & Audio/Dubs)
            AnimatedVisibility(
                visible = showDrawer && !inPipModeState,
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                val detail = mediaDetail
                val seasons = detail?.seasons.orEmpty()
                val languages = detail?.languages.orEmpty()

                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                            .width(316.dp)
                            .padding(vertical = 10.dp, horizontal = 10.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xE01B202C), Color(0xF20A0C12))))
                            .border(0.85.dp, Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF))), RoundedCornerShape(24.dp))
                        .clickable(enabled = false) {}
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (seasons.isNotEmpty()) {
                                DrawerTabChip("Episodes", drawerTab == 0) { drawerTab = 0 }
                            }
                            if (languages.isNotEmpty()) {
                                DrawerTabChip("Audio / Dubs", drawerTab == 1) { drawerTab = 1 }
                            }
                        }
                        IconButton(onClick = { showDrawer = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFA3A3A3))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (drawerTab == 0 && seasons.isNotEmpty()) {
                        if (seasons.size > 1) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                itemsIndexed(seasons) { idx, s ->
                                    DrawerTabChip("S${s.seasonNumber}", drawerSeasonIdx == idx) {
                                        drawerSeasonIdx = idx
                                    }
                                }
                            }
                        }
                        val seasonObj = seasons.getOrNull(drawerSeasonIdx) ?: seasons.first()
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(seasonObj.episodes, key = { it.id }) { ep ->
                                val isCurrent = (ep.season == seasonState && ep.episode == episodeState)
                                SheetOptionRow(
                                    text = "E${ep.episode} • ${ep.title}",
                                    selected = isCurrent,
                                    onClick = {
                                        showDrawer = false
                                        if (!isCurrent) {
                                            saveCurrentProgress()
                                            seasonState = ep.season
                                            episodeState = ep.episode
                                            totalEpisodesState = seasonObj.episodes.size
                                            localFilePathState = null
                                            reloadTrigger += 1
                                        }
                                    }
                                )
                            }
                        }
                    } else if (languages.isNotEmpty()) {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(languages) { lang ->
                                val isCurrent = if (lang.type == "dub") {
                                    lang.subjectId == subjectIdState
                                } else {
                                    lang.resourceId == resourceIdState
                                }
                                SheetOptionRow(
                                    text = lang.name,
                                    selected = isCurrent,
                                    onClick = {
                                        showDrawer = false
                                        val keepPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: currentPosMs
                                        if (lang.type == "dub" && lang.subjectId != subjectIdState) {
                                            subjectIdState = lang.subjectId
                                            resourceIdState = null
                                            localFilePathState = null
                                            scope.launch {
                                                val newDet = cache.getDetail(lang.subjectId)
                                                    ?: runCatching { repo.getDetail(lang.subjectId) }.getOrNull()
                                                if (newDet != null) {
                                                    cache.putDetail(lang.subjectId, newDet)
                                                    mediaDetail = newDet
                                                    titleState = newDet.item.title
                                                    posterState = newDet.item.poster
                                                }
                                            }
                                            pendingResumeMs = keepPos
                                        } else if (lang.resourceId != resourceIdState) {
                                            pendingResumeMs = keepPos
                                            resourceIdState = lang.resourceId
                                            localFilePathState = null
                                            reloadTrigger += 1
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 10. Option Sheets (Quality / Subtitles + Online Search / Speed)
            if (activeSheet != ActiveSheet.NONE && !inPipModeState) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xAA000000)).clickable { activeSheet = ActiveSheet.NONE },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .width(380.dp)
                            .imePadding()
                            .heightIn(max = 330.dp)
                            .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xEB1B1F2A), Color(0xF50B0D12))))
                        .border(1.dp, Brush.verticalGradient(listOf(Color(0x52FFFFFF), Color(0x14FFFFFF))), RoundedCornerShape(22.dp))
                            .clickable(enabled = false) {}
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = when (activeSheet) {
                                    ActiveSheet.QUALITY -> "Video Quality"
                                    ActiveSheet.SUBTITLE -> "Subtitles"
                                    ActiveSheet.SPEED -> "Playback Speed"
                                    ActiveSheet.NONE -> ""
                                },
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { activeSheet = ActiveSheet.NONE }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFA3A3A3))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        when (activeSheet) {
                            ActiveSheet.QUALITY -> {
                                LazyColumn {
                                    if (adaptiveTracks.size > 1) {
                                        item {
                                            SheetOptionRow("Auto (Best)", selectedAdaptiveHeight == 0) {
                                                selectedAdaptiveHeight = 0
                                                exoPlayer?.let { p ->
                                                    p.trackSelectionParameters = p.trackSelectionParameters
                                                        .buildUpon()
                                                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                                        .build()
                                                }
                                                activeSheet = ActiveSheet.NONE
                                            }
                                        }
                                        itemsIndexed(adaptiveTracks) { _, t ->
                                            SheetOptionRow(t.label, selectedAdaptiveHeight == t.height) {
                                                selectedAdaptiveHeight = t.height
                                                activeVideoHeight = t.height
                                                exoPlayer?.let { p ->
                                                    p.trackSelectionParameters = p.trackSelectionParameters
                                                        .buildUpon()
                                                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                                        .addOverride(TrackSelectionOverride(t.trackGroup, t.trackIndex))
                                                        .build()
                                                }
                                                activeSheet = ActiveSheet.NONE
                                            }
                                        }
                                        val directMp4s = resolvedStream?.qualities.orEmpty()
                                            .mapIndexed { i, q -> i to q }
                                            .filter { (i, q) -> i !in truncatedQualityIndices && q.url.lowercase().contains(".mp4") }
                                        if (directMp4s.isNotEmpty()) {
                                            itemsIndexed(directMp4s) { _, (idx, q) ->
                                                SheetOptionRow("${q.quality} (Full MP4)", false) {
                                                    activeSheet = ActiveSheet.NONE
                                                    switchQualityOrSubtitle(idx, activeSubtitle)
                                                }
                                            }
                                        }
                                    } else {
                                        val rawList = resolvedStream?.qualities.orEmpty()
                                        val visibleList = rawList.mapIndexed { i, q -> i to q }
                                            .filter { (i, _) -> i !in truncatedQualityIndices }
                                            .ifEmpty { rawList.mapIndexed { i, q -> i to q } }
                                        itemsIndexed(visibleList) { _, (idx, q) ->
                                            val label = buildString {
                                                append(q.quality)
                                                if (q.codec.isNotBlank()) append(" (${q.codec})")
                                            }
                                            SheetOptionRow(label, idx == selectedQualityIdx) {
                                                activeSheet = ActiveSheet.NONE
                                                if (idx != selectedQualityIdx) switchQualityOrSubtitle(idx, activeSubtitle)
                                            }
                                        }
                                    }
                                }
                            }
                            ActiveSheet.SUBTITLE -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Font Size: ${subtitleSizeSp.toInt()}sp", color = Color(0xFFA3A3A3), fontSize = 12.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PlayerChipButton(Icons.Rounded.Subtitles, "A-") {
                                            subtitleSizeSp = (subtitleSizeSp - 2f).coerceAtLeast(12f)
                                            config.subtitleFontSizeSp = subtitleSizeSp
                                        }
                                        PlayerChipButton(Icons.Rounded.Subtitles, "A+") {
                                            subtitleSizeSp = (subtitleSizeSp + 2f).coerceAtMost(32f)
                                            config.subtitleFontSizeSp = subtitleSizeSp
                                        }
                                    }
                                }

                                // Online Subtitle Search Bar
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = subSearchQuery,
                                        onValueChange = { subSearchQuery = it },
                                        placeholder = { Text("Search online subtitles...", color = Color(0xFF777777), fontSize = 11.sp) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(8.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color(0xFFE50914),
                                            unfocusedBorderColor = Color(0xFF2B2B2B),
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White
                                        ),
                                        modifier = Modifier.weight(1f).height(56.dp)
                                    )
                                    Button(
                                        enabled = !subSearchLoading && subSearchQuery.trim().length >= 2,
                                        onClick = {
                                            scope.launch {
                                                subSearchLoading = true
                                                searchedSubtitles = repo.searchSubtitles(subSearchQuery)
                                                subSearchLoading = false
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier.height(56.dp)
                                    ) {
                                        if (subSearchLoading) {
                                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                        } else {
                                            Icon(Icons.Rounded.Search, contentDescription = "Search Subtitles", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                val streamSubs = resolvedStream?.subtitles.orEmpty()
                                LazyColumn {
                                    item {
                                        SheetOptionRow("Off", activeSubtitle == null) {
                                            activeSheet = ActiveSheet.NONE
                                            if (activeSubtitle != null) switchQualityOrSubtitle(selectedQualityIdx, null)
                                        }
                                    }
                                    itemsIndexed(streamSubs) { _, sub ->
                                        SheetOptionRow(sub.language, activeSubtitle?.url == sub.url) {
                                            activeSheet = ActiveSheet.NONE
                                            if (activeSubtitle?.url != sub.url) switchQualityOrSubtitle(selectedQualityIdx, sub)
                                        }
                                    }
                                    if (searchedSubtitles.isNotEmpty()) {
                                        item {
                                            Text(
                                                text = "ONLINE SEARCH RESULTS",
                                                color = Color(0xFFE50914),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
                                            )
                                        }
                                        itemsIndexed(searchedSubtitles) { _, sub ->
                                            SheetOptionRow(sub.language, activeSubtitle?.url == sub.url) {
                                                activeSheet = ActiveSheet.NONE
                                                if (activeSubtitle?.url != sub.url) switchQualityOrSubtitle(selectedQualityIdx, sub)
                                            }
                                        }
                                    }
                                }
                            }
                            ActiveSheet.SPEED -> {
                                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                LazyColumn {
                                    itemsIndexed(speeds) { _, sp ->
                                        SheetOptionRow("${sp}x", playbackSpeed == sp) {
                                            playbackSpeed = sp
                                            exoPlayer?.playbackParameters = PlaybackParameters(sp)
                                            activeSheet = ActiveSheet.NONE
                                        }
                                    }
                                }
                            }
                            ActiveSheet.NONE -> {}
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerTabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) Color.White else Color(0xFFA3A3A3),
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .liquidGlassChip(selected = selected, radius = 14.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun GlassCapsule(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x8A252A3A), Color(0xB80D1017))
                )
            )
            .border(
                0.85.dp,
                Brush.verticalGradient(
                    listOf(Color(0x4DFFFFFF), Color(0x16FFFFFF), Color(0x08FFFFFF))
                ),
                RoundedCornerShape(22.dp)
            )
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun GlassCapsuleItem(
    icon: ImageVector,
    label: String? = null,
    active: Boolean = false,
    accentColor: Color = Color(0xFFFFD54F),
    contentDescription: String? = label,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "capItemScale"
    )
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(18.dp))
            .background(
                when {
                    active -> Brush.verticalGradient(listOf(Color(0x7AE50914), Color(0x4D9E060E)))
                    pressed -> Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x14FFFFFF)))
                    else -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                }
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(
                horizontal = if (label != null) 10.dp else 9.dp,
                vertical = 7.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) accentColor else Color(0xFFF2F4F8),
            modifier = Modifier.size(17.dp)
        )
        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = if (active) Color.White else Color(0xFFECEFF4),
                fontSize = 11.5.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GlassCapsuleDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(0.8.dp)
            .height(16.dp)
            .background(Color(0x28FFFFFF))
    )
}

@Composable
private fun GlassCircleAction(
    sizeDp: Dp,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "glassOrbScale"
    )
    Box(
        modifier = Modifier
            .size(sizeDp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(
                if (highlighted) {
                    Brush.verticalGradient(listOf(Color(0x8F333A4F), Color(0xBA121620)))
                } else {
                    Brush.verticalGradient(listOf(Color(0x66222736), Color(0x8C0D0F16)))
                }
            )
            .border(
                if (highlighted) 1.15.dp else 0.85.dp,
                if (highlighted) {
                    Brush.verticalGradient(listOf(Color(0x8CFFFFFF), Color(0x2EFFFFFF), Color(0x14FFFFFF)))
                } else {
                    Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color(0x12FFFFFF)))
                },
                CircleShape
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
private fun LiquidGlassSeekBar(
    fraction: Float,
    bufferedFraction: Float,
    isSeeking: Boolean,
    onSeekChange: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onSeekCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onSeekChange)
    val latestOnCommit by rememberUpdatedState(onSeekCommit)
    val latestOnCancel by rememberUpdatedState(onSeekCancel)
    val trackHeight by animateDpAsState(
        targetValue = if (isSeeking) 6.dp else 3.5.dp,
        label = "seekTrackH"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isSeeking) 8.dp else 5.5.dp,
        label = "seekThumbR"
    )
    Box(
        modifier = modifier
            .height(30.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    latestOnCommit(f)
                }
            }
            .pointerInput(Unit) {
                var dragFrac = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragFrac = (offset.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        latestOnChange(dragFrac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFrac = (change.position.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        latestOnChange(dragFrac)
                    },
                    onDragEnd = { latestOnCommit(dragFrac) },
                    onDragCancel = { latestOnCancel() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
            val w = size.width
            val cy = size.height / 2f
            val th = trackHeight.toPx()
            val r = th / 2f
            val top = cy - r
            drawRoundRect(
                color = Color(0x38FFFFFF),
                topLeft = Offset(0f, top),
                size = Size(w, th),
                cornerRadius = CornerRadius(r, r)
            )
            val bufW = w * bufferedFraction.coerceIn(0f, 1f)
            if (bufW > 0.5f) {
                drawRoundRect(
                    color = Color(0x5CFFFFFF),
                    topLeft = Offset(0f, top),
                    size = Size(bufW, th),
                    cornerRadius = CornerRadius(r, r)
                )
            }
            val playedW = w * fraction.coerceIn(0f, 1f)
            if (playedW > 0.5f) {
                drawRoundRect(
                    color = Color(0x47E50914),
                    topLeft = Offset(0f, cy - th * 1.15f),
                    size = Size(playedW, th * 2.3f),
                    cornerRadius = CornerRadius(th * 1.15f, th * 1.15f)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(Color(0xFFE50914), Color(0xFFFF4D5A))),
                    topLeft = Offset(0f, top),
                    size = Size(playedW, th),
                    cornerRadius = CornerRadius(r, r)
                )
            }
            val tx = playedW.coerceIn(0f, w)
            val tr = thumbRadius.toPx()
            drawCircle(
                color = Color(0x55FF3B47),
                radius = tr * 1.75f,
                center = Offset(tx, cy)
            )
            drawCircle(
                color = Color.White,
                radius = tr,
                center = Offset(tx, cy)
            )
        }
    }
}

@Composable
private fun PlayerChipButton(icon: ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) Brush.verticalGradient(listOf(Color(0x88E50914), Color(0x5599060E)))
                else Brush.verticalGradient(listOf(Color(0x9E262B38), Color(0xBE11131A)))
            )
            .border(
                1.dp,
                if (active) Brush.verticalGradient(listOf(Color(0xDDFF7A80), Color(0x88E50914)))
                else Brush.verticalGradient(listOf(Color(0x47FFFFFF), Color(0x14FFFFFF))),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (active) Color(0xFFFFD54F) else Color.White, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SheetOptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0x38E50914) else Color.Transparent)
            .border(1.dp, if (selected) Color(0x66E50914) else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = text,
            color = if (selected) Color(0xFFE50914) else Color.White,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFFE50914), modifier = Modifier.size(18.dp))
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
