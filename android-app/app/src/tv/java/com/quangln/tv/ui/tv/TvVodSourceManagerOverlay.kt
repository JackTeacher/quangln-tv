package com.quangln.tv.ui.tv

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import com.quangln.tv.core.network.QrCodeHelper
import com.quangln.tv.core.vod.VOD_PRESET_SOURCES
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodHealthStatus
import com.quangln.tv.core.vod.VodPresetSource
import com.quangln.tv.core.vod.VodSourceHealth
import com.quangln.tv.core.vod.VodUrlProbeResult
import com.quangln.tv.ui.theme.LocalQuanglnColors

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
    accent: Color,
    sourceFirstFocus: FocusRequester,
    sourceNameFieldFocus: FocusRequester,
    sourceUrlFieldFocus: FocusRequester,
    detectProtocol: (String) -> String,
    onSelectSource: (String) -> Unit,
    onCheckAllHealth: () -> Unit,
    onCheckSingleHealth: (VodApiSource) -> Unit,
    onMoveSource: (String, Int) -> Unit,
    onToggleEnabled: (String) -> Unit,
    onRemoveSource: (String) -> Unit,
    onAddPreset: (VodPresetSource) -> Unit,
    onToggleAutoFailover: (Boolean) -> Unit,
    onToggleMultiSearch: (Boolean) -> Unit,
    onOpenKeyboard: (String) -> Unit,
    onAddSource: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var focusedIndex by remember(allSources.size) {
        val activeIdx = allSources.indexOfFirst { it.id == activeSourceId }.coerceAtLeast(0)
        mutableIntStateOf(activeIdx.coerceIn(0, (allSources.size - 1).coerceAtLeast(0)))
    }
    val focusedSource = allSources.getOrNull(focusedIndex) ?: allSources.firstOrNull()
    val customSources = remember(allSources) { allSources.filterNot { it.isBuiltIn } }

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
                            label = if (isCheckingHealth) "Đang ping..." else "⚡ Kiểm tra tất cả",
                            onClick = onCheckAllHealth
                        )
                        TvFocusButton(
                            label = "Đóng (BACK)",
                            onClick = onDismiss
                        )
                    }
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
                        itemsIndexed(allSources, key = { _, src -> "tv_src_${src.id}" }) { idx, src ->
                            val isActive = src.id == activeSourceId
                            val isSelected = idx == focusedIndex
                            val h = healthMap[src.id]
                            val proto = h?.protocolLabel?.ifBlank { detectProtocol(src.baseUrl) }
                                ?: detectProtocol(src.baseUrl).ifBlank { if (src.isBuiltIn) "Archive" else "API" }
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
                                    focusedContainerColor = Color(0xFF1E1B4B)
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
                                    M3Surface(color = accent.copy(alpha = 0.2f), shape = RoundedCornerShape(5.dp)) {
                                        Text(
                                            text = proto,
                                            color = accent,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // RIGHT PANEL: Details, Quick Actions, Presets, Manual Add + QR LAN Sync
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        if (focusedSource != null) {
                            item(key = "tv_focused_detail") {
                                TvVodFocusedSourcePanel(
                                    source = focusedSource,
                                    isActive = focusedSource.id == activeSourceId,
                                    health = healthMap[focusedSource.id],
                                    canMoveUp = !focusedSource.isBuiltIn && customSources.indexOfFirst { it.id == focusedSource.id } > 0,
                                    canMoveDown = !focusedSource.isBuiltIn && customSources.indexOfFirst { it.id == focusedSource.id } in 0 until (customSources.size - 1),
                                    protocolLabel = detectProtocol(focusedSource.baseUrl).ifBlank { if (focusedSource.isBuiltIn) "Archive" else "REST" },
                                    accent = accent,
                                    onUse = { onSelectSource(focusedSource.id) },
                                    onPing = { onCheckSingleHealth(focusedSource) },
                                    onMoveUp = { onMoveSource(focusedSource.id, -1) },
                                    onMoveDown = { onMoveSource(focusedSource.id, 1) },
                                    onToggleEnabled = { onToggleEnabled(focusedSource.id) },
                                    onRemove = { onRemoveSource(focusedSource.id) }
                                )
                            }
                        }

                        item(key = "tv_presets_settings") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("THÊM NHANH NGUỒN MẪU & TÙY CHỌN", color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VOD_PRESET_SOURCES.forEach { preset ->
                                        val already = allSources.any {
                                            it.baseUrl.trim().trimEnd('/').equals(preset.baseUrl, ignoreCase = true)
                                        }
                                        TvFocusButton(
                                            label = if (already) "✓ ${preset.name}" else "+ ${preset.name}",
                                            selected = already,
                                            onClick = { onAddPreset(preset) }
                                        )
                                    }
                                    TvFocusButton(
                                        label = "Dự phòng: ${if (vodAutoFailover) "BẬT" else "TẮT"}",
                                        selected = vodAutoFailover,
                                        onClick = { onToggleAutoFailover(!vodAutoFailover) }
                                    )
                                    TvFocusButton(
                                        label = "Tìm đa nguồn: ${if (vodMultiSourceSearch) "BẬT" else "TẮT"}",
                                        selected = vodMultiSourceSearch,
                                        onClick = { onToggleMultiSearch(!vodMultiSourceSearch) }
                                    )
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

                        item(key = "tv_qr_companion") {
                            TvVodQrSyncCard(tvCompanionUrl = tvCompanionUrl, accent = accent)
                        }
                    }
                }
            }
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
    accent: Color,
    onUse: () -> Unit,
    onPing: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleEnabled: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    M3Surface(
        color = colors.background950,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(tvVodStatusColor(health?.status)))
                    Text(source.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    text = "${health?.protocolLabel?.ifBlank { protocolLabel } ?: protocolLabel} • ${if ((health?.pingMs ?: -1) > 0) "${health!!.pingMs}ms" else "Chưa đo"} • ${formatTvVodCount(health?.totalItems ?: 0)} phim",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(source.baseUrl, color = colors.textSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvFocusButton(label = if (isActive) "✓ Đang dùng" else "Dùng nguồn này", selected = isActive, onClick = onUse)
                TvFocusButton(label = "⚡ Kiểm tra", onClick = onPing)
                if (canMoveUp) TvFocusButton(label = "▲ Lên", onClick = onMoveUp)
                if (canMoveDown) TvFocusButton(label = "▼ Xuống", onClick = onMoveDown)
                if (!source.isBuiltIn) {
                    TvFocusButton(label = if (source.enabled) "Đang bật" else "Đang tắt", onClick = onToggleEnabled)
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
            Text("+ THÊM URL API THỦ CÔNG (MACCMS / KKPHIM / NGUỒN C)", color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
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

@Composable
private fun TvVodQrSyncCard(tvCompanionUrl: String?, accent: Color) {
    val colors = LocalQuanglnColors.current
    val qrBitmap = remember(tvCompanionUrl) {
        tvCompanionUrl?.let { QrCodeHelper.generateQrBitmap(it, 220) }
    }
    M3Surface(
        color = accent.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (qrBitmap != null) {
                M3Surface(color = Color.White, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(84.dp)) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "QR gửi nguồn từ điện thoại",
                        modifier = Modifier.fillMaxSize().padding(5.dp)
                    )
                }
            } else {
                Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = accent, modifier = Modifier.size(56.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Thêm nguồn bằng Điện thoại (không cần gõ remote)",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Quét mã QR hoặc gửi hàng loạt từ Tab \"Gửi sang TV\" trên app Mobile cùng Wi-Fi.",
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
