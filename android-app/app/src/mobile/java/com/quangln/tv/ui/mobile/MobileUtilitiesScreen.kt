package com.quangln.tv.ui.mobile

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.quangln.tv.ui.shared.LunarCalendarUtil
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
fun MobileUtilitiesScreen(
    viewModel: QuanglnViewModel,
    onOpenPlayer: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val isRefreshingWeather by viewModel.isRefreshingWeather.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()
    val uiState by viewModel.coordinator.uiState.collectAsStateWithLifecycle()
    val speedtestStatus by viewModel.speedtestStatus.collectAsStateWithLifecycle()
    val probeResults by viewModel.streamProbeResults.collectAsStateWithLifecycle()
    val isProbing by viewModel.isProbingStreams.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val discoveredTvs by viewModel.discoveredTvs.collectAsStateWithLifecycle()
    val isDiscoveringTvs by viewModel.isDiscoveringTvs.collectAsStateWithLifecycle()
    val lastConnectedTvUrl by viewModel.lastConnectedTvUrl.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()

    val lunar = remember { LunarCalendarUtil.getTodayLunar() }
    val activeSlot = uiState.slotStates.firstOrNull()
    val activeChannel = activeSlot?.channel
    var noteInput by remember { mutableStateOf("") }
    var reminderTimeInput by remember { mutableStateOf("19:00") }
    var reminderTitleInput by remember { mutableStateOf("") }
    var tvAddressInput by remember { mutableStateOf(lastConnectedTvUrl) }
    var remoteChannelQuery by remember { mutableStateOf("") }
    var showTvQrScanner by remember { mutableStateOf(false) }
    var hasCoarseLocation by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCoarseLocation = granted
        if (granted) {
            viewModel.refreshWeather(showFeedback = true)
        } else {
            viewModel.showToast("Vẫn tự động cập nhật thời tiết qua khu vực mạng")
            viewModel.refreshWeather(showFeedback = false)
        }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    if (showTvQrScanner) {
        MobileQrScannerOverlay(
            accent = colors.accent,
            onQrScanned = { scanned ->
                showTvQrScanner = false
                tvAddressInput = scanned.trim()
                viewModel.showToast("Đã quét địa chỉ Android TV")
            },
            onDismiss = { showTvQrScanner = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
    ) {
        if (onBack != null) {
            Surface(
                color = colors.surface900.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, colors.borderSubtle.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = colors.textPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Trung Tâm Tiện Ích",
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Thời tiết • Hẹn ngủ • Speedtest • DVR",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = { viewModel.toggleLightDarkTheme(colors.isDark) },
                        color = colors.surface800,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Đổi Sáng/Tối",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (colors.isDark) "Sáng" else "Tối",
                                color = colors.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 860.dp)
                    .fillMaxSize()
                    .then(if (onBack == null) Modifier.statusBarsPadding() else Modifier),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 8.dp,
                    bottom = 148.dp + navBarBottom
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            if (onBack == null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Trung Tâm Tiện Ích",
                                color = colors.textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Thời tiết thực • Hẹn giờ ngủ • Đo nguồn phát • DVR & PNG",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = { viewModel.toggleLightDarkTheme(colors.isDark) },
                            color = colors.surface900,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.borderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = "Đổi Sáng/Tối",
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (colors.isDark) "Sáng" else "Tối",
                                    color = colors.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

        // LIVE WEATHER & LUNAR CALENDAR CARD
        item {
            MobileUtilitiesWeatherCard(
                liveWeather = liveWeather,
                lunar = lunar,
                isRefreshingWeather = isRefreshingWeather,
                hasCoarseLocation = hasCoarseLocation,
                onRefresh = { viewModel.refreshWeather(showFeedback = true) },
                onRequestLocation = {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            )
        }

        // SLEEP TIMER & AUDIO-ONLY RADIO MODE
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = colors.warning, modifier = Modifier.size(18.dp))
                            Text("Hẹn giờ Ngủ & Nghe Radio nền", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        if (sleepRemaining > 0) {
                            val mm = sleepRemaining / 60
                            val ss = sleepRemaining % 60
                            Text(
                                text = "%02d:%02d".format(mm, ss),
                                color = colors.warning,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Tắt", 15 to "15p", 30 to "30p", 45 to "45p", 60 to "60p", 90 to "90p").forEach { (mins, lbl) ->
                            val sel = settings.sleepTimerMinutes == mins && (mins == 0 || sleepRemaining > 0)
                            Surface(
                                onClick = { viewModel.setSleepTimer(mins) },
                                color = if (sel) colors.accent else colors.surface800,
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (sel) colors.onAccent else colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .padding(vertical = 8.dp)
                                        .fillMaxWidth(),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    if (sleepRemaining > 0) {
                        OutlinedButton(
                            onClick = { viewModel.extendSleepTimer(10) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Gia hạn thêm +10 phút", color = colors.warning, maxLines = 1, softWrap = false)
                        }
                    }

                    Surface(color = colors.surface800, shape = RoundedCornerShape(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("Nghe nền không hình (Audio-Only)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("Tiết kiệm pin khi nghe thời sự & radio", color = colors.textSecondary, fontSize = 11.sp)
                                }
                            }
                            Switch(
                                checked = uiState.isAudioOnly,
                                onCheckedChange = { viewModel.toggleAudioOnly() },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent)
                            )
                        }
                    }
                }
            }
        }

        // SPEEDTEST & LIVE STREAM HEALTH PROBE
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        Text("Kiểm tra Mạng & Nguồn kênh", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.runSpeedtest() },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Đo tốc độ", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { viewModel.probeActiveChannelStreams() },
                            enabled = !isProbing && activeChannel != null,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Sensors, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isProbing) "Đang kiểm tra..." else "Đo nguồn kênh",
                                color = colors.accent,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = speedtestStatus,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    if (activeChannel != null) {
                        Text(
                            text = "Kênh đang chọn: ${activeChannel.name} (${activeChannel.streams.size} luồng)",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                        probeResults.values.sortedBy { it.streamIndex }.forEach { res ->
                            Surface(color = colors.surface800, shape = RoundedCornerShape(9.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${res.streamIndex + 1} ${res.label}",
                                        color = colors.textPrimary,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = res.statusText,
                                        color = if (res.ok) colors.success else colors.danger,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // DVR RECORDINGS (PLAYABLE IN EXOPLAYER) + SNAPSHOT GALLERY
        item {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, tint = colors.danger, modifier = Modifier.size(16.dp))
                        Text("Bản ghi DVR (${settings.dvrRecords.size})", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.toggleDvr(0) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, tint = colors.danger, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (activeSlot?.isRecording == true) "Dừng DVR" else "Ghi DVR",
                                color = colors.danger,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.captureSnapshot(0) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Chụp PNG",
                                color = colors.accent,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (settings.dvrRecords.isEmpty()) {
                        Text(
                            text = "Chưa có bản ghi DVR. Nhấn Ghi DVR để lưu luồng MPEG-TS trực tiếp về máy và phát lại offline.",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        settings.dvrRecords.forEach { rec ->
                            Surface(color = colors.surface800, shape = RoundedCornerShape(10.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${rec.channelName} • ${rec.title}",
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${rec.createdAt} • ${rec.sizeBytes / 1024} KB",
                                            color = colors.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.playDvrRecord(rec)
                                            onOpenPlayer()
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Phát DVR", tint = colors.accent)
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteDvrRecord(rec) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = colors.danger)
                                    }
                                }
                            }
                        }
                    }

                    if (snapshots.isNotEmpty()) {
                        Text("Ảnh chụp PNG (${snapshots.size})", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(snapshots, key = { it.id }) { snap ->
                                Surface(color = colors.surface800, shape = RoundedCornerShape(10.dp)) {
                                    Column(modifier = Modifier.padding(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        AsyncImage(
                                            model = snap.filePathOrUri,
                                            contentDescription = snap.channelName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 140.dp, height = 78.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Text(
                                            text = snap.channelName,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = snap.createdAt,
                                            color = colors.textSecondary,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // QUICK NOTES
        item {
            MobileUtilitiesNotesCard(
                notes = settings.notes,
                noteInput = noteInput,
                onNoteInputChange = { noteInput = it },
                onSaveNote = {
                    viewModel.addNote(noteInput)
                    noteInput = ""
                },
                onDeleteNote = { viewModel.deleteNote(it) }
            )
        }

        // PROGRAM REMINDERS
        item {
            val targetCh = activeChannel ?: allChannels.firstOrNull()
            MobileUtilitiesRemindersCard(
                targetChannelName = targetCh?.name ?: "VTV1 HD",
                reminders = settings.reminders,
                reminderTimeInput = reminderTimeInput,
                onTimeChange = { if (it.length <= 5) reminderTimeInput = it },
                reminderTitleInput = reminderTitleInput,
                onTitleChange = { reminderTitleInput = it },
                onAddReminder = {
                    if (targetCh != null) {
                        viewModel.addScheduledReminder(targetCh, reminderTimeInput, reminderTitleInput, autoSwitch = true)
                        reminderTitleInput = ""
                    }
                },
                onDeleteReminder = { viewModel.deleteReminder(it) }
            )
        }

        // COMPANION REMOTE & WIFI QR SYNC TO ANDROID TV
        item {
            MobileUtilitiesTvCompanionCard(
                discoveredTvs = discoveredTvs,
                isDiscoveringTvs = isDiscoveringTvs,
                tvAddressInput = tvAddressInput,
                onTvAddressChange = { tvAddressInput = it },
                activeChannelName = activeChannel?.name,
                remoteChannelQuery = remoteChannelQuery,
                onRemoteChannelQueryChange = { remoteChannelQuery = it },
                onDiscover = { viewModel.discoverTvsOnLan() },
                onCastCurrentChannel = {
                    viewModel.castCurrentChannelToTv(tvAddressInput, pausePhoneOnSuccess = true)
                },
                onSendRemoteCommand = { action, value ->
                    viewModel.sendTvRemoteCommand(tvAddressInput, action, value)
                },
                onSyncConfig = { viewModel.syncConfigToTv(tvAddressInput) },
                onScanQr = { showTvQrScanner = true }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun MobileUtilitiesWeatherCard(
    liveWeather: com.quangln.tv.core.data.WeatherInfo,
    lunar: com.quangln.tv.ui.shared.LunarDateInfo,
    isRefreshingWeather: Boolean,
    hasCoarseLocation: Boolean,
    onRefresh: () -> Unit,
    onRequestLocation: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = colors.warning, modifier = Modifier.size(19.dp))
                    Text(
                        text = "Thời tiết thực & Lịch Âm",
                        color = colors.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !isRefreshingWeather,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Làm mới thời tiết",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = liveWeather.cityName,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val feelsText = liveWeather.feelsLikeC?.let { " • Cảm giác ${it}°C" }.orEmpty()
                    Text(
                        text = "${liveWeather.description}$feelsText",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metricsText = buildString {
                        liveWeather.humidityPercent?.let { append("Độ ẩm $it% • ") }
                        liveWeather.windKmh?.let { append("Gió $it km/h • ") }
                        append(liveWeather.aqiLabel)
                    }
                    Text(
                        text = metricsText,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = liveWeather.tempDisplay,
                    color = colors.accent,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Surface(
                color = colors.surface800,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = colors.warning, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Âm lịch hôm nay: ${lunar.day}/${lunar.month}${if (lunar.isLeap) " (Nhuận)" else ""} năm ${lunar.canChiYear}",
                            color = colors.warning,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = "Giờ Hoàng Đạo: ${lunar.hoangDaoHours}",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Surface(
                color = colors.surface800,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tự động theo khu vực hiện tại",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { if (hasCoarseLocation) onRefresh() else onRequestLocation() },
                        enabled = !isRefreshingWeather,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = when {
                                isRefreshingWeather -> "Đang định vị..."
                                hasCoarseLocation -> "Cập nhật vị trí"
                                else -> "Định vị GPS"
                            },
                            color = colors.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UtilitiesCardHeader(
    icon: ImageVector,
    title: String,
    iconTint: Color = LocalQuanglnColors.current.accent,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = iconTint.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            text = title,
            color = colors.textPrimary,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
private fun MobileUtilitiesNotesCard(
    notes: List<com.quangln.tv.core.data.QuickNote>,
    noteInput: String,
    onNoteInputChange: (String) -> Unit,
    onSaveNote: () -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UtilitiesCardHeader(
                icon = Icons.AutoMirrored.Rounded.NoteAdd,
                title = "Ghi chú nhanh khi xem TV (${notes.size})"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = onNoteInputChange,
                    placeholder = { Text("Ghi nhanh tỷ số, công thức...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = utilitiesTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onSaveNote,
                    enabled = noteInput.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Lưu", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
                }
            }

            if (notes.isEmpty()) {
                Text(
                    text = "Chưa có ghi chú nào. Ghi lại nhanh khi đang xem kênh yêu thích.",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp
                )
            } else {
                notes.forEach { note ->
                    Surface(color = colors.surface800, shape = RoundedCornerShape(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${note.channelName} • ${note.timeLabel}", color = colors.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                Text(note.text, color = colors.textPrimary, fontSize = 12.5.sp)
                            }
                            IconButton(
                                onClick = { onDeleteNote(note.id) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa ghi chú", tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun utilitiesTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalQuanglnColors.current.accent,
    unfocusedBorderColor = LocalQuanglnColors.current.borderSubtle,
    focusedTextColor = LocalQuanglnColors.current.textPrimary,
    unfocusedTextColor = LocalQuanglnColors.current.textPrimary,
    focusedPlaceholderColor = LocalQuanglnColors.current.textSecondary,
    unfocusedPlaceholderColor = LocalQuanglnColors.current.textSecondary,
    focusedLabelColor = LocalQuanglnColors.current.accent,
    unfocusedLabelColor = LocalQuanglnColors.current.textSecondary
)

@Composable
private fun MobileUtilitiesRemindersCard(
    targetChannelName: String,
    reminders: List<com.quangln.tv.core.data.ProgramReminder>,
    reminderTimeInput: String,
    onTimeChange: (String) -> Unit,
    reminderTitleInput: String,
    onTitleChange: (String) -> Unit,
    onAddReminder: () -> Unit,
    onDeleteReminder: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            UtilitiesCardHeader(
                icon = Icons.Rounded.Alarm,
                title = "Nhắc giờ phát sóng (${reminders.size})"
            )
            Surface(
                color = colors.surface800,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Kênh hẹn giờ: $targetChannelName • Tự mở đúng giờ hàng ngày",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            UtilitiesReminderFormRow(
                reminderTimeInput = reminderTimeInput,
                onTimeChange = onTimeChange,
                reminderTitleInput = reminderTitleInput,
                onTitleChange = onTitleChange,
                onAddReminder = onAddReminder
            )
            reminders.forEach { rem ->
                UtilitiesReminderItemRow(rem = rem, onDeleteReminder = onDeleteReminder)
            }
        }
    }
}

@Composable
private fun UtilitiesReminderFormRow(
    reminderTimeInput: String,
    onTimeChange: (String) -> Unit,
    reminderTitleInput: String,
    onTitleChange: (String) -> Unit,
    onAddReminder: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val tfColors = utilitiesTextFieldColors()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Row 1: Smart time input + 1-tap preset chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = reminderTimeInput,
                onValueChange = onTimeChange,
                label = { Text("Giờ", fontSize = 11.sp) },
                placeholder = { Text("19:00") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = tfColors,
                modifier = Modifier.width(92.dp)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("19:00", "20:00", "21:00", "22:00").forEach { preset ->
                    val selected = reminderTimeInput == preset
                    Surface(
                        onClick = { onTimeChange(preset) },
                        color = if (selected) colors.accent else colors.surface800,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle)
                    ) {
                        Text(
                            text = preset,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
        // Row 2: Wide program title + balanced action button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = reminderTitleInput,
                onValueChange = onTitleChange,
                placeholder = {
                    Text(
                        text = "Tên chương trình (VD: Thời sự)...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = tfColors,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onAddReminder,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.height(52.dp)
            ) {
                Text("Hẹn giờ", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun UtilitiesReminderItemRow(
    rem: com.quangln.tv.core.data.ProgramReminder,
    onDeleteReminder: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(color = colors.surface800, shape = RoundedCornerShape(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${rem.slotLabel} • ${rem.channelName}", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(rem.title, color = colors.textPrimary, fontSize = 12.5.sp)
            }
            IconButton(
                onClick = { onDeleteReminder(rem.key) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = colors.danger, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun MobileUtilitiesTvCompanionCard(
    discoveredTvs: List<com.quangln.tv.core.network.DiscoveredTv>,
    isDiscoveringTvs: Boolean,
    tvAddressInput: String,
    onTvAddressChange: (String) -> Unit,
    activeChannelName: String?,
    remoteChannelQuery: String,
    onRemoteChannelQueryChange: (String) -> Unit,
    onDiscover: () -> Unit,
    onCastCurrentChannel: () -> Unit,
    onSendRemoteCommand: (action: String, value: String) -> Unit,
    onSyncConfig: () -> Unit,
    onScanQr: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val tfColors = utilitiesTextFieldColors()
    val parsedPin = com.quangln.tv.core.network.MobileCompanionClient.extractPairingPin(tvAddressInput)
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            UtilitiesCardHeader(
                icon = Icons.Rounded.CastConnected,
                title = "Remote & Kết nối Android TV",
                trailing = {
                    Surface(
                        color = if (parsedPin.isNotEmpty()) colors.success.copy(alpha = 0.16f) else colors.surface800,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (parsedPin.isNotEmpty()) colors.success.copy(alpha = 0.45f) else colors.borderSubtle
                        )
                    ) {
                        Text(
                            text = if (parsedPin.isNotEmpty()) "PIN $parsedPin" else "LAN Wi-Fi",
                            color = if (parsedPin.isNotEmpty()) colors.success else colors.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            )

            // Wide, non-squished discovery + QR scan row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDiscover,
                    enabled = !isDiscoveringTvs,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Sensors, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isDiscoveringTvs) "Đang tìm..." else "Tìm TV Wi-Fi",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onScanQr,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Quét QR TV",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (discoveredTvs.isNotEmpty()) {
                UtilitiesDiscoveredTvChips(
                    discoveredTvs = discoveredTvs,
                    tvAddressInput = tvAddressInput,
                    onTvAddressChange = onTvAddressChange
                )
            }

            OutlinedTextField(
                value = tvAddressInput,
                onValueChange = onTvAddressChange,
                label = { Text("Địa chỉ IP / QR của Android TV", fontSize = 11.5.sp) },
                placeholder = { Text("http://192.168.1.x:8788/?pin=...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )

            if (activeChannelName != null) {
                Button(
                    onClick = onCastCurrentChannel,
                    enabled = tvAddressInput.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CastConnected, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "Phát lên TV: $activeChannelName",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            UtilitiesRemoteButtonsRow(onSendRemoteCommand = onSendRemoteCommand)

            UtilitiesRemoteSearchRow(
                remoteChannelQuery = remoteChannelQuery,
                onRemoteChannelQueryChange = onRemoteChannelQueryChange,
                onSendChannel = { onSendRemoteCommand("select_channel", remoteChannelQuery) }
            )

            Button(
                onClick = onSyncConfig,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accentSecondary, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "Đồng bộ Yêu thích, PIN & M3U",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UtilitiesDiscoveredTvChips(
    discoveredTvs: List<com.quangln.tv.core.network.DiscoveredTv>,
    tvAddressInput: String,
    onTvAddressChange: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(discoveredTvs, key = { it.baseUrl }) { tv ->
            val targetUrl = if (tv.pairingPin.isNotBlank()) "${tv.baseUrl}/?pin=${tv.pairingPin}" else tv.baseUrl
            val selected = tvAddressInput == targetUrl || tvAddressInput == tv.baseUrl
            Surface(
                onClick = { onTvAddressChange(targetUrl) },
                color = if (selected) colors.accent else colors.surface800,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle)
            ) {
                Text(
                    text = "${tv.name} (${tv.ip})",
                    color = if (selected) colors.onAccent else colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun UtilitiesRemoteButtonsRow(
    onSendRemoteCommand: (action: String, value: String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UtilitiesRemoteKeyTile(
            icon = Icons.Rounded.SkipPrevious,
            label = "Kênh trước",
            modifier = Modifier.weight(1f),
            onClick = { onSendRemoteCommand("zap_up", "") }
        )
        UtilitiesRemoteKeyTile(
            icon = Icons.Rounded.PlayArrow,
            label = "Phát / Dừng",
            modifier = Modifier.weight(1f),
            onClick = { onSendRemoteCommand("play_pause", "") }
        )
        UtilitiesRemoteKeyTile(
            icon = Icons.Rounded.SkipNext,
            label = "Kênh sau",
            modifier = Modifier.weight(1f),
            onClick = { onSendRemoteCommand("zap_down", "") }
        )
    }
}

@Composable
private fun UtilitiesRemoteKeyTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = colors.surface800,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun UtilitiesRemoteSearchRow(
    remoteChannelQuery: String,
    onRemoteChannelQueryChange: (String) -> Unit,
    onSendChannel: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val tfColors = utilitiesTextFieldColors()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = remoteChannelQuery,
            onValueChange = onRemoteChannelQueryChange,
            placeholder = { Text("Gõ tên kênh...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = tfColors,
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = onSendChannel,
            enabled = remoteChannelQuery.isNotBlank(),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier.height(52.dp)
        ) {
            Text("Mở TV", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, softWrap = false)
        }
    }
}
