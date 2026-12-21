package com.quangln.tv.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import com.quangln.tv.core.network.QrCodeHelper
import com.quangln.tv.core.vod.VOD_PRESET_SOURCES
import com.quangln.tv.core.vod.VodAdultContentFilter
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodHealthStatus
import com.quangln.tv.core.vod.VodPresetSource
import com.quangln.tv.core.vod.VodRepoSubscription
import com.quangln.tv.core.vod.VodSourceHealth
import com.quangln.tv.core.vod.VodUrlProbeResult
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

private fun tvVodStatusColor(status: VodHealthStatus?): Color = when (status) {
    VodHealthStatus.ALIVE -> Color(0xFF22C55E)
    VodHealthStatus.SLOW -> Color(0xFFF59E0B)
    VodHealthStatus.ERROR -> Color(0xFFEF4444)
    VodHealthStatus.CHECKING -> Color(0xFF06B6D4)
    VodHealthStatus.UNKNOWN, null -> Color(0xFF94A3B8)
}

private fun formatTvVodCount(count: Int): String = when {
    count <= 0 -> "—"
    count >= 1000 -> "%.1fk".format(count / 1000f)
    else -> count.toString()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvVodSourceManagerOverlay(
    allSources: List<VodApiSource>,
    activeSourceId: String,
    healthMap: Map<String, VodSourceHealth>,
    isCheckingHealth: Boolean,
    urlProbeResult: VodUrlProbeResult?,
    isProbingUrl: Boolean,
    newSourceName: String,
    newSourceUrl: String,
    vodAutoFailover: Boolean,
    vodMultiSourceSearch: Boolean,
    tvCompanionUrl: String?,
    isKids: Boolean = false,
    isKidsProfile: Boolean = isKids,
    savedVodRepos: List<VodRepoSubscription> = emptyList(),
    accent: Color,
    sourceFirstFocus: FocusRequester,
    sourceNameFieldFocus: FocusRequester,
    sourceUrlFieldFocus: FocusRequester,
    detectProtocol: (String) -> String,
    onSelectSource: (String) -> Unit,
    onCheckAllHealth: () -> Unit,
    onCheckSingleHealth: (VodApiSource) -> Unit,
    onMoveSource: (String, Int) -> Unit,
    onCycleGroup: (String) -> Unit = {},
    onToggleAdultMark: (String, Boolean) -> Unit = { _, _ -> },
    onToggleEnabled: (String) -> Unit,
    onRemoveSource: (String) -> Unit,
    onAddPreset: (VodPresetSource) -> Unit,
    onImportSampleRepo: () -> Unit = {},
    onRefreshRepo: (VodRepoSubscription) -> Unit = {},
    onRemoveRepo: (String) -> Unit = {},
    onToggleAutoFailover: (Boolean) -> Unit,
    onToggleMultiSearch: (Boolean) -> Unit,
    onOpenKeyboard: (String) -> Unit,
    onAddSource: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var selectedGroupId by remember { mutableStateOf<String?>(null) }
    val filteredSources = remember(allSources, selectedGroupId) {
        if (selectedGroupId == null) allSources else allSources.filter { it.resolvedGroup.id == selectedGroupId }
    }
    var focusedIndex by remember(filteredSources.size, selectedGroupId) {
        val activeIdx = filteredSources.indexOfFirst { it.id == activeSourceId }.coerceAtLeast(0)
        mutableIntStateOf(activeIdx.coerceIn(0, (filteredSources.size - 1).coerceAtLeast(0)))
    }
    var showLargeQrModal by remember { mutableStateOf(false) }
    val focusedSource = filteredSources.getOrNull(focusedIndex) ?: filteredSources.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, accent),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TRUNG TÂM QUẢN LÝ & CHUYỂN NGUỒN API PHIM",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${allSources.size} nguồn • Dự phòng tự động theo thứ tự ưu tiên từ trên xuống",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvFocusButton(
                            label = "📱 Quét QR",
                            modifier = if (allSources.isEmpty()) Modifier.focusRequester(sourceFirstFocus) else Modifier,
                            onClick = { showLargeQrModal = true }
                        )
                        TvFocusButton(
                            label = if (isCheckingHealth) "Đang ping..." else "⚡ Kiểm tra tất cả",
                            onClick = onCheckAllHealth
                        )
                        TvFocusButton(
                            label = "Đóng (BACK)",
                            onClick = onDismiss
                        )
                    }
                }

                if (allSources.isNotEmpty()) {
                    TvVodGroupFilterBar(
                        allSources = allSources,
                        selectedGroupId = selectedGroupId,
                        isKids = isKids,
                        onSelectGroup = { selectedGroupId = it }
                    )
                }

                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // LEFT RAIL: 10-foot Source List
                    LazyColumn(
                        modifier = Modifier.width(340.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        if (filteredSources.isEmpty()) {
                            item(key = "tv_src_empty") {
                                M3Surface(
                                    color = colors.background950,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (allSources.isEmpty()) {
                                            "Chưa có nguồn API phim nào.\n\nHãy chọn nhanh nguồn mẫu, nhập Repo mẫu hoặc quét mã QR ở cột bên phải."
                                        } else {
                                            "Nhóm này chưa có nguồn nào."
                                        },
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                        itemsIndexed(filteredSources, key = { _, src -> "tv_src_${src.id}" }) { idx, src ->
                            val isActive = src.id == activeSourceId
                            val isSelected = idx == focusedIndex
                            val h = healthMap[src.id]
                            val proto = h?.protocolLabel?.ifBlank { detectProtocol(src.baseUrl) }
                                ?: detectProtocol(src.baseUrl).ifBlank { src.protocolHint.ifBlank { "API" } }
                            val subText = when {
                                !src.enabled -> "Đã tắt"
                                h?.status == VodHealthStatus.CHECKING -> "Đang đo ping..."
                                h?.status == VodHealthStatus.ERROR -> h.errorMessage ?: "Lỗi kết nối"
                                (h?.pingMs ?: -1) > 0 -> "${h!!.pingMs}ms • ${formatTvVodCount(h.totalItems)} phim"
                                else -> proto
                            }
                            TvSurface(
                                onClick = {
                                    focusedIndex = idx
                                    onSelectSource(src.id)
                                },
                                modifier = (if (idx == 0) Modifier.focusRequester(sourceFirstFocus) else Modifier)
                                    .fillMaxWidth()
                                    .onFocusChanged { if (it.isFocused) focusedIndex = idx },
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
                                glow = rememberBrandFocusGlow(accent),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(
                                        BorderStroke(
                                            if (isActive || isSelected) 1.5.dp else 1.dp,
                                            if (isActive) accent else colors.borderSubtle
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ),
                                    focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = RoundedCornerShape(12.dp))
                                ),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = if (isActive) accent.copy(alpha = 0.2f) else colors.surface800,
                                    focusedContainerColor = colors.surface800
                                ),
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (!src.enabled) colors.textSecondary else tvVodStatusColor(h?.status))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${if (isActive) "✓ " else ""}${src.name}",
                                            color = Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = subText,
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        val isAdultSrc = VodAdultContentFilter.isAdultSource(src)
                                        val isSuspected = !isAdultSrc && h?.isAdultSampled == true
                                        val grpColor = if (src.resolvedGroup.isAdult) Color(0xFFFB7185) else accent
                                        M3Surface(color = grpColor.copy(alpha = 0.2f), shape = RoundedCornerShape(5.dp)) {
                                            Text(
                                                text = src.resolvedGroup.shortLabel,
                                                color = grpColor,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                        if (isAdultSrc && !src.resolvedGroup.isAdult) {
                                            M3Surface(color = Color(0xFFFB7185).copy(alpha = 0.24f), shape = RoundedCornerShape(5.dp)) {
                                                Text(
                                                    text = "18+",
                                                    color = Color(0xFFFB7185),
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        } else if (isSuspected) {
                                            M3Surface(color = Color(0xFFF59E0B).copy(alpha = 0.22f), shape = RoundedCornerShape(5.dp)) {
                                                Text(
                                                    text = "18+?",
                                                    color = Color(0xFFFBBF24),
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        M3Surface(color = Color.White.copy(alpha = 0.08f), shape = RoundedCornerShape(5.dp)) {
                                            Text(
                                                text = proto,
                                                color = colors.textSecondary,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // RIGHT PANEL: Details, QR LAN Sync (always visible), Presets, Manual Add
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        if (focusedSource != null) {
                            item(key = "tv_focused_detail") {
                                val focusedIdx = allSources.indexOfFirst { it.id == focusedSource.id }
                                TvVodFocusedSourcePanel(
                                    source = focusedSource,
                                    isActive = focusedSource.id == activeSourceId,
                                    health = healthMap[focusedSource.id],
                                    canMoveUp = focusedIdx > 0,
                                    canMoveDown = focusedIdx in 0 until (allSources.size - 1),
                                    protocolLabel = detectProtocol(focusedSource.baseUrl).ifBlank { focusedSource.protocolHint.ifBlank { "REST" } },
                                    isKidsProfile = isKidsProfile,
                                    accent = accent,
                                    onUse = { onSelectSource(focusedSource.id) },
                                    onPing = { onCheckSingleHealth(focusedSource) },
                                    onCycleGroup = { onCycleGroup(focusedSource.id) },
                                    onToggleAdultMark = { mark -> onToggleAdultMark(focusedSource.id, mark) },
                                    onMoveUp = { onMoveSource(focusedSource.id, -1) },
                                    onMoveDown = { onMoveSource(focusedSource.id, 1) },
                                    onToggleEnabled = { onToggleEnabled(focusedSource.id) },
                                    onRemove = { onRemoveSource(focusedSource.id) }
                                )
                            }
                        }

                        item(key = "tv_qr_companion") {
                            TvVodQrSyncCard(
                                tvCompanionUrl = tvCompanionUrl,
                                accent = accent,
                                onOpenLargeQr = { showLargeQrModal = true }
                            )
                        }

                        item(key = "tv_saved_repos") {
                            TvVodSavedReposCard(
                                savedRepos = savedVodRepos,
                                accent = accent,
                                onImportSampleRepo = onImportSampleRepo,
                                onRefreshRepo = onRefreshRepo,
                                onRemoveRepo = onRemoveRepo
                            )
                        }

                        item(key = "tv_presets_settings") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("THÊM NHANH NGUỒN MẪU & TÙY CHỌN", color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp)
                                ) {
                                    items(VOD_PRESET_SOURCES, key = { it.baseUrl }) { preset ->
                                        val already = allSources.any {
                                            it.baseUrl.trim().trimEnd('/').equals(preset.baseUrl, ignoreCase = true)
                                        }
                                        TvFocusButton(
                                            label = if (already) "✓ ${preset.name}" else "+ ${preset.name}",
                                            selected = already,
                                            onClick = { onAddPreset(preset) }
                                        )
                                    }
                                    item(key = "tog_failover") {
                                        TvFocusButton(
                                            label = "Dự phòng: ${if (vodAutoFailover) "BẬT" else "TẮT"}",
                                            selected = vodAutoFailover,
                                            onClick = { onToggleAutoFailover(!vodAutoFailover) }
                                        )
                                    }
                                    item(key = "tog_multisearch") {
                                        TvFocusButton(
                                            label = "Tìm đa nguồn: ${if (vodMultiSourceSearch) "BẬT" else "TẮT"}",
                                            selected = vodMultiSourceSearch,
                                            onClick = { onToggleMultiSearch(!vodMultiSourceSearch) }
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "tv_manual_add") {
                            TvVodManualAddCard(
                                newSourceName = newSourceName,
                                newSourceUrl = newSourceUrl,
                                urlProbeResult = urlProbeResult,
                                isProbingUrl = isProbingUrl,
                                syncProto = detectProtocol(newSourceUrl),
                                accent = accent,
                                sourceNameFieldFocus = sourceNameFieldFocus,
                                sourceUrlFieldFocus = sourceUrlFieldFocus,
                                onOpenKeyboard = onOpenKeyboard,
                                onAddSource = onAddSource
                            )
                        }
                    }
                }
            }
        }

        if (showLargeQrModal) {
            TvVodLargeQrDialog(
                qrUrl = tvCompanionUrl?.let { "$it#vod" },
                displayUrl = tvCompanionUrl,
                accent = accent,
                onDismiss = { showLargeQrModal = false }
            )
        }
    }
}

@Composable
private fun TvVodFocusedSourcePanel(
    source: VodApiSource,
    isActive: Boolean,
    health: VodSourceHealth?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    protocolLabel: String,
    isKidsProfile: Boolean = false,
    accent: Color,
    onUse: () -> Unit,
    onPing: () -> Unit,
    onCycleGroup: () -> Unit,
    onToggleAdultMark: (Boolean) -> Unit = {},
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleEnabled: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val isAdult = VodAdultContentFilter.isAdultSource(source)
    M3Surface(
        color = colors.background950,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(tvVodStatusColor(health?.status)))
                    Text(source.name, color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    text = "${source.resolvedGroup.shortLabel} • ${health?.protocolLabel?.ifBlank { protocolLabel } ?: protocolLabel} • ${if ((health?.pingMs ?: -1) > 0) "${health!!.pingMs}ms" else "Chưa đo"} • ${formatTvVodCount(health?.totalItems ?: 0)} phim",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(source.baseUrl, color = colors.textSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item(key = "act_use") {
                    TvFocusButton(label = if (isActive) "✓ Đang dùng" else "Dùng nguồn này", selected = isActive, onClick = onUse)
                }
                item(key = "act_ping") {
                    TvFocusButton(label = "⚡ Kiểm tra", onClick = onPing)
                }
                item(key = "act_group") {
                    TvFocusButton(label = "Nhóm: ${source.resolvedGroup.shortLabel}", onClick = onCycleGroup)
                }
                if (!isKidsProfile) {
                    item(key = "act_adult") {
                        TvFocusButton(
                            label = if (isAdult) "✓ Nguồn 18+ (Bỏ gắn)" else "Đánh dấu 18+",
                            selected = isAdult,
                            onClick = { onToggleAdultMark(!isAdult) }
                        )
                    }
                }
                if (canMoveUp) {
                    item(key = "act_up") { TvFocusButton(label = "▲ Lên", onClick = onMoveUp) }
                }
                if (canMoveDown) {
                    item(key = "act_down") { TvFocusButton(label = "▼ Xuống", onClick = onMoveDown) }
                }
                item(key = "act_toggle") {
                    TvFocusButton(label = if (source.enabled) "Đang bật" else "Đang tắt", onClick = onToggleEnabled)
                }
                item(key = "act_del") {
                    TvFocusButton(label = "Xóa", onClick = onRemove)
                }
            }
        }
    }
}

@Composable
private fun TvVodManualAddCard(
    newSourceName: String,
    newSourceUrl: String,
    urlProbeResult: VodUrlProbeResult?,
    isProbingUrl: Boolean,
    syncProto: String,
    accent: Color,
    sourceNameFieldFocus: FocusRequester,
    sourceUrlFieldFocus: FocusRequester,
    onOpenKeyboard: (String) -> Unit,
    onAddSource: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    M3Surface(
        color = colors.background950,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("+ THÊM URL API / STREMIO ADDON / REPO JSON", color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TvVodFieldTrigger(
                    label = "Tên nguồn",
                    value = newSourceName,
                    placeholder = "Nhấn OK để nhập...",
                    accent = accent,
                    modifier = Modifier.weight(0.35f).focusRequester(sourceNameFieldFocus),
                    onClick = { onOpenKeyboard("name") }
                )
                TvVodFieldTrigger(
                    label = "URL API",
                    value = newSourceUrl,
                    placeholder = "https://phim.nguonc.com/api",
                    accent = accent,
                    modifier = Modifier.weight(0.65f).focusRequester(sourceUrlFieldFocus),
                    onClick = { onOpenKeyboard("url") }
                )
            }
            if (newSourceUrl.isNotBlank()) {
                val probeMsg = when {
                    isProbingUrl -> "Đang tự nhận diện${if (syncProto.isNotBlank()) " ($syncProto)" else ""}..."
                    urlProbeResult?.ok == true -> "✓ Nhận diện: ${urlProbeResult.protocolLabel} • ${urlProbeResult.pingMs}ms • ${formatTvVodCount(urlProbeResult.totalItems)} phim"
                    urlProbeResult != null -> "⚠ ${urlProbeResult.errorMessage ?: "Không đọc được API"}"
                    syncProto.isNotBlank() -> "Nhận diện nhanh: $syncProto"
                    else -> ""
                }
                if (probeMsg.isNotBlank()) {
                    Text(
                        text = probeMsg,
                        color = if (urlProbeResult?.ok == true) Color(0xFF22C55E) else accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            TvFocusButton(label = "Thêm & Dùng ngay", selected = true, onClick = onAddSource)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvVodQrSyncCard(
    tvCompanionUrl: String?,
    accent: Color,
    onOpenLargeQr: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val qrTarget = remember(tvCompanionUrl) { tvCompanionUrl?.let { "$it#vod" } }
    val qrBitmap = remember(qrTarget) {
        qrTarget?.let { QrCodeHelper.generateQrBitmap(it, 220) }
    }
    TvSurface(
        onClick = onOpenLargeQr,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        glow = rememberBrandFocusGlow(accent),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)), shape = RoundedCornerShape(14.dp)),
            focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = RoundedCornerShape(14.dp))
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = accent.copy(alpha = 0.12f),
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (qrBitmap != null) {
                M3Surface(color = Color.White, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(76.dp)) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "QR gửi nguồn từ điện thoại",
                        modifier = Modifier.fillMaxSize().padding(4.dp)
                    )
                }
            } else {
                Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = accent, modifier = Modifier.size(52.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Thêm nguồn bằng Điện thoại (không cần gõ remote)",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Quét mã QR hoặc gửi hàng loạt từ Tab \"Gửi sang TV\" trên app Mobile • Nhấn OK để phóng to QR",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp
                )
                Text(
                    text = tvCompanionUrl ?: "Đang khởi động máy chủ Wi-Fi LAN...",
                    color = accent,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TvVodLargeQrDialog(
    qrUrl: String?,
    displayUrl: String?,
    accent: Color,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val closeFocus = remember { FocusRequester() }
    val qrBitmap = remember(qrUrl) {
        qrUrl?.let { QrCodeHelper.generateQrBitmap(it, 420) }
    }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { closeFocus.requestFocus() }
    }
    BackHandler(enabled = true) { onDismiss() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.84f))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Back || ev.key == Key.Escape)) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, accent),
            modifier = Modifier.widthIn(min = 380.dp, max = 480.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Quét QR bằng Điện thoại",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Dán URL API phim trên trình duyệt điện thoại (cùng Wi-Fi) để thêm thẳng lên TV:",
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center
                )
                if (qrBitmap != null) {
                    M3Surface(color = Color.White, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(232.dp)) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "Mã QR lớn kết nối TV",
                            modifier = Modifier.fillMaxSize().padding(10.dp)
                        )
                    }
                } else {
                    Text("Đang khởi tạo máy chủ Wi-Fi LAN...", color = colors.warning, fontSize = 13.sp)
                }
                Text(
                    text = displayUrl ?: "Chưa có địa chỉ IP Wi-Fi",
                    color = accent,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                TvFocusButton(
                    label = "Đóng (BACK)",
                    selected = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(closeFocus),
                    onClick = onDismiss
                )
            }
        }
    }
}
