package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.vietsub.VietsubModelsUiState
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun TvOnDeviceAiModelPanel(
    modelsState: VietsubModelsUiState,
    accent: Color,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    M3Surface(
        color = colors.background950,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (modelsState.fullOfflineAsrReady) Color(0xFF34D399).copy(alpha = 0.6f) else accent.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (modelsState.fullOfflineAsrReady) {
                    "✓ AI Offline sẵn sàng (Silero VAD + SenseVoice Int8 • 0 Key)"
                } else {
                    "Gói AI Offline: Silero VAD (2MB) + SenseVoice Int8 (228MB)"
                },
                color = if (modelsState.fullOfflineAsrReady) Color(0xFF34D399) else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            if (modelsState.isLowRamDevice) {
                Text(
                    text = "Gợi ý: TV RAM ${modelsState.ramTotalMb} MB — nên bật \"Trạm AI Wi-Fi\" trên điện thoại cùng mạng để dịch siêu nhanh không nặng TV.",
                    color = colors.warning,
                    fontSize = 10.5.sp
                )
            }
            if (modelsState.downloading) {
                Text(modelsState.activeDownloadLabel, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(
                    progress = { modelsState.progress.coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = colors.surface800,
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                )
                TvFocusButton(
                    label = "Hủy tải gói AI",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCancel
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!modelsState.fullOfflineAsrReady) {
                        TvFocusButton(
                            label = "⬇ Tải gói AI Offline",
                            selected = true,
                            modifier = Modifier.weight(1f),
                            onClick = onDownload
                        )
                    }
                    if (modelsState.totalInstalledMb > 0.5f) {
                        TvFocusButton(
                            label = "Xóa (${"%.0f".format(modelsState.totalInstalledMb)}MB)",
                            modifier = Modifier.weight(1f),
                            onClick = onDelete
                        )
                    }
                }
            }
            if (!modelsState.lastError.isNullOrBlank()) {
                Text(modelsState.lastError, color = colors.warning, fontSize = 10.5.sp)
            }
        }
    }
}
