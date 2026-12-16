package com.krishna.ksflix.ui.screens

import com.krishna.ksflix.ui.theme.liquidGlass
import com.krishna.ksflix.ui.theme.liquidGlassChip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.krishna.ksflix.data.local.LocalDatabaseHelper
import com.krishna.ksflix.data.model.MediaItem
import com.krishna.ksflix.data.model.WatchHistoryEntry
import com.krishna.ksflix.data.model.WatchlistEntry
import com.krishna.ksflix.download.DownloadManagerHelper
import com.krishna.ksflix.player.PlayerActivity
import com.krishna.ksflix.ui.components.AnimatedDownloadIcon
import com.krishna.ksflix.ui.components.AnimatedEmptyStateVisual
import com.krishna.ksflix.ui.components.PosterCard
import com.krishna.ksflix.ui.theme.UkBlack
import com.krishna.ksflix.ui.theme.UkBorder
import com.krishna.ksflix.ui.theme.UkGreen
import com.krishna.ksflix.ui.theme.UkRed
import com.krishna.ksflix.ui.theme.UkSurface
import com.krishna.ksflix.ui.theme.UkTextPrimary
import com.krishna.ksflix.ui.theme.UkTextSecondary

@Composable
fun LibraryScreen(
    db: LocalDatabaseHelper,
    downloadManager: DownloadManagerHelper,
    onOpenDetail: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Watchlist, 1=History, 2=Downloads
    var watchlist by remember { mutableStateOf<List<WatchlistEntry>>(emptyList()) }
    var history by remember { mutableStateOf<List<WatchHistoryEntry>>(emptyList()) }
    val downloads by downloadManager.downloads.collectAsState()
    val speeds by downloadManager.speeds.collectAsState()

    LaunchedEffect(selectedTab) {
        watchlist = db.getWatchlist()
        history = db.getWatchHistory(50)
        downloadManager.refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UkBlack)
            .padding(top = 14.dp)
    ) {
        Text(
            text = "Library",
            color = UkTextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Watchlist", "History", "Downloads").forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Text(
                    text = label,
                    color = if (active) Color.White else UkTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlassChip(selected = active, radius = 14.dp)
                        .clickable { selectedTab = idx }
                        .padding(vertical = 9.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (selectedTab) {
            0 -> {
                if (watchlist.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AnimatedEmptyStateVisual("Your Watchlist is empty.")
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(watchlist, key = { it.subjectId }, contentType = { "watchlist_card" }) { w ->
                            PosterCard(
                                item = MediaItem(
                                    subjectId = w.subjectId,
                                    title = w.title,
                                    poster = w.poster,
                                    score = w.score,
                                    releaseYear = w.releaseYear,
                                    subjectType = w.subjectType
                                ),
                                onClick = { onOpenDetail(w.subjectId) },
                                modifier = Modifier.fillMaxWidth(),
                                width = 110.dp
                            )
                        }
                    }
                }
            }
            1 -> {
                if (history.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AnimatedEmptyStateVisual("No watch history yet.")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Clear History",
                            color = UkRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                db.clearHistory()
                                history = emptyList()
                            }
                        )
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(history, key = { it.subjectId }, contentType = { "history_row" }) { h ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(radius = 16.dp)
                                    .clickable {
                                        context.startActivity(
                                            PlayerActivity.createIntent(
                                                context = context,
                                                subjectId = h.subjectId,
                                                title = h.title,
                                                poster = h.poster,
                                                subjectType = h.subjectType,
                                                season = h.season,
                                                episode = h.episode,
                                                totalEpisodes = if (h.subjectType == 2) 24 else 1
                                            )
                                        )
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context).data(h.poster).crossfade(true).build(),
                                    contentDescription = h.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(54.dp, 72.dp).clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(h.title, color = UkTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (h.subjectType == 2) "Season ${h.season} • Episode ${h.episode}" else "Movie",
                                        color = UkTextSecondary,
                                        fontSize = 11.sp
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { h.progressFraction },
                                        modifier = Modifier.fillMaxWidth().height(3.dp),
                                        color = UkRed,
                                        trackColor = Color(0xFF262626)
                                    )
                                }
                                IconButton(onClick = {
                                    db.deleteHistoryItem(h.subjectId)
                                    history = db.getWatchHistory(50)
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = UkTextSecondary)
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                if (downloads.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AnimatedEmptyStateVisual("No offline downloads yet.")
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(downloads, key = { it.id }, contentType = { "download_row" }) { dl ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(radius = 16.dp)
                                    .clickable(enabled = dl.status == "COMPLETED") {
                                        context.startActivity(
                                            PlayerActivity.createIntent(
                                                context = context,
                                                subjectId = dl.subjectId,
                                                title = dl.title,
                                                poster = dl.poster,
                                                subjectType = 2,
                                                season = dl.season,
                                                episode = dl.episode,
                                                localFilePath = dl.filePath
                                            )
                                        )
                                    }
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (dl.status == "DOWNLOADING" || dl.status == "QUEUED") {
                                        AnimatedDownloadIcon(isDownloading = true, modifier = Modifier.size(22.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dl.title, color = UkTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val spd = speeds.values[dl.id].orEmpty()
                                        Text(
                                            text = "S${dl.season}E${dl.episode} • ${dl.status} • ${dl.progress}% ${if (spd.isNotBlank()) "• $spd" else ""}",
                                            color = if (dl.status == "COMPLETED") UkGreen else UkTextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    when (dl.status) {
                                        "DOWNLOADING" -> IconButton(onClick = { downloadManager.pauseDownload(dl.id) }) {
                                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White)
                                        }
                                        "PAUSED", "FAILED" -> IconButton(onClick = { downloadManager.resumeDownload(dl.id) }) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = "Resume", tint = UkRed)
                                        }
                                        "COMPLETED" -> Icon(Icons.Rounded.DownloadDone, contentDescription = "Ready", tint = UkGreen, modifier = Modifier.padding(horizontal = 8.dp))
                                    }
                                    IconButton(onClick = { downloadManager.cancelOrDeleteDownload(dl.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = UkTextSecondary)
                                    }
                                }
                                if (dl.status == "DOWNLOADING" || dl.status == "PAUSED") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (dl.progress / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(4.dp),
                                        color = UkRed,
                                        trackColor = Color(0xFF262626)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
