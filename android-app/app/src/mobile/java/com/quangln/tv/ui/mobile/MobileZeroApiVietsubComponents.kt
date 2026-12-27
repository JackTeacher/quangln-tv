package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.vietsub.MobileLanAsrStatus
import com.quangln.tv.core.vietsub.OnDeviceAsrPackId
import com.quangln.tv.core.vietsub.OnDeviceTranslatePackId
import com.quangln.tv.core.vietsub.PreferredOnDeviceAsr
import com.quangln.tv.core.vietsub.VietsubDiagnosticsUiState
import com.quangln.tv.core.vietsub.VietsubModelManager
import com.quangln.tv.core.vietsub.VietsubModelsUiState
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun MobileOnDeviceAiModelCard(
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
                        text = if (installedCount > 0) {
                            "AI Offline: bật $enabledCount/$installedCount gói đã tải (0 Key)"
                        } else {
                            "Kho AI Offline trên thiết bị (0 API Key)"
                        },
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val ramText = if (modelsState.ramTotalMb > 0L) "RAM ${modelsState.ramTotalMb} MB" else "ARM/Android"
                    Text(
                        text = "$ramText • Đã cài ${"%.1f".format(modelsState.totalInstalledMb)} MB • Bật 1–2 gói để sub nhanh nhất",
                        color = colors.textSecondary,
                        fontSize = 10.5.sp
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                val vadOn = modelsState.vadEnabled
                ModelStatusPill(
                    label = when {
                        !modelsState.vadReady -> "Silero VAD (2MB)"
                        vadOn -> "Silero VAD: BẬT"
                        else -> "Silero VAD: TẮT (Energy)"
                    },
                    ready = vadOn,
                    modifier = Modifier.weight(1f),
                    onClick = if (modelsState.vadReady && onToggleLibraryEnabled != null) {
                        { onToggleLibraryEnabled(VietsubModelManager.VAD_PACK_ID, !vadOn) }
                    } else null
                )
                ModelStatusPill(
                    label = when {
                        !modelsState.senseVoiceReady -> "SenseVoice (228MB)"
                        modelsState.isPackEnabled(OnDeviceAsrPackId.SENSEVOICE_SMALL) -> "SenseVoice: BẬT"
                        else -> "SenseVoice: TẮT"
                    },
                    ready = modelsState.isPackEnabled(OnDeviceAsrPackId.SENSEVOICE_SMALL),
                    modifier = Modifier.weight(1f),
                    onClick = if (modelsState.senseVoiceReady && onToggleLibraryEnabled != null) {
                        {
                            val cur = modelsState.isPackEnabled(OnDeviceAsrPackId.SENSEVOICE_SMALL)
                            onToggleLibraryEnabled(OnDeviceAsrPackId.SENSEVOICE_SMALL.id, !cur)
                        }
                    } else null
                )
            }

            if (onSelectPreferredAsr != null) {
                MobilePreferredAsrRow(
                    selectedPreferredAsrId = selectedPreferredAsrId,
                    accent = accent,
                    onSelectPreferredAsr = onSelectPreferredAsr
                )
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
                            Text("Tải gói chuẩn", fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
                            Text("Xóa tất cả", color = colors.danger, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (onDownloadPack != null && onDeletePack != null) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "Thư viện 7 gói ONNX (tải riêng theo ngôn ngữ & RAM)",
                        color = colors.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OnDeviceAsrPackId.entries.forEach { pack ->
                        MobileAsrPackRow(
                            pack = pack,
                            installed = modelsState.isPackInstalled(pack),
                            enabled = modelsState.isPackEnabled(pack),
                            downloadingThis = modelsState.downloading && modelsState.downloadingPackId == pack.id,
                            anyDownloading = modelsState.downloading,
                            ramTotalMb = modelsState.ramTotalMb,
                            accent = accent,
                            onDownload = { onDownloadPack(pack) },
                            onDelete = { onDeletePack(pack) },
                            onToggleEnabled = onToggleLibraryEnabled?.let { cb -> { en -> cb(pack.id, en) } }
                        )
                    }
                }
            }

            if (onDownloadSpeakerPack != null || onDownloadTranslatePack != null) {
                MobileStage2AiPacksSection(
                    modelsState = modelsState,
                    accent = accent,
                    onDownloadSpeakerPack = onDownloadSpeakerPack,
                    onDeleteSpeakerPack = onDeleteSpeakerPack,
                    onDownloadTranslatePack = onDownloadTranslatePack,
                    onDeleteTranslatePack = onDeleteTranslatePack,
                    onToggleLibraryEnabled = onToggleLibraryEnabled
                )
            }

            if (diagnosticsState != null && onRunSelfTest != null) {
                MobileAiDiagnosticsStrip(
                    diag = diagnosticsState,
                    accent = accent,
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
private fun MobileStage2AiPacksSection(
    modelsState: VietsubModelsUiState,
    accent: Color,
    onDownloadSpeakerPack: (() -> Unit)?,
    onDeleteSpeakerPack: (() -> Unit)?,
    onDownloadTranslatePack: ((OnDeviceTranslatePackId) -> Unit)?,
    onDeleteTranslatePack: ((OnDeviceTranslatePackId) -> Unit)?,
    onToggleLibraryEnabled: ((packId: String, enabled: Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (onDownloadSpeakerPack != null && onDeleteSpeakerPack != null) {
            Text(
                text = "Phân vai đa nhân vật AI (CAM++ ONNX • tối đa 5 giọng/tập)",
                color = colors.textSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            MobileCompactPackActionRow(
                title = "CAM++ Speaker Diarization (ZH/EN)",
                subtitle = "27 MB • Tách giọng 2–5 nhân vật cùng giới khi lồng tiếng",
                installed = modelsState.speakerDiarizationReady,
                enabled = modelsState.speakerDiarizationEnabled,
                downloadingThis = modelsState.downloading && modelsState.downloadingPackId == VietsubModelManager.SPEAKER_PACK_ID,
                anyDownloading = modelsState.downloading,
                sizeLabel = "27MB",
                accent = accent,
                onDownload = onDownloadSpeakerPack,
                onDelete = onDeleteSpeakerPack,
                onToggleEnabled = onToggleLibraryEnabled?.let { cb -> { en -> cb(VietsubModelManager.SPEAKER_PACK_ID, en) } }
            )
        }
        if (onDownloadTranslatePack != null && onDeleteTranslatePack != null) {
            Text(
                text = "Dịch Neural Đa ngôn ngữ Offline (cài EN→VI + Đa ngữ = 100+ tiếng)",
                color = colors.textSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            OnDeviceTranslatePackId.entries.forEach { pack ->
                MobileCompactPackActionRow(
                    title = pack.displayName,
                    subtitle = pack.languagesSummary,
                    installed = modelsState.isTranslatePackInstalled(pack),
                    enabled = modelsState.isTranslatePackEnabled(pack),
                    downloadingThis = modelsState.downloading && modelsState.downloadingPackId == pack.id,
                    anyDownloading = modelsState.downloading,
                    sizeLabel = "${pack.sizeMb}MB",
                    accent = accent,
                    onDownload = { onDownloadTranslatePack(pack) },
                    onDelete = { onDeleteTranslatePack(pack) },
                    onToggleEnabled = onToggleLibraryEnabled?.let { cb -> { en -> cb(pack.id, en) } }
                )
            }
        }
    }
}

@Composable
private fun MobileCompactPackActionRow(
    title: String,
    subtitle: String,
    installed: Boolean,
    enabled: Boolean,
    downloadingThis: Boolean,
    anyDownloading: Boolean,
    sizeLabel: String,
    accent: Color,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: ((Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val active = installed && enabled
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            when {
                active -> Color(0xFF34D399).copy(alpha = 0.5f)
                else -> colors.borderSubtle
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                        else -> colors.textPrimary
                    },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            when {
                installed -> {
                    if (onToggleEnabled != null) {
                        Switch(
                            checked = enabled,
                            onCheckedChange = onToggleEnabled,
                            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = colors.onAccent)
                        )
                    }
                    Surface(
                        onClick = onDelete,
                        color = colors.danger.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text("Xóa", color = colors.danger, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
                downloadingThis -> Text("Đang tải...", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                else -> Surface(
                    onClick = { if (!anyDownloading) onDownload() },
                    color = accent.copy(alpha = if (anyDownloading) 0.08f else 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (anyDownloading) "Chờ..." else "⬇ $sizeLabel",
                        color = if (anyDownloading) colors.textSecondary else accent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileAiDiagnosticsStrip(
    diag: VietsubDiagnosticsUiState,
    accent: Color,
    onRunSelfTest: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val ramTxt = if (diag.totalRamMb > 0L) "${diag.availRamMb}/${diag.totalRamMb} MB" else "N/A"
            val asrTxt = if (diag.asrCalls > 0) "${diag.lastAsrLatencyMs}ms (TB ${diag.avgAsrLatencyMs}ms)" else "chưa chạy"
            Text(
                text = "Chẩn đoán: RAM trống $ramTxt • Nạp: ${diag.activeAsrPack}",
                color = colors.textPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "ASR: $asrTxt • Dịch: ${diag.activeTranslateTier} (${diag.lastTranslateLatencyMs}ms, cache ${diag.cacheHitRatePct}%)",
                color = colors.textSecondary,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (diag.selfTestSummary.isNotBlank()) {
                    Text(
                        text = diag.selfTestSummary,
                        color = if (diag.selfTestSummary.startsWith("✓")) Color(0xFF34D399) else colors.warning,
                        fontSize = 9.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Surface(
                    onClick = { if (!diag.selfTestRunning) onRunSelfTest() },
                    color = accent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = if (diag.selfTestRunning) "Đang test..." else "⚡ Test nhanh AI",
                        color = accent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MobilePreferredAsrRow(
    selectedPreferredAsrId: String,
    accent: Color,
    onSelectPreferredAsr: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val selected = PreferredOnDeviceAsr.fromId(selectedPreferredAsrId)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Bộ nhận dạng ưu tiên",
            color = colors.textSecondary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PreferredOnDeviceAsr.entries.forEach { pref ->
                val active = selected == pref
                Surface(
                    onClick = { onSelectPreferredAsr(pref.id) },
                    color = if (active) accent.copy(alpha = 0.22f) else colors.surface900,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle)
                ) {
                    Text(
                        text = pref.label,
                        color = if (active) accent else colors.textPrimary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileAsrPackRow(
    pack: OnDeviceAsrPackId,
    installed: Boolean,
    enabled: Boolean,
    downloadingThis: Boolean,
    anyDownloading: Boolean,
    ramTotalMb: Long,
    accent: Color,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: ((Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val active = installed && enabled
    val ramWarn = ramTotalMb in 1L until pack.minRamMb.toLong()
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(
            1.dp,
            when {
                active -> Color(0xFF34D399).copy(alpha = 0.45f)
                downloadingThis -> accent.copy(alpha = 0.7f)
                else -> colors.borderSubtle
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = if (installed && !enabled) "${pack.displayName} (Đã tắt)" else pack.displayName,
                    color = when {
                        active -> Color(0xFF34D399)
                        installed -> colors.textSecondary
                        else -> colors.textPrimary
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${pack.languagesSummary} • ${pack.sizeMb} MB",
                    color = colors.textSecondary,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (ramWarn) {
                    Text(
                        text = "Khuyên dùng RAM ≥ ${pack.minRamMb / 1000}GB",
                        color = colors.warning,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            when {
                installed -> {
                    if (onToggleEnabled != null) {
                        Switch(
                            checked = enabled,
                            onCheckedChange = onToggleEnabled,
                            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = colors.onAccent)
                        )
                    }
                    Surface(
                        onClick = onDelete,
                        color = colors.danger.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Xóa",
                            color = colors.danger,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
                downloadingThis -> {
                    Text(
                        text = "Đang tải...",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                else -> {
                    Surface(
                        onClick = { if (!anyDownloading) onDownload() },
                        color = if (anyDownloading) colors.surface800 else accent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, if (anyDownloading) colors.borderSubtle else accent.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "⬇ Tải",
                            color = if (anyDownloading) colors.textSecondary else accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelStatusPill(
    label: String,
    ready: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val shape = RoundedCornerShape(8.dp)
    val bg = if (ready) Color(0xFF064E3B).copy(alpha = 0.45f) else colors.surface900
    val border = BorderStroke(1.dp, if (ready) Color(0xFF34D399).copy(alpha = 0.5f) else colors.borderSubtle)
    val textContent: @Composable () -> Unit = {
        Text(
            text = if (ready) "✓ $label" else "• $label",
            color = if (ready) Color(0xFF34D399) else colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
    if (onClick != null) {
        Surface(onClick = onClick, color = bg, shape = shape, border = border, modifier = modifier, content = textContent)
    } else {
        Surface(color = bg, shape = shape, border = border, modifier = modifier, content = textContent)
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
