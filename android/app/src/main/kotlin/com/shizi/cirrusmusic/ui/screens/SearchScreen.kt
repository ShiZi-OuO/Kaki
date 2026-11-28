package com.shizi.cirrusmusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.TextButton
import com.shizi.cirrusmusic.data.repository.NeteaseRepository
import com.shizi.cirrusmusic.player.HistoryStore
import com.shizi.cirrusmusic.ui.components.CirrusArtwork
import com.shizi.cirrusmusic.ui.components.M3EConnectedSegmentedBar
import com.shizi.cirrusmusic.ui.seam.SeamTop
import com.shizi.cirrusmusic.ui.seam.expressivePageSeamBackground
import com.shizi.cirrusmusic.ui.seam.seamDissolve
import com.shizi.cirrusmusic.ui.seam.seamDissolveViewport
import com.shizi.cirrusmusic.ui.seam.seamFade
import com.shizi.cirrusmusic.ui.seam.seamRemainingPx
import com.shizi.cirrusmusic.ui.seam.seamScrolledPx
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.theme.CirrusMotion
import com.shizi.cirrusmusic.ui.theme.CirrusSpacing
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    uiState: CirrusUiState,
    repository: NeteaseRepository,
    listState: LazyListState,
    expandedListState: LazyListState = rememberLazyListState(),
) {
    val haptic = LocalHapticFeedback.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val historyStore = remember(ctx) { HistoryStore(ctx) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val categories = listOf("歌曲", "歌单")
    var selectedCategory by rememberSaveable { mutableIntStateOf(0) }
    val history = uiState.searchHistory
    val hotTags = uiState.hotSearchKeywords
    val currentTrackId = uiState.currentTrack?.id

    var liveResults by remember { mutableStateOf<List<com.shizi.cirrusmusic.ui.state.DemoTrack>>(emptyList()) }
    var livePlaylists by remember { mutableStateOf<List<com.shizi.cirrusmusic.ui.state.DemoPlaylist>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(query, selectedCategory) {
        val kw = query.trim()
        if (kw.isBlank()) {
            liveResults = emptyList()
            livePlaylists = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(320L)
        if (selectedCategory == 1) {
            livePlaylists = repository.searchPlaylists(kw)
        } else {
            liveResults = repository.searchTracks(kw)
        }
        uiState.searchHistory = historyStore.addSearchKeyword(kw)
        isSearching = false
    }

    val filtered = if (query.isBlank()) {
        uiState.queue
    } else if (liveResults.isNotEmpty() || isSearching) {
        liveResults
    } else {
        uiState.queue.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.album.contains(query, ignoreCase = true)
        }
    }

    BackHandler(enabled = searchExpanded) {
        searchExpanded = false
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        val sharedScope = this
        AnimatedContent(
            targetState = searchExpanded,
            transitionSpec = {
                fadeIn(tween(220)).togetherWith(fadeOut(tween(160)))
            },
            label = "searchBarMorph",
        ) { expanded ->
            val animScope = this
            if (!expanded) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .seamDissolveViewport(
                                top = SeamTop.Chrome,
                                topInset = statusTop,
                                background = expressivePageSeamBackground(),
                                remainingPx = { listState.seamRemainingPx() },
                            ) { listState.seamScrolledPx() },
                        contentPadding = PaddingValues(
                            start = CirrusSpacing.lg,
                            end = CirrusSpacing.lg,
                            top = statusTop + CirrusSpacing.lg,
                            bottom = 172.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(CirrusSpacing.md),
                    ) {
                        item {
                            Text(
                                text = "搜索",
                                style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier.seamFade(),
                            )
                        }

                        // Collapsed Search Capsule (sharedBounds morphs to full top bar on tap)
                        item {
                            with(sharedScope) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .sharedBounds(
                                            sharedContentState = rememberSharedContentState(key = "search_capsule"),
                                            animatedVisibilityScope = animScope,
                                            boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                        )
                                        .seamDissolve()
                                        .clip(RoundedCornerShape(28.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            searchExpanded = true
                                        },
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = if (query.isBlank()) "搜索歌曲、歌手、专辑或歌单" else query,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = if (query.isBlank()) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        if (history.isNotEmpty()) {
                            item {
                                Column {
                                    Text(
                                        text = "搜索历史",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.seamFade(),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        history.forEach { keyword ->
                                            AssistChip(
                                                onClick = {
                                                    query = keyword
                                                    searchExpanded = true
                                                },
                                                label = { Text(keyword) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (hotTags.isNotEmpty()) {
                            item {
                                Column {
                                    Text(
                                        text = "热门搜索",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.seamFade(),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        hotTags.forEach { keyword ->
                                            AssistChip(
                                                onClick = {
                                                    query = keyword
                                                    searchExpanded = true
                                                },
                                                label = { Text(keyword) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (filtered.isNotEmpty()) {
                            item {
                                Text(
                                    text = "正在播放列表",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.seamFade(),
                                )
                            }

                            itemsIndexed(
                                items = filtered,
                                key = { idx, track -> "${track.id}_$idx" },
                                contentType = { _, _ -> "track_row" },
                            ) { _, track ->
                                TrackRowCard(
                                    track = track,
                                    isCurrent = currentTrackId == track.id,
                                    onClick = { uiState.selectTrack(track) },
                                    onLongClick = { uiState.actionMenuTrack = track },
                                )
                            }
                        }
                    }
                }
            } else {
                // Expanded Immersive Search View with Staggered Spring Chips
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = statusTop + CirrusSpacing.sm),
                ) {
                    with(sharedScope) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = CirrusSpacing.md)
                                .height(56.dp)
                                .sharedBounds(
                                    sharedContentState = rememberSharedContentState(key = "search_capsule"),
                                    animatedVisibilityScope = animScope,
                                    boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                ),
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        searchExpanded = false
                                    },
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(focusRequester),
                                    decorationBox = { innerTextField ->
                                        if (query.isEmpty()) {
                                            Text(
                                                "输入歌名、歌手或专辑...",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        innerTextField()
                                    },
                                )
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "清除")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(CirrusSpacing.md))

                    LazyColumn(
                        state = expandedListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .seamDissolveViewport(
                                top = SeamTop.Chrome,
                                background = expressivePageSeamBackground(),
                                remainingPx = { expandedListState.seamRemainingPx() },
                            ) { expandedListState.seamScrolledPx() },
                        contentPadding = PaddingValues(
                            start = CirrusSpacing.lg,
                            end = CirrusSpacing.lg,
                            bottom = 172.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(CirrusSpacing.md),
                    ) {
                        if (query.isBlank()) {
                            item {
                                Text(
                                    text = "热门搜索",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    hotTags.forEachIndexed { idx, tag ->
                                        StaggeredChip(
                                            text = tag,
                                            index = idx,
                                            onClick = { query = tag },
                                        )
                                    }
                                }
                            }
                            item {
                                Text(
                                    text = "最近搜过",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    history.forEachIndexed { idx, kw ->
                                        StaggeredChip(
                                            text = kw,
                                            index = idx + hotTags.size,
                                            onClick = { query = kw },
                                        )
                                    }
                                }
                            }
                        } else {
                            item {
                                M3EConnectedSegmentedBar(
                                    items = categories,
                                    selected = categories[selectedCategory],
                                    labelOf = { it },
                                    onSelect = { selectedCategory = categories.indexOf(it) },
                                )
                            }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val count = if (selectedCategory == 1) livePlaylists.size else filtered.size
                                    Text(
                                        text = if (isSearching) "正在搜索网易云..." else "搜索结果 ($count)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (isSearching) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    }
                                }
                            }
                            if (selectedCategory == 1) {
                                items(
                                    items = livePlaylists,
                                    key = { "exp_pl_${it.id}" },
                                    contentType = { "search_playlist" },
                                ) { pl ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .seamDissolve()
                                            .clip(MaterialTheme.shapes.medium)
                                            .clickable {
                                                uiState.openedPlaylist = pl
                                            },
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    ) {
                                        ListItem(
                                            leadingContent = {
                                                CirrusArtwork(
                                                    coverUrl = pl.coverUrl,
                                                    fallbackPrimary = pl.coverPrimary,
                                                    fallbackSecondary = pl.coverSecondary,
                                                    cornerRadius = 10.dp,
                                                    sizeParam = 160,
                                                    modifier = Modifier.size(46.dp),
                                                )
                                            },
                                            headlineContent = { Text(pl.title, maxLines = 1) },
                                            supportingContent = { Text("${pl.trackCount} 首 · ${pl.subtitle}", maxLines = 1) },
                                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = filtered,
                                    key = { idx, track -> "exp_${track.id}_$idx" },
                                    contentType = { _, _ -> "track_row" },
                                ) { idx, track ->
                                    TrackRowCard(
                                        track = track,
                                        isCurrent = currentTrackId == track.id,
                                        onClick = { uiState.playTracks(filtered, idx) },
                                        onLongClick = { uiState.actionMenuTrack = track },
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

@Composable
private fun StaggeredChip(
    text: String,
    index: Int,
    onClick: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index * 28L).coerceAtMost(240L))
        progress.animateTo(1f, CirrusMotion.defaultSpatial())
    }
    AssistChip(
        onClick = onClick,
        label = { Text(text) },
        modifier = Modifier.graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 26f
            scaleX = 0.88f + 0.12f * p
            scaleY = 0.88f + 0.12f * p
        },
    )
}
