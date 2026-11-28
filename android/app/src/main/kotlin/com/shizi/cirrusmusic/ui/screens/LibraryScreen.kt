package com.shizi.cirrusmusic.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.data.repository.NeteaseRepository
import kotlinx.coroutines.launch
import com.shizi.cirrusmusic.ui.components.CirrusArtwork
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LibraryScreen(
    uiState: CirrusUiState,
    repository: NeteaseRepository,
    listState: LazyListState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val playlists = uiState.userPlaylists
    val likedPlaylist = uiState.userPlaylists.firstOrNull()
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var newPlaylistPrivate by remember { mutableStateOf(false) }
    var isCreating by remember { mutableStateOf(false) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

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
                Text(text = "音乐库", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.seamFade())
            }

            // Liked Songs Hero
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().seamDissolve(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    onClick = {
                        if (likedPlaylist != null) {
                            uiState.openedPlaylist = likedPlaylist
                        } else {
                            uiState.isQrLoginOpen = true
                        }
                    },
                ) {
                Row(
                    modifier = Modifier.padding(CirrusSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "我喜欢的音乐",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            if (likedPlaylist != null) "${likedPlaylist.trackCount} 首" else "登录后同步",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }

        // Cloud Drive + Local Music (P1)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CirrusSpacing.md),
            ) {
                Card(
                    modifier = Modifier.weight(1f).seamDissolve(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        uiState.isCloudDriveOpen = true
                    },
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text("音乐云盘", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (uiState.cloudTotalCount > 0) "${uiState.cloudTotalCount} 首" else "云端曲库",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Card(
                    modifier = Modifier.weight(1f).seamDissolve(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        uiState.isLocalMusicOpen = true
                    },
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text("本地音乐", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (uiState.localTracks.isNotEmpty()) "${uiState.localTracks.size} 首" else "本机曲库",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("创建与收藏的歌单", style = MaterialTheme.typography.titleLarge)
                if (uiState.accountProfile != null) {
                    FilledTonalButton(
                        onClick = {
                            newPlaylistName = ""
                            newPlaylistPrivate = false
                            showCreateDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新建歌单", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        items(
            items = playlists,
            key = { it.id },
            contentType = { "user_playlist" },
        ) { playlist ->
            with(sharedTransitionScope) {
                Surface(
                    modifier = Modifier
                        .sharedBounds(
                            sharedContentState = rememberSharedContentState(key = "playlist_card_${playlist.id}"),
                            animatedVisibilityScope = animatedVisibilityScope,
                            boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                        )
                        .seamDissolve()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            uiState.openedPlaylist = playlist
                        },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = playlist.title,
                                modifier = Modifier.sharedBounds(
                                    sharedContentState = rememberSharedContentState(key = "playlist_title_${playlist.id}"),
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                ),
                            )
                        },
                        supportingContent = { Text("${playlist.trackCount} 首 · ${playlist.subtitle}") },
                        leadingContent = {
                            CirrusArtwork(
                                coverUrl = playlist.coverUrl,
                                fallbackPrimary = playlist.coverPrimary,
                                fallbackSecondary = playlist.coverSecondary,
                                cornerRadius = 10.dp,
                                sizeParam = 160,
                                modifier = Modifier
                                    .size(44.dp)
                                    .sharedElement(
                                        state = rememberSharedContentState(key = "playlist_cover_${playlist.id}"),
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                    ),
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    )
                }
            }
        }
        }

        if (showCreateDialog) {
            AlertDialog(
                onDismissRequest = { if (!isCreating) showCreateDialog = false },
                title = { Text("新建歌单") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            label = { Text("歌单名称") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { newPlaylistPrivate = !newPlaylistPrivate },
                        ) {
                            Checkbox(
                                checked = newPlaylistPrivate,
                                onCheckedChange = { newPlaylistPrivate = it },
                            )
                            Text("设为隐私歌单", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = newPlaylistName.isNotBlank() && !isCreating,
                        onClick = {
                            scope.launch {
                                isCreating = true
                                val created = repository.createPlaylist(newPlaylistName, newPlaylistPrivate)
                                if (created != null) {
                                    uiState.accountProfile?.let { profile ->
                                        uiState.userPlaylists = repository.loadUserPlaylists(profile.userId)
                                    }
                                    android.widget.Toast.makeText(context, "已创建歌单「${created.title}」", android.widget.Toast.LENGTH_SHORT).show()
                                    showCreateDialog = false
                                } else {
                                    android.widget.Toast.makeText(context, "创建失败，请稍后重试", android.widget.Toast.LENGTH_SHORT).show()
                                }
                                isCreating = false
                            }
                        },
                    ) {
                        Text(if (isCreating) "创建中…" else "创建")
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isCreating,
                        onClick = { showCreateDialog = false },
                    ) {
                        Text("取消")
                    }
                },
            )
        }
    }
}
