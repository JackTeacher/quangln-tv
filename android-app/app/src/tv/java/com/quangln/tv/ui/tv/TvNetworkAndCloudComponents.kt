package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import com.quangln.tv.R
import com.quangln.tv.core.data.UserSettings
import com.quangln.tv.core.network.CloudIdentifierUtils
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
    settings: UserSettings,
    onOpenQrLogin: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val config = settings.cloudSyncConfig
    val ui by viewModel.cloudSyncUiState.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (config.isLoggedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                contentDescription = null,
                tint = if (config.isLoggedIn) Color(0xFF22C55E) else colors.accent,
                modifier = Modifier.size(18.dp)
            )
            if (config.isLoggedIn) {
                val badge = CloudIdentifierUtils.providerBadgeLabel(config.authProvider, config.email)
                val displayId = CloudIdentifierUtils.formatDisplayIdentifier(config.email)
                Text(
                    text = "[$badge] $displayId • ${settings.profiles.size} hồ sơ",
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = "Đồng bộ Đám mây & Đăng nhập QR (Google / SĐT / Email)",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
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

        // TV device profile lock row (useful for kids bedroom TVs)
        Text(
            text = "Khóa TV này vào 1 hồ sơ gia đình:",
            color = colors.textSecondary,
            fontSize = 11.5.sp
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TvProfileLockChip(
                label = "Không khóa",
                selected = settings.lockedProfileId.isBlank(),
                onClick = { viewModel.setDeviceLockedProfile("") }
            )
            settings.profiles.forEach { profile ->
                TvProfileLockChip(
                    label = profile.name,
                    selected = settings.lockedProfileId == profile.id,
                    onClick = { viewModel.setDeviceLockedProfile(profile.id) }
                )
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
private fun TvProfileLockChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    TvSurface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(999.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) colors.accent else colors.surface800,
            focusedContainerColor = if (selected) colors.accent else colors.accent.copy(alpha = 0.25f)
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(2.dp, Color.White))
        )
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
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
            modifier = Modifier.width(680.dp)
        ) {
            Row(
                modifier = Modifier.padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left column: QR + 6-char code
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.width(230.dp)
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "Mã QR đăng nhập TV",
                            modifier = Modifier
                                .size(200.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(8.dp)
                        )
                    } else {
                        Box(modifier = Modifier.size(200.dp), contentAlignment = Alignment.Center) {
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
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                            )
                        }
                    }
                    val mins = remainingSec / 60
                    val secs = remainingSec % 60
                    Text(
                        text = "Hết hạn sau ${"%d:%02d".format(mins, secs)}",
                        color = Color(0xFFFCD34D),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Right column: Provider badges + 3 steps + actions
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Đăng nhập Đám mây trên TV",
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Google", "SĐT (+84)", "Email E2EE").forEach { tag ->
                            M3Surface(
                                color = colors.surface800,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (tag == "Google") {
                                        Image(
                                            painter = painterResource(R.drawable.ic_google_g),
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = tag,
                                        color = colors.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    TvQrStepRow("1", "Mở QUANGLN TV trên điện thoại đã đăng nhập Google, SĐT hoặc Email.")
                    TvQrStepRow("2", "Vào Cài đặt → Đồng bộ Đám mây → Quét QR (hoặc nhập mã 6 ký tự).")
                    TvQrStepRow("3", "TV tự nhận khóa ECDH P-256 an toàn và đồng bộ toàn bộ hồ sơ gia đình.")

                    ui.errorMessage?.let {
                        Text(text = it, color = Color(0xFFF87171), fontSize = 12.sp, textAlign = TextAlign.Start)
                    }
                    Spacer(Modifier.size(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvSurface(
                            onClick = { viewModel.startTvCloudQrPairing() },
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = colors.accent,
                                focusedContainerColor = colors.accent
                            ),
                            border = ClickableSurfaceDefaults.border(
                                focusedBorder = Border(BorderStroke(2.dp, Color.White))
                            )
                        ) {
                            Text(
                                text = "Tạo mã mới",
                                color = colors.onAccent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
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
                                text = "Đóng (Back)",
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvQrStepRow(step: String, text: String) {
    val colors = LocalQuanglnColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.accent),
            contentAlignment = Alignment.Center
        ) {
            Text(step, color = colors.onAccent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(text, color = colors.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}
