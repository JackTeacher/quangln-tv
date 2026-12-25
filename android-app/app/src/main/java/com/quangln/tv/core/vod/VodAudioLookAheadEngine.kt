package com.quangln.tv.core.vod

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import com.quangln.tv.core.vietsub.AudioVocalFrontend
import com.quangln.tv.core.vietsub.PcmWavCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class HlsSegmentInfo(
    val url: String,
    val startMs: Long,
    val durationMs: Long
)

class VodSubtitleCacheStore(private val context: Context) {

    private val cacheDir: File
        get() = File(context.filesDir, "vod_asr_subs").apply { if (!exists()) mkdirs() }

    private fun fileForUrl(streamUrl: String): File {
        val normalized = streamUrl.trim().substringBefore('#')
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return File(cacheDir, "$hex.srt")
    }

    suspend fun loadCachedCues(streamUrl: String, parser: VodSubtitleRepository): List<VodSubtitleCue> =
        withContext(Dispatchers.IO) {
            if (streamUrl.isBlank()) return@withContext emptyList()
            val f = fileForUrl(streamUrl)
            if (!f.exists() || f.length() < 12L) return@withContext emptyList()
            runCatching {
                val raw = f.readText(Charsets.UTF_8)
                parser.parseSrtOrVtt(raw).map { cue ->
                    cue.copy(translatedText = cue.rawText)
                }
            }.getOrDefault(emptyList())
        }

    suspend fun saveCachedCues(streamUrl: String, cues: List<VodSubtitleCue>) = withContext(Dispatchers.IO) {
        if (streamUrl.isBlank() || cues.isEmpty()) return@withContext
        runCatching {
            val sorted = cues.sortedBy { it.startMs }
            val sb = StringBuilder()
            sorted.forEachIndexed { idx, cue ->
                val text = cue.displayText.trim()
                if (text.isEmpty()) return@forEachIndexed
                sb.append(idx + 1).append('\n')
                sb.append(formatSrtTime(cue.startMs)).append(" --> ").append(formatSrtTime(cue.endMs.coerceAtLeast(cue.startMs + 500L))).append('\n')
                sb.append(text).append("\n\n")
            }
            if (sb.isNotEmpty()) {
                val target = fileForUrl(streamUrl)
                target.writeText(sb.toString(), Charsets.UTF_8)
                pruneOldFiles()
            }
        }
    }

    suspend fun clearCachedCues(streamUrl: String) = withContext(Dispatchers.IO) {
        if (streamUrl.isBlank()) return@withContext
        runCatching {
            val f = fileForUrl(streamUrl)
            if (f.exists()) f.delete()
        }
    }

    private fun pruneOldFiles() {
        val files = cacheDir.listFiles()?.filter { it.isFile && it.name.endsWith(".srt") } ?: return
        if (files.size <= MAX_CACHE_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_CACHE_FILES)
            .forEach { runCatching { it.delete() } }
    }

    private fun formatSrtTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val mins = (safe % 3_600_000L) / 60_000L
        val secs = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, mins, secs, millis)
    }

    companion object {
        private const val MAX_CACHE_FILES = 40
    }
}

class HlsLookAheadAudioExtractor(private val context: Context) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun loadPlaylist(
        streamUrl: String,
        headers: Map<String, String>
    ): List<HlsSegmentInfo>? = withContext(Dispatchers.IO) {
        val clean = streamUrl.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) return@withContext null
        val pathLower = clean.substringBefore('?').lowercase(Locale.US)
        if (!pathLower.endsWith(".m3u8") && "m3u8" !in clean.lowercase(Locale.US)) {
            return@withContext null
        }

        val initial = fetchText(clean, headers) ?: return@withContext null
        if (!initial.trimStart().startsWith("#EXTM3U")) return@withContext null

        val mediaPlaylistPair = if ("#EXT-X-STREAM-INF" in initial) {
            val variantUrl = pickLowestBandwidthVariant(clean, initial) ?: return@withContext null
            val body = fetchText(variantUrl, headers) ?: return@withContext null
            variantUrl to body
        } else {
            clean to initial
        }

        val (mediaUrl, mediaBody) = mediaPlaylistPair
        // Encrypted HLS falls back cleanly to Layer 3 ExoPlayer Audio-Tap.
        if (mediaBody.contains("#EXT-X-KEY:", ignoreCase = true) &&
            !mediaBody.contains("METHOD=NONE", ignoreCase = true)
        ) {
            return@withContext null
        }

        parseMediaSegments(mediaUrl, mediaBody).ifEmpty { null }
    }

    suspend fun downloadWindowTempFile(
        segments: List<HlsSegmentInfo>,
        windowStartMs: Long,
        windowTargetMs: Long,
        headers: Map<String, String>,
        maxSegments: Int = 18
    ): Pair<File, Long>? = withContext(Dispatchers.IO) {
        if (segments.isEmpty()) return@withContext null
        val startIdx = segments.indexOfFirst { it.startMs + it.durationMs > windowStartMs }
            .takeIf { it >= 0 } ?: return@withContext null

        val selected = mutableListOf<HlsSegmentInfo>()
        var accumulatedMs = 0L
        var idx = startIdx
        while (idx < segments.size && accumulatedMs < windowTargetMs && selected.size < maxSegments) {
            val seg = segments[idx]
            selected.add(seg)
            accumulatedMs += seg.durationMs
            idx++
        }
        if (selected.isEmpty()) return@withContext null

        val tempFile = File.createTempFile("vod_hls_win_", ".ts", context.cacheDir)
        try {
            FileOutputStream(tempFile).use { fos ->
                for (seg in selected) {
                    val bytes = fetchBytes(seg.url, headers) ?: run {
                        runCatching { tempFile.delete() }
                        return@withContext null
                    }
                    fos.write(bytes)
                }
            }
            if (tempFile.length() < 1024L) {
                runCatching { tempFile.delete() }
                return@withContext null
            }
            tempFile to accumulatedMs.coerceAtLeast(1_000L)
        } catch (_: Throwable) {
            runCatching { tempFile.delete() }
            null
        }
    }

    suspend fun extractWindowPcm16kMono(
        segments: List<HlsSegmentInfo>,
        windowStartMs: Long,
        windowTargetMs: Long,
        headers: Map<String, String>,
        vocalBoost: Boolean = true,
        maxDurationSec: Int = 52
    ): Pair<ShortArray, Long>? = withContext(Dispatchers.IO) {
        val maxSegs = if (maxDurationSec > 60) 36 else 18
        val (tempFile, accumulatedMs) = downloadWindowTempFile(
            segments = segments,
            windowStartMs = windowStartMs,
            windowTargetMs = windowTargetMs,
            headers = headers,
            maxSegments = maxSegs
        ) ?: return@withContext null
        try {
            val pcmBytes = decodeAudioTo16kMonoPcm(tempFile, vocalBoost, maxDurationSec) ?: return@withContext null
            if (pcmBytes.size < 3_200) return@withContext null
            val sampleCount = pcmBytes.size / 2
            val shorts = ShortArray(sampleCount)
            val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until sampleCount) {
                shorts[i] = bb.getShort(i * 2)
            }
            val actualDurationMs = (sampleCount.toDouble() / 16_000.0 * 1000.0).toLong()
                .coerceAtLeast(accumulatedMs.coerceAtLeast(1_000L))
            shorts to actualDurationMs
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    suspend fun extractWindowWav16kMono(
        segments: List<HlsSegmentInfo>,
        windowStartMs: Long,
        windowTargetMs: Long,
        headers: Map<String, String>,
        vocalBoost: Boolean = true
    ): Pair<ByteArray, Long>? = withContext(Dispatchers.IO) {
        val (pcm, durMs) = extractWindowPcm16kMono(
            segments = segments,
            windowStartMs = windowStartMs,
            windowTargetMs = windowTargetMs,
            headers = headers,
            vocalBoost = vocalBoost
        ) ?: return@withContext null
        PcmWavCodec.encodeShortArrayToWav16kMono(pcm) to durMs
    }

    private fun pickLowestBandwidthVariant(baseUrl: String, masterBody: String): String? {
        val lines = masterBody.lines().map { it.trim() }
        var bestUrl: String? = null
        var bestBw = Long.MAX_VALUE
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                val bwMatch = BANDWIDTH_REGEX.find(line)
                val bw = bwMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: Long.MAX_VALUE - 1L
                val nextLine = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                if (nextLine != null && bw < bestBw) {
                    bestBw = bw
                    bestUrl = resolveUrl(baseUrl, nextLine)
                }
            }
            i++
        }
        return bestUrl
    }

    private fun parseMediaSegments(baseUrl: String, body: String): List<HlsSegmentInfo> {
        val out = mutableListOf<HlsSegmentInfo>()
        var pendingDurationMs = 0L
        var cursorMs = 0L
        for (raw in body.lines()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#EXTINF:") -> {
                    val durStr = line.removePrefix("#EXTINF:").substringBefore(',').trim()
                    val durSec = durStr.toDoubleOrNull() ?: 4.0
                    pendingDurationMs = (durSec * 1000.0).toLong().coerceAtLeast(200L)
                }
                line.startsWith("#") -> Unit
                else -> {
                    val segUrl = resolveUrl(baseUrl, line) ?: continue
                    val dur = if (pendingDurationMs > 0L) pendingDurationMs else 4_000L
                    out.add(HlsSegmentInfo(url = segUrl, startMs = cursorMs, durationMs = dur))
                    cursorMs += dur
                    pendingDurationMs = 0L
                }
            }
        }
        return out
    }

    suspend fun extractMp4WindowPcm16kMono(
        streamUrl: String,
        windowStartMs: Long,
        windowTargetMs: Long,
        headers: Map<String, String>,
        vocalBoost: Boolean = true,
        maxDurationSec: Int = 60
    ): Pair<ShortArray, Long>? = withContext(Dispatchers.IO) {
        val clean = streamUrl.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) return@withContext null
        val pathLower = clean.substringBefore('?').lowercase(Locale.US)
        if (pathLower.endsWith(".m3u8") || "m3u8" in clean.lowercase(Locale.US) || pathLower.endsWith(".mpd")) {
            return@withContext null
        }
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(clean, headers)
            if (windowStartMs > 0L) {
                extractor.seekTo(windowStartMs * 1_000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }
            val effectiveSec = ((windowTargetMs / 1_000L).toInt()).coerceIn(10, maxDurationSec)
            val pcmBytes = decodeExtractorAudioTo16kMonoPcm(extractor, vocalBoost, effectiveSec)
                ?: return@withContext null
            if (pcmBytes.size < 3_200) return@withContext null
            val sampleCount = pcmBytes.size / 2
            val shorts = ShortArray(sampleCount)
            val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until sampleCount) {
                shorts[i] = bb.getShort(i * 2)
            }
            val actualDurationMs = (sampleCount.toDouble() / 16_000.0 * 1000.0).toLong().coerceAtLeast(1_000L)
            shorts to actualDurationMs
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun decodeAudioTo16kMonoPcm(
        file: File,
        vocalBoost: Boolean = true,
        maxDurationSec: Int = 52
    ): ByteArray? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.absolutePath)
            decodeExtractorAudioTo16kMonoPcm(extractor, vocalBoost, maxDurationSec)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun decodeExtractorAudioTo16kMonoPcm(
        extractor: MediaExtractor,
        vocalBoost: Boolean = true,
        maxDurationSec: Int = 52
    ): ByteArray? {
        var codec: MediaCodec? = null
        val vocalFrontend = if (vocalBoost) AudioVocalFrontend(16_000f) else null
        try {
            var audioTrackIdx = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || audioFormat == null) return null

            val mime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            extractor.selectTrack(audioTrackIdx)
            val created = MediaCodec.createDecoderByType(mime)
            codec = created
            created.configure(audioFormat, null, null, 0)
            created.start()

            var sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
            var channelCount = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            var isFloatPcm = Build.VERSION.SDK_INT >= 24 &&
                audioFormat.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                audioFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) == android.media.AudioFormat.ENCODING_PCM_FLOAT

            val outPcm = ByteArrayOutputStream(256 * 1024)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var phase = 0.0
            val maxSamplesOut = 16_000 * maxDurationSec.coerceIn(10, 150)

            while (!outputDone && outPcm.size() < maxSamplesOut * 2) {
                if (!inputDone) {
                    val inIdx = created.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = created.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val read = extractor.readSampleData(inBuf, 0)
                            if (read < 0) {
                                created.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                created.queueInputBuffer(inIdx, 0, read, extractor.sampleTime.coerceAtLeast(0L), 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = created.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val fmt = created.outputFormat
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (Build.VERSION.SDK_INT >= 24 && fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            isFloatPcm = fmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == android.media.AudioFormat.ENCODING_PCM_FLOAT
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = created.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val chunkMono = resampleChunkTo16kMono(outBuf, sampleRate, channelCount, isFloatPcm, phase, vocalFrontend)
                            phase = chunkMono.second
                            outPcm.write(chunkMono.first)
                        }
                        created.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            return outPcm.toByteArray()
        } catch (_: Throwable) {
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
        }
    }

    private fun resampleChunkTo16kMono(
        buf: ByteBuffer,
        inSampleRate: Int,
        channels: Int,
        isFloat: Boolean,
        startPhase: Double,
        vocalFrontend: AudioVocalFrontend? = null
    ): Pair<ByteArray, Double> {
        val dup = buf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val bytesPerSample = if (isFloat) 4 else 2
        val totalFrames = dup.remaining() / (bytesPerSample * channels)
        if (totalFrames <= 0) return ByteArray(0) to startPhase

        val monoSamples = FloatArray(totalFrames)
        for (f in 0 until totalFrames) {
            if (vocalFrontend != null && channels >= 2) {
                val l = (if (isFloat) dup.float else (dup.short / 32768f)).coerceIn(-1f, 1f) * 32767f
                val r = (if (isFloat) dup.float else (dup.short / 32768f)).coerceIn(-1f, 1f) * 32767f
                for (c in 2 until channels) {
                    if (isFloat) dup.float else dup.short
                }
                monoSamples[f] = (vocalFrontend.mixStereoFrameToVocalMono(l, r) / 32768f).coerceIn(-1f, 1f)
            } else {
                var sum = 0f
                for (c in 0 until channels) {
                    val s = if (isFloat) dup.float else (dup.short / 32768f)
                    sum += s
                }
                monoSamples[f] = (sum / channels).coerceIn(-1f, 1f)
            }
        }

        val ratio = inSampleRate.toDouble() / 16_000.0
        var phase = startPhase
        val outEstimate = ((totalFrames - phase) / ratio).toInt().coerceAtLeast(1) + 4
        val out = ByteBuffer.allocate(outEstimate * 2).order(ByteOrder.LITTLE_ENDIAN)
        while (phase < totalFrames - 1 && out.remaining() >= 2) {
            val idx0 = phase.toInt()
            val frac = (phase - idx0).toFloat()
            val rawS = monoSamples[idx0] + (monoSamples[idx0 + 1] - monoSamples[idx0]) * frac
            val filtered = if (vocalFrontend != null) {
                vocalFrontend.filterSpeechSample(rawS * 32767f)
            } else {
                rawS * 32767f
            }
            val pcm16 = filtered.roundToInt().coerceIn(-32768, 32767).toShort()
            out.putShort(pcm16)
            phase += ratio
        }
        val bytes = ByteArray(out.position())
        out.flip()
        out.get(bytes)
        val nextPhase = (phase - totalFrames).coerceAtLeast(0.0)
        return bytes to nextPhase
    }

    private fun wrapPcmAsWav16kMono(pcm: ByteArray): ByteArray {
        val byteRate = 16_000 * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + pcm.size)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(1) // Mono
        header.putInt(16_000)
        header.putInt(byteRate)
        header.putShort(2) // Block align
        header.putShort(16) // Bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(pcm.size)
        val out = ByteArray(44 + pcm.size)
        System.arraycopy(header.array(), 0, out, 0, 44)
        System.arraycopy(pcm, 0, out, 44, pcm.size)
        return out
    }

    private fun fetchText(url: String, headers: Map<String, String>): String? =
        runCatching {
            val b = Request.Builder().url(url).header("User-Agent", MOBILE_UA)
            headers.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) b.header(k, v) }
            http.newCall(b.build()).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        }.getOrNull()

    private fun fetchBytes(url: String, headers: Map<String, String>): ByteArray? =
        runCatching {
            val b = Request.Builder().url(url).header("User-Agent", MOBILE_UA)
            headers.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) b.header(k, v) }
            http.newCall(b.build()).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.bytes()
            }
        }.getOrNull()

    private fun resolveUrl(base: String, ref: String): String? =
        runCatching {
            if (ref.startsWith("http://") || ref.startsWith("https://")) ref
            else URI(base).resolve(ref).toString()
        }.getOrNull()

    companion object {
        private val BANDWIDTH_REGEX = Regex("BANDWIDTH=(\\d+)")
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
