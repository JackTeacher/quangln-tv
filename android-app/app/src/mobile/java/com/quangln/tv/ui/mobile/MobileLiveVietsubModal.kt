package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.player.LiveAsrEngine
import com.quangln.tv.core.player.LiveSourceLanguage
import com.quangln.tv.core.player.LiveTvVietsubConfig
import com.quangln.tv.core.player.LiveTvVietsubUiState
import com.quangln.tv.core.player.LiveVietsubMode
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileLiveVietsubModal(
    viewModel: QuanglnViewModel,
    uiState: LiveTvVietsubUiState,
    config: LiveTvVietsubConfig,
    accent: Color,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val lastTvUrl by viewModel.lastConnectedTvUrl.collectAsStateWithLifecycle()
    val modelsState by viewModel.vietsubModelsState.collectAsStateWithLifecycle()
    val diagState by viewModel.vietsubDiagnosticsState.collectAsStateWithLifecycle()
    val lanAsrStatus by viewModel.mobileLanAsrStatus.collectAsStateWithLifecycle()
    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = colors.borderSubtle,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary
    )
    var keyDraft by remember(config.asrEngineId) {
        mutableStateOf(
            when (config.resolvedEngine) {
                LiveAsrEngine.ON_DEVICE_AI -> ""
                LiveAsrEngine.GEMINI_AUDIO -> config.geminiApiKey
                LiveAsrEngine.GROQ_WHISPER -> config.groqApiKey
                LiveAsrEngine.CUSTOM_LAN_WHISPER -> config.customWhisperUrl
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface900
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ClosedCaption, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    Column {
                        Text("Vietsub Live TV (2 Tầng)", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = uiState.statusBadge.ifBlank {
                                if (uiState.hasEmbeddedTextTrack) "Kênh có phụ đề gốc" else "Sẵn sàng nghe âm thanh ExoPlayer"
                            },
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { en -> viewModel.updateLiveTvVietsubConfig { it.copy(enabled = en) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = accent)
                )
            }

            if (uiState.enabled) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Tín hiệu giọng nói nội bộ (${(uiState.speechLevel * 100).roundToInt()}%)",
                        color = colors.textSecondary,
                        fontSize = 10.5.sp
                    )
                    LinearProgressIndicator(
                        progress = { uiState.speechLevel.coerceIn(0f, 1f) },
                        color = accent,
                        trackColor = colors.surface800,
                        modifier = Modifier.fillMaxWidth().height(4.dp)
                    )
                }
            }

            LiveVietsubToggleTile(
                title = "Tự bật khi xem kênh Quốc tế",
                subtitle = "Tự động kích hoạt trên NHK, BBC, CNN, Bloomberg, KBS, HBO...",
                checked = config.autoEnableForForeignChannels,
                accent = accent,
                onCheckedChange = { v -> viewModel.updateLiveTvVietsubConfig { it.copy(autoEnableForForeignChannels = v) } }
            )
            LiveVietsubToggleTile(
                title = "Hiển thị song ngữ (Gốc + Việt)",
                subtitle = "Hiện thêm 1 dòng nguyên văn để tiện theo dõi & học ngoại ngữ",
                checked = config.showOriginalLine,
                accent = accent,
                onCheckedChange = { v -> viewModel.updateLiveTvVietsubConfig { it.copy(showOriginalLine = v) } }
            )
            LiveVietsubToggleTile(
                title = "Thuyết minh trực tiếp (AI Voice)",
                subtitle = "Đọc tiếng Việt & tự hạ mượt âm lượng kênh gốc qua VodDubbingEngine",
                checked = config.liveDubbingEnabled,
                accent = accent,
                onCheckedChange = { v -> viewModel.updateLiveTvVietsubConfig { it.copy(liveDubbingEnabled = v) } }
            )
            LiveVietsubToggleTile(
                title = "Lọc nhạc nền & tăng lời thoại (Mid-Side DSP)",
                subtitle = "Giảm nhạc/SFX stereo và tự dự phòng dịch Offline ML Kit khi rớt mạng",
                checked = config.vocalBoostEnabled,
                accent = accent,
                onCheckedChange = { v ->
                    viewModel.updateLiveTvVietsubConfig { it.copy(vocalBoostEnabled = v, offlineTranslateFallback = v) }
                }
            )
            LiveVietsubToggleTile(
                title = "Biên dịch cảm xúc điện ảnh (LLM)",
                subtitle = "Nghe 0đ trên máy + dịch text siêu tốc (~0.2s) bằng Groq/Gemini; tự lùi về 0-Key nếu chưa nhập khóa",
                checked = config.llmEmotionTranslateEnabled,
                accent = accent,
                onCheckedChange = { v ->
                    viewModel.updateLiveTvVietsubConfig { it.copy(llmEmotionTranslateEnabled = v) }
                }
            )
            LiveVietsubToggleTile(
                title = "Ưu tiên dịch Neural Offline (OPUS-MT ONNX)",
                subtitle = "Dùng trực tiếp gói dịch EN/ZH/KO/Đa ngữ đã tải trên máy trước khi gọi mạng",
                checked = config.preferOnDeviceNeuralTranslate,
                accent = accent,
                onCheckedChange = { v ->
                    viewModel.updateLiveTvVietsubConfig { it.copy(preferOnDeviceNeuralTranslate = v) }
                }
            )

            Text("CHẾ ĐỘ HYBRID 2 TẦNG", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(LiveVietsubMode.entries.toList(), key = { it.id }) { m ->
                    val sel = config.resolvedMode == m
                    Surface(
                        onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(modeId = m.id) } },
                        color = if (sel) accent else colors.surface800,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, if (sel) accent else colors.borderSubtle)
                    ) {
                        Text(
                            text = m.label,
                            color = if (sel) colors.onAccent else colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            Text(config.resolvedMode.subtitle, color = colors.textSecondary, fontSize = 11.sp)

            Text("ENGINE TẦNG 2 (AI NGHE ÂM THANH KHI KHÔNG CÓ CC)", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(LiveAsrEngine.entries.toList(), key = { it.id }) { eng ->
                    val sel = config.resolvedEngine == eng
                    Surface(
                        onClick = {
                            viewModel.updateLiveTvVietsubConfig { it.copy(asrEngineId = eng.id) }
                            keyDraft = when (eng) {
                                LiveAsrEngine.ON_DEVICE_AI -> ""
                                LiveAsrEngine.GEMINI_AUDIO -> config.geminiApiKey
                                LiveAsrEngine.GROQ_WHISPER -> config.groqApiKey
                                LiveAsrEngine.CUSTOM_LAN_WHISPER -> config.customWhisperUrl
                            }
                        },
                        color = if (sel) accent else colors.surface800,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, if (sel) accent else colors.borderSubtle)
                    ) {
                        Text(
                            text = eng.label,
                            color = if (sel) colors.onAccent else colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            Text(config.resolvedEngine.subtitle, color = colors.textSecondary, fontSize = 11.sp)

            if (config.resolvedEngine == LiveAsrEngine.ON_DEVICE_AI) {
                MobileOnDeviceAiModelCard(
                    modelsState = modelsState,
                    accent = accent,
                    onDownload = { viewModel.downloadOnDeviceVietsubModels() },
                    onCancel = { viewModel.cancelOnDeviceVietsubDownload() },
                    onDelete = { viewModel.deleteOnDeviceVietsubModels() },
                    selectedPreferredAsrId = config.preferredOnDeviceAsrId,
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
                if (config.llmEmotionTranslateEnabled) {
                    OnDeviceLlmKeyCard(
                        groqApiKey = config.groqApiKey,
                        geminiApiKey = config.geminiApiKey,
                        lanTranslateUrl = config.lanTranslateUrl,
                        accent = accent,
                        tfColors = tfColors,
                        onSaveKeys = { groq, gemini, lanUrl ->
                            viewModel.updateLiveTvVietsubConfig {
                                it.copy(
                                    groqApiKey = groq.trim(),
                                    geminiApiKey = gemini.trim(),
                                    lanTranslateUrl = lanUrl.trim()
                                )
                            }
                            viewModel.showToast(
                                when {
                                    lanUrl.isNotBlank() -> "Đã bật Dịch Ollama LAN (0-Key)"
                                    groq.isNotBlank() || gemini.isNotBlank() -> "Đã bật Dịch cảm xúc LLM"
                                    else -> "Đã chuyển về Dịch ngữ cảnh 0-Key"
                                }
                            )
                        }
                    )
                }
            } else {
                val fieldLabel = when (config.resolvedEngine) {
                    LiveAsrEngine.ON_DEVICE_AI -> ""
                    LiveAsrEngine.GEMINI_AUDIO -> "Gemini API Key (AI Studio miễn phí)"
                    LiveAsrEngine.GROQ_WHISPER -> "Groq API Key (gsk_... miễn phí)"
                    LiveAsrEngine.CUSTOM_LAN_WHISPER -> "URL Server LAN Whisper + Dịch Ollama (VD: http://192.168.1.10:8790)"
                }
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    label = { Text(fieldLabel, fontSize = 12.sp) },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val trimmed = keyDraft.trim()
                        viewModel.updateLiveTvVietsubConfig { cur ->
                            when (cur.resolvedEngine) {
                                LiveAsrEngine.ON_DEVICE_AI -> cur.copy(enabled = true)
                                LiveAsrEngine.GEMINI_AUDIO -> cur.copy(geminiApiKey = trimmed, enabled = true)
                                LiveAsrEngine.GROQ_WHISPER -> cur.copy(groqApiKey = trimmed, enabled = true)
                                LiveAsrEngine.CUSTOM_LAN_WHISPER -> cur.copy(customWhisperUrl = trimmed, enabled = true)
                            }
                        }
                        viewModel.showToast("Đã lưu cấu hình ${config.resolvedEngine.label}")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.onAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lưu khóa / URL & Kích hoạt ngay", fontWeight = FontWeight.Bold)
                }
            }

            MobileLanAsrBridgeCard(
                lanStatus = lanAsrStatus,
                modelsReady = modelsState.fullOfflineAsrReady,
                lastTvUrl = lastTvUrl,
                accent = accent,
                onToggleServer = { viewModel.toggleMobileLanAsrServer() },
                onPushToTv = { viewModel.pushMobileLanAsrToTv(lastTvUrl) }
            )

            Text("NGÔN NGỮ NGUỒN & HIỂN THỊ", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(LiveSourceLanguage.entries.toList(), key = { it.code }) { lang ->
                    val sel = config.resolvedLanguage == lang
                    Surface(
                        onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(sourceLangCode = lang.code) } },
                        color = if (sel) accent else colors.surface800,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) accent else colors.borderSubtle)
                    ) {
                        Text(
                            text = lang.label,
                            color = if (sel) colors.onAccent else colors.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Text(
                text = "Cỡ chữ: ${config.subtitleSizeSp.roundToInt()}sp • Cụm nghe tối đa: ${"%.1f".format(config.chunkMaxSeconds)}s (nhỏ = ít trễ)",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Slider(
                    value = config.subtitleSizeSp.coerceIn(13f, 24f),
                    onValueChange = { s -> viewModel.updateLiveTvVietsubConfig { it.copy(subtitleSizeSp = s) } },
                    valueRange = 13f..24f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    modifier = Modifier.weight(1f)
                )
                Slider(
                    value = config.chunkMaxSeconds.coerceIn(1.6f, 4.5f),
                    onValueChange = { sec -> viewModel.updateLiveTvVietsubConfig { it.copy(chunkMaxSeconds = sec) } },
                    valueRange = 1.6f..4.5f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    modifier = Modifier.weight(1f)
                )
            }

            if (lastTvUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = { viewModel.syncLiveVietsubConfigToTv(lastTvUrl) },
                    border = BorderStroke(1.dp, accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gửi Key & Cài đặt sang Android TV", color = accent, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun LiveVietsubToggleTile(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface800,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = colors.textSecondary, fontSize = 10.5.sp, lineHeight = 14.sp)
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
private fun OnDeviceLlmKeyCard(
    groqApiKey: String,
    geminiApiKey: String,
    lanTranslateUrl: String = "",
    accent: Color,
    tfColors: androidx.compose.material3.TextFieldColors,
    onSaveKeys: (groq: String, gemini: String, lanUrl: String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    var groqDraft by remember(groqApiKey) { mutableStateOf(groqApiKey) }
    var geminiDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var lanDraft by remember(lanTranslateUrl) { mutableStateOf(lanTranslateUrl) }
    val hasAny = lanTranslateUrl.isNotBlank() || groqApiKey.isNotBlank() || geminiApiKey.isNotBlank()
    val activeLabel = when {
        lanTranslateUrl.isNotBlank() -> "✓ Đang bật Dịch Ollama LAN (0-Key)"
        groqApiKey.isNotBlank() -> "✓ Đang bật Dịch cảm xúc LLM (Groq siêu tốc)"
        geminiApiKey.isNotBlank() -> "✓ Đang bật Dịch cảm xúc LLM (Gemini Flash Lite)"
        else -> "Đang dùng Dịch ngữ cảnh 0-Key (nhập URL LAN hoặc Key miễn phí để tăng cảm xúc)"
    }
    val activeColor = if (hasAny) Color(0xFF22C55E) else colors.textSecondary

    Surface(
        color = colors.surface800,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                text = "NÂNG CẤP DỊCH CẢM XÚC (TÙY CHỌN)",
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(text = activeLabel, color = activeColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = groqDraft,
                onValueChange = { groqDraft = it },
                label = { Text("Groq API Key (gsk_... khuyên dùng ~0.2s)", fontSize = 11.5.sp) },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = geminiDraft,
                onValueChange = { geminiDraft = it },
                label = { Text("Gemini API Key (AI Studio dự phòng)", fontSize = 11.5.sp) },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = lanDraft,
                onValueChange = { lanDraft = it },
                label = { Text("URL Dịch Ollama LAN 0-Key (VD: http://192.168.1.10:8790)", fontSize = 11.5.sp) },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = { onSaveKeys(groqDraft, geminiDraft, lanDraft) },
                border = BorderStroke(1.dp, accent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Lưu khóa dịch cảm xúc", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}
