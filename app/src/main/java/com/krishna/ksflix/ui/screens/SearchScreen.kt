package com.krishna.ksflix.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.ksflix.data.model.MediaItem
import com.krishna.ksflix.data.repository.MediaRepository
import com.krishna.ksflix.ui.components.AnimatedEmptyStateVisual
import com.krishna.ksflix.ui.components.AnimatedFireIcon
import com.krishna.ksflix.ui.components.PosterCard
import com.krishna.ksflix.ui.theme.UkBlack
import com.krishna.ksflix.ui.theme.UkBorder
import com.krishna.ksflix.ui.theme.UkRed
import com.krishna.ksflix.ui.theme.UkSurface
import com.krishna.ksflix.ui.theme.UkTextPrimary
import com.krishna.ksflix.ui.theme.UkTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    repo: MediaRepository,
    onOpenDetail: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var query by remember { mutableStateOf("") }
    var subjectType by remember { mutableIntStateOf(0) }
    var selectedGenre by remember { mutableStateOf("") }
    var filteredItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var isFiltering by remember { mutableStateOf(false) } // 0=All, 1=Movies, 2=Series
    var isSearching by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }

    var results by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var recentSearches by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        recentSearches = repo.db.getRecentSearches(10)
        runCatching { suggestions = repo.getSearchSuggestions() }
    }

    LaunchedEffect(selectedGenre) {
        if (selectedGenre.isBlank()) {
            filteredItems = emptyList()
            isFiltering = false
            return@LaunchedEffect
        }
        isFiltering = true
        runCatching {
            val fMap = if (selectedGenre == "2026") mapOf("year" to "2026") else mapOf("genre" to selectedGenre)
            filteredItems = repo.filterCatalog(fMap, page = 1)
        }
        isFiltering = false
    }

    LaunchedEffect(query, subjectType) {
        val clean = query.trim()
        if (clean.length < 2) {
            results = emptyList()
            isSearching = false
            isLoadingMore = false
            currentPage = 1
            hasMore = true
            return@LaunchedEffect
        }
        isSearching = true
        currentPage = 1
        hasMore = true
        delay(320L)
        runCatching {
            val page1 = repo.search(clean, page = 1, subjectType = subjectType)
            results = page1
            hasMore = page1.size >= 10
            recentSearches = repo.db.getRecentSearches(10)
        }
        isSearching = false
    }

    // Infinite scroll trigger when reaching near bottom of search grid
    LaunchedEffect(gridState, query, subjectType) {
        snapshotFlow {
            val layoutInfo = gridState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to layoutInfo.totalItemsCount
        }
            .distinctUntilChanged()
            .collect { (lastVisible, total) ->
                val clean = query.trim()
                if (clean.length >= 2 && total >= 9 && lastVisible >= total - 6 && !isSearching && !isLoadingMore && hasMore) {
                    isLoadingMore = true
                    val nextPage = currentPage + 1
                    scope.launch {
                        runCatching {
                            val more = repo.search(clean, page = nextPage, subjectType = subjectType)
                            val existingIds = results.map { it.subjectId }.toHashSet()
                            val fresh = more.filter { existingIds.add(it.subjectId) }
                            if (fresh.isEmpty()) {
                                hasMore = false
                            } else {
                                results = results + fresh
                                currentPage = nextPage
                                if (more.size < 10) hasMore = false
                            }
                        }.onFailure {
                            hasMore = false
                        }
                        isLoadingMore = false
                    }
                }
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UkBlack)
            .padding(top = 12.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search Hindi Anime, Movies, Series...", color = UkTextSecondary, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = UkRed) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = UkTextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0xCC1C212F),
                unfocusedContainerColor = Color(0xCC1C212F),
                focusedBorderColor = UkRed,
                unfocusedBorderColor = Color(0x3DFFFFFF),
                focusedTextColor = UkTextPrimary,
                unfocusedTextColor = UkTextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0 to "All", 1 to "Movies", 2 to "Series / Anime").forEach { (typeVal, label) ->
                val selected = subjectType == typeVal
                Text(
                    text = label,
                    color = if (selected) Color.White else UkTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .liquidGlassChip(selected = selected, radius = 20.dp)
                        .clickable { subjectType = typeVal }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            query.trim().length < 2 -> {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    // Quick Genre & Year Explore Chips (Pack 3)
                    Text("Browse by Genre & Year", color = UkTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("Action", "Adventure", "Fantasy", "Romance", "Comedy", "Sci-Fi", "2026")) { g ->
                            val active = selectedGenre == g
                            Text(
                                text = g,
                                color = if (active) Color.White else UkTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier
                                    .liquidGlassChip(selected = active, radius = 18.dp)
                                    .clickable { selectedGenre = if (active) "" else g }
                                    .padding(horizontal = 13.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    if (selectedGenre.isNotBlank()) {
                        if (isFiltering) {
                            Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = UkRed)
                            }
                        } else if (filteredItems.isNotEmpty()) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                contentPadding = PaddingValues(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredItems, key = { it.subjectId }, contentType = { "poster_card" }) { item ->
                                    PosterCard(
                                        item = item,
                                        onClick = { onOpenDetail(item.subjectId) },
                                        modifier = Modifier.fillMaxWidth(),
                                        width = null
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                                Text("No titles found for $selectedGenre", color = UkTextSecondary, fontSize = 13.sp)
                            }
                        }
                    } else {
                    if (recentSearches.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = UkRed, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Recent Searches", color = UkTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "Clear",
                                color = UkTextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable {
                                    repo.db.clearRecentSearches()
                                    recentSearches = emptyList()
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recentSearches, contentType = { "recent_chip" }) { item ->
                                Text(
                                    text = item,
                                    color = UkTextPrimary,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .liquidGlassChip(selected = false, radius = 14.dp)
                                        .clickable { query = item }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                    }

                    if (suggestions.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedFireIcon(modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Trending Searches", color = UkTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        suggestions.take(10).forEach { word ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { query = word }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = UkTextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(word, color = UkTextPrimary, fontSize = 13.sp)
                            }
                        }
                    }
                    }
                }
            }
            isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = UkRed)
                }
            }
            results.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AnimatedEmptyStateVisual("No results found for \"$query\"")
                }
            }
            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results, key = { it.subjectId }, contentType = { "poster_card" }) { item ->
                        PosterCard(
                            item = item,
                            onClick = { onOpenDetail(item.subjectId) },
                            modifier = Modifier.fillMaxWidth(),
                            width = null
                        )
                    }
                    if (isLoadingMore) {
                        item(span = { GridItemSpan(3) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = UkRed,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
