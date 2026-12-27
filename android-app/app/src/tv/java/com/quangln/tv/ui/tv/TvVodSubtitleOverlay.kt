package com.quangln.tv.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.player.LiveAsrEngine
import com.quangln.tv.core.vod.VodSubtitleSourceType
import com.quangln.tv.core.vod.VodVoiceEngine
import com.quangln.tv.core.vod.VodVoiceGenderMode
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

@Composable
fun TvVodSubtitleOverlay(
    viewModel: QuanglnViewModel,
    movieTitle: String,
    movieYear: String = "",
    movieOriginalTitle: String = "",
    episodeLabel: String,
    accent: Color,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val subState by viewModel.vodSubtitleState.collectAsStateWithLifecycle()
    val modelsState by viewModel.vietsubModelsState.collectAsStateWithLifecycle()
    val diagState by viewModel.vietsubDiagnosticsState.collectAsStateWithLifecycle()
    val voicesState by viewModel.dubbingVoicesState.collectAsStateWithLifecycle()
    val cfg = settings.vodDubbingConfig
    val liveCfg = settings.liveTvVietsubConfig
    val firstFocus = remember { FocusRequester() }
    var editingVodLanKeyboard by remember { mutableStateOf(false) }
    val isAiSubSource = subState.sourceType == VodSubtitleSourceType.AUDIO_AI_CACHE ||
        subState.sourceType == VodSubtitleSourceType.AUDIO_AI_LOOKAHEAD ||
        subState.sourceType == VodSubtitleSourceType.AUDIO_AI_REALTIME ||
        subState.sourceType == VodSubtitleSourceType.HARDSUB_OCR

    BackHandler(enabled = !editingVodLanKeyboard, onBack = onDismiss)

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, accent),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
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
                            text = "PHỤ ĐỀ TIẾNG VIỆT & THUYẾT MINH AI",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (subState.selectedTrackLabel.isNotBlank()) {
                                "${subState.selectedTrackLabel} (${subState.cues.size} dòng)"
                            } else {
                                "$movieTitle • $episodeLabel"
                            },
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TvFocusButton(label = "Đóng (BACK)", onClick = onDismiss)
                }

                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // LEFT CONTROLS (10-FOOT D-PAD)
                    LazyColumn(
                        modifier = Modifier.width(380.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        item(key = "tv_sub_enable") {
                            TvFocusButton(
                                label = if (cfg.subtitlesEnabled) "✓ Phụ đề Tiếng Việt: ĐANG BẬT" else "Phụ đề Tiếng Việt: TẮT",
                                selected = cfg.subtitlesEnabled,
                                modifier = Modifier.fillMaxWidth().focusRequester(firstFocus),
                                onClick = { viewModel.updateVodDubbingConfig { it.copy(subtitlesEnabled = !it.subtitlesEnabled) } }
                            )
                        }
                        item(key = "tv_sub_autotrans") {
                            TvFocusButton(
                                label = if (cfg.autoTranslateForeignSub) "✓ Tự dịch phụ đề ngoại ngữ: BẬT" else "Tự dịch phụ đề ngoại ngữ: TẮT",
                                selected = cfg.autoTranslateForeignSub,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { viewModel.updateVodDubbingConfig { it.copy(autoTranslateForeignSub = !it.autoTranslateForeignSub) } }
                            )
                        }
                        item(key = "tv_sub_context_mt") {
                            TvFocusButton(
                                label = if (cfg.vodContextTranslateEnabled) "✓ Dịch ngữ cảnh + Hán-Việt + Offline: BẬT" else "Dịch ngữ cảnh + Hán-Việt: TẮT",
                                selected = cfg.vodContextTranslateEnabled,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    viewModel.updateVodDubbingConfig {
                                        it.copy(
                                            vodContextTranslateEnabled = !it.vodContextTranslateEnabled,
                                            vodOfflineTranslateFallback = !it.vodContextTranslateEnabled
                                        )
                                    }
                                }
                            )
                        }
                        item(key = "tv_sub_hardsub_ocr") {
                            TvFocusButton(
                                label = if (cfg.vodHardsubOcrEnabled) "✓ Đọc phụ đề cứng (Hardsub OCR): BẬT" else "Đọc phụ đề cứng (Hardsub OCR): TẮT",
                                selected = cfg.vodHardsubOcrEnabled,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { viewModel.updateVodDubbingConfig { it.copy(vodHardsubOcrEnabled = !it.vodHardsubOcrEnabled) } }
                            )
                        }
                        item(key = "tv_sub_stage2_toggles") {
                            TvVodStage2TogglesRow(
                                cfg = cfg,
                                onToggleBlurMask = { viewModel.updateVodDubbingConfig { it.copy(vodHardsubBlurMaskEnabled = !it.vodHardsubBlurMaskEnabled) } },
                                onToggleDiarization = { viewModel.updateVodDubbingConfig { it.copy(vodMultiSpeakerDiarizationEnabled = !it.vodMultiSpeakerDiarizationEnabled) } },
                                onToggleNeuralOffline = { viewModel.updateVodDubbingConfig { it.copy(preferOnDeviceNeuralTranslate = !it.preferOnDeviceNeuralTranslate) } }
                            )
                        }
                        item(key = "tv_sub_audio_ai") {
                            TvFocusButton(
                                label = if (cfg.vodAudioAiEnabled) "✓ Vietsub Âm thanh AI: ĐANG BẬT" else "Vietsub Âm thanh AI: TẮT",
                                selected = cfg.vodAudioAiEnabled,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { viewModel.updateVodDubbingConfig { it.copy(vodAudioAiEnabled = !it.vodAudioAiEnabled) } }
                            )
                        }
                        if (cfg.vodAudioAiEnabled) {
                            item(key = "tv_sub_audio_ai_lookahead") {
                                TvFocusButton(
                                    label = if (cfg.vodAudioAiLookAheadEnabled) "✓ Quét trước HLS (0ms): BẬT" else "Quét trước HLS (0ms): TẮT",
                                    selected = cfg.vodAudioAiLookAheadEnabled,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { viewModel.updateVodDubbingConfig { it.copy(vodAudioAiLookAheadEnabled = !it.vodAudioAiLookAheadEnabled) } }
                                )
                            }
                            item(key = "tv_sub_audio_ai_engine") {
                                TvFocusButton(
                                    label = "Engine AI: ${liveCfg.resolvedEngine.label}",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        val all = LiveAsrEngine.entries
                                        val next = all[(all.indexOf(liveCfg.resolvedEngine) + 1) % all.size]
                                        viewModel.updateLiveTvVietsubConfig { it.copy(asrEngineId = next.id) }
                                    }
                                )
                            }
                            if (liveCfg.resolvedEngine == LiveAsrEngine.ON_DEVICE_AI) {
                                item(key = "tv_sub_ondevice_models") {
                                    TvOnDeviceAiModelPanel(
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
                                }
                                item(key = "tv_sub_lan_translate") {
                                    TvFocusButton(
                                        label = if (liveCfg.lanTranslateUrl.isNotBlank()) "✓ Dịch Ollama LAN: ${liveCfg.lanTranslateUrl}" else "Nhập URL Dịch Ollama LAN (0-Key)...",
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { editingVodLanKeyboard = true }
                                    )
                                }
                            }
                        }
                        item(key = "tv_dub_enable") {
                            TvFocusButton(
                                label = if (cfg.dubbingEnabled) "✓ Thuyết minh Tiếng Việt: ĐANG BẬT" else "Thuyết minh Tiếng Việt: TẮT",
                                selected = cfg.dubbingEnabled,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { viewModel.updateVodDubbingConfig { it.copy(dubbingEnabled = !it.dubbingEnabled) } }
                            )
                        }
                        item(key = "tv_dub_engine") {
                            TvFocusButton(
                                label = "Engine: ${cfg.resolvedVoiceEngine.label}",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val all = VodVoiceEngine.entries
                                    val next = all[(all.indexOf(cfg.resolvedVoiceEngine) + 1) % all.size]
                                    viewModel.updateVodDubbingConfig { it.copy(voiceEngineId = next.id) }
                                }
                            )
                        }
                        if (cfg.resolvedVoiceEngine == VodVoiceEngine.ON_DEVICE_ONNX) {
                            item(key = "tv_dub_onnx_voices") {
                                TvOnDeviceDubbingVoicePanel(
                                    cfg = cfg,
                                    voicesState = voicesState,
                                    accent = accent,
                                    onToggleAutoDirector = {
                                        viewModel.updateVodDubbingConfig { it.copy(autoDirectorEnabled = !it.autoDirectorEnabled) }
                                    },
                                    onCycleFemaleVoice = { vid ->
                                        viewModel.updateVodDubbingConfig { it.copy(onnxVoiceId = vid) }
                                    },
                                    onCycleMaleVoice = { vid ->
                                        viewModel.updateVodDubbingConfig { it.copy(onnxMaleVoiceId = vid) }
                                    },
                                    onDownloadPack = { pid -> viewModel.downloadDubbingVoicePack(pid) },
                                    onCancelDownload = { viewModel.cancelDubbingVoiceDownload() },
                                    onDeletePack = { pid -> viewModel.deleteDubbingVoicePack(pid) },
                                    onToggleVoicePackEnabled = { pid, en -> viewModel.setDubbingVoicePackEnabled(pid, en) }
                                )
                            }
                        }
                        item(key = "tv_dub_gender") {
                            TvFocusButton(
                                label = "Giọng: ${cfg.resolvedVoiceGender.label}",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val all = VodVoiceGenderMode.entries
                                    val next = all[(all.indexOf(cfg.resolvedVoiceGender) + 1) % all.size]
                                    viewModel.updateVodDubbingConfig { it.copy(voiceGenderId = next.id) }
                                }
                            )
                        }
                        item(key = "tv_dub_emotion") {
                            TvFocusButton(
                                label = if (cfg.prosodyEmotionEnabled) "✓ Ngữ điệu cảm xúc: BẬT" else "Ngữ điệu cảm xúc: TẮT",
                                selected = cfg.prosodyEmotionEnabled,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { viewModel.updateVodDubbingConfig { it.copy(prosodyEmotionEnabled = !it.prosodyEmotionEnabled) } }
                            )
                        }
                        item(key = "tv_sub_size_offset") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvFocusButton(
                                    label = "Cỡ chữ: ${cfg.subtitleSizeSp.toInt()}sp",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val sizes = listOf(15f, 18f, 21f, 24f)
                                        val curIdx = sizes.indexOfFirst { kotlin.math.abs(it - cfg.subtitleSizeSp) < 1.2f }
                                        val next = sizes[if (curIdx >= 0) (curIdx + 1) % sizes.size else 1]
                                        viewModel.updateVodDubbingConfig { it.copy(subtitleSizeSp = next) }
                                    }
                                )
                                TvFocusButton(
                                    label = "Tốc độ: ${"%.2fx".format(cfg.baseSpeechRate)}",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val rates = listOf(0.95f, 1.05f, 1.15f, 1.25f)
                                        val curIdx = rates.indexOfFirst { kotlin.math.abs(it - cfg.baseSpeechRate) < 0.04f }
                                        val next = rates[if (curIdx >= 0) (curIdx + 1) % rates.size else 1]
                                        viewModel.updateVodDubbingConfig { it.copy(baseSpeechRate = next) }
                                    }
                                )
                            }
                        }
                        item(key = "tv_sub_offset_row") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvFocusButton(
                                    label = "Sớm -0.5s",
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.updateVodDubbingConfig { it.copy(subtitleOffsetMs = (it.subtitleOffsetMs - 500L).coerceIn(-15_000L, 15_000L)) } }
                                )
                                TvFocusButton(
                                    label = "Nhịp: ${cfg.subtitleOffsetMs / 1000f}s",
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.updateVodDubbingConfig { it.copy(subtitleOffsetMs = 0L) } }
                                )
                                TvFocusButton(
                                    label = "Trễ +0.5s",
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.updateVodDubbingConfig { it.copy(subtitleOffsetMs = (it.subtitleOffsetMs + 500L).coerceIn(-15_000L, 15_000L)) } }
                                )
                            }
                        }
                        item(key = "tv_sub_actions") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvFocusButton(
                                    label = if (subState.loading) "Đang tìm..." else "🔍 Tìm phụ đề",
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.searchVodSubtitles(movieTitle, movieYear, episodeLabel, movieOriginalTitle) }
                                )
                                TvFocusButton(
                                    label = "⚡ Căn FFT",
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.autoSyncCurrentVodSubtitles() }
                                )
                                TvFocusButton(
                                    label = "▶ Nghe thử",
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.previewVodDubbingVoice() }
                                )
                            }
                        }
                        if (subState.autoSyncSummary.isNotBlank()) {
                            item(key = "tv_sub_autosync_info") {
                                Text(subState.autoSyncSummary, color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // RIGHT PANEL: ONLINE TRACKS & VOICE CLONING SYNC NOTE
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        item(key = "tv_sub_right_hdr") {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("DANH SÁCH PHỤ ĐỀ TÌM ĐƯỢC", color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = subState.statusText.ifBlank {
                                        "Bấm \"🔍 Tìm phụ đề\" để tìm Vietsub hoặc phụ đề ngoại ngữ tự động dịch sang tiếng Việt."
                                    },
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        items(subState.availableOnlineTracks, key = { "tv_trk_${it.id}_${it.fileName}" }) { track ->
                            TvFocusButton(
                                label = "${if (track.isVietnamese) "★ " else ""}[${track.languageLabel}] ${track.fileName.take(44)}",
                                selected = subState.selectedTrackLabel.contains(track.fileName),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { viewModel.selectVodSubtitleTrack(track) }
                            )
                        }

                        if (subState.cues.isNotEmpty()) {
                            item(key = "tv_sub_clear") {
                                TvFocusButton(
                                    label = "Xóa phụ đề đang nạp (${subState.cues.size} dòng)",
                                    onClick = { viewModel.clearVodSubtitles() }
                                )
                            }
                        }

                        if (subState.audioAiTierLabel.isNotBlank() || !subState.audioAiError.isNullOrBlank()) {
                            item(key = "tv_sub_audio_ai_status") {
                                TvVodAudioAiStatusCard(subState = subState, accent = accent)
                            }
                        }

                        if (isAiSubSource) {
                            item(key = "tv_sub_clear_ai_cache") {
                                TvFocusButton(
                                    label = "Xóa cache .srt AI của tập này",
                                    onClick = { viewModel.clearCurrentVodAudioAiCache() }
                                )
                            }
                        }

                        item(key = "tv_voice_clone_tip") {
                            M3Surface(
                                color = colors.background950,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Mẹo giọng mẫu (ElevenLabs / F5-TTS): Nhập API Key & Voice ID hoặc URL Server TTS trên app Điện thoại rồi bấm \"Gửi sang TV\" để đồng bộ qua Wi-Fi LAN.",
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingVodLanKeyboard) {
        TvVirtualKeyboardModal(
            initialText = liveCfg.lanTranslateUrl,
            onConfirm = { url ->
                editingVodLanKeyboard = false
                viewModel.updateLiveTvVietsubConfig { it.copy(lanTranslateUrl = url.trim()) }
            },
            onDismiss = { editingVodLanKeyboard = false },
            title = "URL Dịch Ollama LAN (0-Key)",
            placeholder = "http://192.168.1.10:8790",
            maxLength = 140,
            urlMode = true
        )
    }
}

@Composable
private fun TvVodAudioAiStatusCard(
    subState: com.quangln.tv.core.vod.VodSubtitleUiState,
    accent: Color
) {
    val colors = LocalQuanglnColors.current
    M3Surface(
        color = colors.background950,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (subState.audioAiActive) accent.copy(alpha = 0.55f) else colors.warning.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = subState.audioAiTierLabel.ifBlank { "Vietsub Âm thanh AI" },
                color = if (subState.audioAiActive) Color(0xFF34D399) else colors.warning,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            if (subState.audioAiBufferedUntilMs > 0L) {
                val secs = subState.audioAiBufferedUntilMs / 1000L
                Text(
                    text = "Đã quét trước đến %02d:%02d • Lưu cache .srt tự động".format(secs / 60L, secs % 60L),
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
            if (!subState.audioAiError.isNullOrBlank()) {
                Text(
                    text = subState.audioAiError,
                    color = colors.warning,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun TvVodStage2TogglesRow(
    cfg: com.quangln.tv.core.vod.VodDubbingConfig,
    onToggleBlurMask: () -> Unit,
    onToggleDiarization: () -> Unit,
    onToggleNeuralOffline: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TvFocusButton(
            label = if (cfg.vodHardsubBlurMaskEnabled) "✓ Che mờ chữ gốc (Blur Mask): BẬT" else "Che mờ chữ gốc (Blur Mask): TẮT",
            selected = cfg.vodHardsubBlurMaskEnabled,
            modifier = Modifier.fillMaxWidth(),
            onClick = onToggleBlurMask
        )
        TvFocusButton(
            label = if (cfg.vodMultiSpeakerDiarizationEnabled) "✓ Phân vai đa nhân vật (CAM++): BẬT" else "Phân vai đa nhân vật (CAM++): TẮT",
            selected = cfg.vodMultiSpeakerDiarizationEnabled,
            modifier = Modifier.fillMaxWidth(),
            onClick = onToggleDiarization
        )
        TvFocusButton(
            label = if (cfg.preferOnDeviceNeuralTranslate) "✓ Ưu tiên dịch Neural Offline (OPUS-MT): BẬT" else "Ưu tiên dịch Neural Offline (OPUS-MT): TẮT",
            selected = cfg.preferOnDeviceNeuralTranslate,
            modifier = Modifier.fillMaxWidth(),
            onClick = onToggleNeuralOffline
        )
    }
}
