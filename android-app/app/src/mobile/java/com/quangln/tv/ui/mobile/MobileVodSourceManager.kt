package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.network.DiscoveredTv
import com.quangln.tv.core.network.MobileCompanionClient
import com.quangln.tv.core.vod.VOD_PRESET_SOURCES
import com.quangln.tv.core.vod.VodAdultContentFilter
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodHealthStatus
import com.quangln.tv.core.vod.VodPresetSource
import com.quangln.tv.core.vod.VodRepoPreview
import com.quangln.tv.core.vod.VodRepoSourceEntry
import com.quangln.tv.core.vod.VodRepoSubscription
import com.quangln.tv.core.vod.VodSourceGroup
import com.quangln.tv.core.vod.VodSourceHealth
import com.quangln.tv.core.vod.VodUrlProbeResult
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

internal fun vodStatusColor(status: VodHealthStatus?): Color = when (status) {
    VodHealthStatus.ALIVE -> Color(0xFF22C55E)
    VodHealthStatus.SLOW -> Color(0xFFF59E0B)
    VodHealthStatus.ERROR -> Color(0xFFEF4444)
    VodHealthStatus.CHECKING -> Color(0xFF06B6D4)
    VodHealthStatus.UNKNOWN, null -> Color(0xFF94A3B8)
}

internal fun formatVodCountShort(count: Int): String = when {
    count <= 0 -> "—"
    count >= 1000 -> "%.1fk".format(count / 1000f)
    else -> count.toString()
}

@Composable
fun MobileVodQuickSourcePill(
    activeSource: VodApiSource?,
    health: VodSourceHealth?,
    totalCount: Int,
    sourceCount: Int,
    accent: Color,
    onOpenQuickSheet: () -> Unit,
    onOpenManager: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val dotColor = if (activeSource == null) Color(0xFF94A3B8) else vodStatusColor(health?.status)
    val pingPart = when {
        activeSource == null -> "Chạm để thêm"
        health?.status == VodHealthStatus.CHECKING -> "Đang đo ping..."
        health?.status == VodHealthStatus.ERROR -> "Lỗi kết nối"
        (health?.pingMs ?: -1) > 0 -> "${health!!.pingMs}ms"
        else -> "API"
    }
    val countPart = if (activeSource != null && totalCount > 0) " • ${formatVodCountShort(totalCount)} phim" else ""
    val pillLabel = if (activeSource != null) "${activeSource.name} • $pingPart$countPart" else "Chưa có nguồn API phim"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = if (sourceCount == 0) onOpenManager else onOpenQuickSheet,
            color = colors.surface900,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = pillLabel,
                    color = colors.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (sourceCount == 0) "Thêm" else "Đổi ($sourceCount)",
                    color = accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
        }

        Surface(
            onClick = onOpenManager,
            color = colors.surface900,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Settings, contentDescription = "Quản lý nguồn", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun MobileVodSourceQuickSheet(
    allSources: List<VodApiSource>,
    activeSourceId: String,
    healthMap: Map<String, VodSourceHealth>,
    isCheckingHealth: Boolean,
    isKids: Boolean = false,
    accent: Color,
    detectProtocol: (String) -> String,
    onSelectSource: (String) -> Unit,
    onPingAll: () -> Unit,
    onOpenFullManager: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var selectedGroupId by remember { mutableStateOf<String?>(null) }
    val filteredSources = remember(allSources, selectedGroupId) {
        if (selectedGroupId == null) allSources else allSources.filter { it.resolvedGroup.id == selectedGroupId }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.borderSubtle)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chọn nguồn phim",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = colors.textSecondary)
                    }
                }

                if (allSources.isNotEmpty()) {
                    VodGroupFilterStrip(
                        allSources = allSources,
                        selectedGroupId = selectedGroupId,
                        isKids = isKids,
                        accent = accent,
                        onSelectGroup = { selectedGroupId = it }
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((filteredSources.size.coerceIn(1, 5) * 76).dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredSources.isEmpty()) {
                        item(key = "quick_empty") {
                            Text(
                                text = if (allSources.isEmpty()) {
                                    "Chưa có nguồn API phim nào. Hãy mở Trung tâm quản lý để thêm nguồn mẫu, nhập Repo hoặc quét QR."
                                } else {
                                    "Nhóm này chưa có nguồn nào."
                                },
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(filteredSources, key = { "quick_${it.id}" }) { src ->
                            val selected = src.id == activeSourceId
                            val h = healthMap[src.id]
                            val proto = h?.protocolLabel?.ifBlank { detectProtocol(src.baseUrl) }
                                ?: detectProtocol(src.baseUrl).ifBlank { "API" }
                        val statusText = when {
                            !src.enabled -> "Đang tắt"
                            h?.status == VodHealthStatus.CHECKING -> "Đang kiểm tra..."
                            h?.status == VodHealthStatus.ERROR -> h.errorMessage ?: "Lỗi kết nối"
                            (h?.pingMs ?: -1) > 0 -> "${h!!.pingMs}ms • ${formatVodCountShort(h.totalItems)} phim"
                            else -> src.baseUrl.substringAfter("://").substringBefore("/")
                        }

                        Surface(
                            onClick = { onSelectSource(src.id) },
                            color = if (selected) accent.copy(alpha = 0.16f) else colors.surface800,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else colors.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) accent else colors.surface900),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = src.name.firstOrNull()?.uppercaseChar()?.toString() ?: "V",
                                        color = if (selected) colors.onAccent else accent,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = src.name,
                                            color = colors.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        VodSourceDualBadges(
                                            source = src,
                                            protocolText = proto,
                                            accent = accent,
                                            isAdultSuspected = h?.isAdultSampled == true
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (!src.enabled) colors.textSecondary else vodStatusColor(h?.status))
                                        )
                                        Text(
                                            text = statusText,
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) accent else Color.Transparent)
                                        .then(
                                            if (!selected) Modifier.background(colors.surface900, CircleShape) else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPingAll,
                        enabled = !isCheckingHealth,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isCheckingHealth) {
                            CircularProgressIndicator(color = accent, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(if (isCheckingHealth) "Đang đo..." else "Kiểm tra tất cả", fontSize = 12.sp, color = colors.textPrimary)
                    }
                    Button(
                        onClick = onOpenFullManager,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Quản lý nguồn", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun MobileVodSourceManagerModal(
    viewModel: QuanglnViewModel,
    allSources: List<VodApiSource>,
    activeSource: VodApiSource?,
    healthMap: Map<String, VodSourceHealth>,
    isCheckingHealth: Boolean,
    urlProbeResult: VodUrlProbeResult?,
    isProbingUrl: Boolean,
    vodAutoFailover: Boolean,
    vodMultiSourceSearch: Boolean,
    isKids: Boolean = false,
    isKidsProfile: Boolean = isKids,
    savedVodRepos: List<VodRepoSubscription> = emptyList(),
    repoPreview: VodRepoPreview? = null,
    isLoadingRepo: Boolean = false,
    repoError: String? = null,
    accent: Color,
    detectProtocol: (String) -> String,
    onProbeUrl: (String) -> Unit,
    onClearProbe: () -> Unit,
    onLoadRepoPreview: (String) -> Unit = {},
    onClearRepoPreview: () -> Unit = {},
    onCheckAllHealth: () -> Unit,
    onCheckSingleHealth: (VodApiSource) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val discoveredTvs by viewModel.discoveredTvs.collectAsStateWithLifecycle()
    val isDiscovering by viewModel.isDiscoveringTvs.collectAsStateWithLifecycle()
    val lastTvUrl by viewModel.lastConnectedTvUrl.collectAsStateWithLifecycle()

    var selectedGroupId by remember { mutableStateOf<String?>(null) }
    val filteredSources = remember(allSources, selectedGroupId) {
        if (selectedGroupId == null) allSources else allSources.filter { it.resolvedGroup.id == selectedGroupId }
    }
    var addTab by remember { mutableIntStateOf(0) }
    var newName by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }
    var newGroupId by remember { mutableStateOf(VodSourceGroup.VIETSUB.id) }
    var markNewAsAdult by remember { mutableStateOf(false) }
    var userTouchedNewAdult by remember { mutableStateOf(false) }
    var forceWebViewMode by remember { mutableStateOf(false) }
    var userTouchedWebView by remember { mutableStateOf(false) }
    var repoUrlInput by remember { mutableStateOf("") }
    var editingSource by remember { mutableStateOf<VodApiSource?>(null) }
    var tvIpInput by remember(lastTvUrl) { mutableStateOf(lastTvUrl) }
    var showQrScanner by remember { mutableStateOf(false) }

    Surface(
        color = colors.background950,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface900)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Đóng", tint = colors.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trung tâm nguồn phim",
                        color = colors.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${allSources.size} nguồn • Dự phòng theo thứ tự ưu tiên",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { showQrScanner = true }) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Quét QR", tint = accent)
                }
                OutlinedButton(
                    onClick = onCheckAllHealth,
                    enabled = !isCheckingHealth,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isCheckingHealth) "Đo..." else "Ping hết", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeSource != null) {
                    item(key = "hero_active") {
                        VodActiveHeroCard(
                            source = activeSource,
                            health = healthMap[activeSource.id],
                            protocolLabel = detectProtocol(activeSource.baseUrl).ifBlank { "REST" },
                            accent = accent
                        )
                    }
                }

                item(key = "hdr_list") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "PHÂN NHÓM & THỨ TỰ ƯU TIÊN DỰ PHÒNG",
                            color = accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (allSources.isNotEmpty()) {
                            VodGroupFilterStrip(
                                allSources = allSources,
                                selectedGroupId = selectedGroupId,
                                isKids = isKids,
                                accent = accent,
                                onSelectGroup = { selectedGroupId = it }
                            )
                        }
                    }
                }

                if (filteredSources.isEmpty()) {
                    item(key = "mgr_empty_sources") {
                        Surface(
                            color = colors.surface900,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (allSources.isEmpty()) {
                                    "Chưa có nguồn API phim nào. Chọn nhanh nguồn mẫu, dán URL, nhập vod_repo.json hoặc bấm QR để đồng bộ."
                                } else {
                                    "Không có nguồn nào trong nhóm đang chọn."
                                },
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(filteredSources, key = { "mgr_${it.id}" }) { src ->
                        val srcIdx = allSources.indexOfFirst { it.id == src.id }
                        VodSourcePriorityCard(
                            source = src,
                            priorityIndex = srcIdx + 1,
                            isSelected = src.id == activeSource?.id,
                            canMoveUp = srcIdx > 0,
                            canMoveDown = srcIdx in 0 until (allSources.size - 1),
                            health = healthMap[src.id],
                            protocolLabel = detectProtocol(src.baseUrl).ifBlank { src.protocolHint.ifBlank { "API" } },
                            isKidsProfile = isKidsProfile,
                            accent = accent,
                            onSelect = { viewModel.selectVodSource(src.id) },
                            onToggleEnabled = { viewModel.toggleVodSourceEnabled(src.id) },
                            onToggleAdultMark = { mark -> viewModel.setVodSourceAdultMark(src.id, mark) },
                            onMoveUp = { viewModel.moveVodSource(src.id, -1) },
                            onMoveDown = { viewModel.moveVodSource(src.id, 1) },
                            onCheckHealth = { onCheckSingleHealth(src) },
                            onEdit = { editingSource = src },
                            onRemove = { viewModel.removeVodSource(src.id) }
                        )
                    }
                }

                item(key = "add_section") {
                    VodAddSourceSection(
                        addTab = addTab,
                        onSelectTab = { addTab = it },
                        newName = newName,
                        onNewNameChange = { newName = it },
                        newUrl = newUrl,
                        onNewUrlChange = {
                            newUrl = it
                            onProbeUrl(it)
                        },
                        newGroupId = newGroupId,
                        onNewGroupIdChange = { newGroupId = it },
                        markAsAdult = markNewAsAdult,
                        userTouchedAdult = userTouchedNewAdult,
                        onMarkAsAdultChange = { checked ->
                            markNewAsAdult = checked
                            userTouchedNewAdult = true
                        },
                        forceWebViewMode = forceWebViewMode,
                        userTouchedWebView = userTouchedWebView,
                        onForceWebViewModeChange = { checked ->
                            forceWebViewMode = checked
                            userTouchedWebView = true
                        },
                        isKids = isKids,
                        isKidsProfile = isKidsProfile,
                        repoUrlInput = repoUrlInput,
                        onRepoUrlChange = { repoUrlInput = it },
                        repoPreview = repoPreview,
                        isLoadingRepo = isLoadingRepo,
                        repoError = repoError,
                        savedRepos = savedVodRepos,
                        onLoadRepoPreview = onLoadRepoPreview,
                        onImportRepoSelected = { preview, picked ->
                            viewModel.importVodRepoEntries(preview, picked)
                            onClearRepoPreview()
                        },
                        onRefreshRepo = { viewModel.refreshSavedVodRepo(it) },
                        onRemoveRepo = { viewModel.removeSavedVodRepo(it) },
                        allSources = allSources,
                        urlProbeResult = urlProbeResult,
                        isProbingUrl = isProbingUrl,
                        detectProtocol = detectProtocol,
                        accent = accent,
                        onAddCustom = {
                            val resolvedName = newName.ifBlank { urlProbeResult?.suggestedName.orEmpty() }
                            val adultOverride = when {
                                markNewAsAdult -> true
                                userTouchedNewAdult -> false
                                else -> null
                            }
                            val targetGroup = if (markNewAsAdult) VodSourceGroup.ADULT18.id else newGroupId
                            val protoHint = if (forceWebViewMode) "WebView" else urlProbeResult?.protocolLabel.orEmpty()
                            if (viewModel.addVodSource(
                                    name = resolvedName,
                                    baseUrl = newUrl,
                                    groupId = targetGroup,
                                    protocolHint = protoHint,
                                    manualAdultOverride = adultOverride
                                ) != null
                            ) {
                                newName = ""
                                newUrl = ""
                                markNewAsAdult = false
                                userTouchedNewAdult = false
                                forceWebViewMode = false
                                userTouchedWebView = false
                                onClearProbe()
                            }
                        },
                        onOpenRepoWithUrl = { repoUrl ->
                            repoUrlInput = repoUrl
                            addTab = 1
                            onLoadRepoPreview(repoUrl)
                        },
                        onAddPreset = { preset -> viewModel.addPresetVodSource(preset) },
                        discoveredTvs = discoveredTvs,
                        isDiscovering = isDiscovering,
                        tvIpInput = tvIpInput,
                        onTvIpChange = { tvIpInput = it },
                        onDiscoverTvs = { viewModel.discoverTvsOnLan() },
                        onPushToTv = { viewModel.syncVodSourcesToTv(tvIpInput) },
                        onOpenQrScanner = { showQrScanner = true }
                    )
                }

                item(key = "adv_settings") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "CÀI ĐẶT NÂNG CAO",
                            color = accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        VodToggleSettingRow(
                            title = "Tự chuyển nguồn dự phòng khi lỗi",
                            subtitle = "Khi nguồn đang xem lỗi hoặc timeout, tự thử nguồn kế tiếp theo thứ tự ưu tiên",
                            checked = vodAutoFailover,
                            accent = accent,
                            onCheckedChange = { viewModel.setVodAutoFailover(it) }
                        )
                        VodToggleSettingRow(
                            title = "Tìm kiếm gộp đa nguồn & khử trùng",
                            subtitle = "Tìm song song tất cả nguồn đang bật và gom phim trùng kèm nút đổi nguồn phát",
                            checked = vodMultiSourceSearch,
                            accent = accent,
                            onCheckedChange = { viewModel.setVodMultiSourceSearch(it) }
                        )
                    }
                }
            }
        }
    }

    editingSource?.let { target ->
        VodEditSourceDialog(
            source = target,
            isKids = isKids,
            isKidsProfile = isKidsProfile,
            accent = accent,
            onSave = { n, u, gid, markAdult, protoHint ->
                if (viewModel.updateVodSource(
                        sourceId = target.id,
                        name = n,
                        baseUrl = u,
                        groupId = gid,
                        updateAdultOverride = true,
                        manualAdultOverride = markAdult,
                        protocolHint = protoHint
                    )
                ) {
                    editingSource = null
                }
            },
            onDismiss = { editingSource = null }
        )
    }

    if (showQrScanner) {
        MobileQrScannerOverlay(
            accent = accent,
            onQrScanned = { raw ->
                showQrScanner = false
                val trimmed = raw.trim()
                val looksLikeLanTv = ":8788" in trimmed ||
                    trimmed.endsWith("#vod", ignoreCase = true) ||
                    Regex("^https?://(192\\.168\\.|10\\.|172\\.(1[6-9]|2[0-9]|3[01])\\.)").containsMatchIn(trimmed) ||
                    Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?$").matches(trimmed)
                when {
                    looksLikeLanTv -> {
                        val tvBase = MobileCompanionClient.normalizeTvBaseUrl(trimmed)
                        if (tvBase.isNotBlank()) {
                            tvIpInput = tvBase
                            addTab = 3
                            viewModel.syncVodSourcesToTv(tvBase)
                        } else {
                            viewModel.showToast("Không nhận diện được địa chỉ Android TV")
                        }
                    }
                    trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> {
                        val lowerTrim = trimmed.lowercase()
                        if (lowerTrim.endsWith("repo.json") || "vod_repo" in lowerTrim) {
                            addTab = 1
                            repoUrlInput = trimmed
                            onLoadRepoPreview(trimmed)
                            viewModel.showToast("Đã quét link Repo JSON, đang tải danh sách...")
                        } else {
                            addTab = 0
                            newUrl = trimmed
                            onProbeUrl(trimmed)
                            viewModel.showToast("Đã quét URL API, đang tự kiểm tra...")
                        }
                    }
                    else -> {
                        viewModel.showToast("Mã QR không chứa địa chỉ TV hoặc link API hợp lệ")
                    }
                }
            },
            onDismiss = { showQrScanner = false }
        )
    }
}

@Composable
private fun VodActiveHeroCard(
    source: VodApiSource,
    health: VodSourceHealth?,
    protocolLabel: String,
    accent: Color
) {
    val colors = LocalQuanglnColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        color = colors.surface900,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
                            colors.surface900
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(vodStatusColor(health?.status)))
                    Text(
                        text = "Đang dùng: ${source.name}",
                        color = colors.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(color = accent, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = health?.protocolLabel?.ifBlank { protocolLabel } ?: protocolLabel,
                        color = colors.onAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = source.baseUrl,
                color = colors.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VodMiniStatBox(
                    label = "Độ trễ",
                    value = if ((health?.pingMs ?: -1) > 0) "${health!!.pingMs}ms" else "—",
                    valueColor = vodStatusColor(health?.status),
                    modifier = Modifier.weight(1f)
                )
                VodMiniStatBox(
                    label = "Số phim",
                    value = formatVodCountShort(health?.totalItems ?: 0),
                    valueColor = Color.White,
                    modifier = Modifier.weight(1f)
                )
                VodMiniStatBox(
                    label = "Thể loại",
                    value = (health?.categoryCount ?: 0).let { if (it > 0) "$it mục" else "—" },
                    valueColor = Color(0xFF67E8F9),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun VodMiniStatBox(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = Color(0x88020617),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = valueColor, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(label, color = colors.textSecondary, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun VodSourcePriorityCard(
    source: VodApiSource,
    priorityIndex: Int,
    isSelected: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    health: VodSourceHealth?,
    protocolLabel: String,
    isKidsProfile: Boolean = false,
    accent: Color,
    onSelect: () -> Unit,
    onToggleEnabled: () -> Unit,
    onToggleAdultMark: (Boolean) -> Unit = {},
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCheckHealth: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isAdult = VodAdultContentFilter.isAdultSource(source)
    val isSuspected = !isAdult && health?.isAdultSampled == true
    val adultRose = Color(0xFFFB7185)
    val pingText = when {
        !source.enabled -> "Đã tắt"
        health?.status == VodHealthStatus.CHECKING -> "Đang đo..."
        health?.status == VodHealthStatus.ERROR -> health.errorMessage ?: "Lỗi"
        (health?.pingMs ?: -1) > 0 -> "${health!!.pingMs}ms • ${formatVodCountShort(health.totalItems)} phim"
        else -> source.baseUrl
    }

    Surface(
        onClick = onSelect,
        color = if (isSelected) accent.copy(alpha = 0.14f) else colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isSelected) accent else colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier.size(8.dp).clip(CircleShape)
                        .background(if (!source.enabled) colors.textSecondary else vodStatusColor(health?.status))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "#$priorityIndex ${source.name}",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        VodSourceDualBadges(
                            source = source,
                            protocolText = health?.protocolLabel?.ifBlank { protocolLabel } ?: protocolLabel,
                            accent = accent,
                            isAdultSuspected = isSuspected
                        )
                    }
                    Text(
                        text = pingText,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = source.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    colors = SwitchDefaults.colors(checkedTrackColor = accent)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VodSmallActionChip("Ping", Icons.Rounded.Speed, colors.surface800, colors.textPrimary, onClick = onCheckHealth)
                if (!isKidsProfile) {
                    VodSmallActionChip(
                        label = if (isAdult) "18+ ✓" else "18+",
                        icon = Icons.Rounded.Warning,
                        bg = when {
                            isAdult -> adultRose.copy(alpha = 0.22f)
                            isSuspected -> Color(0xFFF59E0B).copy(alpha = 0.20f)
                            else -> colors.surface800
                        },
                        fg = when {
                            isAdult -> adultRose
                            isSuspected -> Color(0xFFFBBF24)
                            else -> colors.textSecondary
                        },
                        onClick = { onToggleAdultMark(!isAdult) }
                    )
                }
                if (canMoveUp) {
                    VodSmallActionChip("Lên", Icons.Rounded.ArrowUpward, colors.surface800, colors.textPrimary, onClick = onMoveUp)
                }
                if (canMoveDown) {
                    VodSmallActionChip("Xuống", Icons.Rounded.ArrowDownward, colors.surface800, colors.textPrimary, onClick = onMoveDown)
                }
                VodSmallActionChip("Sửa", Icons.Rounded.Edit, colors.surface800, colors.textPrimary, onClick = onEdit)
                VodSmallActionChip("Xóa", Icons.Rounded.Delete, colors.danger.copy(alpha = 0.16f), colors.danger, onClick = onRemove)
            }
        }
    }
}

@Composable
internal fun VodSmallActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(13.dp))
            Text(label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun VodAddSourceSection(
    addTab: Int,
    onSelectTab: (Int) -> Unit,
    newName: String,
    onNewNameChange: (String) -> Unit,
    newUrl: String,
    onNewUrlChange: (String) -> Unit,
    newGroupId: String,
    onNewGroupIdChange: (String) -> Unit,
    markAsAdult: Boolean = false,
    userTouchedAdult: Boolean = false,
    onMarkAsAdultChange: (Boolean) -> Unit = {},
    forceWebViewMode: Boolean = false,
    userTouchedWebView: Boolean = false,
    onForceWebViewModeChange: (Boolean) -> Unit = {},
    isKids: Boolean,
    isKidsProfile: Boolean = isKids,
    repoUrlInput: String,
    onRepoUrlChange: (String) -> Unit,
    repoPreview: VodRepoPreview?,
    isLoadingRepo: Boolean,
    repoError: String?,
    savedRepos: List<VodRepoSubscription>,
    onLoadRepoPreview: (String) -> Unit,
    onImportRepoSelected: (VodRepoPreview, List<VodRepoSourceEntry>) -> Unit,
    onRefreshRepo: (VodRepoSubscription) -> Unit,
    onRemoveRepo: (String) -> Unit,
    allSources: List<VodApiSource>,
    urlProbeResult: VodUrlProbeResult?,
    isProbingUrl: Boolean,
    detectProtocol: (String) -> String,
    accent: Color,
    onAddCustom: () -> Unit,
    onOpenRepoWithUrl: (String) -> Unit,
    onAddPreset: (VodPresetSource) -> Unit,
    discoveredTvs: List<DiscoveredTv>,
    isDiscovering: Boolean,
    tvIpInput: String,
    onTvIpChange: (String) -> Unit,
    onDiscoverTvs: () -> Unit,
    onPushToTv: () -> Unit,
    onOpenQrScanner: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = colors.borderSubtle,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary
    )
    val syncProto = remember(newUrl) { detectProtocol(newUrl) }

    LaunchedEffect(urlProbeResult?.suggestedName, urlProbeResult?.suggestedGroupId, urlProbeResult?.isAdultDetected, urlProbeResult?.protocolLabel, newUrl) {
        if (urlProbeResult?.ok == true) {
            if (newName.isBlank() && urlProbeResult.suggestedName.isNotBlank()) {
                onNewNameChange(urlProbeResult.suggestedName)
            }
            if (urlProbeResult.suggestedGroupId.isNotBlank()) {
                onNewGroupIdChange(urlProbeResult.suggestedGroupId)
            }
            if (!userTouchedWebView) {
                val isWeb = urlProbeResult.protocolLabel.equals("WebView", ignoreCase = true)
                if (isWeb != forceWebViewMode) {
                    onForceWebViewModeChange(isWeb)
                }
            }
        }
        if (!userTouchedAdult && !isKidsProfile) {
            val autoAdult = (urlProbeResult?.isAdultDetected == true) || VodAdultContentFilter.isAdultUrl(newUrl)
            if (autoAdult != markAsAdult) {
                onMarkAsAdultChange(autoAdult)
            }
        }
    }

    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("THÊM, NHẬP REPO & ĐỒNG BỘ", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf("Dán URL", "Nhập Repo", "Mẫu", "Gửi TV").forEachIndexed { idx, title ->
                    val active = addTab == idx
                    Surface(
                        onClick = { onSelectTab(idx) },
                        color = if (active) accent else colors.surface800,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = title,
                                color = if (active) colors.onAccent else colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            when (addTab) {
                0 -> {
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = onNewUrlChange,
                        label = { Text("URL API / Stremio manifest.json / vod_repo.json") },
                        singleLine = true,
                        colors = tfColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (newUrl.isNotBlank()) {
                        val (bannerColor, bannerText) = when {
                            isProbingUrl -> accent to "Đang tự nhận diện${if (syncProto.isNotBlank()) " ($syncProto)" else ""}..."
                            urlProbeResult != null && urlProbeResult.ok && urlProbeResult.isAdultDetected && isKids ->
                                colors.warning to "⚠ Quét nguồn phát hiện nội dung 18+ (đang bị ẩn trong Cài đặt) • ${urlProbeResult.pingMs}ms"
                            urlProbeResult != null && urlProbeResult.ok && urlProbeResult.isRepoUrl ->
                                Color(0xFF22C55E) to "✓ Phát hiện Repo: ${urlProbeResult.suggestedName} • ${urlProbeResult.totalItems} nguồn"
                            urlProbeResult != null && urlProbeResult.ok && urlProbeResult.protocolLabel.equals("WebView", ignoreCase = true) ->
                                Color(0xFF22C55E) to "✓ Nhận diện: Trang Web (WebView) • ${urlProbeResult.pingMs}ms"
                            urlProbeResult != null && urlProbeResult.ok ->
                                Color(0xFF22C55E) to "✓ Nhận diện: ${urlProbeResult.protocolLabel} • ${urlProbeResult.pingMs}ms • ${formatVodCountShort(urlProbeResult.totalItems)} phim"
                            urlProbeResult != null && !urlProbeResult.ok ->
                                colors.warning to "⚠ ${urlProbeResult.errorMessage ?: "Không đọc được API"}"
                            syncProto.isNotBlank() -> Color(0xFF06B6D4) to "Đã nhận diện nhanh: $syncProto"
                            else -> colors.textSecondary to "Nhập URL bắt đầu bằng http:// hoặc https://"
                        }
                        Surface(
                            color = bannerColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bannerText,
                                color = bannerColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                        if (urlProbeResult?.ok == true && urlProbeResult.isRepoUrl) {
                            OutlinedButton(
                                onClick = { onOpenRepoWithUrl(newUrl) },
                                border = BorderStroke(1.dp, accent),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Mở bằng tab Nhập Repo →", color = accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newName,
                        onValueChange = onNewNameChange,
                        label = { Text("Tên hiển thị (tự điền hoặc tự đặt)") },
                        singleLine = true,
                        colors = tfColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Chọn nhóm nguồn:", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    VodGroupPickerRow(
                        selectedGroupId = newGroupId,
                        isKids = isKids,
                        accent = accent,
                        onSelectGroup = { gid ->
                            onNewGroupIdChange(gid)
                            if (!isKidsProfile) {
                                onMarkAsAdultChange(gid == VodSourceGroup.ADULT18.id)
                            }
                        }
                    )
                    Surface(
                        color = if (forceWebViewMode) accent.copy(alpha = 0.14f) else colors.surface800,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (forceWebViewMode) accent.copy(alpha = 0.65f) else colors.borderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = if (forceWebViewMode) accent else colors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Chế độ duyệt Web (WebView)",
                                    color = if (forceWebViewMode) accent else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Bật cho trang web HTML/SPA không có API JSON",
                                    color = colors.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = forceWebViewMode,
                                onCheckedChange = onForceWebViewModeChange,
                                colors = SwitchDefaults.colors(checkedTrackColor = accent)
                            )
                        }
                    }
                    if (!isKidsProfile) {
                        Surface(
                            color = if (markAsAdult) Color(0xFFFB7185).copy(alpha = 0.14f) else colors.surface800,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (markAsAdult) Color(0xFFFB7185).copy(alpha = 0.65f) else colors.borderSubtle
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = if (markAsAdult) Color(0xFFFB7185) else colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Đánh dấu nguồn 18+",
                                        color = if (markAsAdult) Color(0xFFFDA4AF) else colors.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Tự ẩn nguồn này khi tắt chế độ 18+ trong Cài đặt",
                                        color = colors.textSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Switch(
                                    checked = markAsAdult,
                                    onCheckedChange = onMarkAsAdultChange,
                                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFFB7185))
                                )
                            }
                        }
                    }
                    Button(
                        onClick = onAddCustom,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Thêm & Dùng ngay", fontWeight = FontWeight.Bold)
                    }
                }
                1 -> {
                    VodRepoImportTab(
                        repoUrlInput = repoUrlInput,
                        onRepoUrlChange = onRepoUrlChange,
                        repoPreview = repoPreview,
                        isLoadingRepo = isLoadingRepo,
                        repoError = repoError,
                        savedRepos = savedRepos,
                        allSources = allSources,
                        hideAdultEntries = isKids,
                        accent = accent,
                        onLoadPreview = onLoadRepoPreview,
                        onImportSelected = onImportRepoSelected,
                        onRefreshRepo = onRefreshRepo,
                        onRemoveRepo = onRemoveRepo
                    )
                }
                2 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VOD_PRESET_SOURCES.forEach { preset ->
                            val already = allSources.any {
                                it.baseUrl.trim().trimEnd('/').equals(preset.baseUrl, ignoreCase = true)
                            }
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
                                    Icon(Icons.Rounded.Public, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(preset.name, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("${VodSourceGroup.fromId(preset.groupId).shortLabel} • ${preset.protocolLabel} • ${preset.tags.joinToString(" • ")}", color = colors.textSecondary, fontSize = 10.5.sp)
                                    }
                                    Button(
                                        onClick = { onAddPreset(preset) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (already) colors.surface900 else accent,
                                            contentColor = if (already) colors.textSecondary else colors.onAccent
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(if (already) "Đã có" else "+ Thêm", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Quét mã QR trên màn hình TV hoặc tìm TV cùng Wi-Fi để đồng bộ toàn bộ nguồn phim:",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                        Button(
                            onClick = onOpenQrScanner,
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Quét mã QR trên TV để đồng bộ ngay", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onDiscoverTvs,
                            enabled = !isDiscovering,
                            border = BorderStroke(1.dp, accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Tv, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isDiscovering) "Đang tìm Android TV..." else "Tìm Android TV cùng Wi-Fi", color = accent, fontWeight = FontWeight.Bold)
                        }
                        if (discoveredTvs.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(discoveredTvs, key = { it.ip }) { tv ->
                                    Surface(
                                        onClick = { onTvIpChange(tv.baseUrl) },
                                        color = if (tvIpInput == tv.baseUrl) accent.copy(alpha = 0.2f) else colors.surface800,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (tvIpInput == tv.baseUrl) accent else colors.borderSubtle)
                                    ) {
                                        Text(
                                            text = "${tv.name} (${tv.ip})",
                                            color = colors.textPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = tvIpInput,
                            onValueChange = onTvIpChange,
                            label = { Text("IP Android TV (VD: 192.168.1.50)") },
                            singleLine = true,
                            colors = tfColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = onPushToTv,
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("📲 Gửi danh sách nguồn sang TV", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VodToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = colors.textSecondary, fontSize = 11.sp, lineHeight = 14.sp)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedTrackColor = accent)
            )
        }
    }
}

@Composable
private fun VodEditSourceDialog(
    source: VodApiSource,
    isKids: Boolean,
    isKidsProfile: Boolean = isKids,
    accent: Color,
    onSave: (String, String, String, Boolean, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var name by remember(source.id) { mutableStateOf(source.name) }
    var url by remember(source.id) { mutableStateOf(source.baseUrl) }
    var groupId by remember(source.id) { mutableStateOf(source.resolvedGroup.id) }
    var markAsAdult by remember(source.id) { mutableStateOf(VodAdultContentFilter.isAdultSource(source)) }
    var isWebViewMode by remember(source.id) { mutableStateOf(source.protocolHint.equals("WebView", ignoreCase = true) || source.protocolHint.equals("web_spa", ignoreCase = true)) }
    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = colors.borderSubtle,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface900,
        title = { Text("Sửa nguồn API phim", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên hiển thị") },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL API") },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Nhóm phân loại:", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                VodGroupPickerRow(
                    selectedGroupId = groupId,
                    isKids = isKids,
                    accent = accent,
                    onSelectGroup = { gid ->
                        val prevGroupId = groupId
                        groupId = gid
                        if (gid == VodSourceGroup.ADULT18.id) {
                            markAsAdult = true
                        } else if (prevGroupId == VodSourceGroup.ADULT18.id) {
                            markAsAdult = false
                        }
                    }
                )
                Surface(
                    color = if (isWebViewMode) accent.copy(alpha = 0.14f) else colors.surface800,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isWebViewMode) accent.copy(alpha = 0.65f) else colors.borderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chế độ duyệt Web (WebView)",
                                color = if (isWebViewMode) accent else colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Dùng cho trang HTML/SPA không có API JSON",
                                color = colors.textSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = isWebViewMode,
                            onCheckedChange = { isWebViewMode = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = accent)
                        )
                    }
                }
                if (!isKidsProfile) {
                    Surface(
                        color = if (markAsAdult) Color(0xFFFB7185).copy(alpha = 0.14f) else colors.surface800,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (markAsAdult) Color(0xFFFB7185).copy(alpha = 0.65f) else colors.borderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Đánh dấu nguồn 18+",
                                    color = if (markAsAdult) Color(0xFFFDA4AF) else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Ẩn khỏi danh sách khi tắt chế độ 18+",
                                    color = colors.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = markAsAdult,
                                onCheckedChange = { checked ->
                                    markAsAdult = checked
                                    if (checked) {
                                        groupId = VodSourceGroup.ADULT18.id
                                    } else if (groupId == VodSourceGroup.ADULT18.id) {
                                        groupId = VodSourceGroup.CUSTOM.id
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFFB7185))
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val nextHint = when {
                        isWebViewMode -> "WebView"
                        source.protocolHint.equals("WebView", ignoreCase = true) || source.protocolHint.equals("web_spa", ignoreCase = true) -> ""
                        else -> null
                    }
                    onSave(name, url, groupId, markAsAdult, nextHint)
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent)
            ) {
                Text("Lưu", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy", color = colors.textSecondary) }
        }
    )
}
