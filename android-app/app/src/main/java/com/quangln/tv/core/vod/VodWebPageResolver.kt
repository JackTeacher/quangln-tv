package com.quangln.tv.core.vod

import android.net.Uri
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.Locale

internal sealed class WebResolvedPlay {
    data class Direct(
        val url: String,
        val streamType: String = "hls",
        val label: String = "HLS Direct",
        val referer: String? = null
    ) : WebResolvedPlay()

    data class Embed(
        val url: String,
        val label: String = "Web Player",
        val referer: String? = null,
        val isJsPage: Boolean = false
    ) : WebResolvedPlay()
}

internal class VodWebPageResolver(private val client: OkHttpClient) {

    fun resolveUrl(detailUrl: String): List<WebResolvedPlay> {
        val clean = detailUrl.trim()
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
            return emptyList()
        }
        if (isDitNhauHost(clean)) {
            return listOf(
                WebResolvedPlay.Embed(
                    url = clean,
                    label = "Server 1 (Web)",
                    referer = null,
                    isJsPage = true
                )
            )
        }
        val origin = extractOrigin(clean)
        val html = fetchHtml(clean, referer = origin.ifBlank { null })
        val resolved = if (html.isNotBlank()) resolveFromHtml(clean, html) else emptyList()
        return resolved.ifEmpty {
            listOf(
                WebResolvedPlay.Embed(
                    url = clean,
                    label = "Server 1 (Web)",
                    referer = null,
                    isJsPage = true
                )
            )
        }
    }

    fun resolveFromHtml(detailUrl: String, pageHtml: String): List<WebResolvedPlay> {
        if (pageHtml.isBlank()) return emptyList()
        if (isDitNhauHost(detailUrl)) {
            return listOf(
                WebResolvedPlay.Embed(
                    url = detailUrl,
                    label = "Server 1 (Web)",
                    referer = null,
                    isJsPage = true
                )
            )
        }

        val out = LinkedHashMap<String, WebResolvedPlay>()

        // 1. player.php iframe -> direct .m3u8 (sex3d.net / vietsex...)
        PLAYER_PHP_IFRAME_REGEX.findAll(pageHtml).take(2).forEach { match ->
            val playerUrl = unescapeUrl(match.groupValues[1])
            if (playerUrl.startsWith("http", ignoreCase = true)) {
                val playerHtml = fetchHtml(playerUrl, referer = detailUrl)
                val streamUrl = extractM3u8FromPlayerHtml(playerHtml)
                if (streamUrl != null) {
                    out.putIfAbsent(
                        streamUrl,
                        WebResolvedPlay.Direct(
                            url = streamUrl,
                            streamType = "hls",
                            label = "HLS Direct",
                            referer = detailUrl
                        )
                    )
                } else {
                    out.putIfAbsent(
                        playerUrl,
                        WebResolvedPlay.Embed(
                            url = playerUrl,
                            label = "Player (Web)",
                            referer = detailUrl
                        )
                    )
                }
            }
        }

        // 2. vscloud.club/player/ iframe -> direct .m3u8 (vlxx.xem.one...)
        VSCLOUD_IFRAME_REGEX.findAll(pageHtml).take(2).forEach { match ->
            val playerUrl = unescapeUrl(match.groupValues[1])
            if (playerUrl.startsWith("http", ignoreCase = true)) {
                val playerHtml = fetchHtml(playerUrl, referer = detailUrl)
                val streamUrl = extractM3u8FromPlayerHtml(playerHtml)
                if (streamUrl != null) {
                    out.putIfAbsent(
                        streamUrl,
                        WebResolvedPlay.Direct(
                            url = streamUrl,
                            streamType = "hls",
                            label = "VSCloud HLS",
                            referer = null
                        )
                    )
                } else {
                    out.putIfAbsent(
                        playerUrl,
                        WebResolvedPlay.Embed(
                            url = playerUrl,
                            label = "VSCloud (Web)",
                            referer = detailUrl
                        )
                    )
                }
            }
        }

        // 3. data-video Base64(UUID) -> emb.cd-vs.com/embed/{uuid} (viet69.limo...)
        var cdVsIdx = 1
        DATA_VIDEO_B64_REGEX.findAll(pageHtml).take(4).forEach { match ->
            if (cdVsIdx > 3) return@forEach
            val b64 = match.groupValues[1].trim()
            val decoded = runCatching {
                String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8).trim()
            }.getOrNull().orEmpty()
            if (decoded.length in 30..40 && UUID_CHARS_REGEX.matches(decoded)) {
                val embedUrl = "https://emb.cd-vs.com/embed/$decoded"
                if (out.putIfAbsent(
                        embedUrl,
                        WebResolvedPlay.Embed(
                            url = embedUrl,
                            label = "Server $cdVsIdx (cd-vs) (Web)",
                            referer = detailUrl
                        )
                    ) == null
                ) {
                    cdVsIdx++
                }
            }
        }

        // 4. iframejav / xhamster / uqload embed iframes
        KNOWN_EMBED_IFRAME_REGEX.findAll(pageHtml).take(3).forEach { match ->
            val embedUrl = unescapeUrl(match.groupValues[1])
            if (embedUrl.startsWith("http", ignoreCase = true)) {
                val lowerEmbed = embedUrl.lowercase(Locale.US)
                val tag = when {
                    "xhamster" in lowerEmbed -> "xHamster"
                    "uqload" in lowerEmbed -> "Uqload"
                    else -> "iframejav"
                }
                out.putIfAbsent(
                    embedUrl,
                    WebResolvedPlay.Embed(
                        url = embedUrl,
                        label = "$tag (Web)",
                        referer = detailUrl
                    )
                )
            }
        }

        // 5. Direct .m3u8 or .vl (manifest-s1) URLs already present in HTML
        DIRECT_HLS_OR_VL_REGEX.findAll(pageHtml).take(3).forEach { match ->
            val streamUrl = unescapeUrl(match.groupValues[1])
            val lower = streamUrl.lowercase(Locale.US)
            if (streamUrl.startsWith("http", ignoreCase = true) && !isLikelyJunkUrl(lower)) {
                out.putIfAbsent(
                    streamUrl,
                    WebResolvedPlay.Direct(
                        url = streamUrl,
                        streamType = "hls",
                        label = if (".vl" in lower) "VLStream HLS" else "HLS Direct",
                        referer = detailUrl
                    )
                )
            }
        }

        return out.values.sortedBy { if (it is WebResolvedPlay.Direct) 0 else 1 }
    }

    private fun extractM3u8FromPlayerHtml(playerHtml: String): String? {
        if (playerHtml.isBlank()) return null
        val explicit = PLAYER_URL_M3U8_REGEX.find(playerHtml)?.groupValues?.getOrNull(1)
            ?.let { unescapeUrl(it) }
        if (!explicit.isNullOrBlank()) return explicit
        return DIRECT_HLS_OR_VL_REGEX.find(playerHtml)?.groupValues?.getOrNull(1)
            ?.let { unescapeUrl(it) }
    }

    private fun fetchHtml(url: String, referer: String?): String = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", MOBILE_CHROME_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        if (!referer.isNullOrBlank()) {
            req.header("Referer", referer)
        }
        client.newCall(req.build()).execute().use { resp ->
            if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
        }
    }.getOrDefault("")

    private fun unescapeUrl(raw: String): String = raw
        .replace("\\/", "/")
        .replace("&amp;", "&")
        .trim()

    private fun isLikelyJunkUrl(lower: String): Boolean =
        "thumb" in lower || "preview" in lower || "/ads/" in lower

    private fun extractOrigin(rawUrl: String): String = runCatching {
        val uri = URI(rawUrl)
        val portPart = if (uri.port > 0) ":${uri.port}" else ""
        "${uri.scheme}://${uri.host}$portPart"
    }.getOrDefault("")

    companion object {
        const val MOBILE_CHROME_UA =
            "Mozilla/5.0 (Linux; Android 13; SM-A536B) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private val PLAYER_PHP_IFRAME_REGEX = Regex(
            "<iframe[^>]+src=[\"'](https?://[^\"']*player\\.php\\?[^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val VSCLOUD_IFRAME_REGEX = Regex(
            "<iframe[^>]+src=[\"'](https?://[^\"']*vscloud\\.club/player/[^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val DATA_VIDEO_B64_REGEX = Regex(
            "data-video=[\"']([A-Za-z0-9+/=]{20,})[\"']",
            RegexOption.IGNORE_CASE
        )
        private val UUID_CHARS_REGEX = Regex("^[0-9a-fA-F-]+$")
        private val KNOWN_EMBED_IFRAME_REGEX = Regex(
            "<iframe[^>]+src=[\"'](https?://(?:iframejav\\.[^\"']+|[^\"']*xhamster\\.com/embed/[^\"']+|[^\"']*uqload\\.[^\"']+/embed-[^\"']+\\.html[^\"']*))[\"']",
            RegexOption.IGNORE_CASE
        )
        private val PLAYER_URL_M3U8_REGEX = Regex(
            "url\\s*=\\s*[\"'](https?://[^\"']+\\.m3u8[^\"']*)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val DIRECT_HLS_OR_VL_REGEX = Regex(
            "(https?://[^\"'\\s<>\\\\]+(?:\\.m3u8|/manifest-s1/[^\"'\\s<>\\\\]*\\.vl)[^\"'\\s<>\\\\]*)",
            RegexOption.IGNORE_CASE
        )

        private val NON_DETAIL_PATH_TOKENS = listOf(
            "/category/", "/categories/", "/tag/", "/tags/", "/page/",
            "/search", "/the-loai/", "/quoc-gia/", "/login", "/register", "/wp-admin"
        )

        fun isDitNhauHost(rawUrl: String): Boolean {
            val lower = rawUrl.lowercase(Locale.US)
            return "ditnhau." in lower || "ditnhau/" in lower
        }

        fun extractRootDomain(rawUrl: String): String {
            val host = runCatching { Uri.parse(rawUrl).host?.lowercase(Locale.US).orEmpty() }
                .getOrDefault("")
            if (host.isBlank()) return ""
            val parts = host.split('.').filter { it.isNotBlank() }
            return if (parts.size >= 2) parts.takeLast(2).joinToString(".") else host
        }

        fun isLikelyDetailUrl(url: String, allowedRootDomain: String): Boolean {
            if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
                return false
            }
            val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
            val targetRoot = extractRootDomain(url)
            if (allowedRootDomain.isNotBlank() && targetRoot != allowedRootDomain) return false
            val path = parsed.path?.lowercase(Locale.US).orEmpty()
            if (path.isBlank() || path == "/") return false
            if (NON_DETAIL_PATH_TOKENS.any { it in path }) return false
            return "/watch/" in path ||
                "/video/" in path ||
                "/phim/" in path ||
                "/movie/" in path ||
                (path.endsWith(".html") && path.length > 8)
        }

        fun titleFromUrl(rawUrl: String, fallback: String): String {
            val parsed = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return fallback
            val segments = parsed.pathSegments.orEmpty().filter { it.isNotBlank() && !it.all(Char::isDigit) }
            val rawSlug = segments.lastOrNull()
                ?.removeSuffix(".html")
                ?.removeSuffix(".htm")
                .orEmpty()
            if (rawSlug.isBlank() || rawSlug.length < 3) return fallback
            return rawSlug
                .replace('-', ' ')
                .replace('_', ' ')
                .split(' ')
                .filter { it.isNotBlank() }
                .joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
                .take(72)
                .ifBlank { fallback }
        }
    }
}
