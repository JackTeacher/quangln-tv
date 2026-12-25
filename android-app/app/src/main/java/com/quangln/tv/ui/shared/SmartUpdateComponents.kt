package com.quangln.tv.ui.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quangln.tv.core.network.AppUpdateChecker
import com.quangln.tv.core.network.OtaDownloadState
import com.quangln.tv.core.network.UpdateCheckResult
import com.quangln.tv.core.network.UpdateVersionEntry
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun SmartUpdateJourneyHeader(
    update: UpdateCheckResult,
    fallbackCurrentVersion: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val curLabel = update.currentVersionName.ifBlank {
        fallbackCurrentVersion.removePrefix("v").removeSuffix("-mobile").removeSuffix("-tv")
    }
    val sizeLabel = AppUpdateChecker.formatSizeMb(update.estimatedApkBytes)
    val metaParts = buildList {
        if (update.versionsBehind > 0) add("+${update.versionsBehind} phiên bản")
        if (update.releasedAt.isNotBlank()) add(update.releasedAt)
        if (sizeLabel.isNotEmpty()) add("~$sizeLabel")
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = colors.surface800,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Text(
                    text = "v$curLabel",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Surface(
                color = accent.copy(alpha = 0.20f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
            ) {
                Text(
                    text = "v${update.latestVersionName}",
                    color = accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" • "),
                    color = colors.textSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (update.summaryTags.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                update.summaryTags.forEach { tag ->
                    Surface(
                        color = accent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = tag,
                            color = colors.textPrimary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SmartUpdateProgressBlock(
    otaDownload: OtaDownloadState,
    estimatedBytes: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    if (!otaDownload.isDownloading && otaDownload.error == null) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (otaDownload.isDownloading) {
            LinearProgressIndicator(
                progress = { (otaDownload.progressPercent / 100f).coerceIn(0f, 1f) },
                color = accent,
                trackColor = colors.surface800,
                modifier = Modifier.fillMaxWidth().height(6.dp)
            )
            val total = if (otaDownload.totalBytes > 0L) otaDownload.totalBytes else estimatedBytes
            val progressText = if (total > 0L && otaDownload.downloadedBytes > 0L) {
                "Đang tải APK: ${AppUpdateChecker.formatSizeMb(otaDownload.downloadedBytes)} / ${AppUpdateChecker.formatSizeMb(total)} (${otaDownload.progressPercent}%)"
            } else {
                "Đang tải APK: ${otaDownload.progressPercent}%"
            }
            Text(
                text = progressText,
                color = colors.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        otaDownload.error?.let { err ->
            Text(
                text = "Lỗi tải OTA: $err",
                color = colors.danger,
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
fun SmartUpdateVersionCard(
    entry: UpdateVersionEntry,
    isLatest: Boolean,
    expanded: Boolean,
    accent: Color,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val (badgeLabel, badgeColor) = categoryBadgeMeta(entry.category, accent, colors.warning, colors.danger)

    Surface(
        color = if (isLatest) accent.copy(alpha = 0.08f) else colors.surface800.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isLatest) accent.copy(alpha = 0.55f) else colors.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
    ) {
        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = "v${entry.versionName}",
                    color = if (isLatest) accent else colors.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    color = badgeColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = badgeLabel,
                        color = badgeColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (entry.date.isNotBlank()) {
                    Text(entry.date, color = colors.textSecondary, fontSize = 10.sp)
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Thu gọn" else "Mở rộng",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (entry.title.isNotBlank()) {
                Text(
                    text = entry.title,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (expanded) 3 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (expanded) {
                val bullets = entry.highlights.ifEmpty {
                    listOfNotNull(entry.rawNotes.takeIf { it.isNotBlank() })
                }
                bullets.forEach { bullet ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("•", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = bullet,
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MobileSmartUpdateDialog(
    update: UpdateCheckResult,
    fallbackCurrentVersion: String,
    otaDownload: OtaDownloadState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val expandedMap = remember(update.latestVersionCode, update.currentVersionCode) {
        mutableStateMapOf<Int, Boolean>().apply {
            update.pendingEntries.forEachIndexed { idx, e -> put(e.versionCode, idx == 0) }
        }
    }
    val allExpanded = update.pendingEntries.isNotEmpty() &&
        update.pendingEntries.all { expandedMap[it.versionCode] == true }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, colors.accent.copy(alpha = 0.5f)),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .heightIn(max = 650.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Có bản cập nhật mới v${update.latestVersionName}",
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (update.versionsBehind > 1) {
                                "Tổng hợp đầy đủ ${update.versionsBehind} phiên bản từ máy bạn đến bản mới nhất"
                            } else {
                                "Chi tiết những nâng cấp mới trên QUANGLN TV"
                            },
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                SmartUpdateJourneyHeader(
                    update = update,
                    fallbackCurrentVersion = fallbackCurrentVersion,
                    accent = colors.accent
                )

                if (update.pendingEntries.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lộ trình thay đổi (${update.pendingEntries.size} mốc)",
                            color = colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (allExpanded) "Thu gọn bớt" else "Mở tất cả",
                            color = colors.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                val next = !allExpanded
                                update.pendingEntries.forEach { expandedMap[it.versionCode] = next }
                            }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 310.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(update.pendingEntries, key = { _, e -> e.versionCode }) { idx, entry ->
                        SmartUpdateVersionCard(
                            entry = entry,
                            isLatest = idx == 0,
                            expanded = expandedMap[entry.versionCode] ?: (idx == 0),
                            accent = colors.accent,
                            onToggleExpand = {
                                expandedMap[entry.versionCode] = !(expandedMap[entry.versionCode] ?: (idx == 0))
                            }
                        )
                    }
                }

                SmartUpdateProgressBlock(
                    otaDownload = otaDownload,
                    estimatedBytes = update.estimatedApkBytes,
                    accent = colors.accent
                )

                HorizontalDivider(color = colors.borderSubtle)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Để sau", color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (otaDownload.downloadedFilePath != null) onInstall() else onDownload()
                        },
                        enabled = !otaDownload.isDownloading,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = when {
                                otaDownload.downloadedFilePath != null -> "Cài đặt ngay"
                                otaDownload.isDownloading -> "Đang tải ${otaDownload.progressPercent}%..."
                                else -> "Cập nhật ngay"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MobileSmartUpdateSettingsCard(
    update: UpdateCheckResult,
    fallbackCurrentVersion: String,
    otaDownload: OtaDownloadState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenFullDetails: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val latest = update.pendingEntries.firstOrNull()

    Surface(
        color = colors.accent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.48f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SmartUpdateJourneyHeader(
                update = update,
                fallbackCurrentVersion = fallbackCurrentVersion,
                accent = colors.accent
            )
            if (latest != null) {
                Text(
                    text = latest.title,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                latest.highlights.take(3).forEach { b ->
                    Text(
                        text = "• $b",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.5.sp
                    )
                }
            }
            if (update.pendingEntries.isNotEmpty()) {
                TextButton(
                    onClick = onOpenFullDetails,
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Text(
                        text = if (update.pendingEntries.size > 1) {
                            "Xem đầy đủ ${update.pendingEntries.size} phiên bản đã qua"
                        } else {
                            "Xem chi tiết bản cập nhật"
                        },
                        color = colors.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            SmartUpdateProgressBlock(
                otaDownload = otaDownload,
                estimatedBytes = update.estimatedApkBytes,
                accent = colors.accent
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (otaDownload.downloadedFilePath != null) onInstall() else onDownload()
                    },
                    enabled = !otaDownload.isDownloading,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = when {
                            otaDownload.downloadedFilePath != null -> "Cài đặt ngay"
                            otaDownload.isDownloading -> "Đang tải ${otaDownload.progressPercent}%..."
                            else -> "Cập nhật ngay"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                OutlinedButton(onClick = onOpenBrowser) {
                    Text("Mở link", color = colors.accent, fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private fun categoryBadgeMeta(
    category: String,
    accent: Color,
    warning: Color,
    danger: Color
): Pair<String, Color> = when (category.lowercase()) {
    "major" -> "BẢN LỚN" to accent
    "hotfix" -> "HOTFIX" to danger
    "fix" -> "VÁ LỖI" to warning
    else -> "TÍNH NĂNG" to Color(0xFF34D399)
}
