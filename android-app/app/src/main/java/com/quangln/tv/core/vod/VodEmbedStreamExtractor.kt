package com.quangln.tv.core.vod

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.util.Locale

internal data class ResolvedEmbedDirect(
    val url: String,
    val streamType: String,
    val label: String,
    val headers: Map<String, String>
)

internal object VodEmbedStreamExtractor {

    private const val BASE62_ALPHABET =
        "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"

    private val PACKED_JS_REGEX = Regex(
        """return p\}\('((?:\\.|[^'\\])*)'\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*'((?:\\.|[^'\\])*)'\.split\('\|'\)"""
    )
    private val WORD_TOKEN_REGEX = Regex("""\b\w+\b""")
    private val MDCORE_URL_REGEX = Regex(
        """MDCore\.(wurl|furl)\s*=\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val M3U8_URL_REGEX = Regex(
        """https?://[^\s"'<>\\]+?\.m3u8[^\s"'<>\\]*""",
        RegexOption.IGNORE_CASE
    )
    private val MP4_URL_REGEX = Regex(
        """https?://[^\s"'<>\\]+?\.mp4(?:\?[^\s"'<>\\]*)?""",
        RegexOption.IGNORE_CASE
    )

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun resolveDirectStream(
        client: OkHttpClient,
        embedUrl: String,
        referer: String,
        hostLabel: String
    ): ResolvedEmbedDirect? = runCatching {
        val cleanEmbed = embedUrl.trim()
        if (!cleanEmbed.startsWith("http://", ignoreCase = true) &&
            !cleanEmbed.startsWith("https://", ignoreCase = true)
        ) {
            return@runCatching null
        }

        val reqBuilder = Request.Builder()
            .url(cleanEmbed)
            .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        if (referer.isNotBlank()) {
            reqBuilder.header("Referer", referer)
        }

        val (finalUrl, html) = client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.request.url.toString() to resp.body?.string().orEmpty()
        }
        if (html.isBlank()) return@runCatching null

        extractDirectFromHtml(html, finalUrl, hostLabel)?.let { return@runCatching it }

        val lowerFinal = finalUrl.lowercase(Locale.US)
        if ("vidara" in lowerFinal || "ogbnequ" in lowerFinal || "/api/stream" in html) {
            val finalOrigin = extractOrigin(finalUrl)
            val filecode = extractFilecode(finalUrl)
            if (finalOrigin.isNotBlank() && filecode.isNotBlank()) {
                val payload = buildJsonObject {
                    put("filecode", filecode)
                    put("device", "mobile")
                    putJsonArray("codecs") {
                        add("avc1")
                        add("h264")
                    }
                }.toString()
                val apiReq = Request.Builder()
                    .url("$finalOrigin/api/stream")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
                    .header("Referer", finalUrl)
                    .header("Origin", finalOrigin)
                    .header("Accept", "application/json, text/plain, */*")
                    .build()
                val apiBody = client.newCall(apiReq).execute().use { resp ->
                    if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
                }
                if (apiBody.isNotBlank()) {
                    parseVidaraStreamResponse(apiBody, finalOrigin)?.let { return@runCatching it }
                }
            }
        }
        null
    }.getOrNull()

    internal fun unpackDeanEdwards(input: String): List<String> {
        if (input.isBlank() || "function(p,a,c,k,e,d)" !in input) return emptyList()
        val results = ArrayList<String>()
        PACKED_JS_REGEX.findAll(input).forEach { match ->
            val rawPayload = match.groupValues[1]
            val radix = match.groupValues[2].toIntOrNull() ?: return@forEach
            val keywords = match.groupValues[4].split('|')
            if (radix !in 2..62 || keywords.isEmpty()) return@forEach

            val payload = rawPayload
                .replace("\\'", "'")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")

            val unpacked = WORD_TOKEN_REGEX.replace(payload) { tokenMatch ->
                val word = tokenMatch.value
                val idx = decodeBaseN(word, radix)
                if (idx != null && idx in keywords.indices && keywords[idx].isNotEmpty()) {
                    keywords[idx]
                } else {
                    word
                }
            }
            if (unpacked.isNotBlank()) {
                results += unpacked
            }
        }
        return results
    }

    internal fun extractDirectFromHtml(
        html: String,
        finalUrl: String,
        hostLabel: String
    ): ResolvedEmbedDirect? {
        if (html.isBlank()) return null
        val finalOrigin = extractOrigin(finalUrl)
        val safeRef = if (finalOrigin.isNotBlank()) "$finalOrigin/" else finalUrl
        val baseHeaders = linkedMapOf(
            "User-Agent" to VodWebPageResolver.MOBILE_CHROME_UA,
            "Referer" to safeRef
        )
        val corpus = unpackDeanEdwards(html) + listOf(html)

        // Priority 1: MixDrop / MDCore (wurl preferred over furl)
        var fallbackFurl = ""
        for (chunk in corpus) {
            MDCORE_URL_REGEX.findAll(chunk).forEach { m ->
                val prop = m.groupValues[1].lowercase(Locale.US)
                val normalized = normalizeStreamUrl(m.groupValues[2])
                if (normalized.isNotBlank() && isPlayableCandidate(normalized)) {
                    if (prop == "wurl") {
                        val streamType = if (".m3u8" in normalized.lowercase(Locale.US)) "hls" else "mp4"
                        return ResolvedEmbedDirect(
                            url = normalized,
                            streamType = streamType,
                            label = "MixDrop (Exo)",
                            headers = baseHeaders
                        )
                    } else if (fallbackFurl.isBlank()) {
                        fallbackFurl = normalized
                    }
                }
            }
        }
        if (fallbackFurl.isNotBlank()) {
            val streamType = if (".m3u8" in fallbackFurl.lowercase(Locale.US)) "hls" else "mp4"
            return ResolvedEmbedDirect(
                url = fallbackFurl,
                streamType = streamType,
                label = "MixDrop (Exo)",
                headers = baseHeaders
            )
        }

        // Priority 2: Direct HLS .m3u8 playlist (prefer master)
        var bestM3u8 = ""
        for (chunk in corpus) {
            val cleaned = chunk.replace("\\/", "/")
            M3U8_URL_REGEX.findAll(cleaned).forEach { m ->
                val cand = normalizeStreamUrl(m.value)
                if (cand.isNotBlank() && isPlayableCandidate(cand)) {
                    if (bestM3u8.isBlank() ||
                        ("master" in cand.lowercase(Locale.US) && "master" !in bestM3u8.lowercase(Locale.US))
                    ) {
                        bestM3u8 = cand
                    }
                }
            }
        }
        if (bestM3u8.isNotBlank()) {
            val hlsHeaders = LinkedHashMap(baseHeaders)
            if (finalOrigin.isNotBlank()) hlsHeaders["Origin"] = finalOrigin
            val cleanHost = hostLabel.ifBlank { "HLS" }
            return ResolvedEmbedDirect(
                url = bestM3u8,
                streamType = "hls",
                label = "$cleanHost (Exo)",
                headers = hlsHeaders
            )
        }

        // Priority 3: Direct MP4 URL in unpacked JS or HTML
        for (chunk in corpus) {
            val cleaned = chunk.replace("\\/", "/")
            val found = MP4_URL_REGEX.findAll(cleaned)
                .map { normalizeStreamUrl(it.value) }
                .firstOrNull { it.isNotBlank() && isPlayableCandidate(it) }
            if (found != null) {
                val cleanHost = hostLabel.ifBlank { "MP4" }
                return ResolvedEmbedDirect(
                    url = found,
                    streamType = "mp4",
                    label = "$cleanHost (Exo)",
                    headers = baseHeaders
                )
            }
        }
        return null
    }

    internal fun parseVidaraStreamResponse(
        jsonBody: String,
        finalOrigin: String
    ): ResolvedEmbedDirect? = runCatching {
        val obj = Json.parseToJsonElement(jsonBody).jsonObject
        val rawUrl = obj["streaming_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            .ifBlank { obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty() }
            .ifBlank { obj["file"]?.jsonPrimitive?.contentOrNull.orEmpty() }
        val normalized = normalizeStreamUrl(rawUrl)
        if (normalized.isBlank() || !isPlayableCandidate(normalized)) return@runCatching null
        val streamType = if (".m3u8" in normalized.lowercase(Locale.US)) "hls" else "mp4"
        val headers = LinkedHashMap<String, String>()
        headers["User-Agent"] = VodWebPageResolver.MOBILE_CHROME_UA
        if (finalOrigin.isNotBlank()) {
            headers["Referer"] = "$finalOrigin/"
            headers["Origin"] = finalOrigin
        }
        ResolvedEmbedDirect(
            url = normalized,
            streamType = streamType,
            label = "Vidara (Exo)",
            headers = headers
        )
    }.getOrNull()

    private fun decodeBaseN(word: String, radix: Int): Int? {
        if (word.isEmpty()) return null
        var acc = 0
        for (ch in word) {
            val digit = BASE62_ALPHABET.indexOf(ch)
            if (digit < 0 || digit >= radix) return null
            acc = acc * radix + digit
            if (acc > 100_000) return null
        }
        return acc
    }

    private fun normalizeStreamUrl(raw: String): String {
        val trimmed = raw.trim().trim('"', '\'').replace("&amp;", "&")
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) -> trimmed
            else -> ""
        }
    }

    private fun isPlayableCandidate(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        if ("/ads/" in lower || "advert" in lower || "preroll" in lower || "vast" in lower) return false
        if ("thumb" in lower || "preview" in lower || "_init_" in pathOnly || "_init." in pathOnly) return false
        if (pathOnly.endsWith("/media.mp4") || pathOnly == "media.mp4") return false
        if (pathOnly.endsWith(".jpg") || pathOnly.endsWith(".jpeg") || pathOnly.endsWith(".png") ||
            pathOnly.endsWith(".webp") || pathOnly.endsWith(".gif") || pathOnly.endsWith(".svg")
        ) return false
        return true
    }

    private fun extractOrigin(rawUrl: String): String = runCatching {
        val uri = URI(rawUrl)
        val port = if (uri.port > 0) ":${uri.port}" else ""
        if (uri.scheme.isNullOrBlank() || uri.host.isNullOrBlank()) "" else "${uri.scheme}://${uri.host}$port"
    }.getOrDefault("")

    private fun extractFilecode(rawUrl: String): String {
        val path = runCatching { URI(rawUrl).path.orEmpty() }.getOrDefault("")
        val last = path.trimEnd('/').substringAfterLast('/').trim()
        return last.removePrefix("embed-").removeSuffix(".html").trim()
    }
}
