package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.quangln.tv.core.vod.DEFAULT_SAMPLE_VOD_REPO_URL
import com.quangln.tv.core.vod.VodAdultContentFilter
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodRepoPreview
import com.quangln.tv.core.vod.VodRepoSourceEntry
import com.quangln.tv.core.vod.VodRepoSubscription
import com.quangln.tv.core.vod.VodSourceGroup
import com.quangln.tv.ui.theme.LocalQuanglnColors

internal fun vodGroupColor(group: VodSourceGroup, accent: Color): Color = when (group) {
    VodSourceGroup.VIETSUB -> Color(0xFF06B6D4)
    VodSourceGroup.ANIME -> Color(0xFF818CF8)
    VodSourceGroup.TVSHOW -> Color(0xFF34D399)
    VodSourceGroup.ADDON -> Color(0xFFF59E0B)
    VodSourceGroup.CUSTOM -> accent
    VodSourceGroup.ADULT18 -> Color(0xFFFB7185)
}

@Composable
internal fun VodSourceDualBadges(
    source: VodApiSource,
    protocolText: String,
    accent: Color,
    isAdultSuspected: Boolean = false
) {
    val grp = source.resolvedGroup
    val grpColor = vodGroupColor(grp, accent)
    val isAdult = VodAdultContentFilter.isAdultSource(source)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(color = grpColor.copy(alpha = 0.16f), shape = RoundedCornerShape(5.dp)) {
            Text(
                text = grp.shortLabel,
                color = grpColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
        if (isAdult && grp != VodSourceGroup.ADULT18) {
            val adultColor = Color(0xFFFB7185)
            Surface(color = adultColor.copy(alpha = 0.22f), shape = RoundedCornerShape(5.dp)) {
                Text(
                    text = "18+",
                    color = adultColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        } else if (!isAdult && isAdultSuspected) {
            val warnColor = Color(0xFFF59E0B)
            Surface(color = warnColor.copy(alpha = 0.20f), shape = RoundedCornerShape(5.dp)) {
                Text(
                    text = "18+?",
                    color = warnColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
        Surface(color = accent.copy(alpha = 0.16f), shape = RoundedCornerShape(5.dp)) {
            Text(
                text = protocolText,
                color = accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
internal fun VodGroupFilterStrip(
    allSources: List<VodApiSource>,
    selectedGroupId: String?,
    isKids: Boolean,
    accent: Color,
    onSelectGroup: (String?) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val visibleGroups = remember(isKids) { VodSourceGroup.visibleGroups(isKids) }
    val countsByGroup = remember(allSources) {
        allSources.groupingBy { it.resolvedGroup.id }.eachCount()
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "grp_all") {
            val active = selectedGroupId == null
            Surface(
                onClick = { onSelectGroup(null) },
                color = if (active) accent else colors.surface800,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle)
            ) {
                Text(
                    text = "Tất cả (${allSources.size})",
                    color = if (active) colors.onAccent else colors.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        items(visibleGroups, key = { "grp_${it.id}" }) { grp ->
            val cnt = countsByGroup[grp.id] ?: 0
            if (cnt == 0 && selectedGroupId != grp.id) return@items
            val active = selectedGroupId == grp.id
            val grpColor = vodGroupColor(grp, accent)
            Surface(
                onClick = { onSelectGroup(if (active) null else grp.id) },
                color = if (active) grpColor else colors.surface800,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (active) grpColor else colors.borderSubtle)
            ) {
                Text(
                    text = "${grp.shortLabel} ($cnt)",
                    color = if (active) colors.onAccent else colors.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
internal fun VodGroupPickerRow(
    selectedGroupId: String,
    isKids: Boolean,
    accent: Color,
    onSelectGroup: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val groups = remember(isKids) { VodSourceGroup.visibleGroups(isKids) }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(groups, key = { "pick_${it.id}" }) { grp ->
            val active = selectedGroupId.equals(grp.id, ignoreCase = true)
            val grpColor = vodGroupColor(grp, accent)
            Surface(
                onClick = { onSelectGroup(grp.id) },
                color = if (active) grpColor.copy(alpha = 0.22f) else colors.surface800,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (active) grpColor else colors.borderSubtle)
            ) {
                Text(
                    text = grp.label,
                    color = if (active) grpColor else colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun VodRepoImportTab(
    repoUrlInput: String,
    onRepoUrlChange: (String) -> Unit,
    repoPreview: VodRepoPreview?,
    isLoadingRepo: Boolean,
    repoError: String?,
    savedRepos: List<VodRepoSubscription>,
    allSources: List<VodApiSource>,
    hideAdultEntries: Boolean = true,
    accent: Color,
    onLoadPreview: (String) -> Unit,
    onImportSelected: (VodRepoPreview, List<VodRepoSourceEntry>) -> Unit,
    onRefreshRepo: (VodRepoSubscription) -> Unit,
    onRemoveRepo: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = colors.borderSubtle,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary
    )
    var selectedUrls by remember(repoPreview) {
        mutableStateOf(repoPreview?.entries?.map { it.baseUrl }?.toSet().orEmpty())
    }
    LaunchedEffect(repoPreview) {
        if (repoPreview != null) {
            selectedUrls = repoPreview.entries.map { it.baseUrl }.toSet()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Dán link vod_repo.json hoặc Stremio Addon (manifest.json) để xem trước & nhập hàng loạt:",
            color = colors.textSecondary,
            fontSize = 11.5.sp
        )
        OutlinedTextField(
            value = repoUrlInput,
            onValueChange = onRepoUrlChange,
            label = { Text("URL Repo JSON hoặc manifest.json") },
            singleLine = true,
            colors = tfColors,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = { onLoadPreview(repoUrlInput) },
                enabled = !isLoadingRepo && repoUrlInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                modifier = Modifier.weight(1f)
            ) {
                if (isLoadingRepo) {
                    CircularProgressIndicator(color = colors.onAccent, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(5.dp))
                Text(if (isLoadingRepo) "Đang tải..." else "Tải danh sách", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    onRepoUrlChange(DEFAULT_SAMPLE_VOD_REPO_URL)
                    onLoadPreview(DEFAULT_SAMPLE_VOD_REPO_URL)
                },
                border = BorderStroke(1.dp, colors.borderSubtle),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.FolderCopy, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Repo mẫu", color = colors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!repoError.isNullOrBlank()) {
            Surface(
                color = colors.warning.copy(alpha = 0.14f),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "⚠ $repoError",
                    color = colors.warning,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (repoPreview != null) {
            VodRepoPreviewCard(
                preview = repoPreview,
                selectedUrls = selectedUrls,
                allSources = allSources,
                hideAdultEntries = hideAdultEntries,
                accent = accent,
                onToggleUrl = { url ->
                    selectedUrls = if (url in selectedUrls) selectedUrls - url else selectedUrls + url
                },
                onToggleAll = {
                    selectedUrls = if (selectedUrls.size == repoPreview.entries.size) {
                        emptySet()
                    } else {
                        repoPreview.entries.map { it.baseUrl }.toSet()
                    }
                },
                onImport = {
                    val picked = repoPreview.entries.filter { it.baseUrl in selectedUrls }
                    onImportSelected(repoPreview, picked)
                }
            )
        }

        if (savedRepos.isNotEmpty()) {
            Text(
                text = "REPO ĐÃ LƯU (${savedRepos.size})",
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 4.dp)
            )
            savedRepos.forEach { repo ->
                Surface(
                    color = colors.surface800,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(repo.name, color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${repo.sourceCount} nguồn • ${repo.repoUrl}", color = colors.textSecondary, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        VodSmallActionChip("Cập nhật", Icons.Rounded.Refresh, colors.surface900, accent, onClick = { onRefreshRepo(repo) })
                        VodSmallActionChip("Xóa", Icons.Rounded.Delete, colors.danger.copy(alpha = 0.14f), colors.danger, onClick = { onRemoveRepo(repo.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun VodRepoPreviewCard(
    preview: VodRepoPreview,
    selectedUrls: Set<String>,
    allSources: List<VodApiSource>,
    hideAdultEntries: Boolean = true,
    accent: Color,
    onToggleUrl: (String) -> Unit,
    onToggleAll: () -> Unit,
    onImport: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val visibleEntries = remember(preview.entries, hideAdultEntries) {
        if (hideAdultEntries) preview.entries.filterNot { VodAdultContentFilter.isAdultRepoEntry(it) } else preview.entries
    }
    val hiddenAdultCount = (preview.entries.size - visibleEntries.size).coerceAtLeast(0)
    Surface(
        color = colors.surface800,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(preview.repoName, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${visibleEntries.size} nguồn hợp lệ", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onToggleAll, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(
                        text = if (selectedUrls.size >= visibleEntries.size && visibleEntries.isNotEmpty()) "Bỏ chọn hết" else "Chọn tất cả",
                        color = accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (hiddenAdultCount > 0) {
                Text(
                    text = "Đã tự ẩn $hiddenAdultCount nguồn 18+ (mở khóa trong Cài đặt để xem).",
                    color = colors.warning,
                    fontSize = 11.sp
                )
            }
            visibleEntries.forEach { entry ->
                val checked = entry.baseUrl in selectedUrls
                val grp = VodSourceGroup.fromId(entry.groupId, entry.baseUrl)
                val grpColor = vodGroupColor(grp, accent)
                val alreadyExists = allSources.any {
                    it.baseUrl.trim().trimEnd('/').equals(entry.baseUrl.trim().trimEnd('/'), ignoreCase = true)
                }
                Surface(
                    onClick = { onToggleUrl(entry.baseUrl) },
                    color = colors.surface900,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, if (checked) accent.copy(alpha = 0.6f) else colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = if (checked) accent else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(entry.name, color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                Surface(color = grpColor.copy(alpha = 0.16f), shape = RoundedCornerShape(4.dp)) {
                                    Text(grp.shortLabel, color = grpColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                                Surface(color = accent.copy(alpha = 0.14f), shape = RoundedCornerShape(4.dp)) {
                                    Text(entry.protocolLabel, color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                            Text(
                                text = (if (alreadyExists) "Đã có (sẽ đồng bộ lại) • " else "") + entry.baseUrl,
                                color = colors.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Button(
                onClick = onImport,
                enabled = selectedUrls.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Nhập ${selectedUrls.size} nguồn đã chọn & Lưu Repo",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
