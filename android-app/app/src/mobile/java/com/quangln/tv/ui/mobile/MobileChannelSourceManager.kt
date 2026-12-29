package com.quangln.tv.ui.mobile

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NoAdultContent
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.CustomChannelSource
import com.quangln.tv.core.data.M3uParser
import com.quangln.tv.core.data.UserSettings
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import com.quangln.tv.ui.theme.QuanglnExtendedColors

private val AdultCrimson = Color(0xFFE11D48)

@Composable
internal fun MobileChannelSourceManagerCard(
    viewModel: QuanglnViewModel,
    settings: UserSettings,
    onChannelAdded: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current

    // 0 = Link, 1 = File, 2 = Single channel
    var modeTab by remember { mutableIntStateOf(0) }
    var sourceName by remember { mutableStateOf("") }
    var m3uImportUrl by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }
    var customGroup by remember { mutableStateOf("Cá nhân") }
    var customReferer by remember { mutableStateOf("") }
    var customUa by remember { mutableStateOf("") }
    var customIspTag by remember { mutableStateOf("") }
    var markAdult18 by remember { mutableStateOf(false) }

    val standaloneChannels = remember(settings.customChannels) {
        settings.customChannels.filter { it.sourceId.isBlank() }
    }
    val visibleCustomCount = remember(settings.customChannels, settings.customChannelSources) {
        M3uParser.filterVisibleCustomChannels(settings.customChannels, settings.customChannelSources).size
    }
    val enabledSourceCount = remember(settings.customChannelSources) {
        settings.customChannelSources.count { it.enabled }
    }
    val hasAnyAdultHidden = !settings.vodShowAdultContent && (
        settings.customChannelSources.any { it.isAdult18Plus } ||
            settings.customChannels.any { it.isAdult18Plus }
        )

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val displayName = resolveDocumentDisplayName(context, uri)
        val rawText = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        }.getOrElse { err ->
            viewModel.showToast("Không đọc được file: ${err.message}")
            return@rememberLauncherForActivityResult
        }
        viewModel.importM3uFromFileContent(
            fileName = displayName,
            content = rawText,
            sourceName = sourceName,
            ispTag = customIspTag,
            isAdult18Plus = markAdult18
        )
        sourceName = ""
    }

    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Quản lý nguồn kênh (Link / File / M3U8)",
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (settings.customChannelSources.isNotEmpty()) {
                            "$enabledSourceCount/${settings.customChannelSources.size} nguồn đang bật • $visibleCustomCount/${settings.customChannels.size} kênh hiển thị"
                        } else {
                            "${settings.customChannels.size} kênh tự thêm"
                        },
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            if (hasAnyAdultHidden) {
                Surface(
                    color = AdultCrimson.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AdultCrimson.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nội dung 18+ đang tắt — các nguồn/kênh gắn 18+ hiện được ẩn an toàn. Bật \"Hiển thị nội dung 18+\" ở mục Bảo mật bên dưới để xem.",
                        color = Color(0xFFFDA4AF),
                        fontSize = 11.2.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // 3-tab segmented switcher
            Surface(
                color = colors.background950.copy(alpha = 0.65f),
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SourceModeTabPill("Nhập Link", Icons.Rounded.Link, modeTab == 0, Modifier.weight(1f)) { modeTab = 0 }
                    SourceModeTabPill("Nhập File", Icons.Rounded.UploadFile, modeTab == 1, Modifier.weight(1f)) { modeTab = 1 }
                    SourceModeTabPill("Kênh lẻ", Icons.Rounded.Tv, modeTab == 2, Modifier.weight(1f)) { modeTab = 2 }
                }
            }

            when (modeTab) {
                0 -> {
                    OutlinedTextField(
                        value = sourceName,
                        onValueChange = { sourceName = it },
                        label = { Text("Tên nguồn (tùy chọn)") },
                        singleLine = true,
                        colors = channelFieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = m3uImportUrl,
                        onValueChange = { m3uImportUrl = it },
                        label = { Text("Link danh sách (.m3u / .m3u8 / .json)") },
                        singleLine = true,
                        colors = channelFieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                1 -> {
                    OutlinedTextField(
                        value = sourceName,
                        onValueChange = { sourceName = it },
                        label = { Text("Tên nguồn (tùy chọn)") },
                        singleLine = true,
                        colors = channelFieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Hỗ trợ tệp .m3u, .m3u8, .json (Playlist hoặc mảng kênh) và .txt (mỗi dòng 1 link).",
                        color = colors.textSecondary,
                        fontSize = 11.2.sp
                    )
                }
                else -> {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Tên kênh hiển thị") },
                        singleLine = true,
                        colors = channelFieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { customUrl = it },
                        label = { Text("URL (.m3u8 hoặc YouTube Live)") },
                        singleLine = true,
                        colors = channelFieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customGroup,
                            onValueChange = { customGroup = it },
                            label = { Text("Nhóm") },
                            singleLine = true,
                            colors = channelFieldColors(colors),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customReferer,
                            onValueChange = { customReferer = it },
                            label = { Text("Referer") },
                            singleLine = true,
                            colors = channelFieldColors(colors),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = customUa,
                        onValueChange = { customUa = it },
                        label = { Text("User-Agent Header (tùy chọn)") },
                        singleLine = true,
                        colors = channelFieldColors(colors),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Shared ISP tag selector
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "Gắn nhãn nhà mạng / server:",
                    color = colors.textSecondary,
                    fontSize = 11.2.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "" to "Mọi mạng",
                        "vnpt" to "VNPT",
                        "fpt" to "FPT",
                        "viettel" to "Viettel",
                        "home_lan" to "LAN nhà"
                    ).forEach { (tag, label) ->
                        val selected = customIspTag == tag
                        Surface(
                            onClick = { customIspTag = tag },
                            color = if (selected) colors.accent else colors.surface800,
                            shape = RoundedCornerShape(9.dp),
                            border = if (selected) null else BorderStroke(1.dp, colors.borderSubtle)
                        ) {
                            Text(
                                text = label,
                                color = if (selected) colors.onAccent else colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp)
                            )
                        }
                    }
                }
            }

            // Prominent 18+ toggle card
            Surface(
                onClick = { markAdult18 = !markAdult18 },
                color = if (markAdult18) AdultCrimson.copy(alpha = 0.16f) else colors.surface800.copy(alpha = 0.65f),
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(1.dp, if (markAdult18) AdultCrimson.copy(alpha = 0.78f) else colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NoAdultContent,
                        contentDescription = null,
                        tint = if (markAdult18) AdultCrimson else colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (modeTab == 2) "Đánh dấu kênh 18+" else "Đánh dấu nguồn 18+",
                            color = if (markAdult18) Color(0xFFFFE4E6) else colors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tự động gắn nhãn 18+ cho toàn bộ kênh từ nguồn này & ẩn trên Hồ sơ Trẻ em / khi tắt 18+.",
                            color = if (markAdult18) Color(0xFFFDA4AF) else colors.textSecondary,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        )
                    }
                    Switch(
                        checked = markAdult18,
                        onCheckedChange = { markAdult18 = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AdultCrimson,
                            uncheckedTrackColor = colors.surface900
                        )
                    )
                }
            }

            // Primary action button per tab
            when (modeTab) {
                0 -> Button(
                    onClick = {
                        viewModel.importM3uFromUrl(
                            m3uUrl = m3uImportUrl,
                            ispTag = customIspTag,
                            sourceName = sourceName,
                            isAdult18Plus = markAdult18
                        )
                        m3uImportUrl = ""
                        sourceName = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nhập danh sách từ Link", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                1 -> Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chọn file .m3u / .m3u8 / .json từ máy", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                else -> Button(
                    onClick = {
                        val willHide = markAdult18 && !settings.vodShowAdultContent
                        viewModel.addCustomChannel(
                            name = customName,
                            url = customUrl,
                            group = customGroup,
                            referer = customReferer,
                            userAgent = customUa,
                            ispTag = customIspTag,
                            isAdult18Plus = markAdult18
                        )
                        customName = ""
                        customUrl = ""
                        customReferer = ""
                        customUa = ""
                        if (!willHide) onChannelAdded()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (markAdult18 && !settings.vodShowAdultContent) "Thêm kênh 18+" else "Thêm vào danh sách & Phát ngay",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Managed Imported Sources list
            if (settings.customChannelSources.isNotEmpty()) {
                HorizontalDivider(color = colors.borderSubtle)
                Text(
                    text = "Nguồn kênh đã nhập (${settings.customChannelSources.size})",
                    color = colors.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    settings.customChannelSources.forEach { src ->
                        ManagedChannelSourceRow(
                            source = src,
                            onSetEnabled = { next -> viewModel.setCustomChannelSourceEnabled(src.id, next) },
                            onToggleAdult = { viewModel.toggleCustomChannelSourceAdult(src.id) },
                            onRefresh = { viewModel.refreshCustomChannelSource(src.id) },
                            onDelete = { viewModel.deleteCustomChannelSource(src.id) }
                        )
                    }
                }
            }

            // Standalone custom channels list
            if (standaloneChannels.isNotEmpty()) {
                HorizontalDivider(color = colors.borderSubtle)
                Text(
                    text = "Kênh tự thêm lẻ (${standaloneChannels.size})",
                    color = colors.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    standaloneChannels.forEach { ch ->
                        StandaloneCustomChannelRow(
                            channel = ch,
                            onToggleAdult = { viewModel.toggleCustomChannelAdult(ch.id) },
                            onDelete = { viewModel.deleteCustomChannel(ch.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceModeTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) colors.accent else Color.Transparent,
        shape = RoundedCornerShape(9.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.onAccent else colors.textSecondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = if (selected) colors.onAccent else colors.textPrimary,
                fontSize = 11.2.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ManagedChannelSourceRow(
    source: CustomChannelSource,
    onSetEnabled: (Boolean) -> Unit,
    onToggleAdult: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = if (source.enabled) colors.surface800.copy(alpha = 0.7f) else colors.surface800.copy(alpha = 0.35f),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(
            1.dp,
            when {
                !source.enabled -> colors.borderSubtle.copy(alpha = 0.6f)
                source.isAdult18Plus -> AdultCrimson.copy(alpha = 0.50f)
                else -> colors.borderSubtle
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = if (source.kind == "file") Color(0xFF6366F1).copy(alpha = 0.2f) else colors.accent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (source.kind == "file") "FILE" else "LINK",
                        color = if (source.kind == "file") Color(0xFFA5B4FC) else colors.accent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = source.name,
                            color = if (source.enabled) colors.textPrimary else colors.textSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!source.enabled) {
                            Surface(color = colors.borderSubtle.copy(alpha = 0.7f), shape = RoundedCornerShape(5.dp)) {
                                Text(
                                    text = "Đang tắt",
                                    color = colors.textSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (source.isAdult18Plus) {
                            Surface(color = AdultCrimson, shape = RoundedCornerShape(5.dp)) {
                                Text(
                                    text = "18+",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    val meta = buildString {
                        append("${source.channelCount} kênh")
                        if (!source.enabled) append(" • Đã ẩn")
                        val origin = if (source.kind == "file") source.fileName else source.url
                        if (origin.isNotBlank()) append(" • ${origin.take(36)}")
                    }
                    Text(
                        text = meta,
                        color = colors.textSecondary,
                        fontSize = 10.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = source.enabled,
                    onCheckedChange = onSetEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onToggleAdult,
                    color = if (source.isAdult18Plus) AdultCrimson.copy(alpha = 0.22f) else colors.surface900,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (source.isAdult18Plus) AdultCrimson else colors.borderSubtle)
                ) {
                    Text(
                        text = if (source.isAdult18Plus) "18+ (Đang gắn)" else "Gắn 18+",
                        color = if (source.isAdult18Plus) Color(0xFFFFE4E6) else colors.textPrimary,
                        fontSize = 10.8.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                if (source.kind == "url") {
                    Surface(
                        onClick = onRefresh,
                        color = colors.surface900,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = colors.accent, modifier = Modifier.size(13.dp))
                            Text("Tải lại", color = colors.textPrimary, fontSize = 10.8.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onDelete,
                    color = AdultCrimson.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AdultCrimson.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(13.dp))
                        Text("Xóa", color = Color(0xFFFDA4AF), fontSize = 10.8.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun StandaloneCustomChannelRow(
    channel: Channel,
    onToggleAdult: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface800.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (channel.isAdult18Plus) AdultCrimson.copy(alpha = 0.45f) else colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = channel.name,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (channel.isAdult18Plus) {
                        Surface(color = AdultCrimson, shape = RoundedCornerShape(4.dp)) {
                            Text(
                                text = "18+",
                                color = Color.White,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = channel.group,
                    color = colors.textSecondary,
                    fontSize = 10.2.sp,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = onToggleAdult,
                border = BorderStroke(1.dp, if (channel.isAdult18Plus) AdultCrimson else colors.borderSubtle),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Text(
                    text = if (channel.isAdult18Plus) "Gỡ 18+" else "18+",
                    color = if (channel.isAdult18Plus) Color(0xFFFDA4AF) else colors.textPrimary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Surface(
                onClick = onDelete,
                color = AdultCrimson.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Xóa kênh", tint = Color(0xFFFDA4AF), modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun channelFieldColors(colors: QuanglnExtendedColors) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = colors.accent,
    unfocusedBorderColor = colors.borderSubtle,
    focusedTextColor = colors.textPrimary,
    unfocusedTextColor = colors.textPrimary,
    focusedLabelColor = colors.accent,
    unfocusedLabelColor = colors.textSecondary,
    cursorColor = colors.accent
)

private fun resolveDocumentDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: (uri.lastPathSegment?.substringAfterLast('/') ?: "playlist.m3u")
}
