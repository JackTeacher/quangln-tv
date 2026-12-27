package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.vietsub.OnDeviceAsrPackId
import com.quangln.tv.core.vietsub.OnDeviceTranslatePackId
import com.quangln.tv.core.vietsub.PreferredOnDeviceAsr
import com.quangln.tv.core.vietsub.VietsubDiagnosticsUiState
import com.quangln.tv.core.vietsub.VietsubModelManager
import com.quangln.tv.core.vietsub.VietsubModelsUiState
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun TvOnDeviceAiModelPanel(
    modelsState: VietsubModelsUiState,
    accent: Color,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    selectedPreferredAsrId: String = "auto",
    onSelectPreferredAsr: ((String) -> Unit)? = null,
    onDownloadPack: ((OnDeviceAsrPackId) -> Unit)? = null,
    onDeletePack: ((OnDeviceAsrPackId) -> Unit)? = null,
    diagnosticsState: VietsubDiagnosticsUiState? = null,
    onRunSelfTest: (() -> Unit)? = null,
    onDownloadSpeakerPack: (() -> Unit)? = null,
    onDeleteSpeakerPack: (() -> Unit)? = null,
    onDownloadTranslatePack: ((OnDeviceTranslatePackId) -> Unit)? = null,
    onDeleteTranslatePack: ((OnDeviceTranslatePackId) -> Unit)? = null,
    onToggleLibraryEnabled: ((packId: String, enabled: Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val enabledCount = modelsState.enabledInstalledPackIds.size
    val installedCount = modelsState.installedPackIds.size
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
                text = if (installedCount > 0) {
                    "AI Offline: bật $enabledCount/$installedCount gói đã tải (0 Key)"
                } else {
                    "Kho AI Offline: Silero VAD + 7 gói ONNX tùy chọn"
                },
                color = if (modelsState.fullOfflineAsrReady) Color(0xFF34D399) else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            if (modelsState.vadReady && onToggleLibraryEnabled != null) {
                val vadOn = modelsState.vadEnabled
                TvFocusButton(
                    label = if (vadOn) "✓ Silero VAD (2MB): BẬT" else "Silero VAD (2MB): TẮT (Energy)",
                    selected = vadOn,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onToggleLibraryEnabled(VietsubModelManager.VAD_PACK_ID, !vadOn) }
                )
            }
            if (modelsState.isLowRamDevice) {
                Text(
                    text = "Gợi ý: TV RAM ${modelsState.ramTotalMb} MB — nên dùng Zipformer EN (69MB) hoặc bật \"Trạm AI Wi-Fi\" trên điện thoại.",
                    color = colors.warning,
                    fontSize = 10.5.sp
                )
            }
            if (onSelectPreferredAsr != null) {
                TvPreferredAsrRow(
                    selectedPreferredAsrId = selectedPreferredAsrId,
                    onSelectPreferredAsr = onSelectPreferredAsr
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
                            label = "⬇ Tải gói chuẩn (230MB)",
                            selected = true,
                            modifier = Modifier.weight(1f),
                            onClick = onDownload
                        )
                    }
                    if (modelsState.totalInstalledMb > 0.5f) {
                        TvFocusButton(
                            label = "Xóa tất cả (${"%.0f".format(modelsState.totalInstalledMb)}MB)",
                            modifier = Modifier.weight(1f),
                            onClick = onDelete
                        )
                    }
                }
            }
            if (onDownloadPack != null && onDeletePack != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OnDeviceAsrPackId.entries.forEach { pack ->
                        TvAsrPackRow(
                            pack = pack,
                            installed = modelsState.isPackInstalled(pack),
                            enabled = modelsState.isPackEnabled(pack),
                            downloadingThis = modelsState.downloading && modelsState.downloadingPackId == pack.id,
                            anyDownloading = modelsState.downloading,
                            ramTotalMb = modelsState.ramTotalMb,
                            onDownload = { onDownloadPack(pack) },
                            onDelete = { onDeletePack(pack) },
                            onToggleEnabled = onToggleLibraryEnabled?.let { cb -> { en -> cb(pack.id, en) } }
                        )
                    }
                }
            }
            if (onDownloadSpeakerPack != null || onDownloadTranslatePack != null) {
                TvStage2AiPacksSection(
                    modelsState = modelsState,
                    onDownloadSpeakerPack = onDownloadSpeakerPack,
                    onDeleteSpeakerPack = onDeleteSpeakerPack,
                    onDownloadTranslatePack = onDownloadTranslatePack,
                    onDeleteTranslatePack = onDeleteTranslatePack,
                    onToggleLibraryEnabled = onToggleLibraryEnabled
                )
            }
            if (diagnosticsState != null && onRunSelfTest != null) {
                TvAiDiagnosticsStrip(
                    diag = diagnosticsState,
                    onRunSelfTest = onRunSelfTest
                )
            }
            if (!modelsState.lastError.isNullOrBlank()) {
                Text(modelsState.lastError, color = colors.warning, fontSize = 10.5.sp)
            }
        }
    }
}

@Composable
private fun TvStage2AiPacksSection(
    modelsState: VietsubModelsUiState,
    onDownloadSpeakerPack: (() -> Unit)?,
    onDeleteSpeakerPack: (() -> Unit)?,
    onDownloadTranslatePack: ((OnDeviceTranslatePackId) -> Unit)?,
    onDeleteTranslatePack: ((OnDeviceTranslatePackId) -> Unit)?,
    onToggleLibraryEnabled: ((packId: String, enabled: Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (onDownloadSpeakerPack != null && onDeleteSpeakerPack != null) {
            TvCompactPackActionRow(
                title = "CAM++ Phân vai đa nhân vật",
                subtitle = "27MB • Tách tối đa 5 giọng/tập",
                installed = modelsState.speakerDiarizationReady,
                enabled = modelsState.speakerDiarizationEnabled,
                downloadingThis = modelsState.downloading && modelsState.downloadingPackId == VietsubModelManager.SPEAKER_PACK_ID,
                anyDownloading = modelsState.downloading,
                sizeLabel = "27MB",
                onDownload = onDownloadSpeakerPack,
                onDelete = onDeleteSpeakerPack,
                onToggleEnabled = onToggleLibraryEnabled?.let { cb -> { en -> cb(VietsubModelManager.SPEAKER_PACK_ID, en) } }
            )
        }
        if (onDownloadTranslatePack != null && onDeleteTranslatePack != null) {
            Text(
                text = "Dịch Neural Đa ngôn ngữ Offline (cài EN→VI + Đa ngữ = 100+ tiếng)",
                color = colors.textSecondary,
                fontSize = 10.sp
            )
            OnDeviceTranslatePackId.entries.forEach { pack ->
                TvCompactPackActionRow(
                    title = pack.displayName,
                    subtitle = "${pack.languagesSummary} • ${pack.sizeMb}MB",
                    installed = modelsState.isTranslatePackInstalled(pack),
                    enabled = modelsState.isTranslatePackEnabled(pack),
                    downloadingThis = modelsState.downloading && modelsState.downloadingPackId == pack.id,
                    anyDownloading = modelsState.downloading,
                    sizeLabel = "${pack.sizeMb}MB",
                    onDownload = { onDownloadTranslatePack(pack) },
                    onDelete = { onDeleteTranslatePack(pack) },
                    onToggleEnabled = onToggleLibraryEnabled?.let { cb -> { en -> cb(pack.id, en) } }
                )
            }
        }
    }
}

@Composable
private fun TvCompactPackActionRow(
    title: String,
    subtitle: String,
    installed: Boolean,
    enabled: Boolean,
    downloadingThis: Boolean,
    anyDownloading: Boolean,
    sizeLabel: String,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: ((Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val active = installed && enabled
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when {
                    active -> "✓ $title"
                    installed -> "○ $title (Đã tắt)"
                    else -> title
                },
                color = when {
                    active -> Color(0xFF34D399)
                    installed -> colors.textSecondary
                    else -> Color.White
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        when {
            installed -> {
                if (onToggleEnabled != null) {
                    TvFocusButton(
                        label = if (enabled) "BẬT" else "TẮT",
                        selected = enabled,
                        onClick = { onToggleEnabled(!enabled) }
                    )
                }
                TvFocusButton(label = "Xóa", onClick = onDelete)
            }
            downloadingThis -> TvFocusButton(label = "Đang tải...", onClick = {})
            else -> TvFocusButton(
                label = if (anyDownloading) "Chờ..." else "⬇ $sizeLabel",
                onClick = { if (!anyDownloading) onDownload() }
            )
        }
    }
}

@Composable
private fun TvAiDiagnosticsStrip(
    diag: VietsubDiagnosticsUiState,
    onRunSelfTest: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val ramTxt = if (diag.totalRamMb > 0L) "${diag.availRamMb}/${diag.totalRamMb}MB" else "N/A"
        Text(
            text = "Chẩn đoán: RAM trống $ramTxt • Nạp: ${diag.activeAsrPack} • Dịch: ${diag.activeTranslateTier} (${diag.cacheHitRatePct}% cache)",
            color = colors.textSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (diag.selfTestSummary.isNotBlank()) {
            Text(
                text = diag.selfTestSummary,
                color = if (diag.selfTestSummary.startsWith("✓")) Color(0xFF34D399) else colors.warning,
                fontSize = 10.sp
            )
        }
        TvFocusButton(
            label = if (diag.selfTestRunning) "Đang kiểm tra AI..." else "⚡ Kiểm tra nhanh AI",
            onClick = { if (!diag.selfTestRunning) onRunSelfTest() }
        )
    }
}

@Composable
private fun TvPreferredAsrRow(
    selectedPreferredAsrId: String,
    onSelectPreferredAsr: (String) -> Unit
) {
    val selected = PreferredOnDeviceAsr.fromId(selectedPreferredAsrId)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(PreferredOnDeviceAsr.entries.toList(), key = { it.id }) { pref ->
            TvFocusButton(
                label = pref.label,
                selected = selected == pref,
                onClick = { onSelectPreferredAsr(pref.id) }
            )
        }
    }
}

@Composable
private fun TvAsrPackRow(
    pack: OnDeviceAsrPackId,
    installed: Boolean,
    enabled: Boolean,
    downloadingThis: Boolean,
    anyDownloading: Boolean,
    ramTotalMb: Long,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: ((Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val active = installed && enabled
    val ramWarn = ramTotalMb in 1L until pack.minRamMb.toLong()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when {
                    active -> "✓ ${pack.displayName}"
                    installed -> "○ ${pack.displayName} (Đã tắt)"
                    else -> pack.displayName
                },
                color = when {
                    active -> Color(0xFF34D399)
                    installed -> colors.textSecondary
                    else -> Color.White
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${pack.languagesSummary} • ${pack.sizeMb}MB" + if (ramWarn) " (RAM ≥ ${pack.minRamMb / 1000}GB)" else "",
                color = if (ramWarn) colors.warning else colors.textSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        when {
            installed -> {
                if (onToggleEnabled != null) {
                    TvFocusButton(
                        label = if (enabled) "BẬT" else "TẮT",
                        selected = enabled,
                        onClick = { onToggleEnabled(!enabled) }
                    )
                }
                TvFocusButton(label = "Xóa", onClick = onDelete)
            }
            downloadingThis -> TvFocusButton(label = "Đang tải...", onClick = {})
            else -> TvFocusButton(
                label = if (anyDownloading) "Chờ..." else "⬇ ${pack.sizeMb}MB",
                selected = !anyDownloading && pack == OnDeviceAsrPackId.ZIPFORMER_STREAM_EN && ramWarn,
                onClick = { if (!anyDownloading) onDownload() }
            )
        }
    }
}
