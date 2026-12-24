package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.vietsub.MobileLanAsrStatus
import com.quangln.tv.core.vietsub.VietsubModelsUiState
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun MobileOnDeviceAiModelCard(
    modelsState: VietsubModelsUiState,
    accent: Color,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface800,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (modelsState.fullOfflineAsrReady) Color(0xFF34D399).copy(alpha = 0.6f) else accent.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (modelsState.fullOfflineAsrReady) Icons.Rounded.CheckCircle else Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = if (modelsState.fullOfflineAsrReady) Color(0xFF34D399) else accent,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (modelsState.fullOfflineAsrReady) {
                            "Đã sẵn sàng chạy AI Offline (0 API Key)"
                        } else {
                            "Gói AI Offline trên thiết bị (~230 MB)"
                        },
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val ramText = if (modelsState.ramTotalMb > 0L) "RAM ${modelsState.ramTotalMb} MB" else "ARM/Android"
                    Text(
                        text = "$ramText • Đã cài ${"%.1f".format(modelsState.totalInstalledMb)} MB",
                        color = colors.textSecondary,
                        fontSize = 10.5.sp
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                ModelStatusPill("Silero VAD (2MB)", modelsState.vadReady, Modifier.weight(1f))
                ModelStatusPill("SenseVoice Int8 (228MB)", modelsState.senseVoiceReady, Modifier.weight(1f))
            }

            if (modelsState.downloading) {
                Text(
                    text = modelsState.activeDownloadLabel,
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LinearProgressIndicator(
                    progress = { modelsState.progress.coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = colors.surface900,
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                )
                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Hủy tải", color = colors.warning, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!modelsState.fullOfflineAsrReady) {
                        Button(
                            onClick = onDownload,
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tải gói AI (1 lần)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    if (modelsState.totalInstalledMb > 0.5f) {
                        OutlinedButton(
                            onClick = onDelete,
                            border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(9.dp),
                            modifier = if (modelsState.fullOfflineAsrReady) Modifier.fillMaxWidth() else Modifier
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.danger, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Xóa model", color = colors.danger, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (!modelsState.lastError.isNullOrBlank()) {
                Text(modelsState.lastError, color = colors.warning, fontSize = 10.5.sp)
            }
        }
    }
}

@Composable
private fun ModelStatusPill(label: String, ready: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = if (ready) Color(0xFF064E3B).copy(alpha = 0.45f) else colors.surface900,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (ready) Color(0xFF34D399).copy(alpha = 0.5f) else colors.borderSubtle),
        modifier = modifier
    ) {
        Text(
            text = if (ready) "✓ $label" else "• $label",
            color = if (ready) Color(0xFF34D399) else colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun MobileLanAsrBridgeCard(
    lanStatus: MobileLanAsrStatus,
    modelsReady: Boolean,
    lastTvUrl: String,
    accent: Color,
    onToggleServer: () -> Unit,
    onPushToTv: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface800,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (lanStatus.running) accent.copy(alpha = 0.65f) else colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Router, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Biến Điện thoại thành Trạm AI cho TV",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (lanStatus.running) {
                            "${lanStatus.url} • Đã xử lý ${lanStatus.requestsHandled} lượt"
                        } else {
                            "TV Box yếu gửi âm thanh qua Wi-Fi cho điện thoại dịch (0 API Key)"
                        },
                        color = if (lanStatus.running) Color(0xFF34D399) else colors.textSecondary,
                        fontSize = 10.5.sp
                    )
                }
                Switch(
                    checked = lanStatus.running,
                    onCheckedChange = { onToggleServer() },
                    colors = SwitchDefaults.colors(checkedTrackColor = accent)
                )
            }
            if (!modelsReady && lanStatus.running) {
                Text(
                    text = "⚠ Hãy tải gói AI Offline (~230 MB) trên điện thoại để TV gọi được.",
                    color = colors.warning,
                    fontSize = 10.5.sp
                )
            }
            if (!lanStatus.lastError.isNullOrBlank()) {
                Text(lanStatus.lastError, color = colors.warning, fontSize = 10.5.sp)
            }
            if (lanStatus.running && lastTvUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = onPushToTv,
                    border = BorderStroke(1.dp, accent),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nối Android TV với Trạm AI này", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
