package com.shizi.cirrusmusic.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.zIndex
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.shizi.cirrusmusic.ui.player.FullPlayerOverlay
import com.shizi.cirrusmusic.ui.player.MiniPlayerBar
import com.shizi.cirrusmusic.ui.player.QueueBottomSheet
import com.shizi.cirrusmusic.ui.player.TabletNowPlayingPane
import com.shizi.cirrusmusic.ui.seam.ProvideSeamBarField
import com.shizi.cirrusmusic.ui.seam.SeamBarFieldShown
import com.shizi.cirrusmusic.ui.seam.SeamTopPreference
import com.shizi.cirrusmusic.ui.seam.SeamTopStyle
import com.shizi.cirrusmusic.ui.seam.seamBarSource
import com.shizi.cirrusmusic.data.repository.NeteaseRepository
import com.shizi.cirrusmusic.player.CirrusPlayerController
import com.shizi.cirrusmusic.ui.components.CoverLyricPreference
import com.shizi.cirrusmusic.ui.components.QrLoginBottomSheet
import com.shizi.cirrusmusic.ui.components.SeamStyle
import com.shizi.cirrusmusic.ui.components.SongCommentsBottomSheet
import com.shizi.cirrusmusic.ui.screens.CloudDriveScreen
import com.shizi.cirrusmusic.ui.screens.DiscoverScreen
import com.shizi.cirrusmusic.ui.screens.LibraryScreen
import com.shizi.cirrusmusic.ui.screens.LocalMusicScreen
import com.shizi.cirrusmusic.ui.screens.PlaylistDetailScreen
import com.shizi.cirrusmusic.ui.screens.ProfileScreen
import com.shizi.cirrusmusic.ui.screens.SearchScreen
import com.shizi.cirrusmusic.ui.screens.SettingsScreen
import com.shizi.cirrusmusic.ui.screens.ToplistScreen
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.state.DemoPlaylist
import com.shizi.cirrusmusic.ui.theme.CirrusMotion
import kotlinx.coroutines.launch

enum class TopTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Discover("发现", Icons.Rounded.Explore, Icons.Outlined.Explore),
    Search("搜索", Icons.Rounded.Search, Icons.Outlined.Search),
    Library("音乐库", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    Profile("我的", Icons.Rounded.Person, Icons.Outlined.Person),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun CirrusApp(uiState: CirrusUiState) {
    var currentTab by rememberSaveable { mutableStateOf(TopTab.Discover) }
    val config = LocalConfiguration.current
    val isExpandedWidth = uiState.tabletLayoutEnabled && (config.screenWidthDp >= 600 || config.screenWidthDp > config.screenHeightDp)
    val useThreePaneLayout = isExpandedWidth && uiState.tabletLayoutStyle == com.shizi.cirrusmusic.ui.state.TabletLayoutStyle.ThreePane
    val useCompactTabletDock = isExpandedWidth && uiState.tabletLayoutStyle == com.shizi.cirrusmusic.ui.state.TabletLayoutStyle.CompactFloating
    val showDockedPlayerPane = useThreePaneLayout && config.screenWidthDp >= 720 && config.screenWidthDp > config.screenHeightDp
    val dockedPaneWidth = (config.screenWidthDp * 0.34f).dp.coerceIn(380.dp, 460.dp)

    val discoverListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val expandedSearchListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val profileListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    val playlistDetailListState = rememberLazyListState()
    val cloudDriveListState = rememberLazyListState()
    val localMusicListState = rememberLazyListState()
    val toplistListState = rememberLazyListState()

    BackHandler(
        enabled = uiState.actionMenuTrack != null ||
            uiState.isCommentsSheetOpen ||
            uiState.isQueueSheetOpen ||
            uiState.isFullPlayerOpen ||
            uiState.openedPlaylist != null ||
            uiState.isToplistOpen ||
            uiState.isCloudDriveOpen ||
            uiState.isLocalMusicOpen ||
            uiState.isSettingsOpen ||
            currentTab != TopTab.Discover,
    ) {
        when {
            uiState.actionMenuTrack != null -> uiState.actionMenuTrack = null
            uiState.isCommentsSheetOpen -> uiState.isCommentsSheetOpen = false
            uiState.isQueueSheetOpen -> uiState.isQueueSheetOpen = false
            uiState.isFullPlayerOpen -> uiState.isFullPlayerOpen = false
            uiState.openedPlaylist != null -> uiState.openedPlaylist = null
            uiState.isToplistOpen -> uiState.isToplistOpen = false
            uiState.isCloudDriveOpen -> uiState.isCloudDriveOpen = false
            uiState.isLocalMusicOpen -> uiState.isLocalMusicOpen = false
            uiState.isSettingsOpen -> uiState.openedSettingsSection = null
            currentTab != TopTab.Discover -> currentTab = TopTab.Discover
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember(context) { NeteaseRepository(context) }
    val playerController = remember(context, repository, uiState) {
        CirrusPlayerController(context, repository, uiState)
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(playerController, lifecycleOwner) {
        uiState.onRequestPlayTrack = { track -> playerController.loadAndPlay(track) }
        uiState.onRequestTogglePlayPause = { playerController.togglePlayPause() }
        uiState.onRequestSeekFraction = { f -> playerController.seekToFraction(f) }
        uiState.onRequestSeekMs = { ms -> playerController.seekToMs(ms) }
        uiState.onRequestChangeQuality = { q -> playerController.changeQuality(q) }
        uiState.onRequestChangeSpeed = { s -> playerController.changeSpeed(s) }
        uiState.onRequestSetSleepTimer = { m -> playerController.setSleepTimer(m) }
        uiState.onRequestToggleLike = { id -> playerController.toggleLike(id) }
        uiState.onRequestActivateHeartbeat = { playerController.activateHeartbeatMode() }
        uiState.onRequestSyncSession = { playerController.syncWidget() }
        uiState.onRequestInvalidateGapless = { playerController.invalidateGaplessNext() }
        playerController.restoreSavedState()
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                playerController.syncFromController()
            } else if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP ||
                event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE
            ) {
                playerController.persistCurrentState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            playerController.release()
        }
    }

    // Initial startup hydration: restore Seam preference, Keystore session, Discover playlists & hot search
    androidx.compose.runtime.LaunchedEffect(Unit) {
        SeamTopPreference.ensureLoaded(context)
        uiState.seamStyle = when (SeamTopPreference.style) {
            SeamTopStyle.Tide -> SeamStyle.Tide
            SeamTopStyle.Dots -> SeamStyle.Dots
            SeamTopStyle.Cookie -> SeamStyle.Cookie
        }
        uiState.coverLyricStyle = CoverLyricPreference.loadStyle(context)
        uiState.coverLyricSpeed = CoverLyricPreference.loadSpeed(context)
        uiState.tabletLayoutEnabled = com.shizi.cirrusmusic.player.PlaybackPreferences.isTabletLayoutEnabled(context)
        uiState.tabletLayoutStyle = com.shizi.cirrusmusic.player.PlaybackPreferences.getTabletLayoutStyle(context)
        uiState.compactDockPlayerSide = com.shizi.cirrusmusic.player.PlaybackPreferences.getCompactDockPlayerSide(context)
        // Restore cached account immediately, then refresh live from NetEase
        uiState.accountProfile = repository.cachedProfile()
        if (repository.hasSavedCookie()) {
            val fresh = repository.refreshAccountProfile()
            if (fresh != null) {
                uiState.accountProfile = fresh
            }
        }
        uiState.isDiscoverLoading = true
        val personalized = repository.loadPersonalizedPlaylists(12)
        if (personalized.isNotEmpty()) uiState.discoverPlaylists = personalized
        val toplists = repository.loadToplists()
        if (toplists.isNotEmpty()) uiState.toplistPlaylists = toplists
        val hot = repository.loadHotSearch()
        if (hot.isNotEmpty()) uiState.hotSearchKeywords = hot.map { it.keyword }
        uiState.isDiscoverLoading = false
    }

    // Hydrate user playlists, liked IDs, daily songs & personalized discover immediately whenever logged in (startup OR fresh QR login!)
    androidx.compose.runtime.LaunchedEffect(uiState.accountProfile?.userId) {
        val uid = uiState.accountProfile?.userId ?: return@LaunchedEffect
        kotlinx.coroutines.coroutineScope {
            launch {
                val pls = repository.loadUserPlaylists(uid)
                if (pls.isNotEmpty()) uiState.userPlaylists = pls
            }
            launch {
                val liked = repository.loadLikedIds(uid)
                if (liked.isNotEmpty()) uiState.likedTrackIds = liked
            }
            launch {
                val daily = repository.loadDailyRecommendSongs()
                if (daily.isNotEmpty()) uiState.dailySongs = daily
            }
            launch {
                val personalized = repository.loadPersonalizedPlaylists(12)
                if (personalized.isNotEmpty()) uiState.discoverPlaylists = personalized
            }
        }
    }

    // Hydrate tracks & reset playlist scroll ONLY when switching to a different playlist
    androidx.compose.runtime.LaunchedEffect(uiState.openedPlaylist?.id) {
        val pl = uiState.openedPlaylist ?: return@LaunchedEffect
        playlistDetailListState.scrollToItem(0)
        uiState.openedPlaylistTracks = emptyList()
        if (pl.id.all { it.isDigit() }) {
            uiState.isPlaylistLoading = true
            uiState.openedPlaylistTracks = repository.loadPlaylistTracks(pl.id)
            uiState.isPlaylistLoading = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        ProvideSeamBarField {
            SeamBarFieldShown(false)
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            val sharedScope = this

            AnimatedContent(
                targetState = uiState.isFullPlayerOpen,
                transitionSpec = {
                    fadeIn(tween(240)).togetherWith(fadeOut(tween(200)))
                },
                label = "shellToFullPlayer",
            ) { fullPlayerOpen ->
                val animScope = this
                if (fullPlayerOpen) {
                    FullPlayerOverlay(
                        uiState = uiState,
                        sharedTransitionScope = sharedScope,
                        animatedVisibilityScope = animScope,
                    )
                } else if (useThreePaneLayout) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Spacer(Modifier.height(16.dp))
                            TopTab.entries.forEach { tab ->
                                val selected = currentTab == tab && !uiState.isSettingsOpen &&
                                    !uiState.isToplistOpen && !uiState.isCloudDriveOpen && !uiState.isLocalMusicOpen
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        uiState.openedSettingsSection = null
                                        uiState.isCloudDriveOpen = false
                                        uiState.isLocalMusicOpen = false
                                        uiState.isToplistOpen = false
                                        uiState.openedPlaylist = null
                                        currentTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                MainContentHost(
                                    currentTab = currentTab,
                                    uiState = uiState,
                                    repository = repository,
                                    discoverListState = discoverListState,
                                    searchListState = searchListState,
                                    expandedSearchListState = expandedSearchListState,
                                    libraryListState = libraryListState,
                                    profileListState = profileListState,
                                    settingsListState = settingsListState,
                                    playlistDetailListState = playlistDetailListState,
                                    cloudDriveListState = cloudDriveListState,
                                    localMusicListState = localMusicListState,
                                    toplistListState = toplistListState,
                                    onSelectTab = { currentTab = it },
                                )
                            }
                            if (!showDockedPlayerPane) {
                                Box(modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    MiniPlayerBar(
                                        uiState = uiState,
                                        sharedTransitionScope = sharedScope,
                                        animatedVisibilityScope = animScope,
                                    )
                                }
                            }
                        }
                        if (showDockedPlayerPane) {
                            TabletNowPlayingPane(
                                uiState = uiState,
                                sharedTransitionScope = sharedScope,
                                animatedVisibilityScope = animScope,
                                modifier = Modifier.width(dockedPaneWidth),
                            )
                        }
                    }
                } else {
                    // Full-bleed Box; Yoin's AGSL SeamDissolveViewport runs inside each tab's LazyColumn
                    Box(modifier = Modifier.fillMaxSize()) {
                        MainContentHost(
                            currentTab = currentTab,
                            uiState = uiState,
                            repository = repository,
                            discoverListState = discoverListState,
                            searchListState = searchListState,
                            expandedSearchListState = expandedSearchListState,
                            libraryListState = libraryListState,
                            profileListState = profileListState,
                            settingsListState = settingsListState,
                            playlistDetailListState = playlistDetailListState,
                            cloudDriveListState = cloudDriveListState,
                            localMusicListState = localMusicListState,
                            toplistListState = toplistListState,
                            onSelectTab = { currentTab = it },
                        )

                        if (useCompactTabletDock) {
                            TabletCompactFloatingDock(
                                uiState = uiState,
                                currentTab = currentTab,
                                sharedTransitionScope = sharedScope,
                                animatedVisibilityScope = animScope,
                                onSelectTab = {
                                    uiState.openedSettingsSection = null
                                    uiState.openedPlaylist = null
                                    uiState.isToplistOpen = false
                                    uiState.isCloudDriveOpen = false
                                    uiState.isLocalMusicOpen = false
                                    currentTab = it
                                },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .seamBarSource(
                                        shape = RoundedCornerShape(30.dp),
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(if (uiState.isMiniPlayerHidden) 0.dp else 8.dp),
                            ) {
                                MiniPlayerBar(
                                    uiState = uiState,
                                    sharedTransitionScope = sharedScope,
                                    animatedVisibilityScope = animScope,
                                )
                                FloatingExpressiveNavDock(
                                    currentTab = currentTab,
                                    isSettingsOpen = uiState.isSettingsOpen,
                                    onSelectTab = {
                                        uiState.openedSettingsSection = null
                                        uiState.openedPlaylist = null
                                        uiState.isToplistOpen = false
                                        uiState.isCloudDriveOpen = false
                                        uiState.isLocalMusicOpen = false
                                        currentTab = it
                                    },
                                    onSwipeUpRestoreMiniPlayer = {
                                        if (uiState.isMiniPlayerHidden) {
                                            uiState.isMiniPlayerHidden = false
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isQrLoginOpen) {
                QrLoginBottomSheet(
                    repository = repository,
                    onLoginSuccess = { profile ->
                        uiState.accountProfile = profile
                        uiState.isQrLoginOpen = false
                    },
                    onDismiss = { uiState.isQrLoginOpen = false },
                )
            }

            if (uiState.isQueueSheetOpen) {
                QueueBottomSheet(
                    uiState = uiState,
                    onDismiss = { uiState.isQueueSheetOpen = false },
                )
            }

            if (uiState.isCommentsSheetOpen) {
                val target = uiState.currentTrack
                if (target != null && !target.isLocal) {
                    SongCommentsBottomSheet(
                        track = target,
                        repository = repository,
                        onDismiss = { uiState.isCommentsSheetOpen = false },
                    )
                } else {
                    uiState.isCommentsSheetOpen = false
                }
            }

            uiState.actionMenuTrack?.let { track ->
                val actionScope = androidx.compose.runtime.rememberCoroutineScope()
                var pickPlaylistMode by remember(track.id) { mutableStateOf(false) }
                val ownedPlaylists = uiState.userPlaylists.filter { it.tag == "自建歌单" || it.tag == "我喜欢" }
                val openedPl = uiState.openedPlaylist
                val canRemoveFromOpened = openedPl != null && (openedPl.tag == "自建歌单" || openedPl.tag == "我喜欢") && !track.isLocal

                val actionSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(onDismissRequest = { uiState.actionMenuTrack = null }, sheetState = actionSheetState) {
                    Column(modifier = Modifier.padding(bottom = 24.dp)) {
                        Text(
                            text = if (pickPlaylistMode) "选择要收藏到的歌单" else "${track.title} · ${track.artist}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        )
                        if (!pickPlaylistMode) {
                            ListItem(
                                modifier = Modifier.clickable {
                                    uiState.selectTrack(track)
                                    uiState.actionMenuTrack = null
                                },
                                headlineContent = { Text("立即播放") },
                            )
                            ListItem(
                                modifier = Modifier.clickable {
                                    uiState.playNext(track)
                                    uiState.actionMenuTrack = null
                                },
                                headlineContent = { Text("下一首播放") },
                            )
                            if (!track.isLocal && ownedPlaylists.isNotEmpty()) {
                                ListItem(
                                    modifier = Modifier.clickable { pickPlaylistMode = true },
                                    headlineContent = { Text("收藏到歌单") },
                                )
                            }
                            if (canRemoveFromOpened && openedPl != null) {
                                ListItem(
                                    modifier = Modifier.clickable {
                                        actionScope.launch {
                                            val ok = repository.removeTrackFromPlaylist(openedPl.id, track.id)
                                            if (ok) {
                                                uiState.openedPlaylistTracks = uiState.openedPlaylistTracks.filterNot { it.id == track.id }
                                                uiState.accountProfile?.let { p ->
                                                    uiState.userPlaylists = repository.loadUserPlaylists(p.userId)
                                                }
                                                android.widget.Toast.makeText(context, "已从歌单移除", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                android.widget.Toast.makeText(context, "移除失败", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                            uiState.actionMenuTrack = null
                                        }
                                    },
                                    headlineContent = { Text("从当前歌单移除", color = MaterialTheme.colorScheme.error) },
                                )
                            }
                            ListItem(
                                modifier = Modifier.clickable {
                                    com.shizi.cirrusmusic.ui.components.ShareHelper.shareTrack(context, track)
                                    uiState.actionMenuTrack = null
                                },
                                headlineContent = { Text("分享歌曲") },
                            )
                        } else {
                            ownedPlaylists.forEach { pl ->
                                ListItem(
                                    modifier = Modifier.clickable {
                                        actionScope.launch {
                                            val ok = repository.addTrackToPlaylist(pl.id, track.id)
                                            if (ok) {
                                                uiState.accountProfile?.let { p ->
                                                    uiState.userPlaylists = repository.loadUserPlaylists(p.userId)
                                                }
                                                android.widget.Toast.makeText(context, "已收藏到「${pl.title}」", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                android.widget.Toast.makeText(context, "收藏失败（可能已在歌单中）", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                            uiState.actionMenuTrack = null
                                        }
                                    },
                                    headlineContent = { Text(pl.title) },
                                    supportingContent = { Text("${pl.trackCount} 首 · ${pl.tag}") },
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun TabletCompactFloatingDock(
    uiState: CirrusUiState,
    currentTab: TopTab,
    sharedTransitionScope: androidx.compose.animation.SharedTransitionScope,
    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope,
    onSelectTab: (TopTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val hasTrack = uiState.currentTrack != null
    val isHidden = !hasTrack || uiState.isMiniPlayerHidden
    val side = uiState.compactDockPlayerSide

    // Inner-edge dissolve direction:
    // Player on RIGHT touches Nav on its LEFT edge -> dissolve starts from LEFT edge (SeamDissolveDirection.Right)
    // Player on LEFT touches Nav on its RIGHT edge -> dissolve starts from RIGHT edge (SeamDissolveDirection.Left)
    val innerDissolveDir = if (side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Right) {
        com.shizi.cirrusmusic.ui.components.SeamDissolveDirection.Right
    } else {
        com.shizi.cirrusmusic.ui.components.SeamDissolveDirection.Left
    }

    BoxWithConstraints(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .height(64.dp),
    ) {
        val railW = with(density) { maxWidth.toPx() }
        val gapPx = with(density) { 12.dp.toPx() }
        val navW = (railW - gapPx) * 0.46f
        val playerW = (railW - gapPx) * 0.54f
        val navWDp = with(density) { navW.toDp() }
        val playerWDp = with(density) { playerW.toDp() }

        val navRightStateX = 0f
        val playerRightStateX = navW + gapPx
        val navHiddenX = (railW - navW) * 0.5f
        // Tuck completely behind the Nav capsule so nothing pokes out when hidden
        val playerHiddenX = (railW - playerW) * 0.5f
        val playerLeftStateX = 0f
        val navLeftStateX = playerW + gapPx

        // Deliberate, non-twitchy thresholds + small dead-zone so taps never jitter
        val deadZonePx = with(density) { 10.dp.toPx() }
        val navHideThPx = with(density) { 96.dp.toPx() }
        val playerSwapThPx = with(density) { 110.dp.toPx() }
        val dragRangePx = with(density) { 190.dp.toPx() }
        val swapRangePx = with(density) { 230.dp.toPx() }

        val targetNavX = when {
            isHidden -> navHiddenX
            side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Right -> navRightStateX
            else -> navLeftStateX
        }
        val targetPlayerX = when {
            isHidden -> playerHiddenX
            side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Right -> playerRightStateX
            else -> playerLeftStateX
        }
        val targetDissolve = if (isHidden) 1f else 0f
        val targetScaleP = if (isHidden) 0.94f else 1f

        // Single source of truth Animatables — zero snap-back / jitter on finger release!
        val navXAnim = remember { androidx.compose.animation.core.Animatable(targetNavX) }
        val playerXAnim = remember { androidx.compose.animation.core.Animatable(targetPlayerX) }
        val dissolveAnim = remember { androidx.compose.animation.core.Animatable(targetDissolve) }
        val scalePAnim = remember { androidx.compose.animation.core.Animatable(targetScaleP) }

        var isDragging by remember { mutableStateOf(false) }
        var dragDx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }

        val slowSpring = remember {
            androidx.compose.animation.core.spring<Float>(
                dampingRatio = 0.88f,
                stiffness = 110f,
            )
        }
        val dissolveTween = remember {
            tween<Float>(
                durationMillis = 820,
                easing = androidx.compose.animation.core.FastOutSlowInEasing,
            )
        }

        fun animateToTargets(
            tNavX: Float = targetNavX,
            tPlayerX: Float = targetPlayerX,
            tDissolve: Float = targetDissolve,
            tScaleP: Float = targetScaleP,
        ) {
            scope.launch { navXAnim.animateTo(tNavX, slowSpring) }
            scope.launch { playerXAnim.animateTo(tPlayerX, slowSpring) }
            scope.launch { dissolveAnim.animateTo(tDissolve, dissolveTween) }
            scope.launch { scalePAnim.animateTo(tScaleP, slowSpring) }
        }

        // Sync smoothly whenever state or layout width changes (when not actively dragging)
        androidx.compose.runtime.LaunchedEffect(isHidden, side, railW) {
            if (!isDragging) {
                animateToTargets()
            }
        }

        val effNavX = navXAnim.value
        val effPlayerX = playerXAnim.value
        val effDissolve = dissolveAnim.value
        val effScaleP = scalePAnim.value
        // Smooth tail alpha fade ensures 100% clean disappearance with zero leftover edges
        val tailAlpha = (1f - ((effDissolve - 0.82f) / 0.18f)).coerceIn(0f, 1f)
        val showPlayerBox = hasTrack && (tailAlpha > 0.005f || isDragging)

        // Player Capsule (zIndex 1f: use layout offset so SharedTransitionLayout tracks its exact live bounds!)
        if (showPlayerBox) {
            Box(
                modifier = Modifier
                    .zIndex(1f)
                    .offset { IntOffset(effPlayerX.roundToInt(), 0) }
                    .width(playerWDp)
                    .height(64.dp)
                    .graphicsLayer {
                        scaleX = effScaleP
                        scaleY = effScaleP
                        alpha = tailAlpha
                    },
            ) {
                MiniPlayerBar(
                    uiState = uiState,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    dissolveDirection = innerDissolveDir,
                    externalDissolveProgress = effDissolve,
                    enableVerticalSwipeDown = false,
                )
            }
        }

        // Nav Capsule (zIndex 2f: horizontal swipe hides / reveals Player on its docked side)
        Box(
            modifier = Modifier
                .zIndex(2f)
                .offset { IntOffset(effNavX.roundToInt(), 0) }
                .width(navWDp)
                .height(64.dp)
                .pointerInput(isHidden, side, hasTrack, railW) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDragging = true
                            dragDx = 0f
                        },
                        onDragCancel = {
                            isDragging = false
                            dragDx = 0f
                            animateToTargets()
                        },
                        onDragEnd = {
                            val dx = dragDx
                            isDragging = false
                            dragDx = 0f
                            if (hasTrack) {
                                when {
                                    !isHidden && side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Right && dx <= -navHideThPx -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        uiState.isMiniPlayerHidden = true
                                        animateToTargets(
                                            tNavX = navHiddenX,
                                            tPlayerX = playerHiddenX,
                                            tDissolve = 1f,
                                            tScaleP = 0.94f,
                                        )
                                    }
                                    !isHidden && side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Left && dx >= navHideThPx -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        uiState.isMiniPlayerHidden = true
                                        animateToTargets(
                                            tNavX = navHiddenX,
                                            tPlayerX = playerHiddenX,
                                            tDissolve = 1f,
                                            tScaleP = 0.94f,
                                        )
                                    }
                                    isHidden && side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Right && dx >= navHideThPx -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        uiState.isMiniPlayerHidden = false
                                        animateToTargets(
                                            tNavX = navRightStateX,
                                            tPlayerX = playerRightStateX,
                                            tDissolve = 0f,
                                            tScaleP = 1f,
                                        )
                                    }
                                    isHidden && side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Left && dx <= -navHideThPx -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        uiState.isMiniPlayerHidden = false
                                        animateToTargets(
                                            tNavX = navLeftStateX,
                                            tPlayerX = playerLeftStateX,
                                            tDissolve = 0f,
                                            tScaleP = 1f,
                                        )
                                    }
                                    else -> animateToTargets()
                                }
                            } else {
                                animateToTargets()
                            }
                        },
                    ) { _, dragAmount ->
                        dragDx += dragAmount
                        if (!hasTrack) return@detectHorizontalDragGestures
                        val effDx = when {
                            dragDx > deadZonePx -> dragDx - deadZonePx
                            dragDx < -deadZonePx -> dragDx + deadZonePx
                            else -> 0f
                        }
                        scope.launch {
                            if (!isHidden && side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Right && effDx < 0f) {
                                val t = (kotlin.math.abs(effDx) / dragRangePx).coerceIn(0f, 1f)
                                dissolveAnim.snapTo(t * 0.92f)
                                navXAnim.snapTo(navRightStateX + (navHiddenX - navRightStateX) * t)
                                playerXAnim.snapTo(playerRightStateX + (playerHiddenX - playerRightStateX) * t)
                                scalePAnim.snapTo(1f - t * 0.06f)
                            } else if (!isHidden && side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Left && effDx > 0f) {
                                val t = (effDx / dragRangePx).coerceIn(0f, 1f)
                                dissolveAnim.snapTo(t * 0.92f)
                                navXAnim.snapTo(navLeftStateX + (navHiddenX - navLeftStateX) * t)
                                playerXAnim.snapTo(playerLeftStateX + (playerHiddenX - playerLeftStateX) * t)
                                scalePAnim.snapTo(1f - t * 0.06f)
                            } else if (isHidden && side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Right && effDx > 0f) {
                                val t = (effDx / dragRangePx).coerceIn(0f, 1f)
                                dissolveAnim.snapTo(1f - t * 0.88f)
                                navXAnim.snapTo(navHiddenX + (navRightStateX - navHiddenX) * t)
                                playerXAnim.snapTo(playerHiddenX + (playerRightStateX - playerHiddenX) * t)
                                scalePAnim.snapTo(0.94f + t * 0.06f)
                            } else if (isHidden && side == com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Left && effDx < 0f) {
                                val t = (kotlin.math.abs(effDx) / dragRangePx).coerceIn(0f, 1f)
                                dissolveAnim.snapTo(1f - t * 0.88f)
                                navXAnim.snapTo(navHiddenX + (navLeftStateX - navHiddenX) * t)
                                playerXAnim.snapTo(playerHiddenX + (playerLeftStateX - playerHiddenX) * t)
                                scalePAnim.snapTo(0.94f + t * 0.06f)
                            }
                        }
                    }
                },
        ) {
            FloatingExpressiveNavDock(
                currentTab = currentTab,
                isSettingsOpen = uiState.isSettingsOpen,
                onSelectTab = onSelectTab,
                onSwipeUpRestoreMiniPlayer = {
                    if (uiState.isMiniPlayerHidden) {
                        uiState.isMiniPlayerHidden = false
                    }
                },
                itemHeight = 52.dp,
            )
        }
    }
}

@Composable
private fun FloatingExpressiveNavDock(
    currentTab: TopTab,
    isSettingsOpen: Boolean,
    onSelectTab: (TopTab) -> Unit,
    onSwipeUpRestoreMiniPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: androidx.compose.ui.unit.Dp = 50.dp,
) {
    val haptic = LocalHapticFeedback.current
    val dockShape = RoundedCornerShape(32.dp)
    val dockColor = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -14f) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSwipeUpRestoreMiniPlayer()
                    }
                }
            },
        shape = dockShape,
        color = dockColor,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val activeBg = MaterialTheme.colorScheme.secondaryContainer
            // Same RGB at alpha=0 prevents interpolating through black (Color.Transparent) which caused dark flash!
            val inactiveBg = activeBg.copy(alpha = 0f)
            TopTab.entries.forEach { tab ->
                val selected = currentTab == tab && !isSettingsOpen
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()

                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.92f else 1f,
                    animationSpec = CirrusMotion.fastSpatial(),
                    label = "navScale",
                )
                val bg by animateColorAsState(
                    targetValue = if (selected) activeBg else inactiveBg,
                    animationSpec = tween(200),
                    label = "navBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(200),
                    label = "navFg",
                )
                val radius by animateDpAsState(
                    targetValue = if (selected) 24.dp else 16.dp,
                    animationSpec = CirrusMotion.fastSpatial(),
                    label = "navRadius",
                )

                // Equal-width tabs prevent sibling layout reflow/flicker on tab switch
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(itemHeight)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(radius))
                        .background(bg)
                        .clickable(interactionSource = interactionSource, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(tab)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = fg,
                        modifier = Modifier.size(21.dp),
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                    )
                }
            }
        }
    }
}

private sealed interface MainRoute {
    data class Tab(val tab: TopTab) : MainRoute
    data class PlaylistDetail(val playlist: DemoPlaylist) : MainRoute
    data object Toplist : MainRoute
    data object CloudDrive : MainRoute
    data object LocalMusic : MainRoute
    data class Settings(val section: com.shizi.cirrusmusic.ui.state.SettingsSection) : MainRoute
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MainContentHost(
    currentTab: TopTab,
    uiState: CirrusUiState,
    repository: NeteaseRepository,
    discoverListState: androidx.compose.foundation.lazy.LazyListState,
    searchListState: androidx.compose.foundation.lazy.LazyListState,
    expandedSearchListState: androidx.compose.foundation.lazy.LazyListState,
    libraryListState: androidx.compose.foundation.lazy.LazyListState,
    profileListState: androidx.compose.foundation.lazy.LazyListState,
    settingsListState: androidx.compose.foundation.lazy.LazyListState,
    playlistDetailListState: androidx.compose.foundation.lazy.LazyListState,
    cloudDriveListState: androidx.compose.foundation.lazy.LazyListState,
    localMusicListState: androidx.compose.foundation.lazy.LazyListState,
    toplistListState: androidx.compose.foundation.lazy.LazyListState,
    onSelectTab: (TopTab) -> Unit,
) {
    val route: MainRoute = when {
        uiState.openedSettingsSection != null -> MainRoute.Settings(uiState.openedSettingsSection!!)
        uiState.openedPlaylist != null -> MainRoute.PlaylistDetail(uiState.openedPlaylist!!)
        uiState.isToplistOpen -> MainRoute.Toplist
        uiState.isCloudDriveOpen -> MainRoute.CloudDrive
        uiState.isLocalMusicOpen -> MainRoute.LocalMusic
        else -> MainRoute.Tab(currentTab)
    }

    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        val navSharedScope = this
        AnimatedContent(
            targetState = route,
            transitionSpec = {
                if (targetState is MainRoute.PlaylistDetail || initialState is MainRoute.PlaylistDetail) {
                    fadeIn(tween(240)).togetherWith(fadeOut(tween(180)))
                } else {
                    val forward = when {
                        targetState is MainRoute.Settings -> true
                        initialState is MainRoute.Settings -> false
                        initialState is MainRoute.Tab && targetState is MainRoute.Tab ->
                            (targetState as MainRoute.Tab).tab.ordinal >= (initialState as MainRoute.Tab).tab.ordinal
                        else -> true
                    }
                    val sign = if (forward) 1 else -1
                    (slideInHorizontally(CirrusMotion.defaultSpatial()) { sign * it / 6 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(CirrusMotion.fastSpatial()) { -sign * it / 8 } + fadeOut(tween(150)))
                }
            },
            label = "mainContentRoute",
        ) { target ->
            val animScope = this
            when (target) {
                is MainRoute.Settings -> SettingsScreen(
                    section = target.section,
                    uiState = uiState,
                    listState = settingsListState,
                    onBack = { uiState.openedSettingsSection = null },
                )
                MainRoute.Toplist -> ToplistScreen(
                    uiState = uiState,
                    listState = toplistListState,
                    onBack = { uiState.isToplistOpen = false },
                )
                MainRoute.CloudDrive -> CloudDriveScreen(
                    uiState = uiState,
                    repository = repository,
                    listState = cloudDriveListState,
                    onBack = { uiState.isCloudDriveOpen = false },
                )
                MainRoute.LocalMusic -> LocalMusicScreen(
                    uiState = uiState,
                    listState = localMusicListState,
                    onBack = { uiState.isLocalMusicOpen = false },
                )
                is MainRoute.PlaylistDetail -> {
                    val plScope = androidx.compose.runtime.rememberCoroutineScope()
                    val plCtx = androidx.compose.ui.platform.LocalContext.current
                    PlaylistDetailScreen(
                        playlist = target.playlist,
                        uiState = uiState,
                        listState = playlistDetailListState,
                        sharedTransitionScope = navSharedScope,
                        animatedVisibilityScope = animScope,
                        onBack = { uiState.openedPlaylist = null },
                        onDeletePlaylist = { pl ->
                            plScope.launch {
                                val ok = repository.deletePlaylist(pl.id)
                                if (ok) {
                                    uiState.openedPlaylist = null
                                    uiState.userPlaylists = uiState.userPlaylists.filterNot { it.id == pl.id }
                                    uiState.accountProfile?.let { p ->
                                        uiState.userPlaylists = repository.loadUserPlaylists(p.userId)
                                    }
                                    android.widget.Toast.makeText(plCtx, "已删除歌单「${pl.title}」", android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    android.widget.Toast.makeText(plCtx, "删除失败，请稍后重试", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    )
                }
                is MainRoute.Tab -> when (target.tab) {
                    TopTab.Discover -> DiscoverScreen(
                        uiState = uiState,
                        repository = repository,
                        listState = discoverListState,
                        sharedTransitionScope = navSharedScope,
                        animatedVisibilityScope = animScope,
                    )
                    TopTab.Search -> SearchScreen(
                        uiState = uiState,
                        repository = repository,
                        listState = searchListState,
                        expandedListState = expandedSearchListState,
                    )
                    TopTab.Library -> LibraryScreen(
                        uiState = uiState,
                        repository = repository,
                        listState = libraryListState,
                        sharedTransitionScope = navSharedScope,
                        animatedVisibilityScope = animScope,
                    )
                    TopTab.Profile -> ProfileScreen(
                        uiState = uiState,
                        listState = profileListState,
                        onOpenSettingsSection = { uiState.openedSettingsSection = it },
                        onOpenLibrary = { onSelectTab(TopTab.Library) },
                        onOpenQrLogin = { uiState.isQrLoginOpen = true },
                        onLogout = {
                            repository.logout()
                            uiState.accountProfile = null
                            uiState.userPlaylists = emptyList()
                            uiState.dailySongs = emptyList()
                        },
                    )
                }
            }
        }
    }
}
