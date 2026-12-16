package com.krishna.ksflix.ui.screens

import com.krishna.ksflix.ui.theme.UkGlassBorderBrush
import com.krishna.ksflix.ui.theme.UkGlassSubtleBrush
import com.krishna.ksflix.ui.theme.liquidGlass
import com.krishna.ksflix.ui.theme.liquidGlassChip
import com.krishna.ksflix.ui.theme.liquidGlassCircle
import com.krishna.ksflix.ui.theme.liquidGlassSubtle
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.krishna.ksflix.data.local.CatalogCache
import com.krishna.ksflix.data.model.MediaDetail
import com.krishna.ksflix.data.repository.MediaRepository
import com.krishna.ksflix.download.DownloadManagerHelper
import com.krishna.ksflix.player.PlayerActivity
import com.krishna.ksflix.ui.components.AnimatedBookmarkBadge
import com.krishna.ksflix.ui.components.AnimatedStarIcon
import com.krishna.ksflix.ui.components.PosterCard
import com.krishna.ksflix.ui.components.SectionHeader
import com.krishna.ksflix.ui.theme.UkBlack
import com.krishna.ksflix.ui.theme.UkBorder
import com.krishna.ksflix.ui.theme.UkRed
import com.krishna.ksflix.ui.theme.UkSurface
import com.krishna.ksflix.ui.theme.UkTextPrimary
import com.krishna.ksflix.ui.theme.UkTextSecondary

@Composable
fun DetailScreen(
    subjectId: String,
    repo: MediaRepository,
    cache: CatalogCache,
    downloadManager: DownloadManagerHelper,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit
) {
    val context = LocalContext.current

    var detail by remember(subjectId) { mutableStateOf(cache.getDetail(subjectId)) }
    var isLoading by remember(subjectId) { mutableStateOf(detail == null) }
    var isWatchlisted by remember { mutableStateOf(false) }
    var selectedSeasonIdx by remember { mutableIntStateOf(0) }
    var selectedResourceId by remember { mutableStateOf<String?>(null) }

    // Track 2: Download Quality Picker + Batch Download state
    var batchMode by remember { mutableStateOf(false) }
    var selectedBatchEps by remember { mutableStateOf<Set<Pair<Int, Int>>>(emptySet()) }
    var pendingDownloadTargets by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }

    LaunchedEffect(subjectId) {
        val cached = cache.getDetail(subjectId)
        if (cached != null) {
            detail = cached
            isWatchlisted = repo.db.isInWatchlist(subjectId)
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        runCatching {
            val d = repo.getDetail(subjectId)
            if (d != null) cache.putDetail(subjectId, d)
            detail = d
            isWatchlisted = d?.item?.isFavorite == true
            selectedSeasonIdx = 0
            selectedResourceId = null
        }
        isLoading = false
    }

    Box(modifier = Modifier.fillMaxSize().background(UkBlack)) {
        when {
            isLoading -> {
                CircularProgressIndicator(color = UkRed, modifier = Modifier.align(Alignment.Center))
            }
            detail == null -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = UkRed, modifier = Modifier.size(38.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Title details unavailable.", color = UkTextPrimary, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = UkRed)) {
                        Text("Go Back")
                    }
                }
            }
            else -> {
                val d = detail!!
                val item = d.item
                val seasons = d.seasons
                val currentSeason = seasons.getOrNull(selectedSeasonIdx)
                val episodes = currentSeason?.episodes.orEmpty()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    // Backdrop + Poster Header
                    item {
                        Box(modifier = Modifier.fillMaxWidth().height(290.dp)) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(item.poster).size(720, 960).crossfade(true).build(),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0x66000000), Color(0xAA000000), UkBlack)
                                        )
                                    )
                            )
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .padding(14.dp)
                                    .align(Alignment.TopStart)
                                    .liquidGlassCircle()
                            ) {
                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }

                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context).data(item.poster).size(260, 390).crossfade(true).build(),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(104.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, UkGlassBorderBrush, RoundedCornerShape(16.dp))
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = UkTextPrimary,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (item.score != "N/A") {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                AnimatedStarIcon(modifier = Modifier.size(15.dp), animated = true)
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(item.score, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Text(item.releaseYear, color = UkTextSecondary, fontSize = 12.sp)
                                        Text(
                                            text = if (item.isSeries) "SERIES" else "MOVIE",
                                            color = UkRed,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier
                                                .background(Color(0x22E50914), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Action Buttons (Play, Watchlist, Download w/ Quality Picker, Share)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val firstEp = episodes.firstOrNull()
                                    context.startActivity(
                                        PlayerActivity.createIntent(
                                            context = context,
                                            subjectId = item.subjectId,
                                            title = item.title,
                                            poster = item.poster,
                                            subjectType = item.subjectType,
                                            season = firstEp?.season ?: 1,
                                            episode = firstEp?.episode ?: 1,
                                            totalEpisodes = episodes.size.coerceAtLeast(1),
                                            resourceId = selectedResourceId
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = UkRed),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play Now", fontWeight = FontWeight.Bold)
                            }

                            IconButton(
                                onClick = {
                                    isWatchlisted = repo.db.toggleWatchlist(item)
                                    Toast.makeText(
                                        context,
                                        if (isWatchlisted) "Added to Watchlist" else "Removed from Watchlist",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier
                                    .size(46.dp)
                                    .liquidGlass(radius = 14.dp)
                            ) {
                                AnimatedBookmarkBadge(
                                    isBookmarked = isWatchlisted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    val firstEp = episodes.firstOrNull()
                                    pendingDownloadTargets = listOf((firstEp?.season ?: 1) to (firstEp?.episode ?: 1))
                                },
                                modifier = Modifier
                                    .size(46.dp)
                                    .liquidGlass(radius = 14.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Download", tint = Color.White)
                            }

                            IconButton(
                                onClick = {
                                    val shareText = buildString {
                                        append("Watch ${item.title}")
                                        if (item.releaseYear.isNotBlank() && item.releaseYear != "N/A") {
                                            append(" (${item.releaseYear})")
                                        }
                                        append(" in HD!")
                                    }
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, item.title)
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share via"))
                                },
                                modifier = Modifier
                                    .size(46.dp)
                                    .liquidGlass(radius = 14.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White)
                            }
                        }
                    }

                    // Synopsis
                    if (item.description.isNotBlank()) {
                        item {
                            Text(
                                text = item.description,
                                color = UkTextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Audio / Dubs
                    if (d.languages.isNotEmpty()) {
                        item {
                            SectionHeader("Audio / Dubs")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(d.languages, contentType = { "lang_chip" }) { lang ->
                                    val isSelected = if (lang.type == "dub") {
                                        lang.subjectId == subjectId
                                    } else {
                                        lang.resourceId == selectedResourceId
                                    }
                                    Text(
                                        text = lang.name,
                                        color = if (isSelected) Color.White else UkTextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier
                                            .liquidGlassChip(selected = isSelected, radius = 14.dp)
                                            .clickable {
                                                if (lang.type == "dub" && lang.subjectId != subjectId) {
                                                    onOpenDetail(lang.subjectId)
                                                } else {
                                                    selectedResourceId = lang.resourceId
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }

                    // Seasons & Episodes + Batch Download Controls
                    if (seasons.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SectionHeader("Episodes (${episodes.size})")
                                }
                                if (episodes.size > 1) {
                                    if (batchMode) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = if (selectedBatchEps.size == episodes.size) "Clear" else "All",
                                                color = UkTextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .liquidGlassChip(selected = false, radius = 12.dp)
                                                    .clickable {
                                                        selectedBatchEps = if (selectedBatchEps.size == episodes.size) {
                                                            emptySet()
                                                        } else {
                                                            episodes.map { it.season to it.episode }.toSet()
                                                        }
                                                    }
                                                    .padding(horizontal = 11.dp, vertical = 7.dp)
                                            )
                                            Text(
                                                text = "Get (${selectedBatchEps.size})",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (selectedBatchEps.isNotEmpty()) UkRed else Color(0xFF333333))
                                                    .clickable(enabled = selectedBatchEps.isNotEmpty()) {
                                                        pendingDownloadTargets = selectedBatchEps.sortedWith(
                                                            compareBy({ it.first }, { it.second })
                                                        )
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                            )
                                            Text(
                                                text = "Cancel",
                                                color = UkTextSecondary,
                                                fontSize = 11.sp,
                                                modifier = Modifier
                                                    .clickable {
                                                        batchMode = false
                                                        selectedBatchEps = emptySet()
                                                    }
                                                    .padding(horizontal = 4.dp, vertical = 5.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Batch Download",
                                            color = UkRed,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .liquidGlassSubtle(radius = 12.dp, accentRed = true)
                                                .clickable {
                                                    batchMode = true
                                                    selectedBatchEps = emptySet()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }

                            if (seasons.size > 1) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(seasons.indices.toList(), key = { it }, contentType = { "season_tab" }) { idx ->
                                        val sNum = seasons[idx].seasonNumber
                                        val active = idx == selectedSeasonIdx
                                        Text(
                                            text = "Season $sNum",
                                            color = if (active) Color.White else UkTextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .liquidGlassChip(selected = active, radius = 14.dp)
                                                .clickable {
                                                    selectedSeasonIdx = idx
                                                    selectedBatchEps = emptySet()
                                                }
                                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }

                        items(episodes, key = { it.id }, contentType = { "episode_row" }) { ep ->
                            val epKey = ep.season to ep.episode
                            val isChecked = selectedBatchEps.contains(epKey)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                                    .liquidGlass(radius = 16.dp, accentRed = (batchMode && isChecked))
                                    .clickable {
                                        if (batchMode) {
                                            selectedBatchEps = if (isChecked) {
                                                selectedBatchEps - epKey
                                            } else {
                                                selectedBatchEps + epKey
                                            }
                                        } else {
                                            context.startActivity(
                                                PlayerActivity.createIntent(
                                                    context = context,
                                                    subjectId = item.subjectId,
                                                    title = item.title,
                                                    poster = item.poster,
                                                    subjectType = 2,
                                                    season = ep.season,
                                                    episode = ep.episode,
                                                    totalEpisodes = episodes.size,
                                                    resourceId = selectedResourceId
                                                )
                                            )
                                        }
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val epThumbUrl = ep.thumbnail.ifBlank { item.poster }
                                val epThumbReq = remember(epThumbUrl) {
                                    ImageRequest.Builder(context)
                                        .data(epThumbUrl)
                                        .size(320, 180)
                                        .crossfade(false)
                                        .build()
                                }
                                Box(
                                    modifier = Modifier
                                        .width(116.dp)
                                        .height(66.dp)
                                        .liquidGlassSubtle(radius = 11.dp, accentRed = (batchMode && isChecked)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = epThumbReq,
                                        contentDescription = ep.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0x55000000))
                                    )
                                    if (batchMode) {
                                        Icon(
                                            imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Select",
                                            tint = if (isChecked) UkRed else Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(Color(0xCCE50914), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Text(
                                        text = "EP ${ep.episode}",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(4.dp)
                                            .background(Color(0xCC000000), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "E${ep.episode} • ${ep.title}",
                                        color = UkTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("Season ${ep.season}", color = UkTextSecondary, fontSize = 11.sp)
                                }
                                if (!batchMode) {
                                    IconButton(onClick = {
                                        pendingDownloadTargets = listOf(epKey)
                                    }) {
                                        Icon(Icons.Rounded.Download, contentDescription = "Download Episode", tint = UkTextSecondary)
                                    }
                                }
                            }
                        }
                    }

                    // Cast
                    if (d.cast.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(12.dp))
                            SectionHeader("Cast")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(d.cast.take(12), contentType = { "cast_item" }) { member ->
                                    Column(
                                        modifier = Modifier.width(74.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context).data(member.avatar).size(160, 160).crossfade(true).build(),
                                            contentDescription = member.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(62.dp)
                                                .clip(CircleShape)
                                                .background(UkGlassSubtleBrush, CircleShape)
                                .border(0.9.dp, UkGlassBorderBrush, CircleShape)
                                        )
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = member.name,
                                            color = UkTextPrimary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Related / Recommendations
                    if (d.recommendations.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(14.dp))
                            SectionHeader("More Like This")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(d.recommendations, key = { it.subjectId }, contentType = { "rec_card" }) { rec ->
                                    PosterCard(item = rec, onClick = { onOpenDetail(rec.subjectId) })
                                }
                            }
                        }
                    }
                }

                // Download Quality Picker Overlay
                if (pendingDownloadTargets.isNotEmpty()) {
                    val count = pendingDownloadTargets.size
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xBB000000))
                            .clickable { pendingDownloadTargets = emptyList() },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp)
                                .liquidGlass(radius = 24.dp, elevated = true)
                                .clickable(enabled = false) {}
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Select Download Quality", color = UkTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (count == 1) {
                                            val (s, e) = pendingDownloadTargets.first()
                                            if (item.isSeries) "Season $s • Episode $e" else item.title
                                        } else {
                                            "$count episodes selected"
                                        },
                                        color = UkTextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                IconButton(onClick = { pendingDownloadTargets = emptyList() }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = UkTextSecondary)
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))

                            listOf("1080p" to "Full HD (Best Quality)", "720p" to "HD (Balanced Size)", "480p" to "SD (Data Saver)", "360p" to "Low (Fastest)").forEach { (q, desc) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .liquidGlassSubtle(radius = 14.dp)
                                        .clickable {
                                            val targets = pendingDownloadTargets
                                            pendingDownloadTargets = emptyList()
                                            batchMode = false
                                            selectedBatchEps = emptySet()
                                            downloadManager.startBatchDownload(
                                                subjectId = item.subjectId,
                                                title = item.title,
                                                poster = item.poster,
                                                episodes = targets,
                                                quality = q,
                                                resourceId = selectedResourceId
                                            )
                                            Toast.makeText(
                                                context,
                                                if (targets.size == 1) "Downloading in $q..." else "Queued ${targets.size} episodes ($q)",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(q, color = UkRed, fontSize = 14.sp, fontWeight = FontWeight.Black)
                                    Text(desc, color = UkTextSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
