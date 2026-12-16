package com.quangln.tv.core.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class ChannelRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val cacheFile: File
        get() = File(context.filesDir, "channels_cache.json")

    suspend fun loadInitialChannels(): Result<PlaylistPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val seedPayload = loadSeedPayload()
            val seedLogos = seedPayload.channels.associate { it.id to it.logo }

            if (cacheFile.exists() && cacheFile.length() > 10) {
                val cachedText = cacheFile.readText(Charsets.UTF_8)
                val parsed = runCatching { json.decodeFromString<PlaylistPayload>(cachedText) }.getOrNull()
                if (parsed != null && parsed.channels.isNotEmpty()) {
                    if (seedPayload.updatedAt > parsed.updatedAt) {
                        val localizedSeed = seedPayload.copy(
                            channels = seedPayload.channels.map {
                                it.copy(
                                    logo = normalizeChannelLogo(it, seedLogos),
                                    group = M3uParser.localizeGroupToVietnamese(it.group)
                                )
                            }
                        )
                        runCatching { cacheFile.writeText(json.encodeToString(localizedSeed), Charsets.UTF_8) }
                        return@runCatching localizedSeed
                    }
                    val upgradedChannels = parsed.channels.map { ch ->
                        ch.copy(
                            logo = normalizeChannelLogo(ch, seedLogos),
                            group = M3uParser.localizeGroupToVietnamese(ch.group)
                        )
                    }
                    return@runCatching parsed.copy(channels = upgradedChannels)
                }
            }
            seedPayload.copy(
                channels = seedPayload.channels.map {
                    it.copy(
                        logo = normalizeChannelLogo(it, seedLogos),
                        group = M3uParser.localizeGroupToVietnamese(it.group)
                    )
                }
            )
        }
    }

    suspend fun refreshFromRemote(url: String): Result<PlaylistPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = url.trim()
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "URL playlist không hợp lệ"
            }
            val request = Request.Builder()
                .url(trimmed)
                .header("User-Agent", "QUANGLN-TV/3.0 (Android)")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code} khi tải playlist")
                }
                val body = response.body?.string().orEmpty()
                val rawPayload = if (body.trimStart().startsWith("{")) {
                    json.decodeFromString<PlaylistPayload>(body)
                } else if ("#EXTM3U" in body) {
                    val m3uChannels = M3uParser.parsePlaylist(body, defaultGroup = "Cá nhân")
                    PlaylistPayload(
                        updatedAt = java.time.Instant.now().toString(),
                        schemaVersion = "3.0",
                        pipeline = "custom-m3u-import",
                        channelCount = m3uChannels.size,
                        channels = m3uChannels
                    )
                } else {
                    error("Định dạng playlist không hỗ trợ (cần JSON hoặc #EXTM3U)")
                }

                if (rawPayload.channels.isEmpty()) {
                    error("Danh sách kênh trả về rỗng")
                }
                val seedLogos = runCatching { loadSeedPayload().channels.associate { it.id to it.logo } }
                    .getOrDefault(emptyMap())
                val payload = rawPayload.copy(
                    channels = rawPayload.channels.map {
                        it.copy(
                            logo = normalizeChannelLogo(it, seedLogos),
                            group = M3uParser.localizeGroupToVietnamese(it.group)
                        )
                    }
                )
                cacheFile.writeText(json.encodeToString(payload), Charsets.UTF_8)
                payload
            }
        }
    }

    suspend fun importM3uUrl(m3uUrl: String, ispTag: String = ""): Result<List<Channel>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(m3uUrl.trim())
                .header("User-Agent", "QUANGLN-TV/3.0 (Android)")
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val parsed = M3uParser.parsePlaylist(body, defaultGroup = "Cá nhân", ispTag = ispTag)
                if (parsed.isEmpty()) error("Không tìm thấy kênh #EXTINF hợp lệ")
                parsed
            }
        }
    }

    fun exportChannelsJson(channels: List<Channel>): String {
        val payload = PlaylistPayload(
            updatedAt = java.time.Instant.now().toString(),
            schemaVersion = "3.0",
            pipeline = "quangln-tv-local-export",
            channelCount = channels.size,
            channels = channels
        )
        return json.encodeToString(payload)
    }

    suspend fun saveCache(payload: PlaylistPayload) = withContext(Dispatchers.IO) {
        runCatching {
            cacheFile.writeText(json.encodeToString(payload), Charsets.UTF_8)
        }
    }

    private fun loadSeedPayload(): PlaylistPayload {
        val seedText = context.assets.open("channels_seed.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        return json.decodeFromString(seedText)
    }

    private fun normalizeChannelLogo(channel: Channel, seedLogos: Map<String, String>): String {
        val current = channel.logo.trim()
        CROPPED_POSTIMG_LOGO_FIXES[current]?.let { return it }

        val seedLogo = seedLogos[channel.id].orEmpty().trim()
        if (channel.id.equals("vtv1", ignoreCase = true) && seedLogo.isNotEmpty() && (current.isBlank() || "Logo_VTV1" in current)) {
            return seedLogo
        }
        if (seedLogo.isNotEmpty() && (current.isBlank() || ("i.postimg.cc" in current && current !in CROPPED_POSTIMG_LOGO_FIXES.values))) {
            return seedLogo
        }
        return current
    }

    companion object {
        private val CROPPED_POSTIMG_LOGO_FIXES: Map<String, String> = mapOf(
            "https://i.postimg.cc/BjpqCL1S/BNTV.png" to "https://i.postimg.cc/rpXKM5Vr/BNTV.png",
            "https://i.postimg.cc/grHBjV9t/Gialai.png" to "https://i.postimg.cc/FFMtPpTv/Gialai.png",
            "https://i.postimg.cc/14vcbJhC/KH1.png" to "https://i.postimg.cc/3JTS4cLT/KH1.png",
            "https://i.postimg.cc/f35Jkqv6/LD1.png" to "https://i.postimg.cc/sXCS6tGD/LD1.png",
            "https://i.postimg.cc/n99zRFfP/LD2.png" to "https://i.postimg.cc/zv0gfvt8/LD2.png",
            "https://i.postimg.cc/34pk2LsV/Logo-natv-2026.png" to "https://i.postimg.cc/269nRM2k/Logo-natv-2026.png",
            "https://i.postimg.cc/8jwBQ42q/dnrt1.png" to "https://i.postimg.cc/QdZ67n0x/dnrt1.png",
            "https://i.postimg.cc/870Rs5Pm/dnrt2.png" to "https://i.postimg.cc/FK9DWdM8/dnrt2.png",
            "https://i.postimg.cc/HJN6GzyV/DN1.png" to "https://i.postimg.cc/KzGwMscr/DN1.png",
            "https://i.postimg.cc/Mf75Q8r8/DN2.png" to "https://i.postimg.cc/mkq5KLYh/DN2.png"
        )
    }
}
