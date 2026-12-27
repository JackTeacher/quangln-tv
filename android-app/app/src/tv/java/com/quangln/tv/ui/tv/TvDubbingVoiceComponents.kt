package com.quangln.tv.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.vietsub.DubbingVoiceCatalog
import com.quangln.tv.core.vietsub.DubbingVoicesUiState
import com.quangln.tv.core.vod.VodDubbingConfig
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun TvOnDeviceDubbingVoicePanel(
    cfg: VodDubbingConfig,
    voicesState: DubbingVoicesUiState,
    accent: Color,
    onToggleAutoDirector: () -> Unit,
    onCycleFemaleVoice: (String) -> Unit,
    onCycleMaleVoice: (String) -> Unit,
    onDownloadPack: (String) -> Unit,
    onCancelDownload: () -> Unit,
    onDeletePack: (String) -> Unit,
    onToggleVoicePackEnabled: ((packId: String, enabled: Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val installedSpeakers = remember(voicesState.enabledPackIds) {
        DubbingVoiceCatalog.allSpeakers().filter { it.packId in voicesState.enabledPackIds }
    }
    val femaleOptions = remember(installedSpeakers) { listOf("auto" to "Tự động") + installedSpeakers.filter { !it.isMale }.map { it.voiceId to it.name } }
    val maleOptions = remember(installedSpeakers) { listOf("auto" to "Tự động") + installedSpeakers.filter { it.isMale }.map { it.voiceId to it.name } }
    val recommended = remember { DubbingVoiceCatalog.recommendedPacks() }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (voicesState.hasAnyVoiceInstalled) {
                "✓ Đã cài ${voicesState.installedPackIds.size} gói giọng (${"%.0f".format(voicesState.totalInstalledMb)} MB)"
            } else {
                "Chưa tải gói giọng ONNX (mặc định nên tải Gói 5 giọng 73.5 MB)"
            },
            color = if (voicesState.hasAnyVoiceInstalled) Color(0xFF4ADE80) else Color(0xFFFDE68A),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold
        )

        TvFocusButton(
            label = if (cfg.autoDirectorEnabled) "✓ Tự phối giọng & cảm xúc: BẬT" else "Tự phối giọng & cảm xúc: TẮT",
            selected = cfg.autoDirectorEnabled,
            modifier = Modifier.fillMaxWidth(),
            onClick = onToggleAutoDirector
        )

        if (installedSpeakers.isNotEmpty()) {
            val curFLabel = femaleOptions.firstOrNull { it.first == cfg.onnxVoiceId }?.second ?: "Tự động"
            val curMLabel = maleOptions.firstOrNull { it.first == cfg.onnxMaleVoiceId }?.second ?: "Tự động"
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TvFocusButton(
                    label = "Nữ: $curFLabel",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val idx = femaleOptions.indexOfFirst { it.first == cfg.onnxVoiceId }.coerceAtLeast(0)
                        onCycleFemaleVoice(femaleOptions[(idx + 1) % femaleOptions.size].first)
                    }
                )
                TvFocusButton(
                    label = "Nam: $curMLabel",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val idx = maleOptions.indexOfFirst { it.first == cfg.onnxMaleVoiceId }.coerceAtLeast(0)
                        onCycleMaleVoice(maleOptions[(idx + 1) % maleOptions.size].first)
                    }
                )
            }
        }

        if (voicesState.downloadingPackId != null) {
            Text(
                text = voicesState.downloadLabel,
                color = accent,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LinearProgressIndicator(
                progress = { voicesState.progress.coerceIn(0f, 1f) },
                color = accent,
                trackColor = colors.surface800,
                modifier = Modifier.fillMaxWidth().height(5.dp)
            )
            TvFocusButton(
                label = "Hủy tải gói giọng",
                modifier = Modifier.fillMaxWidth(),
                onClick = onCancelDownload
            )
        }

        voicesState.lastError?.takeIf { it.isNotBlank() }?.let { err ->
            Text("⚠ $err", color = Color(0xFFFCA5A5), fontSize = 11.sp)
        }

        recommended.forEach { pack ->
            val installed = pack.packId in voicesState.installedPackIds
            val enabled = voicesState.isPackEnabled(pack.packId)
            if (installed) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    TvFocusButton(
                        label = if (enabled) "✓ ${pack.displayName}: BẬT" else "○ ${pack.displayName}: TẮT",
                        selected = enabled,
                        modifier = Modifier.weight(1f),
                        onClick = { onToggleVoicePackEnabled?.invoke(pack.packId, !enabled) }
                    )
                    TvFocusButton(
                        label = "Xóa",
                        onClick = { onDeletePack(pack.packId) }
                    )
                }
            } else {
                TvFocusButton(
                    label = "⬇ ${pack.displayName} (${pack.sizeMb} MB)",
                    selected = false,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onDownloadPack(pack.packId) }
                )
            }
        }
    }
}
