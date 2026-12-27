package com.quangln.tv.ui.mobile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.player.LiveAsrEngine
import com.quangln.tv.core.vod.VodDubbingConfig
import com.quangln.tv.core.vod.VodSubtitleSourceType
import com.quangln.tv.core.vod.VodVoiceEngine
import com.quangln.tv.core.vod.VodVoiceGenderMode
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlin.math.abs

@Composable
fun MobileVodSubtitleModal(
    viewModel: QuanglnViewModel,
    movieTitle: String,
    movieYear: String,
    movieOriginalTitle: String = "",
    episodeLabel: String,
    accent: Color,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val subState by viewModel.vodSubtitleState.collectAsStateWithLifecycle()
    val voicesState by viewModel.dubbingVoicesState.collectAsStateWithLifecycle()
    val lastTvUrl by viewModel.lastConnectedTvUrl.collectAsStateWithLifecycle()
    val cfg = settings.vodDubbingConfig

    var customSubUrl by remember { mutableStateOf("") }
    var elevenKey by remember(cfg.elevenLabsApiKey) { mutableStateOf(cfg.elevenLabsApiKey) }
    var elevenVoice by remember(cfg.elevenLabsVoiceId) { mutableStateOf(cfg.elevenLabsVoiceId) }
    var customTtsEndpoint by remember(cfg.customTtsUrl) { mutableStateOf(cfg.customTtsUrl) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().toString(Charsets.UTF_8)
                }.orEmpty()
            }.onSuccess { text ->
                if (text.isNotBlank()) {
                    val label = uri.lastPathSegment?.substringAfterLast('/') ?: "Tệp phụ đề"
                    viewModel.loadVodSubtitleText(text, label)
                }
            }
        }
    }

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
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Đóng", tint = colors.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Phụ đề Việt & Thuyết minh AI",
                        color = colors.textPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (subState.selectedTrackLabel.isNotBlank()) {
                            "${subState.selectedTrackLabel} (${subState.cues.size} dòng)"
                        } else {
                            movieTitle
                        },
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // SECTION 1: VIETSUB
                item(key = "sec_sub") {
                    Text("1. PHỤ ĐỀ TIẾNG VIỆT (VIETSUB)", color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }

                item(key = "sub_toggles") {
                    Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            VodSubSwitchRow(
                                label = "Hiển thị phụ đề tiếng Việt",
                                checked = cfg.subtitlesEnabled,
                                accent = accent,
                                onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(subtitlesEnabled = on) } }
                            )
                            VodSubSwitchRow(
                                label = "Tự động dịch phụ đề ngoại ngữ sang Tiếng Việt",
                                checked = cfg.autoTranslateForeignSub,
                                accent = accent,
                                onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(autoTranslateForeignSub = on) } }
                            )
                            VodSubSwitchRow(
                                label = "Dịch ngữ cảnh + Hán-Việt + ML Kit Offline",
                                checked = cfg.vodContextTranslateEnabled,
                                accent = accent,
                                onCheckedChange = { on ->
                                    viewModel.updateVodDubbingConfig {
                                        it.copy(vodContextTranslateEnabled = on, vodOfflineTranslateFallback = on)
                                    }
                                }
                            )
                            VodSubSwitchRow(
                                label = "Đọc phụ đề cứng trong video (Hardsub OCR)",
                                checked = cfg.vodHardsubOcrEnabled,
                                accent = accent,
                                onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(vodHardsubOcrEnabled = on) } }
                            )
                            VodSubSwitchRow(
                                label = "Che mờ chữ gốc (Hardsub Blur Mask)",
                                checked = cfg.vodHardsubBlurMaskEnabled,
                                accent = accent,
                                onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(vodHardsubBlurMaskEnabled = on) } }
                            )
                            VodSubSwitchRow(
                                label = "Phân vai đa nhân vật AI (CAM++ 27MB)",
                                checked = cfg.vodMultiSpeakerDiarizationEnabled,
                                accent = accent,
                                onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(vodMultiSpeakerDiarizationEnabled = on) } }
                            )
                            VodSubSwitchRow(
                                label = "Ưu tiên dịch Neural Offline (OPUS-MT)",
                                checked = cfg.preferOnDeviceNeuralTranslate,
                                accent = accent,
                                onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(preferOnDeviceNeuralTranslate = on) } }
                            )
                            if (subState.statusText.isNotBlank()) {
                                Text(subState.statusText, color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.searchVodSubtitles(movieTitle, movieYear, episodeLabel, movieOriginalTitle) },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                                    shape = RoundedCornerShape(10.dp),
                                    enabled = !subState.loading,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (subState.loading) {
                                        CircularProgressIndicator(color = colors.onAccent, modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tìm phụ đề", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { filePicker.launch(arrayOf("*/*")) },
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tệp .SRT/.VTT", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (subState.cues.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { viewModel.clearVodSubtitles() },
                                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.55f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.danger, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Gỡ phụ đề đang nạp", color = colors.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                item(key = "sub_audio_ai") {
                    MobileVodAudioAiCard(
                        viewModel = viewModel,
                        cfg = cfg,
                        liveCfg = settings.liveTvVietsubConfig,
                        subState = subState,
                        accent = accent
                    )
                }

                item(key = "sub_url_input") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customSubUrl,
                            onValueChange = { customSubUrl = it },
                            placeholder = { Text("Dán URL tệp .srt hoặc .vtt...", fontSize = 12.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = colors.borderSubtle,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (customSubUrl.isNotBlank()) viewModel.loadVodSubtitleUrl(customSubUrl)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Nạp", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                if (subState.availableOnlineTracks.isNotEmpty()) {
                    items(subState.availableOnlineTracks, key = { "subtrk_${it.id}_${it.fileName}" }) { track ->
                        Surface(
                            onClick = { viewModel.selectVodSubtitleTrack(track) },
                            color = colors.surface900,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(
                                1.dp,
                                if (track.isVietnamese) accent.copy(alpha = 0.7f) else colors.borderSubtle
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Subtitles,
                                    contentDescription = null,
                                    tint = if (track.isVietnamese) accent else colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.fileName,
                                        color = colors.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${track.languageLabel} • ${track.format.uppercase()}",
                                        color = if (track.isVietnamese) accent else colors.textSecondary,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "sub_size_offset") {
                    Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Cỡ chữ phụ đề", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(14f to "Nhỏ", 17f to "Vừa", 20f to "Lớn", 24f to "Rất lớn").forEach { (sz, lbl) ->
                                    val selected = abs(cfg.subtitleSizeSp - sz) < 0.8f
                                    VodSubChip(lbl, selected, accent, Modifier.weight(1f)) {
                                        viewModel.updateVodDubbingConfig { it.copy(subtitleSizeSp = sz) }
                                    }
                                }
                            }
                            Text("Chỉnh lệch nhịp (${cfg.subtitleOffsetMs / 1000f}s)", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                VodSubChip("-0.5s", false, accent, Modifier.weight(1f)) {
                                    viewModel.updateVodDubbingConfig { it.copy(subtitleOffsetMs = (it.subtitleOffsetMs - 500L).coerceIn(-15_000L, 15_000L)) }
                                }
                                VodSubChip("0s", cfg.subtitleOffsetMs == 0L, accent, Modifier.weight(1f)) {
                                    viewModel.updateVodDubbingConfig { it.copy(subtitleOffsetMs = 0L) }
                                }
                                VodSubChip("+0.5s", false, accent, Modifier.weight(1f)) {
                                    viewModel.updateVodDubbingConfig { it.copy(subtitleOffsetMs = (it.subtitleOffsetMs + 500L).coerceIn(-15_000L, 15_000L)) }
                                }
                                VodSubChip("⚡ FFT", false, accent, Modifier.weight(1f)) {
                                    viewModel.autoSyncCurrentVodSubtitles()
                                }
                            }
                            if (subState.autoSyncSummary.isNotBlank()) {
                                Text(subState.autoSyncSummary, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // SECTION 2: DUBBING
                item(key = "sec_dub") {
                    Text("2. THUYẾT MINH TIẾNG VIỆT (AI VOICE-OVER)", color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }

                item(key = "dub_card") {
                    Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (cfg.dubbingEnabled) accent.copy(alpha = 0.7f) else colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            VodSubSwitchRow(
                                label = "Bật thuyết minh tiếng Việt khi phát phim",
                                checked = cfg.dubbingEnabled,
                                accent = accent,
                                onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(dubbingEnabled = on) } }
                            )
                            VodSubSwitchRow(
                                label = "Ngữ điệu cảm xúc theo dấu câu (!, ?, ...)",
                                checked = cfg.prosodyEmotionEnabled,
                                accent = accent,
                                onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(prosodyEmotionEnabled = on) } }
                            )

                            Text("Kiểu giọng thuyết minh", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VodVoiceGenderMode.entries.forEach { mode ->
                                    VodSubChip(mode.label, cfg.resolvedVoiceGender == mode, accent) {
                                        viewModel.updateVodDubbingConfig { it.copy(voiceGenderId = mode.id) }
                                    }
                                }
                            }

                            Text("Engine giọng đọc", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                VodVoiceEngine.entries.forEach { eng ->
                                    val selected = cfg.resolvedVoiceEngine == eng
                                    Surface(
                                        onClick = { viewModel.updateVodDubbingConfig { it.copy(voiceEngineId = eng.id) } },
                                        color = if (selected) accent.copy(alpha = 0.16f) else colors.surface800,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (selected) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = null,
                                                tint = if (selected) accent else colors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(eng.label, color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                                Text(eng.subtitle, color = colors.textSecondary, fontSize = 10.5.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            if (cfg.resolvedVoiceEngine == VodVoiceEngine.ON_DEVICE_ONNX) {
                                MobileOnDeviceDubbingVoiceSection(
                                    cfg = cfg,
                                    voicesState = voicesState,
                                    accent = accent,
                                    onToggleAutoDirector = { on ->
                                        viewModel.updateVodDubbingConfig { it.copy(autoDirectorEnabled = on) }
                                    },
                                    onSelectFemaleVoice = { vid ->
                                        viewModel.updateVodDubbingConfig { it.copy(onnxVoiceId = vid) }
                                    },
                                    onSelectMaleVoice = { vid ->
                                        viewModel.updateVodDubbingConfig { it.copy(onnxMaleVoiceId = vid) }
                                    },
                                    onDownloadPack = { pid -> viewModel.downloadDubbingVoicePack(pid) },
                                    onCancelDownload = { viewModel.cancelDubbingVoiceDownload() },
                                    onDeletePack = { pid -> viewModel.deleteDubbingVoicePack(pid) },
                                    onToggleVoicePackEnabled = { pid, en -> viewModel.setDubbingVoicePackEnabled(pid, en) }
                                )
                            } else if (cfg.resolvedVoiceEngine == VodVoiceEngine.ELEVENLABS) {
                                OutlinedTextField(
                                    value = elevenKey,
                                    onValueChange = {
                                        elevenKey = it
                                        viewModel.updateVodDubbingConfig { c -> c.copy(elevenLabsApiKey = it.trim()) }
                                    },
                                    label = { Text("ElevenLabs API Key", fontSize = 11.sp) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = elevenVoice,
                                    onValueChange = {
                                        elevenVoice = it
                                        viewModel.updateVodDubbingConfig { c -> c.copy(elevenLabsVoiceId = it.trim()) }
                                    },
                                    label = { Text("ElevenLabs Voice ID (giọng mẫu)", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else if (cfg.resolvedVoiceEngine == VodVoiceEngine.CUSTOM_URL) {
                                OutlinedTextField(
                                    value = customTtsEndpoint,
                                    onValueChange = {
                                        customTtsEndpoint = it
                                        viewModel.updateVodDubbingConfig { c -> c.copy(customTtsUrl = it.trim()) }
                                    },
                                    label = { Text("URL Trạm LAN (VieNeu / Piper / F5-TTS)", fontSize = 11.sp) },
                                    placeholder = { Text("http://192.168.1.x:8800/v1/audio/speech", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (lastTvUrl.isNotBlank() && voicesState.hasAnyVoiceInstalled) {
                                    OutlinedButton(
                                        onClick = { viewModel.pushMobileLanTtsToTv(lastTvUrl) },
                                        border = BorderStroke(1.dp, accent),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Phát giọng ONNX từ điện thoại này sang TV",
                                            color = accent,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Text("Giảm âm lượng phim gốc khi đọc (${(cfg.duckingLevel * 100).toInt()}%)", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(0.15f to "Nhỏ (15%)", 0.25f to "Vừa (25%)", 0.42f to "Rõ (42%)").forEach { (lvl, lbl) ->
                                    VodSubChip(lbl, abs(cfg.duckingLevel - lvl) < 0.05f, accent, Modifier.weight(1f)) {
                                        viewModel.updateVodDubbingConfig { it.copy(duckingLevel = lvl) }
                                    }
                                }
                            }

                            Text("Tốc độ đọc cơ bản", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(0.95f to "0.95x", 1.05f to "1.05x", 1.15f to "1.15x", 1.25f to "1.25x").forEach { (spd, lbl) ->
                                    VodSubChip(lbl, abs(cfg.baseSpeechRate - spd) < 0.04f, accent, Modifier.weight(1f)) {
                                        viewModel.updateVodDubbingConfig { it.copy(baseSpeechRate = spd) }
                                    }
                                }
                            }

                            Button(
                                onClick = { viewModel.previewVodDubbingVoice() },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Nghe thử giọng thuyết minh", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VodSubSwitchRow(
    label: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = accent)
        )
    }
}

@Composable
private fun VodSubChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = if (selected) accent else colors.surface800,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) colors.onAccent else colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun MobileVodAudioAiCard(
    viewModel: QuanglnViewModel,
    cfg: VodDubbingConfig,
    liveCfg: com.quangln.tv.core.player.LiveTvVietsubConfig,
    subState: com.quangln.tv.core.vod.VodSubtitleUiState,
    accent: Color
) {
    val colors = LocalQuanglnColors.current
    val modelsState by viewModel.vietsubModelsState.collectAsStateWithLifecycle()
    val diagState by viewModel.vietsubDiagnosticsState.collectAsStateWithLifecycle()
    val lanAsrStatus by viewModel.mobileLanAsrStatus.collectAsStateWithLifecycle()
    val lastTvUrl by viewModel.lastConnectedTvUrl.collectAsStateWithLifecycle()
    var geminiKey by remember(liveCfg.geminiApiKey) { mutableStateOf(liveCfg.geminiApiKey) }
    var groqKey by remember(liveCfg.groqApiKey) { mutableStateOf(liveCfg.groqApiKey) }
    var lanUrl by remember(liveCfg.customWhisperUrl) { mutableStateOf(liveCfg.customWhisperUrl) }
    val isAiSource = subState.sourceType == VodSubtitleSourceType.AUDIO_AI_CACHE ||
        subState.sourceType == VodSubtitleSourceType.AUDIO_AI_LOOKAHEAD ||
        subState.sourceType == VodSubtitleSourceType.AUDIO_AI_REALTIME ||
        subState.sourceType == VodSubtitleSourceType.HARDSUB_OCR

    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (cfg.vodAudioAiEnabled) accent.copy(alpha = 0.55f) else colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VIETSUB ÂM THANH AI (HYBRID 3 LỚP)",
                    color = accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                if (subState.audioAiBufferedUntilMs > 0L) {
                    val secs = subState.audioAiBufferedUntilMs / 1000L
                    Text(
                        text = "Đã quét %02d:%02d".format(secs / 60L, secs % 60L),
                        color = colors.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (subState.audioAiTierLabel.isNotBlank()) {
                Text(
                    text = subState.audioAiTierLabel,
                    color = if (subState.audioAiActive) Color(0xFF34D399) else colors.warning,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (!subState.audioAiError.isNullOrBlank()) {
                Text(
                    text = subState.audioAiError,
                    color = colors.warning,
                    fontSize = 11.sp
                )
            }
            VodSubSwitchRow(
                label = "Tự động nghe âm thanh & tạo Vietsub AI",
                checked = cfg.vodAudioAiEnabled,
                accent = accent,
                onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(vodAudioAiEnabled = on) } }
            )
            if (cfg.vodAudioAiEnabled) {
                VodSubSwitchRow(
                    label = "Quét trước HLS 40s (khớp miệng 0ms)",
                    checked = cfg.vodAudioAiLookAheadEnabled,
                    accent = accent,
                    onCheckedChange = { on -> viewModel.updateVodDubbingConfig { it.copy(vodAudioAiLookAheadEnabled = on) } }
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiveAsrEngine.entries.forEach { eng ->
                        val active = liveCfg.resolvedEngine == eng
                        Surface(
                            onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(asrEngineId = eng.id) } },
                            color = if (active) accent.copy(alpha = 0.22f) else colors.surface800,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) accent else colors.borderSubtle)
                        ) {
                            Text(
                                text = eng.label,
                                color = if (active) accent else colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                when (liveCfg.resolvedEngine) {
                    LiveAsrEngine.ON_DEVICE_AI -> {
                        MobileOnDeviceAiModelCard(
                            modelsState = modelsState,
                            accent = accent,
                            onDownload = { viewModel.downloadOnDeviceVietsubModels() },
                            onCancel = { viewModel.cancelOnDeviceVietsubDownload() },
                            onDelete = { viewModel.deleteOnDeviceVietsubModels() },
                            selectedPreferredAsrId = liveCfg.preferredOnDeviceAsrId,
                            onSelectPreferredAsr = { prefId ->
                                viewModel.updateLiveTvVietsubConfig { it.copy(preferredOnDeviceAsrId = prefId) }
                            },
                            onDownloadPack = { pack -> viewModel.downloadOnDeviceAsrPack(pack) },
                            onDeletePack = { pack -> viewModel.deleteOnDeviceAsrPack(pack) },
                            diagnosticsState = diagState,
                            onRunSelfTest = { viewModel.runVietsubSelfTest() },
                            onDownloadSpeakerPack = { viewModel.downloadSpeakerDiarizationPack() },
                            onDeleteSpeakerPack = { viewModel.deleteSpeakerDiarizationPack() },
                            onDownloadTranslatePack = { pack -> viewModel.downloadOnDeviceTranslatePack(pack) },
                            onDeleteTranslatePack = { pack -> viewModel.deleteOnDeviceTranslatePack(pack) },
                            onToggleLibraryEnabled = { pid, en -> viewModel.setVietsubLibraryEnabled(pid, en) }
                        )
                        VodLanTranslateRow(
                            initialUrl = liveCfg.lanTranslateUrl,
                            accent = accent,
                            onSave = { url ->
                                viewModel.updateLiveTvVietsubConfig { it.copy(lanTranslateUrl = url.trim()) }
                                viewModel.showToast(if (url.isNotBlank()) "Đã bật Dịch Ollama LAN (0-Key)" else "Đã tắt Dịch Ollama LAN")
                            }
                        )
                        MobileLanAsrBridgeCard(
                            lanStatus = lanAsrStatus,
                            modelsReady = modelsState.fullOfflineAsrReady,
                            lastTvUrl = lastTvUrl,
                            accent = accent,
                            onToggleServer = { viewModel.toggleMobileLanAsrServer() },
                            onPushToTv = { viewModel.pushMobileLanAsrToTv(lastTvUrl) }
                        )
                    }
                    LiveAsrEngine.GEMINI_AUDIO -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = geminiKey,
                                onValueChange = { geminiKey = it },
                                label = { Text("Gemini API Key (dùng chung TV)", fontSize = 11.sp) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(geminiApiKey = geminiKey.trim()) } },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("Lưu", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    LiveAsrEngine.GROQ_WHISPER -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = groqKey,
                                onValueChange = { groqKey = it },
                                label = { Text("Groq API Key (dùng chung TV)", fontSize = 11.sp) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(groqApiKey = groqKey.trim()) } },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("Lưu", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    LiveAsrEngine.CUSTOM_LAN_WHISPER -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = lanUrl,
                                onValueChange = { lanUrl = it },
                                label = { Text("URL Server LAN Whisper", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(customWhisperUrl = lanUrl.trim()) } },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("Lưu", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
            if (isAiSource) {
                OutlinedButton(
                    onClick = { viewModel.clearCurrentVodAudioAiCache() },
                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.warning, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Xóa cache .srt AI của tập này", color = colors.warning, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VodLanTranslateRow(
    initialUrl: String,
    accent: Color,
    onSave: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    var draft by remember(initialUrl) { mutableStateOf(initialUrl) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text("URL Dịch Ollama LAN 0-Key (dùng chung Live/VOD)", fontSize = 10.5.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = { onSave(draft) },
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
            shape = RoundedCornerShape(8.dp)
        ) { Text("Lưu", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
    }
}
