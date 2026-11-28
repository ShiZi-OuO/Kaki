package com.shizi.cirrusmusic.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.data.netease.AccountProfile
import com.shizi.cirrusmusic.data.netease.QrCodeRenderer
import com.shizi.cirrusmusic.data.netease.QrPollState
import com.shizi.cirrusmusic.data.repository.NeteaseRepository
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrLoginBottomSheet(
    repository: NeteaseRepository,
    onLoginSuccess: (AccountProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusText by remember { mutableStateOf("正在生成网易云登录二维码...") }
    var isExpired by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTrigger) {
        isExpired = false
        qrBitmap = null
        statusText = "正在生成网易云登录二维码..."
        val unikey = repository.createQrUnikey()
        if (unikey.isNullOrBlank()) {
            statusText = "获取二维码失败，请检查网络后重试"
            isExpired = true
            return@LaunchedEffect
        }
        val qrUrl = "https://music.163.com/login?codekey=$unikey"
        qrBitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            QrCodeRenderer.render(qrUrl, 520)
        }
        statusText = "请使用网易云音乐 App 扫码登录"

        while (true) {
            delay(2000L)
            val res = repository.pollQrLogin(unikey)
            when (res.state) {
                QrPollState.WaitingScan -> {
                    statusText = "请使用网易云音乐 App 扫码登录"
                }
                QrPollState.WaitingConfirm -> {
                    statusText = if (res.nickname.isNotBlank()) {
                        "已扫码（${res.nickname}），请在手机上点击确认"
                    } else {
                        "已扫码，请在手机上点击确认登录"
                    }
                }
                QrPollState.Success -> {
                    statusText = "登录成功，正在同步账号与歌单..."
                    val profile = repository.refreshAccountProfile()
                    if (profile != null) {
                        onLoginSuccess(profile)
                    } else {
                        statusText = "Cookie 已获取，但拉取账号信息失败，请重试"
                        isExpired = true
                    }
                    return@LaunchedEffect
                }
                QrPollState.Expired -> {
                    statusText = "二维码已过期，请点击刷新"
                    isExpired = true
                    return@LaunchedEffect
                }
                QrPollState.Error -> {
                    statusText = "轮询异常（code=${res.code}），继续重试中..."
                }
            }
        }
    }

    val qrSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = qrSheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "网易云扫码登录",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Surface(
                modifier = Modifier.size(220.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                tonalElevation = 2.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val bmp = qrBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "网易云登录二维码",
                            modifier = Modifier
                                .size(196.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White),
                        )
                    } else if (!isExpired) {
                        CircularProgressIndicator()
                    }
                }
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )

            if (isExpired) {
                Button(onClick = { refreshTrigger++ }) {
                    Text("刷新二维码")
                }
            } else {
                TextButton(onClick = { refreshTrigger++ }) {
                    Text("重新生成二维码")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
