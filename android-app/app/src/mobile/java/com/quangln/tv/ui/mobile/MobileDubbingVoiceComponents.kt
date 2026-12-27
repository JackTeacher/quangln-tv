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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.vietsub.DubbingVoiceCatalog
import com.quangln.tv.core.vietsub.DubbingVoiceCategory
import com.quangln.tv.core.vietsub.DubbingVoicePack
import com.quangln.tv.core.vietsub.DubbingVoicesUiState
import com.quangln.tv.core.vod.VodDubbingConfig
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun MobileOnDeviceDubbingVoiceSection(
    cfg: VodDubbingConfig,
    voicesState: DubbingVoicesUiState,
    accent: Color,
    onToggleAutoDirector: (Boolean) -> Unit,
    onSelectFemaleVoice: (String) -> Unit,
    onSelectMaleVoice: (String) -> Unit,
    onDownloadPack: (String) -> Unit,
    onCancelDownload: () -> Unit,
    onDeletePack: (String) -> Unit,
    onToggleVoicePackEnabled: ((packId: String, enabled: Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    var selectedCategory by remember { mutableStateOf(DubbingVoiceCategory.MULTI) }

    val installedSpeakers = remember(voicesState.enabledPackIds) {
        DubbingVoiceCatalog.allSpeakers().filter { it.packId in voicesState.enabledPackIds }
    }
    val visiblePacks = remember(selectedCategory) {
        DubbingVoiceCatalog.packs.filter { it.category == selectedCategory }
    }

    Surface(
        color = colors.surface800,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(
                    text = "KHO GIỌNG ONNX OFFLINE (0 API KEY)",
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                if (voicesState.totalInstalledMb > 0f) {
                    Text(
                        text = "${"%.0f".format(voicesState.totalInstalledMb)} MB",
                        color = colors.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (voicesState.isLowRamDevice) {
                Text(
                    text = "Mẹo RAM thấp: nên ưu tiên Gói 5 giọng (1 tệp = 5 nhân vật) để tiết kiệm bộ nhớ.",
                    color = Color(0xFFFDE68A),
                    fontSize = 10.5.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Tự phối giọng & cảm xúc theo phim",
                        color = colors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tự đổi tensor VITS theo cảm xúc & chọn giọng hợp cổ trang/hài/hành động",
                        color = colors.textSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = cfg.autoDirectorEnabled,
                    onCheckedChange = onToggleAutoDirector,
                    colors = SwitchDefaults.colors(checkedTrackColor = accent)
                )
            }

            if (installedSpeakers.isNotEmpty()) {
                val femaleSpeakers = installedSpeakers.filter { !it.isMale }
                val maleSpeakers = installedSpeakers.filter { it.isMale }

                if (femaleSpeakers.isNotEmpty()) {
                    Text("Giọng Nữ / Chính", color = colors.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VoiceMiniChip("Tự động", cfg.onnxVoiceId == "auto", accent) { onSelectFemaleVoice("auto") }
                        femaleSpeakers.forEach { sp ->
                            VoiceMiniChip(sp.name, cfg.onnxVoiceId == sp.voiceId, accent) { onSelectFemaleVoice(sp.voiceId) }
                        }
                    }
                }
                if (maleSpeakers.isNotEmpty()) {
                    Text("Giọng Nam (đối thoại / thuyết minh)", color = colors.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VoiceMiniChip("Tự động", cfg.onnxMaleVoiceId == "auto", accent) { onSelectMaleVoice("auto") }
                        maleSpeakers.forEach { sp ->
                            VoiceMiniChip(sp.name, cfg.onnxMaleVoiceId == sp.voiceId, accent) { onSelectMaleVoice(sp.voiceId) }
                        }
                    }
                }
            }

            if (voicesState.downloadingPackId != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = voicesState.downloadLabel,
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { voicesState.progress.coerceIn(0f, 1f) },
                            color = accent,
                            trackColor = colors.surface900,
                            modifier = Modifier.weight(1f).height(5.dp)
                        )
                        IconButton(onClick = onCancelDownload, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hủy tải", tint = colors.danger, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            voicesState.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                Text("⚠ $err", color = Color(0xFFFCA5A5), fontSize = 10.5.sp)
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DubbingVoiceCategory.entries.forEach { cat ->
                    VoiceMiniChip(cat.label, selectedCategory == cat, accent) { selectedCategory = cat }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                visiblePacks.forEach { pack ->
                    VoicePackRow(
                        pack = pack,
                        installed = pack.packId in voicesState.installedPackIds,
                        enabled = voicesState.isPackEnabled(pack.packId),
                        downloading = voicesState.downloadingPackId == pack.packId,
                        busyOther = voicesState.downloadingPackId != null && voicesState.downloadingPackId != pack.packId,
                        accent = accent,
                        onDownload = { onDownloadPack(pack.packId) },
                        onDelete = { onDeletePack(pack.packId) },
                        onToggleEnabled = onToggleVoicePackEnabled?.let { cb -> { en -> cb(pack.packId, en) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun VoicePackRow(
    pack: DubbingVoicePack,
    installed: Boolean,
    enabled: Boolean,
    downloading: Boolean,
    busyOther: Boolean,
    accent: Color,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: ((Boolean) -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val active = installed && enabled
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (active) Color(0xFF22C55E).copy(alpha = 0.55f) else colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (installed && !enabled) "${pack.displayName} (Đã tắt)" else pack.displayName,
                    color = if (installed && !enabled) colors.textSecondary else colors.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${pack.sizeMb} MB • ${pack.description}",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (installed) {
                if (onToggleEnabled != null) {
                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = colors.onAccent)
                    )
                }
                OutlinedButton(
                    onClick = onDelete,
                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.danger, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Xóa", color = colors.danger, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onDownload,
                    enabled = !downloading && !busyOther,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = if (downloading) Icons.Rounded.Check else Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (downloading) "..." else "Tải", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VoiceMiniChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) accent else colors.surface900,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle)
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.textPrimary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            maxLines = 1
        )
    }
}
