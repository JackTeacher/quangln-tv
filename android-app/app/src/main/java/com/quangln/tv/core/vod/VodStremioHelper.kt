package com.quangln.tv.core.vod

import com.quangln.tv.core.player.VodStreamHttpUtils
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

class StremioConfigRequiredException(
    message: String,
    val configureUrl: String,
    val addonBaseUrl: String
) : Exception(message)

/**
 * Pure Stremio addon protocol helpers (manifest checks, URL normalization, configure link
 * discovery, request header extraction, stream array parsing, and episode label formatting)
 * extracted from [VodRepository].
 */
internal object VodStremioHelper {

    const val CINEMETA_BASE = "https://v3-cinemeta.strem.io"
    const val OPENSUBTITLES_BASE = "https://opensubtitles-v3.strem.io"
    const val STREAM_TIMEOUT_MS = 15_000L

    val IMDB_ID_REGEX = Regex("^tt\\d+$", RegexOption.IGNORE_CASE)
    private val PROTO_MANIFEST_REGEX = Regex(
        """stremio://[^\s"'<>\\]+/manifest\.json(?:\?[^\s"'<>\\]*)?""",
        RegexOption.IGNORE_CASE
    )
    private val HTTP_MANIFEST_REGEX = Regex(
        """https?://[^\s"'<>\\]+/manifest\.json(?:\?[^\s"'<>\\]*)?""",
        RegexOption.IGNORE_CASE
    )

    fun normalizeRoot(raw: String, normalizeBaseUrl: (String) -> String): String {
        val clean = normalizeBaseUrl(raw).trimEnd('/')
        return if (clean.endsWith("/manifest.json", ignoreCase = true)) {
            clean.substring(0, clean.length - "/manifest.json".length).trimEnd('/')
        } else {
            clean
        }
    }

    fun encodeSegment(seg: String): String =
        URLEncoder.encode(seg, "UTF-8")
            .replace("+", "%20")
            .replace("%3A", ":")

    fun isConfigRequired(manifest: JSONObject?): Boolean =
        manifest?.optJSONObject("behaviorHints")?.optBoolean("configurationRequired", false) == true

    fun manifestSupportsResource(manifest: JSONObject?, resource: String): Boolean {
        if (manifest == null) return true
        val arr = manifest.optJSONArray("resources") ?: return true
        for (i in 0 until arr.length()) {
            val entry = arr.opt(i)
            val name = when (entry) {
                is String -> entry
                is JSONObject -> entry.optString("name")
                else -> ""
            }
            if (name.equals(resource, ignoreCase = true)) return true
        }
        return false
    }

    fun addonAcceptsId(manifest: JSONObject?, videoId: String): Boolean {
        if (manifest == null) return true
        val baseId = videoId.substringBefore(':').trim()
        val resArr = manifest.optJSONArray("resources")
        if (resArr != null) {
            for (i in 0 until resArr.length()) {
                val obj = resArr.optJSONObject(i) ?: continue
                if (obj.optString("name").equals("stream", ignoreCase = true)) {
                    val prefixes = obj.optJSONArray("idPrefixes")
                    if (prefixes != null && prefixes.length() > 0) {
                        return (0 until prefixes.length()).any { idx ->
                            val p = prefixes.optString(idx).trim()
                            p.isNotEmpty() && baseId.startsWith(p, ignoreCase = true)
                        }
                    }
                }
            }
        }
        val topPrefixes = manifest.optJSONArray("idPrefixes") ?: return true
        if (topPrefixes.length() == 0) return true
        return (0 until topPrefixes.length()).any { idx ->
            val p = topPrefixes.optString(idx).trim()
            p.isNotEmpty() && baseId.startsWith(p, ignoreCase = true)
        }
    }

    fun extractRequestHeaders(streamObj: JSONObject): Map<String, String> {
        val merged = LinkedHashMap<String, String>()
        fun absorb(obj: JSONObject?) {
            if (obj == null) return
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next().trim()
                val v = obj.optString(k).trim()
                if (k.isNotBlank() && v.isNotBlank()) merged[k] = v
            }
        }
        absorb(streamObj.optJSONObject("headers"))
        val hints = streamObj.optJSONObject("behaviorHints")
        absorb(hints?.optJSONObject("headers"))
        absorb(hints?.optJSONObject("proxyHeaders")?.optJSONObject("request"))
        if (merged.isEmpty()) return emptyMap()
        val (ua, cleaned) = VodStreamHttpUtils.sanitizeStreamHeaders(merged)
        val out = LinkedHashMap(cleaned)
        if (!ua.isNullOrBlank()) out["User-Agent"] = ua
        return out
    }

    fun parseStreamsArray(
        addonName: String,
        streams: JSONArray,
        metaType: String,
        videoId: String,
        episodeLabel: String
    ): Pair<List<VodEpisode>, Int> {
        var torrentCount = 0
        val shortAddon = addonName.trim().take(16)
        val eps = buildList {
            for (i in 0 until streams.length()) {
                val s = streams.optJSONObject(i) ?: continue
                val rawDirect = optCleanString(s, "url").let {
                    if (it.startsWith("//")) "https:$it" else it
                }
                val rawExternal = optCleanString(s, "externalUrl")
                    .ifBlank { optCleanString(s, "external_url") }
                    .let { if (it.startsWith("//")) "https:$it" else it }
                val ytId = optCleanString(s, "ytId")
                val infoHash = optCleanString(s, "infoHash")
                val isDirect = rawDirect.startsWith("http://") || rawDirect.startsWith("https://")
                val isExternal = !isDirect && (rawExternal.startsWith("http://") || rawExternal.startsWith("https://"))
                val isYt = !isDirect && !isExternal && ytId.isNotBlank()

                if (!isDirect && !isExternal && !isYt) {
                    if (infoHash.isNotBlank()) torrentCount++
                    continue
                }

                val directUrl = if (isDirect) VodStreamHttpUtils.sanitizeHttpStreamUrl(rawDirect) else ""
                val externalUrl = if (isExternal) VodStreamHttpUtils.sanitizeHttpStreamUrl(rawExternal) else ""
                val requestHeaders = extractRequestHeaders(s)
                val sName = optCleanString(s, "title").ifBlank { optCleanString(s, "name") }
                    .lineSequence().firstOrNull().orEmpty().take(28)
                val baseCore = when {
                    sName.isNotBlank() -> sName
                    episodeLabel.isNotBlank() -> episodeLabel
                    else -> "Server ${i + 1}"
                }
                val labeled = if (shortAddon.isNotBlank()) "[$shortAddon] $baseCore" else baseCore

                when {
                    isDirect -> {
                        val pathOnly = directUrl.substringBefore("?").lowercase(Locale.US)
                        val lowerDirect = directUrl.lowercase(Locale.US)
                        val streamType = when {
                            pathOnly.endsWith(".m3u8") || ".m3u8" in lowerDirect -> "hls"
                            pathOnly.endsWith(".mp4") || pathOnly.endsWith(".mkv") || pathOnly.endsWith(".webm") -> "mp4"
                            else -> "auto"
                        }
                        add(
                            VodEpisode(
                                label = labeled,
                                url = directUrl,
                                streamType = streamType,
                                headers = requestHeaders,
                                stremioMetaType = metaType,
                                stremioVideoId = videoId,
                                skipDefaultReferer = true
                            )
                        )
                    }
                    isExternal -> {
                        val webLabel = if (labeled.endsWith("(Web)", ignoreCase = true)) labeled else "$labeled (Web)"
                        add(
                            VodEpisode(
                                label = webLabel,
                                url = externalUrl,
                                streamType = "embed",
                                headers = requestHeaders,
                                stremioMetaType = metaType,
                                stremioVideoId = videoId,
                                skipDefaultReferer = true
                            )
                        )
                    }
                    isYt -> {
                        add(
                            VodEpisode(
                                label = "$labeled (Web)",
                                url = "https://www.youtube.com/watch?v=$ytId",
                                streamType = "embed",
                                stremioMetaType = metaType,
                                stremioVideoId = videoId,
                                skipDefaultReferer = true
                            )
                        )
                    }
                }
            }
        }.distinctBy { it.url }
        return eps to torrentCount
    }

    fun buildConfigureUrl(rawBaseUrl: String): String {
        val clean = rawBaseUrl.trim().trimEnd('/')
        val origin = runCatching {
            val u = URI(clean)
            val scheme = u.scheme?.takeIf { it.isNotBlank() } ?: return@runCatching ""
            val host = u.host?.takeIf { it.isNotBlank() } ?: return@runCatching ""
            val portPart = if (u.port > 0 && u.port != 80 && u.port != 443) ":${u.port}" else ""
            "$scheme://$host$portPart"
        }.getOrDefault("")
        return if (origin.isNotBlank()) "$origin/configure" else "$clean/configure"
    }

    fun hasConfigPathSegment(normalizedRoot: String): Boolean = runCatching {
        val path = URI(normalizedRoot.trim()).path.orEmpty().trim('/')
        path.isNotEmpty()
    }.getOrDefault(false)

    fun extractConfiguredManifestUrl(
        currentUrl: String,
        pageHtml: String,
        expectedHost: String
    ): String? {
        val combined = "$currentUrl\n$pageHtml"
        val candidates = LinkedHashSet<String>()
        PROTO_MANIFEST_REGEX.findAll(combined).forEach { m ->
            val httpUrl = "https://" + m.value.substringAfter("://")
            candidates.add(httpUrl)
        }
        HTTP_MANIFEST_REGEX.findAll(combined).forEach { m ->
            candidates.add(m.value)
        }
        val cleanExpectedHost = expectedHost.trim().lowercase(Locale.US).removePrefix("www.")
        val configured = candidates.filter { url ->
            val noQuery = url.substringBefore('?').trimEnd('/')
            val root = if (noQuery.endsWith("/manifest.json", ignoreCase = true)) {
                noQuery.substring(0, noQuery.length - "/manifest.json".length)
            } else {
                noQuery
            }
            hasConfigPathSegment(root)
        }
        if (configured.isEmpty()) return null
        if (cleanExpectedHost.isNotBlank()) {
            val hostMatched = configured.firstOrNull { url ->
                val h = runCatching { URI(url).host.orEmpty().lowercase(Locale.US).removePrefix("www.") }
                    .getOrDefault("")
                h == cleanExpectedHost
            }
            if (hostMatched != null) return hostMatched
        }
        return configured.firstOrNull()
    }

    fun formatVideoLabel(
        season: Int,
        episodeNumber: Int,
        rawTitle: String,
        movieTitle: String,
        metaType: String,
        totalVideos: Int,
        hasAnySeason: Boolean
    ): String = when {
        season > 0 -> "S${season}E${episodeNumber}"
        hasAnySeason -> "Đặc biệt $episodeNumber"
        totalVideos == 1 -> rawTitle.trim().takeIf {
            it.isNotBlank() && it.length <= 28 && !it.equals(movieTitle.trim(), ignoreCase = true)
        } ?: "Full"
        else -> rawTitle.trim().takeIf {
            it.isNotBlank() && it.length <= 24
        } ?: if (metaType.equals("series", ignoreCase = true)) "Tập $episodeNumber" else "Video $episodeNumber"
    }

    private fun optCleanString(obj: JSONObject?, key: String): String {
        if (obj == null || obj.isNull(key)) return ""
        return obj.optString(key).trim().let { if (it.equals("null", ignoreCase = true)) "" else it }
    }
}
