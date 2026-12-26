package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import com.quangln.tv.core.network.CloudSyncStateConfig
import com.quangln.tv.core.network.QrCodeHelper
import com.quangln.tv.core.network.SecureDnsMode
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvSecureDnsSection(
    currentMode: SecureDnsMode,
    onSelectMode: (SecureDnsMode) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Dns, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Text(
                text = "DNS Bảo mật (DoH 100% miễn phí)",
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecureDnsMode.entries.forEach { mode ->
                val selected = mode == currentMode
                TvSurface(
                    onClick = { onSelectMode(mode) },
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (selected) colors.accent else colors.surface800,
                        focusedContainerColor = if (selected) colors.accent else colors.accent.copy(alpha = 0.25f)
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, Color.White))
                    )
                ) {
                    Text(
                        text = mode.label,
                        color = if (selected) colors.onAccent else colors.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
        Text(text = currentMode.description, color = colors.textSecondary, fontSize = 11.5.sp)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvCloudSyncSection(
    viewModel: QuanglnViewModel,
    config: CloudSyncStateConfig,
    onOpenQrLogin: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val ui by viewModel.cloudSyncUiState.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (config.isLoggedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                contentDescription = null,
                tint = if (config.isLoggedIn) Color(0xFF22C55E) else colors.accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (config.isLoggedIn) "Đám mây E2EE: ${config.email}" else "Đồng bộ Đám mây & Đăng nhập QR",
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (config.isLoggedIn) {
                TvSurface(
                    onClick = { viewModel.cloudSyncNow() },
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = colors.accent,
                        focusedContainerColor = colors.accent
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, Color.White))
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (ui.syncing) {
                            CircularProgressIndicator(color = colors.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(16.dp))
                        }
                        Text("Đồng bộ ngay", color = colors.onAccent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                TvSurface(
                    onClick = { viewModel.cloudLogout() },
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = colors.surface800,
                        focusedContainerColor = Color(0xFF7F1D1D)
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, Color(0xFFF87171)))
                    )
                ) {
                    Text(
                        text = "Đăng xuất",
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            } else {
                TvSurface(
                    onClick = onOpenQrLogin,
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = colors.accent,
                        focusedContainerColor = colors.accent
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, Color.White))
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Quét QR đăng nhập (Không cần gõ phím)",
                            color = colors.onAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
        ui.statusMessage?.let {
            Text(text = it, color = Color(0xFF4ADE80), fontSize = 11.5.sp)
        }
        ui.errorMessage?.let {
            Text(text = it, color = Color(0xFFF87171), fontSize = 11.5.sp)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvCloudQrLoginDialog(
    viewModel: QuanglnViewModel,
    isLoggedIn: Boolean,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val ui by viewModel.cloudSyncUiState.collectAsStateWithLifecycle()
    var remainingSec by remember { mutableStateOf(300) }

    LaunchedEffect(Unit) {
        viewModel.startTvCloudQrPairing()
    }
    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) onClose()
    }
    LaunchedEffect(ui.tvPairingExpiresAtMs) {
        if (ui.tvPairingExpiresAtMs <= 0L) return@LaunchedEffect
        while (true) {
            val left = ((ui.tvPairingExpiresAtMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            remainingSec = left
            if (left <= 0) break
            delay(1000L)
        }
    }

    val qrBitmap: ImageBitmap? = remember(ui.tvPairingQrContent) {
        if (ui.tvPairingQrContent.isBlank()) null
        else runCatching { QrCodeHelper.generateQrBitmap(ui.tvPairingQrContent, 420) }.getOrNull()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDD020617)),
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, colors.accent.copy(alpha = 0.65f)),
            modifier = Modifier.width(540.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Đăng nhập Đám mây E2EE trên TV",
                    color = colors.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Mở QUANGLN TV trên điện thoại → Cài đặt → Đồng bộ Đám mây → Quét QR hoặc nhập mã 6 ký tự bên dưới",
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center
                )
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "Mã QR đăng nhập TV",
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(8.dp)
                    )
                } else {
                    Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                }
                if (ui.tvPairingCode.isNotBlank()) {
                    M3Surface(
                        color = colors.surface800,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.accent)
                    ) {
                        Text(
                            text = ui.tvPairingCode.chunked(3).joinToString(" - "),
                            color = colors.accent,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                        )
                    }
                }
                val mins = remainingSec / 60
                val secs = remainingSec % 60
                Text(
                    text = "Mã dùng 1 lần • Hết hạn sau ${"%d:%02d".format(mins, secs)}",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
                ui.errorMessage?.let {
                    Text(text = it, color = Color(0xFFF87171), fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.size(2.dp))
                TvSurface(
                    onClick = {
                        viewModel.cancelTvCloudQrPairing()
                        onClose()
                    },
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = colors.surface800,
                        focusedContainerColor = colors.accent
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, Color.White))
                    )
                ) {
                    Text(
                        text = "Đóng",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}
