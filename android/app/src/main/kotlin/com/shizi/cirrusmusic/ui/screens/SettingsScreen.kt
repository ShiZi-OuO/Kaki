package com.shizi.cirrusmusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.data.netease.AudioQuality
import com.shizi.cirrusmusic.player.CirrusAudioCache
import com.shizi.cirrusmusic.player.PlaybackPreferences
import com.shizi.cirrusmusic.ui.components.CoverLyricPreference
import com.shizi.cirrusmusic.ui.components.LyricEntrancePickerCard
import com.shizi.cirrusmusic.ui.components.M3EConnectedSegmentedBar
import com.shizi.cirrusmusic.ui.components.SeamStyle
import com.shizi.cirrusmusic.ui.components.SeamStylePickerCard
import kotlinx.coroutines.launch
import com.shizi.cirrusmusic.ui.seam.SeamTopPreference
import com.shizi.cirrusmusic.ui.seam.SeamTopStyle
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.state.PlayerVisualStyle
import com.shizi.cirrusmusic.ui.theme.CirrusSeedPresets
import com.shizi.cirrusmusic.ui.theme.CirrusSpacing
import com.shizi.cirrusmusic.ui.theme.ColorSeedSource
import com.shizi.cirrusmusic.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    section: com.shizi.cirrusmusic.ui.state.SettingsSection,
    uiState: CirrusUiState,
    listState: LazyListState = rememberLazyListState(),
    onBack: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        TopAppBar(
            title = { Text(section.title) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                }
            },
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = CirrusSpacing.lg,
                end = CirrusSpacing.lg,
                top = CirrusSpacing.sm,
                bottom = 172.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(CirrusSpacing.md),
        ) {
            if (section == com.shizi.cirrusmusic.ui.state.SettingsSection.Appearance) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(modifier = Modifier.padding(CirrusSpacing.lg)) {
                        Text("外观与主题", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))

                        Text("深浅模式", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        M3EConnectedSegmentedBar(
                            items = ThemeMode.entries,
                            selected = uiState.themeMode,
                            labelOf = { it.label },
                            onSelect = {
                                uiState.themeMode = it
                                PlaybackPreferences.setThemeMode(ctx, it)
                            },
                        )

                        Spacer(Modifier.height(14.dp))
                        Text("配色来源", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        M3EConnectedSegmentedBar(
                            items = ColorSeedSource.entries,
                            selected = uiState.seedSource,
                            labelOf = { it.label },
                            onSelect = {
                                uiState.seedSource = it
                                PlaybackPreferences.setSeedSource(ctx, it)
                            },
                        )

                        if (uiState.seedSource == ColorSeedSource.Custom) {
                            Spacer(Modifier.height(10.dp))
                            Text("自定义主题色", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CirrusSeedPresets.forEachIndexed { idx, preset ->
                                    val selected = uiState.customSeedIndex == idx
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(preset.color)
                                            .border(
                                                width = if (selected) 3.dp else 0.dp,
                                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                shape = CircleShape,
                                            )
                                            .clickable {
                                                uiState.customSeedIndex = idx
                                                PlaybackPreferences.setCustomSeedIndex(ctx, idx)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = preset.name, tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text("全屏播放器风格", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        M3EConnectedSegmentedBar(
                            items = PlayerVisualStyle.entries,
                            selected = uiState.playerStyle,
                            labelOf = { it.label },
                            onSelect = {
                                uiState.playerStyle = it
                                PlaybackPreferences.setPlayerStyle(ctx, it)
                            },
                        )

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("平板大屏适配", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    if (PlaybackPreferences.isDeviceTablet(ctx)) "已检测到平板设备" else "非平板设备（可手动开启）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = uiState.tabletLayoutEnabled,
                                onCheckedChange = { enabled ->
                                    uiState.tabletLayoutEnabled = enabled
                                    PlaybackPreferences.setTabletLayoutEnabled(ctx, enabled)
                                },
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(visible = uiState.tabletLayoutEnabled) {
                            Column {
                                Spacer(Modifier.height(12.dp))
                                Text("平板布局样式", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(8.dp))
                                com.shizi.cirrusmusic.ui.components.TabletLayoutPickerCard(
                                    selected = uiState.tabletLayoutStyle,
                                    onSelect = { style ->
                                        uiState.tabletLayoutStyle = style
                                        PlaybackPreferences.setTabletLayoutStyle(ctx, style)
                                    },
                                )
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = uiState.tabletLayoutStyle == com.shizi.cirrusmusic.ui.state.TabletLayoutStyle.CompactFloating,
                                ) {
                                    Column {
                                        Spacer(Modifier.height(12.dp))
                                        Text("播放栏位置", style = MaterialTheme.typography.labelLarge)
                                        Spacer(Modifier.height(6.dp))
                                        M3EConnectedSegmentedBar(
                                            items = com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.entries,
                                            selected = uiState.compactDockPlayerSide,
                                            labelOf = { it.label },
                                            onSelect = { side ->
                                                uiState.compactDockPlayerSide = side
                                                uiState.isMiniPlayerHidden = false
                                                PlaybackPreferences.setCompactDockPlayerSide(ctx, side)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Text("边缘与播放栏消失特效", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(8.dp))
                        SeamStylePickerCard(
                            selected = uiState.seamStyle,
                            onSelect = { style ->
                                uiState.seamStyle = style
                                val mapped = when (style) {
                                    SeamStyle.Tide -> SeamTopStyle.Tide
                                    SeamStyle.Dots -> SeamTopStyle.Dots
                                    SeamStyle.Cookie -> SeamTopStyle.Cookie
                                }
                                SeamTopPreference.select(ctx, mapped)
                            },
                        )

                        Spacer(Modifier.height(18.dp))
                        Text("封面歌词入场特效", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(8.dp))
                        LyricEntrancePickerCard(
                            selectedStyle = uiState.coverLyricStyle,
                            selectedSpeed = uiState.coverLyricSpeed,
                            onSelectStyle = { style ->
                                uiState.coverLyricStyle = style
                                CoverLyricPreference.saveStyle(ctx, style)
                            },
                            onSelectSpeed = { speed ->
                                uiState.coverLyricSpeed = speed
                                CoverLyricPreference.saveSpeed(ctx, speed)
                            },
                        )

                        Spacer(Modifier.height(18.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(14.dp))

                        var activeIconStyle by remember {
                            androidx.compose.runtime.mutableStateOf(
                                com.shizi.cirrusmusic.ui.components.AppIconSwitcher.currentStyle(ctx),
                            )
                        }
                        Text("应用图标", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            com.shizi.cirrusmusic.ui.components.AppIconStyle.entries.forEach { style ->
                                val selected = activeIconStyle == style
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(MaterialTheme.shapes.medium)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = MaterialTheme.shapes.medium,
                                        )
                                        .clickable {
                                            if (!selected) {
                                                activeIconStyle = style
                                                com.shizi.cirrusmusic.ui.components.AppIconSwitcher.switchTo(ctx, style)
                                                android.widget.Toast.makeText(
                                                    ctx,
                                                    "已切换为「${style.label}」",
                                                    android.widget.Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        },
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 16.dp, horizontal = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                                .background(
                                                    if (style == com.shizi.cirrusmusic.ui.components.AppIconStyle.Mono) {
                                                        Color(0xFFFFD9E2)
                                                    } else {
                                                        Color(0xFF18122B)
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (style == com.shizi.cirrusmusic.ui.components.AppIconStyle.Color) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            androidx.compose.ui.graphics.Brush.linearGradient(
                                                                listOf(Color(0xFFFF5A79), Color(0xFF7C3AED)),
                                                            ),
                                                        ),
                                                )
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                val barColor = if (style == com.shizi.cirrusmusic.ui.components.AppIconStyle.Mono) {
                                                    Color(0xFF5D102A)
                                                } else {
                                                    Color.White
                                                }
                                                Box(Modifier.size(width = 4.5.dp, height = 12.dp).clip(CircleShape).background(barColor))
                                                Box(Modifier.size(width = 4.5.dp, height = 21.dp).clip(CircleShape).background(barColor))
                                                Box(Modifier.size(width = 4.5.dp, height = 14.dp).clip(CircleShape).background(barColor))
                                            }
                                        }
                                        Text(
                                            text = style.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = style.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            if (section == com.shizi.cirrusmusic.ui.state.SettingsSection.Audio) {
            item {
                val audioScope = androidx.compose.runtime.rememberCoroutineScope()
                var cacheUsageBytes by remember { mutableLongStateOf(0L) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    cacheUsageBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        CirrusAudioCache.currentUsageBytes(ctx)
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(modifier = Modifier.padding(CirrusSpacing.lg)) {
                        Text("播放与音质策略", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))

                        Text("Wi-Fi 默认音质", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = uiState.wifiQuality == q,
                                    onClick = {
                                        uiState.wifiQuality = q
                                        PlaybackPreferences.setWifiQuality(ctx, q)
                                    },
                                    label = { Text(q.shortBadge) },
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text("移动网络默认音质", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(AudioQuality.Standard, AudioQuality.Higher, AudioQuality.Exhigh, AudioQuality.Lossless).forEach { q ->
                                FilterChip(
                                    selected = uiState.cellularQuality == q,
                                    onClick = {
                                        uiState.cellularQuality = q
                                        PlaybackPreferences.setCellularQuality(ctx, q)
                                    },
                                    label = { Text(q.shortBadge) },
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("音量均衡", style = MaterialTheme.typography.titleSmall)
                            androidx.compose.material3.Switch(
                                checked = uiState.loudnessNormalized,
                                onCheckedChange = { enabled ->
                                    uiState.loudnessNormalized = enabled
                                    com.shizi.cirrusmusic.player.CirrusPlaybackService.setLoudnessEnabled(ctx, enabled)
                                },
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(14.dp))

                        Text("流式缓存", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "已缓存 ${String.format("%.1f MB", cacheUsageBytes / 1_048_576.0)}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            OutlinedButton(
                                onClick = {
                                    audioScope.launch {
                                        cacheUsageBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            CirrusAudioCache.clearCache(ctx)
                                            CirrusAudioCache.currentUsageBytes(ctx)
                                        }
                                    }
                                },
                            ) {
                                Text("清理缓存")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("缓存上限", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        M3EConnectedSegmentedBar(
                            items = PlaybackPreferences.cacheLimitOptionsMb,
                            selected = uiState.cacheLimitMb,
                            labelOf = { if (it >= 1024) "${it / 1024} GB" else "$it MB" },
                            onSelect = { mb ->
                                uiState.cacheLimitMb = mb
                                audioScope.launch {
                                    cacheUsageBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        CirrusAudioCache.updateCacheLimitMb(ctx, mb)
                                        CirrusAudioCache.currentUsageBytes(ctx)
                                    }
                                }
                            },
                        )
                    }
                }
            }
            }

            if (section == com.shizi.cirrusmusic.ui.state.SettingsSection.General) {
            item {
                val backupScope = androidx.compose.runtime.rememberCoroutineScope()
                val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip"),
                ) { uri ->
                    if (uri != null) {
                        backupScope.launch {
                            val ok = com.shizi.cirrusmusic.data.backup.BackupManager.exportBackupZip(ctx, uri, uiState)
                            android.widget.Toast.makeText(
                                ctx,
                                if (ok) "备份已导出" else "导出备份失败",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
                val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        backupScope.launch {
                            val ok = com.shizi.cirrusmusic.data.backup.BackupManager.importBackupZip(ctx, uri, uiState)
                            android.widget.Toast.makeText(
                                ctx,
                                if (ok) "已恢复本地偏好与历史记录" else "无法识别备份文件",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(modifier = Modifier.padding(CirrusSpacing.lg)) {
                        Text("数据备份与恢复", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = { exportLauncher.launch("kaki-backup.zip") },
                            ) {
                                Text("导出备份")
                            }
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                            ) {
                                Text("从备份恢复")
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text("关于 Kaki") },
                            supportingContent = { Text("v1.0.0 · 柿子 × 莫诺") },
                        )
                        ListItem(
                            headlineContent = { Text("开源致谢") },
                            supportingContent = {
                                Text("Yoin (Apache-2.0) · CirrusMusic · AndroidX / Media3 / Coil / OkHttp / ZXing")
                            },
                        )
                    }
                }
            }
            }
        }
    }
}
