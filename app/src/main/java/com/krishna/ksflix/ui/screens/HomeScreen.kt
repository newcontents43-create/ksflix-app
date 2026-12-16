package com.krishna.ksflix.ui.screens

import com.krishna.ksflix.ui.theme.liquidGlass
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.krishna.ksflix.data.local.CatalogCache
import com.krishna.ksflix.data.model.HomeSection
import com.krishna.ksflix.data.model.MediaItem
import com.krishna.ksflix.data.model.WatchHistoryEntry
import com.krishna.ksflix.data.repository.MediaRepository
import com.krishna.ksflix.player.PlayerActivity
import com.krishna.ksflix.ui.components.AnimatedFireIcon
import com.krishna.ksflix.ui.components.WeatherEffect
import com.krishna.ksflix.ui.components.WeatherModeIcon
import com.krishna.ksflix.ui.components.AnimatedStarIcon
import com.krishna.ksflix.ui.components.HomeShimmerPlaceholder
import com.krishna.ksflix.ui.components.PosterCard
import com.krishna.ksflix.ui.components.SectionHeader
import com.krishna.ksflix.ui.theme.UkBlack
import com.krishna.ksflix.ui.theme.UkBorder
import com.krishna.ksflix.ui.theme.UkRed
import com.krishna.ksflix.ui.theme.UkSurface
import com.krishna.ksflix.ui.theme.UkTextPrimary
import com.krishna.ksflix.ui.theme.UkTextSecondary
import kotlin.math.absoluteValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class CategoryTab(val id: Int, val label: String)

private val HOME_TABS = listOf(
    CategoryTab(MediaRepository.TAB_ANIME, "Anime"),
    CategoryTab(MediaRepository.TAB_HOME, "Trending"),
    CategoryTab(MediaRepository.TAB_MOVIES, "Movies"),
    CategoryTab(MediaRepository.TAB_INDIAN_SERIES, "Web Series"),
    CategoryTab(MediaRepository.TAB_ASIAN_DRAMA, "Asian"),
    CategoryTab(MediaRepository.TAB_KIDS, "Kids")
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repo: MediaRepository,
    cache: CatalogCache,
    onOpenDetail: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSection: (String) -> Unit,
    weatherEffect: WeatherEffect = WeatherEffect.OFF,
    onToggleWeather: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTabId by remember { mutableIntStateOf(MediaRepository.TAB_ANIME) }
    var sections by remember { mutableStateOf(cache.getTab(MediaRepository.TAB_ANIME).orEmpty()) }
    var isLoading by remember { mutableStateOf(sections.isEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<WatchHistoryEntry>>(emptyList()) }
    var topRankings by remember { mutableStateOf<List<MediaItem>>(emptyList()) }

    val pullRefreshState = rememberPullToRefreshState()

    suspend fun fetchTabData(tabId: Int, forceRefresh: Boolean) {
        history = repo.db.getWatchHistory(12)
        if (topRankings.isEmpty()) { runCatching { topRankings = repo.getTopRankings(1) } }
        errorMsg = null

        if (!forceRefresh) {
            val cached = cache.getTab(tabId)
            if (!cached.isNullOrEmpty()) {
                sections = cached
                isLoading = false
                return
            }
        }

        if (!forceRefresh) isLoading = true
        runCatching {
            val fetched = repo.getTabSections(tabId)
            val resolved = if (fetched.isNotEmpty()) {
                fetched
            } else {
                val fallback = repo.getTrending()
                if (fallback.isNotEmpty()) listOf(HomeSection("Trending Now", "SUBJECTS_MOVIE", fallback))
                else emptyList()
            }
            if (resolved.isEmpty()) error("No content returned from server.")
            cache.putTab(tabId, resolved)
            sections = resolved
        }.onFailure { err ->
            if (sections.isEmpty()) errorMsg = err.message ?: "Unable to load feed"
            else Toast.makeText(context, "Refresh failed: ${err.message}", Toast.LENGTH_SHORT).show()
        }
        isLoading = false
    }

    LaunchedEffect(selectedTabId) {
        fetchTabData(selectedTabId, forceRefresh = false)
    }

    if (pullRefreshState.isRefreshing) {
        LaunchedEffect(Unit) {
            fetchTabData(selectedTabId, forceRefresh = true)
            pullRefreshState.endRefresh()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(UkBlack)
            .nestedScroll(pullRefreshState.nestedScrollConnection)
    ) {
        when {
            isLoading -> {
                Column(modifier = Modifier.fillMaxSize().padding(top = 104.dp)) {
                    HomeShimmerPlaceholder()
                }
            }
            errorMsg != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .liquidGlass(radius = 22.dp, elevated = true)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = UkRed, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(errorMsg.orEmpty(), color = UkTextPrimary, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { scope.launch { fetchTabData(selectedTabId, forceRefresh = true) } },
                            colors = ButtonDefaults.buttonColors(containerColor = UkRed),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            else -> {
                val heroItems = remember(sections) {
                    sections.flatMap { it.items }.distinctBy { it.subjectId }.take(6)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    if (heroItems.isNotEmpty()) {
                        item(key = "hero_carousel", contentType = "hero") {
                            WebsiteHeroCarousel(
                                items = heroItems,
                                onPlay = { item ->
                                    context.startActivity(
                                        PlayerActivity.createIntent(
                                            context = context,
                                            subjectId = item.subjectId,
                                            title = item.title,
                                            poster = item.poster,
                                            subjectType = item.subjectType,
                                            season = 1,
                                            episode = 1,
                                            totalEpisodes = if (item.isSeries) 12 else 1
                                        )
                                    )
                                },
                                onDetails = { onOpenDetail(it.subjectId) }
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    } else {
                        item(contentType = "spacer") { Spacer(modifier = Modifier.height(110.dp)) }
                    }

                    if (history.isNotEmpty()) {
                        item(key = "continue_watching", contentType = "history_rail") {
                            SectionHeader("Continue Watching")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
items(history, key = { it.subjectId }, contentType = { "history_card" }) { entry ->
                                    ContinueWatchingCard(entry) {
                                        context.startActivity(
                                            PlayerActivity.createIntent(
                                                context = context,
                                                subjectId = entry.subjectId,
                                                title = entry.title,
                                                poster = entry.poster,
                                                subjectType = entry.subjectType,
                                                season = entry.season,
                                                episode = entry.episode,
                                                totalEpisodes = if (entry.subjectType == 2) 24 else 1
                                            )
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }

                                if (topRankings.isNotEmpty()) {
                        item(key = "top_10_rankings", contentType = "ranking_rail") {
                            SectionHeader("Top 10 Trending", leadingIcon = { AnimatedFireIcon(Modifier.size(19.dp)) }, onSeeAll = {
                                cache.putSection("top10_trending", HomeSection("Top 10 Trending", "RANKING", topRankings))
                                onOpenSection("top10_trending")
                            })
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(topRankings.size, key = { "rank_${topRankings[it].subjectId}" }, contentType = { "rank_card" }) { idx ->
                                    val rankedItem = topRankings[idx]
                                    Box(modifier = Modifier.width(if (idx >= 9) 154.dp else 138.dp)) {
                                        PosterCard(
                                            item = rankedItem,
                                            onClick = { onOpenDetail(rankedItem.subjectId) },
                                            modifier = Modifier.padding(start = if (idx >= 9) 34.dp else 18.dp),
                                            width = 120.dp
                                        )
                                        Text(
                                            text = "${idx + 1}",
                                            color = UkRed,
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(bottom = 26.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }

                    items(
                        items = sections,
                        key = { "${selectedTabId}_${it.title}_${it.items.firstOrNull()?.subjectId}" },
                        contentType = { "section_rail" }
                    ) { sec ->
                        if (sec.items.isNotEmpty()) {
                            SectionHeader(sec.title, onSeeAll = if (sec.items.size >= 4) {
                                {
                                    val key = "sec_${selectedTabId}_${sec.title.hashCode()}"
                                    cache.putSection(key, sec)
                                    onOpenSection(key)
                                }
                            } else null)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(
                                    items = sec.items,
                                    key = { "${sec.title}_${it.subjectId}" },
                                    contentType = { "poster_card" }
                                ) { media ->
                                    PosterCard(
                                        item = media,
                                        onClick = { onOpenDetail(media.subjectId) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }
                }
            }
        }

        // Website-Style Floating Glassmorphic Header + Animated Red Nav Pills
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFA000000), Color(0xE6000000), Color(0x99000000), Color.Transparent)
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "KS",
                        color = UkRed,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        lineHeight = 22.sp
                    )
                    Text(
                        text = "flix",
                        color = UkTextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.8.sp,
                        lineHeight = 11.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onToggleWeather,
                        modifier = Modifier
                            .size(42.dp)
                            .background(
                                if (weatherEffect != WeatherEffect.OFF) Brush.verticalGradient(listOf(Color(0x77E50914), Color(0x449B060E))) else Brush.verticalGradient(listOf(Color(0x99262A34), Color(0xB3101217))),
                                CircleShape
                            )
                            .border(
                                1.dp,
                                if (weatherEffect != WeatherEffect.OFF) Brush.verticalGradient(listOf(Color(0xCCFF6B73), UkRed)) else Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF))),
                                CircleShape
                            )
                    ) {
                        WeatherModeIcon(effect = weatherEffect, modifier = Modifier.size(18.dp))
                    }

                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .size(42.dp)
                            .background(Brush.verticalGradient(listOf(Color(0x99262A34), Color(0xB3101217))), CircleShape)
                            .border(1.dp, Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF))), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HOME_TABS, key = { it.id }, contentType = { "home_tab" }) { tab ->
                    val selected = tab.id == selectedTabId
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) UkRed else Color(0x881C1F27),
                        animationSpec = tween(200),
                        label = "tabBg"
                    )
                    val pillBorder by animateColorAsState(
                        targetValue = if (selected) Color(0x88FF7A80) else Color(0x3DFFFFFF),
                        animationSpec = tween(200),
                        label = "tabBorder"
                    )
                    Text(
                        text = tab.label,
                        color = if (selected) Color.White else Color(0xFFD4D4D4),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(50))
                            .clickable { selectedTabId = tab.id }
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Pull-to-Refresh indicator positioned cleanly below header
        if (pullRefreshState.isRefreshing || pullRefreshState.progress > 0.01f) {
            PullToRefreshContainer(
                state = pullRefreshState,
                containerColor = Color(0xE8161B26),
                contentColor = UkRed,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 96.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WebsiteHeroCarousel(
    items: List<MediaItem>,
    onPlay: (MediaItem) -> Unit,
    onDetails: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pagerState = rememberPagerState(pageCount = { items.size })

    // Lifecycle-aware auto-scroll: pauses automatically when app is backgrounded
    LaunchedEffect(items.size, lifecycleOwner) {
        if (items.size <= 1) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(5_000L)
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Box(modifier = Modifier.fillMaxWidth().height(405.dp)) {
        HorizontalPager(
            state = pagerState,
            beyondBoundsPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = items[page]
            val heroReq = remember(item.poster) {
                ImageRequest.Builder(context)
                    .data(item.poster)
                    .size(720, 1080)
                    .crossfade(160)
                    .build()
            }
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                .absoluteValue
                .coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1f - (0.05f * pageOffset)
                        scaleX = s
                        scaleY = s
                        alpha = 1f - (0.30f * pageOffset)
                    }
                    .background(UkSurface)
                    .clickable { onDetails(item) }
            ) {
                AsyncImage(
                    model = heroReq,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0xAA000000),
                                    0.28f to Color(0x22000000),
                                    0.62f to Color(0x77000000),
                                    0.86f to Color(0xEE000000),
                                    1.0f to UkBlack
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (item.isSeries) "SERIES" else "MOVIE",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .background(UkRed, RoundedCornerShape(4.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                        if (item.releaseYear.isNotBlank() && item.releaseYear != "N/A") {
                            Text(item.releaseYear, color = Color(0xFFD4D4D4), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (item.score.isNotBlank() && item.score != "N/A" && item.score != "0") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AnimatedStarIcon(modifier = Modifier.size(14.dp), animated = true)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(item.score.take(3), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { onPlay(item) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        Button(
                            onClick = { onDetails(item) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0x781B1E26)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .border(1.dp, Brush.verticalGradient(listOf(Color(0x5CFFFFFF), Color(0x1AFFFFFF))), RoundedCornerShape(14.dp))
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Details", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(items.size) { i ->
                    val dotWidth by animateDpAsState(
                        targetValue = if (i == pagerState.currentPage) 20.dp else 6.dp,
                        animationSpec = tween(240),
                        label = "dotWidth"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(dotWidth)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (i == pagerState.currentPage) UkRed else Color(0x66FFFFFF))
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    entry: WatchHistoryEntry,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumbReq = remember(entry.poster) {
        ImageRequest.Builder(context)
            .data(entry.poster)
            .size(340, 200)
            .crossfade(false)
            .build()
    }
    Column(
        modifier = Modifier
            .width(164.dp)
            .liquidGlass(radius = 16.dp)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(94.dp)) {
            AsyncImage(
                model = thumbReq,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x55000000)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(Color(0xCCE50914), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Text(
                text = if (entry.subjectType == 2) "S${entry.season} E${entry.episode}" else "Resume",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .background(Color(0xCC000000), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }
        LinearProgressIndicator(
            progress = { entry.progressFraction },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = UkRed,
            trackColor = Color(0xFF262626)
        )
        Text(
            text = entry.title,
            color = UkTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
        )
    }
}
