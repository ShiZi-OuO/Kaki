package com.shizi.cirrusmusic.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.player.HistoryStore
import com.shizi.cirrusmusic.ui.components.CirrusArtwork
import com.shizi.cirrusmusic.ui.seam.SeamTop
import com.shizi.cirrusmusic.ui.seam.expressivePageSeamBackground
import com.shizi.cirrusmusic.ui.seam.seamDissolve
import com.shizi.cirrusmusic.ui.seam.seamDissolveViewport
import com.shizi.cirrusmusic.ui.seam.seamFade
import com.shizi.cirrusmusic.ui.seam.seamRemainingPx
import com.shizi.cirrusmusic.ui.seam.seamScrolledPx
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.state.SettingsSection
import com.shizi.cirrusmusic.ui.theme.CirrusSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    uiState: CirrusUiState,
    listState: LazyListState,
    onOpenSettingsSection: (SettingsSection) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenQrLogin: () -> Unit,
    onLogout: () -> Unit,
) {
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
                Text(text = "我的", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.seamFade())
            }

            // Expressive Tonal Gradient Account Hero Card
            item {
                val account = uiState.accountProfile
                val gradStart = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                val gradEnd = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                Surface(
                    modifier = Modifier.fillMaxWidth().seamDissolve(),
                    shape = MaterialTheme.shapes.extraLarge,
                    onClick = { if (account == null) onOpenQrLogin() },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(gradStart, gradEnd)))
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (account != null && account.avatarUrl.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .size(66.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f))
                                        .padding(3.dp),
                                ) {
                                    CirrusArtwork(
                                        coverUrl = account.avatarUrl,
                                        fallbackPrimary = MaterialTheme.colorScheme.primary,
                                        fallbackSecondary = MaterialTheme.colorScheme.secondary,
                                        cornerRadius = 30.dp,
                                        sizeParam = 200,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            } else {
                                Icon(
                                    Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(62.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account?.nickname ?: "登录网易云音乐",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(5.dp))
                                if (account != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                    ) {
                                        Text(
                                            text = if (account.vipType > 0) "黑胶 VIP" else "网易云音乐",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "同步歌单、红心与云盘",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            if (account == null) {
                                FilledTonalButton(onClick = onOpenQrLogin) {
                                    Text("登录")
                                }
                            } else {
                                TextButton(onClick = onLogout) {
                                    Text("退出", color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                        }
                    }
                }
            }

            // 3-Column Expressive Metric Tiles with Tinted Icons
            item {
                val likedPl = uiState.userPlaylists.firstOrNull()
                Row(
                    modifier = Modifier.fillMaxWidth().seamDissolve(),
                    horizontalArrangement = Arrangement.spacedBy(CirrusSpacing.sm),
                ) {
                    ProfileMetricTile(
                        icon = Icons.Rounded.History,
                        iconTint = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        value = uiState.listeningHistory.size.toString(),
                        label = "最近播放",
                        modifier = Modifier.weight(1f),
                        onClick = { uiState.isHistorySheetOpen = true },
                    )
                    ProfileMetricTile(
                        icon = Icons.Rounded.Favorite,
                        iconTint = Color(0xFFE04D6D),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        value = uiState.likedTrackIds.size.toString(),
                        label = "我喜欢",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (likedPl != null) uiState.openedPlaylist = likedPl
                            else if (uiState.accountProfile == null) onOpenQrLogin()
                        },
                    )
                    ProfileMetricTile(
                        icon = Icons.Rounded.LibraryMusic,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        value = uiState.userPlaylists.size.toString(),
                        label = "歌单",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenLibrary() },
                    )
                }
            }

            // Colorful Recent Listening Cover Strip
            if (uiState.listeningHistory.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().seamFade(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("最近常听", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = { uiState.isHistorySheetOpen = true }) {
                                Text("全部")
                            }
                        }
                        val recentTwelve = remember(uiState.listeningHistory) {
                            uiState.listeningHistory.take(12)
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = recentTwelve,
                                key = { "${it.track.id}_${it.playedAtMs}" },
                                contentType = { "recent_cover" },
                            ) { entry ->
                                Column(
                                    modifier = Modifier
                                        .width(92.dp)
                                        .seamDissolve()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { uiState.selectTrack(entry.track) },
                                ) {
                                    CirrusArtwork(
                                        coverUrl = entry.track.coverUrl,
                                        fallbackPrimary = entry.track.coverPrimary,
                                        fallbackSecondary = entry.track.coverSecondary,
                                        cornerRadius = 16.dp,
                                        sizeParam = 220,
                                        modifier = Modifier.size(92.dp),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = entry.track.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = entry.track.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3 Focused, Non-Overlapping Setting Modules
            item {
                Surface(
                    modifier = Modifier.seamDissolve(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column {
                        ProfileSectionRow(
                            icon = Icons.Rounded.Palette,
                            badgeBg = MaterialTheme.colorScheme.primaryContainer,
                            badgeTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            title = "外观与动效",
                            trailingLabel = uiState.themeMode.label,
                            onClick = { onOpenSettingsSection(SettingsSection.Appearance) },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                        ProfileSectionRow(
                            icon = Icons.Rounded.Equalizer,
                            badgeBg = MaterialTheme.colorScheme.secondaryContainer,
                            badgeTint = MaterialTheme.colorScheme.onSecondaryContainer,
                            title = "音质与缓存",
                            trailingLabel = uiState.wifiQuality.shortBadge,
                            onClick = { onOpenSettingsSection(SettingsSection.Audio) },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                        ProfileSectionRow(
                            icon = Icons.Rounded.Backup,
                            badgeBg = MaterialTheme.colorScheme.tertiaryContainer,
                            badgeTint = MaterialTheme.colorScheme.onTertiaryContainer,
                            title = "备份与关于",
                            trailingLabel = "v1.0.0",
                            onClick = { onOpenSettingsSection(SettingsSection.General) },
                        )
                    }
                }
            }
        }
    }

    if (uiState.isHistorySheetOpen) {
        val ctx = LocalContext.current
        val historyStore = remember(ctx) { HistoryStore(ctx) }
        val historySheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { uiState.isHistorySheetOpen = false }, sheetState = historySheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.62f)
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("听歌记录 (${uiState.listeningHistory.size})", style = MaterialTheme.typography.titleLarge)
                    if (uiState.listeningHistory.isNotEmpty()) {
                        TextButton(onClick = {
                            historyStore.clearListeningHistory()
                            uiState.listeningHistory = emptyList()
                        }) {
                            Text("清空")
                        }
                    }
                }
                if (uiState.listeningHistory.isEmpty()) {
                    Text(
                        text = "暂无听歌记录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                    )
                } else {
                    LazyColumn {
                        items(
                            items = uiState.listeningHistory,
                            key = { "${it.track.id}_${it.playedAtMs}" },
                            contentType = { "history_row" },
                        ) { entry ->
                            ListItem(
                                modifier = Modifier.clickable {
                                    uiState.selectTrack(entry.track)
                                    uiState.isHistorySheetOpen = false
                                },
                                headlineContent = { Text(entry.track.title) },
                                supportingContent = { Text("${entry.track.artist} · ${entry.track.album}") },
                                leadingContent = {
                                    CirrusArtwork(
                                        coverUrl = entry.track.coverUrl,
                                        fallbackPrimary = entry.track.coverPrimary,
                                        fallbackSecondary = entry.track.coverSecondary,
                                        cornerRadius = 10.dp,
                                        sizeParam = 140,
                                        modifier = Modifier.size(44.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMetricTile(
    icon: ImageVector,
    iconTint: Color,
    containerColor: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProfileSectionRow(
    icon: ImageVector,
    badgeBg: Color,
    badgeTint: Color,
    title: String,
    trailingLabel: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, fontWeight = FontWeight.Medium) },
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = badgeTint, modifier = Modifier.size(20.dp))
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (trailingLabel.isNotBlank()) {
                    Text(
                        trailingLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
            }
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    )
}
