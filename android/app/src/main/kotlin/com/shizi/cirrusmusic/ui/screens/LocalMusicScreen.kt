package com.shizi.cirrusmusic.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.data.local.LocalAudioScanner
import com.shizi.cirrusmusic.ui.components.CirrusArtwork
import com.shizi.cirrusmusic.ui.seam.SeamTop
import com.shizi.cirrusmusic.ui.seam.expressivePageSeamBackground
import com.shizi.cirrusmusic.ui.seam.seamDissolve
import com.shizi.cirrusmusic.ui.seam.seamDissolveViewport
import com.shizi.cirrusmusic.ui.seam.seamFade
import com.shizi.cirrusmusic.ui.seam.seamRemainingPx
import com.shizi.cirrusmusic.ui.seam.seamScrolledPx
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.theme.CirrusSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LocalMusicScreen(
    uiState: CirrusUiState,
    listState: LazyListState,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    var hasPermission by remember { mutableStateOf(LocalAudioScanner.hasPermission(context)) }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    fun triggerScan() {
        scope.launch {
            uiState.isLocalScanning = true
            uiState.localTracks = LocalAudioScanner.scanAudio(context)
            uiState.isLocalScanning = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        if (granted) {
            permissionDeniedOnce = false
            triggerScan()
        } else {
            permissionDeniedOnce = true
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission && uiState.localTracks.isEmpty()) {
            triggerScan()
        }
    }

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
            top = statusTop + CirrusSpacing.md,
            bottom = 172.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(CirrusSpacing.md),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().seamFade(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("本地音乐", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                if (hasPermission) {
                    IconButton(onClick = { triggerScan() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "重新扫描")
                    }
                }
            }
        }

        if (!hasPermission) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().seamDissolve(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("本地音乐", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "授权后扫描并播放本机音频文件",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (permissionDeniedOnce) {
                            Text(
                                "权限未授予；若已勾选“不再询问”，请在系统设置 → 应用权限中开启“音乐和音频”。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Button(onClick = { permissionLauncher.launch(LocalAudioScanner.requiredPermission()) }) {
                            Text("授权并扫描本地音乐")
                        }
                    }
                }
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().seamDissolve(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "${uiState.localTracks.size} 首本地曲目",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (uiState.localTracks.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    uiState.playTracks(uiState.localTracks, 0)
                                },
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("播放全部")
                            }
                        }
                    }
                }
            }

            if (uiState.isLocalScanning && uiState.localTracks.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (uiState.localTracks.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("未扫描到超过 15 秒的本地音频文件", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                itemsIndexed(
                    items = uiState.localTracks,
                    key = { idx, t -> "${t.id}_$idx" },
                    contentType = { _, _ -> "local_track" },
                ) { idx, track ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .seamDissolve()
                            .clip(MaterialTheme.shapes.medium)
                            .combinedClickable(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    uiState.playTracks(uiState.localTracks, idx)
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    uiState.actionMenuTrack = track
                                },
                            ),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        ListItem(
                            headlineContent = {
                                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                Text("${track.artist} · ${track.album}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingContent = {
                                CirrusArtwork(
                                    coverUrl = track.coverUrl,
                                    fallbackPrimary = track.coverPrimary,
                                    fallbackSecondary = track.coverSecondary,
                                    cornerRadius = 10.dp,
                                    sizeParam = 140,
                                    modifier = Modifier.size(44.dp),
                                )
                            },
                            trailingContent = {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                ) {
                                    Text(
                                        text = track.qualityBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        )
                    }
                }
            }
        }
    }
}
