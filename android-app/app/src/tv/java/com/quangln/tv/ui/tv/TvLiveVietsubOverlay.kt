package com.quangln.tv.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.player.LiveAsrEngine
import com.quangln.tv.core.player.LiveSourceLanguage
import com.quangln.tv.core.player.LiveVietsubMode
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun TvLiveVietsubOverlay(
    viewModel: QuanglnViewModel,
    accent: Color,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uiState by viewModel.liveTvVietsubState.collectAsStateWithLifecycle()
    val modelsState by viewModel.vietsubModelsState.collectAsStateWithLifecycle()
    val diagState by viewModel.vietsubDiagnosticsState.collectAsStateWithLifecycle()
    val cfg = settings.liveTvVietsubConfig
    val firstFocus = remember { FocusRequester() }
    var editingUrlKeyboard by remember { mutableStateOf(false) }
    var editingLanTranslateKeyboard by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }

    BackHandler(enabled = !editingUrlKeyboard && !editingLanTranslateKeyboard) { onDismiss() }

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
            modifier = Modifier.widthIn(min = 520.dp, max = 760.dp)
        ) {
            LazyColumn(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 6.dp)
            ) {
                item(key = "tv_lv_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VIETSUB LIVE TV (HYBRID 2 TẦNG)",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = uiState.statusBadge.ifBlank {
                                    "Tầng 1: Bắt phụ đề gốc (0đ) • Tầng 2: AI nghe tiếng từ ExoPlayer"
                                },
                                color = accent,
                                fontSize = 12.sp
                            )
                        }
                        TvFocusButton(
                            label = "Đóng (BACK)",
                            onClick = onDismiss
                        )
                    }
                }

                item(key = "tv_lv_toggles") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            TvFocusButton(
                                label = "Vietsub Live: ${if (cfg.enabled) "BẬT" else "TẮT"}",
                                selected = cfg.enabled,
                                modifier = Modifier.focusRequester(firstFocus),
                                onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(enabled = !it.enabled) } }
                            )
                        }
                        item {
                            TvFocusButton(
                                label = "Tự bật Quốc tế: ${if (cfg.autoEnableForForeignChannels) "BẬT" else "TẮT"}",
                                selected = cfg.autoEnableForForeignChannels,
                                onClick = {
                                    viewModel.updateLiveTvVietsubConfig {
                                        it.copy(autoEnableForForeignChannels = !it.autoEnableForForeignChannels)
                                    }
                                }
                            )
                        }
                        item {
                            TvFocusButton(
                                label = "Song ngữ: ${if (cfg.showOriginalLine) "BẬT" else "TẮT"}",
                                selected = cfg.showOriginalLine,
                                onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(showOriginalLine = !it.showOriginalLine) } }
                            )
                        }
                        item {
                            TvFocusButton(
                                label = "Thuyết minh Live: ${if (cfg.liveDubbingEnabled) "BẬT" else "TẮT"}",
                                selected = cfg.liveDubbingEnabled,
                                onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(liveDubbingEnabled = !it.liveDubbingEnabled) } }
                            )
                        }
                        item {
                            TvFocusButton(
                                label = "Lọc nhạc DSP: ${if (cfg.vocalBoostEnabled) "BẬT" else "TẮT"}",
                                selected = cfg.vocalBoostEnabled,
                                onClick = {
                                    viewModel.updateLiveTvVietsubConfig {
                                        it.copy(vocalBoostEnabled = !it.vocalBoostEnabled, offlineTranslateFallback = !it.vocalBoostEnabled)
                                    }
                                }
                            )
                        }
                        item {
                            TvFocusButton(
                                label = "Dịch cảm xúc LLM: ${if (cfg.llmEmotionTranslateEnabled) "BẬT" else "TẮT"}",
                                selected = cfg.llmEmotionTranslateEnabled,
                                onClick = {
                                    viewModel.updateLiveTvVietsubConfig {
                                        it.copy(llmEmotionTranslateEnabled = !it.llmEmotionTranslateEnabled)
                                    }
                                }
                            )
                        }
                        item {
                            TvFocusButton(
                                label = "Ưu tiên dịch ONNX: ${if (cfg.preferOnDeviceNeuralTranslate) "BẬT" else "TẮT"}",
                                selected = cfg.preferOnDeviceNeuralTranslate,
                                onClick = {
                                    viewModel.updateLiveTvVietsubConfig {
                                        it.copy(preferOnDeviceNeuralTranslate = !it.preferOnDeviceNeuralTranslate)
                                    }
                                }
                            )
                        }
                    }
                }

                item(key = "tv_lv_mode") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("CHẾ ĐỘ HOẠT ĐỘNG", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LiveVietsubMode.entries.toList(), key = { it.id }) { m ->
                                TvFocusButton(
                                    label = m.label,
                                    selected = cfg.resolvedMode == m,
                                    onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(modeId = m.id) } }
                                )
                            }
                        }
                    }
                }

                item(key = "tv_lv_engine") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ENGINE TẦNG 2 & CẤU HÌNH", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LiveAsrEngine.entries.toList(), key = { it.id }) { eng ->
                                TvFocusButton(
                                    label = eng.label,
                                    selected = cfg.resolvedEngine == eng,
                                    onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(asrEngineId = eng.id) } }
                                )
                            }
                        }
                        val credInfo = when (cfg.resolvedEngine) {
                            LiveAsrEngine.ON_DEVICE_AI -> when {
                                !modelsState.fullOfflineAsrReady -> "⚠ Chưa tải gói AI Offline (~230 MB)"
                                cfg.llmEmotionTranslateEnabled && cfg.lanTranslateUrl.isNotBlank() -> "✓ AI Offline + Dịch Ollama LAN (0-Key)"
                                cfg.llmEmotionTranslateEnabled && cfg.groqApiKey.isNotBlank() -> "✓ AI Offline + Dịch cảm xúc LLM (Groq đã đồng bộ)"
                                cfg.llmEmotionTranslateEnabled && cfg.geminiApiKey.isNotBlank() -> "✓ AI Offline + Dịch cảm xúc LLM (Gemini đã đồng bộ)"
                                else -> "✓ Sẵn sàng chạy AI Offline 0-Key trên TV (thêm URL Ollama LAN hoặc gửi Groq/Gemini Key từ Mobile)"
                            }
                            LiveAsrEngine.GEMINI_AUDIO ->
                                if (cfg.geminiApiKey.isNotBlank()) "✓ Đã có Gemini API Key (đã đồng bộ)" else "⚠ Chưa có Gemini Key — hãy nhập trên app Mobile rồi bấm Gửi sang TV"
                            LiveAsrEngine.GROQ_WHISPER ->
                                if (cfg.groqApiKey.isNotBlank()) "✓ Đã có Groq API Key (đã đồng bộ)" else "⚠ Chưa có Groq Key — hãy nhập trên app Mobile rồi bấm Gửi sang TV"
                            LiveAsrEngine.CUSTOM_LAN_WHISPER ->
                                if (cfg.customWhisperUrl.isNotBlank()) "✓ Server LAN: ${cfg.customWhisperUrl}" else "Chưa nhập URL Server PC / NAS / Trạm AI Mobile"
                        }
                        Text(credInfo, color = colors.textSecondary, fontSize = 11.5.sp)
                        if (cfg.resolvedEngine == LiveAsrEngine.ON_DEVICE_AI) {
                            TvOnDeviceAiModelPanel(
                                modelsState = modelsState,
                                accent = accent,
                                onDownload = { viewModel.downloadOnDeviceVietsubModels() },
                                onCancel = { viewModel.cancelOnDeviceVietsubDownload() },
                                onDelete = { viewModel.deleteOnDeviceVietsubModels() },
                                selectedPreferredAsrId = cfg.preferredOnDeviceAsrId,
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
                            TvFocusButton(
                                label = if (cfg.lanTranslateUrl.isNotBlank()) "✓ Dịch Ollama LAN: ${cfg.lanTranslateUrl}" else "Nhập URL Dịch Ollama LAN (0-Key)...",
                                onClick = { editingLanTranslateKeyboard = true }
                            )
                        }
                        if (cfg.resolvedEngine == LiveAsrEngine.CUSTOM_LAN_WHISPER) {
                            TvFocusButton(
                                label = "Nhập URL Server Whisper / Trạm AI Mobile...",
                                onClick = { editingUrlKeyboard = true }
                            )
                        }
                    }
                }

                item(key = "tv_lv_lang_size") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("NGÔN NGỮ NGUỒN & CỠ CHỮ (${cfg.subtitleSizeSp.roundToInt()}sp)", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LiveSourceLanguage.entries.toList(), key = { it.code }) { lang ->
                                TvFocusButton(
                                    label = lang.label,
                                    selected = cfg.resolvedLanguage == lang,
                                    onClick = { viewModel.updateLiveTvVietsubConfig { it.copy(sourceLangCode = lang.code) } }
                                )
                            }
                            item {
                                TvFocusButton(
                                    label = "Cỡ chữ: ${(cfg.subtitleSizeSp.roundToInt())}sp",
                                    onClick = {
                                        val sizes = listOf(14f, 16.5f, 19f, 22f)
                                        val nextIdx = (sizes.indexOfFirst { kotlin.math.abs(it - cfg.subtitleSizeSp) < 1f } + 1) % sizes.size
                                        viewModel.updateLiveTvVietsubConfig { it.copy(subtitleSizeSp = sizes[nextIdx]) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingUrlKeyboard) {
        TvVirtualKeyboardModal(
            initialText = cfg.customWhisperUrl,
            onConfirm = { url ->
                editingUrlKeyboard = false
                viewModel.updateLiveTvVietsubConfig { it.copy(customWhisperUrl = url.trim(), enabled = true) }
            },
            onDismiss = { editingUrlKeyboard = false },
            title = "URL Server Whisper PC/NAS LAN",
            placeholder = "http://192.168.1.10:8790",
            maxLength = 140,
            urlMode = true
        )
    }

    if (editingLanTranslateKeyboard) {
        TvVirtualKeyboardModal(
            initialText = cfg.lanTranslateUrl,
            onConfirm = { url ->
                editingLanTranslateKeyboard = false
                viewModel.updateLiveTvVietsubConfig { it.copy(lanTranslateUrl = url.trim()) }
            },
            onDismiss = { editingLanTranslateKeyboard = false },
            title = "URL Dịch Ollama LAN (0-Key)",
            placeholder = "http://192.168.1.10:8790",
            maxLength = 140,
            urlMode = true
        )
    }
}
