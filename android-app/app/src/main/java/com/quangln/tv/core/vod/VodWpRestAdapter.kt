package com.quangln.tv.core.vod

import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal class VodWpRestAdapter(private val client: OkHttpClient) {

    private val restBaseCache = ConcurrentHashMap<String, String>()
    private val siteTitleCache = ConcurrentHashMap<String, String>()
    private val webResolver = VodWebPageResolver(client)

    fun normalizeWpSiteBase(rawUrl: String): String {
        val clean = rawUrl.trim().trimEnd('/')
        val wpIdx = clean.indexOf("/wp-json", ignoreCase = true)
        if (wpIdx > 0) {
            return clean.substring(0, wpIdx).trimEnd('/')
        }
        return runCatching {
            val uri = URI(clean)
            val portPart = if (uri.port > 0) ":${uri.port}" else ""
            "${uri.scheme}://${uri.host}$portPart"
        }.getOrDefault(clean)
    }

    private fun buildV2Base(rawUrl: String): String =
        "${normalizeWpSiteBase(rawUrl)}/wp-json/wp/v2"

    fun fetchSiteTitle(rawUrl: String): String {
        val siteBase = normalizeWpSiteBase(rawUrl)
        siteTitleCache[siteBase]?.let { return it }
        val name = runCatching {
            val body = executeGet("$siteBase/wp-json", siteBase).body.trim()
            if (!body.startsWith("{")) return@runCatching ""
            decodeHtmlEntities(JSONObject(body).optString("name").trim())
        }.getOrDefault("")
        if (name.isNotBlank()) siteTitleCache[siteBase] = name
        return name
    }

    fun probeWpSite(rawUrl: String): Boolean {
        val siteBase = normalizeWpSiteBase(rawUrl)
        val v2 = "$siteBase/wp-json/wp/v2"
        val postsProbe = runCatching { executeGet("$v2/posts?per_page=1", siteBase) }.getOrNull()
        if (postsProbe != null && postsProbe.code in 200..299 && postsProbe.body.trimStart().startsWith("[")) {
            val arr = runCatching { JSONArray(postsProbe.body) }.getOrNull()
            if (arr != null && arr.length() > 0) {
                restBaseCache[siteBase] = "posts"
                return true
            }
        }
        val typesProbe = runCatching { executeGet("$v2/types", siteBase) }.getOrNull() ?: return false
        if (typesProbe.code !in 200..299 || !typesProbe.body.trimStart().startsWith("{")) return false
        val typesObj = runCatching { JSONObject(typesProbe.body) }.getOrNull() ?: return false
        for (candidate in PREFERRED_POST_TYPES) {
            val entry = typesObj.optJSONObject(candidate) ?: continue
            val rb = entry.optString("rest_base").trim()
            if (rb.isNotBlank()) {
                restBaseCache[siteBase] = rb
                return true
            }
        }
        if (typesObj.has("post")) {
            restBaseCache[siteBase] = "posts"
            return true
        }
        return false
    }

    fun fetchCategories(rawUrl: String): List<VodCategory> {
        val siteBase = normalizeWpSiteBase(rawUrl)
        val v2 = buildV2Base(rawUrl)
        val base = mutableListOf(VodCategory("all", "Mới cập nhật"))
        val resp = runCatching {
            executeGet("$v2/categories?per_page=40&hide_empty=true&orderby=count&order=desc", siteBase)
        }.getOrNull()
        val body = if (resp != null && resp.code in 200..299 && resp.body.trimStart().startsWith("[")) {
            resp.body
        } else {
            runCatching { executeGet("$v2/categories?per_page=15", siteBase) }
                .getOrNull()
                ?.takeIf { it.code in 200..299 && it.body.trimStart().startsWith("[") }
                ?.body
                .orEmpty()
        }
        if (body.isNotBlank()) {
            val arr = runCatching { JSONArray(body) }.getOrNull()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", -1)
                    val name = decodeHtmlEntities(obj.optString("name").trim())
                    val count = obj.optInt("count", 1)
                    if (id > 0 && name.isNotBlank() && count > 0) {
                        base.add(VodCategory(id = "wpcat:$id", name = name))
                    }
                }
            }
        }
        return base.distinctBy { it.id }
    }

    fun fetchList(
        rawUrl: String,
        page: Int,
        categoryId: String?,
        keyword: String
    ): VodPage {
        val siteBase = normalizeWpSiteBase(rawUrl)
        val v2 = buildV2Base(rawUrl)
        val restBase = restBaseCache[siteBase] ?: run {
            probeWpSite(rawUrl)
            restBaseCache[siteBase] ?: "posts"
        }
        val safePage = page.coerceAtLeast(1)
        val kw = keyword.trim()
        val cat = categoryId?.trim().orEmpty()

        val commonQuery = buildString {
            append("page=").append(safePage)
            if (cat.startsWith("wpcat:")) {
                val cid = cat.removePrefix("wpcat:").trim()
                if (cid.isNotBlank()) append("&categories=").append(encodeQuery(cid))
            }
            if (kw.isNotEmpty()) {
                append("&search=").append(encodeQuery(kw))
            }
        }

        var resp = executeGet("$v2/$restBase?$commonQuery&per_page=24&_embed=1", siteBase)
        if (resp.code == 400 || resp.code == 403 || !resp.body.trimStart().startsWith("[")) {
            // Restricted WP-REST fallback: smaller per_page without _embed
            resp = executeGet("$v2/$restBase?$commonQuery&per_page=10", siteBase)
        }
        if (resp.code !in 200..299) {
            error("WP-REST HTTP ${resp.code}")
        }
        val trimmed = resp.body.trim()
        if (!trimmed.startsWith("[")) {
            error("Nguồn không trả về danh sách JSON WordPress hợp lệ")
        }

        val arr = JSONArray(trimmed)
        val items = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parsePostSummary(obj, siteBase, restBase))
            }
        }
        val total = resp.headers["x-wp-total"]?.toIntOrNull()?.takeIf { it > 0 } ?: items.size
        val totalPages = resp.headers["x-wp-totalpages"]?.toIntOrNull()?.takeIf { it > 0 }
            ?: if (items.size >= 10) safePage + 1 else safePage

        return VodPage(
            items = items,
            page = safePage,
            pageCount = totalPages,
            total = total
        )
    }

    fun fetchDetail(rawUrl: String, item: VodItem): VodItem {
        val siteBase = normalizeWpSiteBase(rawUrl)
        val v2 = buildV2Base(rawUrl)
        val parts = item.id.split('|')
        val restBase = if (parts.size >= 3 && parts[0] == "wp") parts[1] else (restBaseCache[siteBase] ?: "posts")
        val postId = if (parts.size >= 3 && parts[0] == "wp") parts[2] else item.id

        val postObj = runCatching {
            val r = executeGet("$v2/$restBase/$postId?_embed=1", siteBase)
            val body = if (r.code in 200..299 && r.body.trimStart().startsWith("{")) {
                r.body
            } else {
                executeGet("$v2/$restBase/$postId", siteBase).takeIf { it.code in 200..299 }?.body.orEmpty()
            }
            if (body.trimStart().startsWith("{")) JSONObject(body) else null
        }.getOrNull()

        val title = postObj?.optJSONObject("title")?.optString("rendered")
            ?.let { cleanHtmlText(decodeHtmlEntities(it)) }
            ?.ifBlank { item.title }
            ?: item.title
        val postLink = postObj?.optString("link")?.trim().orEmpty().ifBlank { item.referer }
        val contentHtml = postObj?.optJSONObject("content")?.optString("rendered").orEmpty()
        val excerptHtml = postObj?.optJSONObject("excerpt")?.optString("rendered").orEmpty()
        val desc = cleanHtmlText(decodeHtmlEntities(contentHtml.ifBlank { excerptHtml })).ifBlank { item.description }
        val poster = postObj?.let { extractPoster(it, contentHtml, excerptHtml, siteBase) }.orEmpty().ifBlank { item.posterUrl }
        val catName = postObj?.let { extractEmbeddedCategories(it) }.orEmpty().ifBlank { item.categoryName }
        val year = postObj?.optString("date")?.take(4)?.takeIf { it.all(Char::isDigit) }.orEmpty().ifBlank { item.year }

        val episodes = LinkedHashMap<String, VodEpisode>()
        val postJsonText = postObj?.toString().orEmpty()

        // Tier 1: Direct m3u8 / mp4 inside WP-REST JSON (content, acf, meta)
        extractDirectStreamsFromBlob(contentHtml + "\n" + postJsonText, postLink).forEach { ep ->
            episodes.putIfAbsent(ep.url, ep)
        }

        // Tier 2: Fetch post HTML for JS Player configs, direct streams, Blogger video.g, and iframes
        var pageHtml = ""
        if (postLink.startsWith("http", ignoreCase = true) && episodes.isEmpty()) {
            pageHtml = runCatching { executeGet(postLink, siteBase) }
                .getOrNull()
                ?.takeIf { it.code in 200..299 }
                ?.body
                .orEmpty()
            if (pageHtml.isNotBlank()) {
                extractDirectStreamsFromBlob(pageHtml, postLink).forEach { ep ->
                    episodes.putIfAbsent(ep.url, ep)
                }
            }
        }

        // Tier 2B & Tier 3: Blogger video.g resolver + iframejav / generic video iframes
        val combinedHtml = contentHtml + "\n" + pageHtml
        val isDitNhau = VodWebPageResolver.isDitNhauHost(postLink.ifBlank { siteBase })
        if (isDitNhau && postLink.startsWith("http", ignoreCase = true)) {
            episodes[postLink] = VodEpisode(
                label = "Trình phát Web (JS Player)",
                url = postLink,
                streamType = "embed",
                headers = mapOf("Referer" to siteBase),
                skipDefaultReferer = true
            )
        } else {
            // Specialized resolvers (player.php, vscloud.club, data-video cd-vs, xhamster, .vl HLS)
            webResolver.resolveFromHtml(postLink.ifBlank { siteBase }, combinedHtml).forEach { play ->
                when (play) {
                    is WebResolvedPlay.Direct -> episodes.putIfAbsent(
                        play.url,
                        VodEpisode(
                            label = play.label,
                            url = play.url,
                            streamType = play.streamType,
                            headers = if (!play.referer.isNullOrBlank()) mapOf("Referer" to play.referer) else emptyMap(),
                            skipDefaultReferer = true
                        )
                    )
                    is WebResolvedPlay.Embed -> episodes.putIfAbsent(
                        play.url,
                        VodEpisode(
                            label = play.label,
                            url = play.url,
                            streamType = "embed",
                            headers = if (!play.referer.isNullOrBlank()) mapOf("Referer" to play.referer) else emptyMap(),
                            skipDefaultReferer = true
                        )
                    )
                }
            }
            val iframeUrls = extractIframeUrls(combinedHtml, postLink.ifBlank { siteBase })
            var serverCounter = 1
            for (iframeUrl in iframeUrls) {
                if (iframeUrl.contains("blogger.com/video.g", ignoreCase = true)) {
                    val bloggerMp4 = resolveBloggerVideoUrl(iframeUrl, postLink.ifBlank { siteBase })
                    if (bloggerMp4 != null) {
                        episodes.putIfAbsent(
                            bloggerMp4,
                            VodEpisode(
                                label = "Blogger HD",
                                url = bloggerMp4,
                                streamType = "mp4",
                                skipDefaultReferer = true
                            )
                        )
                    } else {
                        episodes.putIfAbsent(
                            iframeUrl,
                            VodEpisode(
                                label = "Blogger (Web)",
                                url = iframeUrl,
                                streamType = "embed",
                                headers = if (postLink.isNotBlank()) mapOf("Referer" to postLink) else emptyMap(),
                                skipDefaultReferer = true
                            )
                        )
                    }
                    continue
                }
                val hostTag = extractHostShort(iframeUrl)
                val lbl = if (hostTag.isNotBlank()) "Server $serverCounter ($hostTag) (Web)" else "Server $serverCounter (Web)"
                serverCounter++
                episodes.putIfAbsent(
                    iframeUrl,
                    VodEpisode(
                        label = lbl,
                        url = iframeUrl,
                        streamType = "embed",
                        headers = if (postLink.isNotBlank()) mapOf("Referer" to postLink) else emptyMap(),
                        skipDefaultReferer = true
                    )
                )
                if (serverCounter > 8) break
            }
        }

        // Tier 4: Restricted WP-REST + dynamic JS Player fallback (load post page in WebView Sniffer)
        if (episodes.isEmpty() && postLink.startsWith("http", ignoreCase = true)) {
            episodes[postLink] = VodEpisode(
                label = "Trình phát Web (JS Player)",
                url = postLink,
                streamType = "embed",
                headers = mapOf("Referer" to siteBase),
                skipDefaultReferer = true
            )
        }

        val orderedEpisodes = episodes.values.sortedBy { if (it.isEmbed) 1 else 0 }
        return item.copy(
            title = title,
            posterUrl = poster,
            year = year,
            categoryName = catName,
            description = desc,
            episodes = orderedEpisodes,
            referer = postLink.ifBlank { siteBase }
        )
    }

    private fun parsePostSummary(obj: JSONObject, siteBase: String, restBase: String): VodItem {
        val postId = obj.optInt("id", 0).toString()
        val rawTitle = obj.optJSONObject("title")?.optString("rendered").orEmpty()
        val title = cleanHtmlText(decodeHtmlEntities(rawTitle)).ifBlank { "Video #$postId" }
        val link = obj.optString("link").trim().ifBlank { siteBase }
        val contentHtml = obj.optJSONObject("content")?.optString("rendered").orEmpty()
        val excerptHtml = obj.optJSONObject("excerpt")?.optString("rendered").orEmpty()
        val poster = extractPoster(obj, contentHtml, excerptHtml, siteBase)
        val year = obj.optString("date").take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()
        val catName = extractEmbeddedCategories(obj)
        val desc = cleanHtmlText(decodeHtmlEntities(excerptHtml.ifBlank { contentHtml })).take(280)
        val hasDirectHint = DIRECT_STREAM_HINT_REGEX.containsMatchIn(contentHtml)
        val remarks = when {
            hasDirectHint -> "HLS / HD"
            contentHtml.contains("blogger.com/video.g", ignoreCase = true) -> "Blogger"
            contentHtml.contains("<iframe", ignoreCase = true) -> "Embed"
            else -> "WP"
        }

        return VodItem(
            id = "wp|$restBase|$postId",
            sourceMode = VodSourceMode.CUSTOM_MACCMS,
            title = title,
            posterUrl = poster,
            year = year,
            area = "",
            categoryName = catName,
            remarks = remarks,
            description = desc,
            episodes = emptyList(),
            referer = link
        )
    }

    private fun extractPoster(obj: JSONObject, contentHtml: String, excerptHtml: String, siteBase: String): String {
        val embeddedMedia = obj.optJSONObject("_embedded")?.optJSONArray("wp:featuredmedia")?.optJSONObject(0)
        val fromEmbed = embeddedMedia?.optJSONObject("media_details")
            ?.optJSONObject("sizes")
            ?.optJSONObject("medium_large")
            ?.optString("source_url")
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: embeddedMedia?.optString("source_url")?.takeIf { it.startsWith("http", ignoreCase = true) }
        if (!fromEmbed.isNullOrBlank()) return fromEmbed

        val jetpack = obj.optString("jetpack_featured_media_url").trim()
        if (jetpack.startsWith("http", ignoreCase = true)) return jetpack

        val yoastImg = obj.optJSONObject("yoast_head_json")
            ?.optJSONArray("og_image")
            ?.optJSONObject(0)
            ?.optString("url")
            ?.trim()
        if (!yoastImg.isNullOrBlank() && yoastImg.startsWith("http", ignoreCase = true)) return yoastImg

        val imgMatch = HTML_IMG_SRC_REGEX.find(contentHtml.ifBlank { excerptHtml })
        val fromContent = imgMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (fromContent.isNotBlank()) {
            return resolveRelativeUrl(siteBase, decodeHtmlEntities(fromContent))
        }

        val acf = obj.optJSONObject("acf") ?: obj.optJSONObject("meta")
        if (acf != null) {
            for (k in POSTER_META_KEYS) {
                val v = acf.optString(k).trim()
                if (v.startsWith("http", ignoreCase = true)) return v
            }
        }
        return ""
    }

    private fun extractEmbeddedCategories(obj: JSONObject): String {
        val terms = obj.optJSONObject("_embedded")?.optJSONArray("wp:term") ?: return ""
        val names = mutableListOf<String>()
        for (i in 0 until terms.length()) {
            val group = terms.optJSONArray(i) ?: continue
            for (j in 0 until group.length()) {
                val term = group.optJSONObject(j) ?: continue
                if (term.optString("taxonomy") == "category" || i == 0) {
                    val n = decodeHtmlEntities(term.optString("name").trim())
                    if (n.isNotBlank()) names.add(n)
                }
            }
        }
        return names.distinct().take(3).joinToString(", ")
    }

    private fun extractDirectStreamsFromBlob(rawBlob: String, referer: String): List<VodEpisode> {
        if (rawBlob.isBlank()) return emptyList()
        val unescaped = rawBlob
            .replace("\\/", "/")
            .replace("&amp;", "&")
            .replace("&#038;", "&")
        val found = LinkedHashMap<String, VodEpisode>()

        for (m in DIRECT_STREAM_URL_REGEX.findAll(unescaped)) {
            val url = m.value.trimEnd('"', '\'', ')', ']', ';', ',', '\\')
            if (isSkippedStreamCandidate(url)) continue
            val pathLower = url.substringBefore('?').lowercase(Locale.US)
            val streamType = when {
                pathLower.endsWith(".m3u8") -> "hls"
                pathLower.endsWith(".mp4") || pathLower.endsWith(".mkv") || pathLower.endsWith(".webm") -> "mp4"
                else -> "auto"
            }
            val label = when {
                found.isEmpty() && streamType == "hls" -> "HLS trực tiếp"
                streamType == "hls" -> "HLS #${found.size + 1}"
                found.isEmpty() -> "MP4 trực tiếp"
                else -> "MP4 #${found.size + 1}"
            }
            found.putIfAbsent(
                url,
                VodEpisode(
                    label = label,
                    url = url,
                    streamType = streamType,
                    headers = if (referer.startsWith("http", ignoreCase = true)) mapOf("Referer" to referer) else emptyMap(),
                    skipDefaultReferer = true
                )
            )
            if (found.size >= 6) break
        }

        // Single-layer base64 atob("...") check for obfuscated JS players
        if (found.isEmpty()) {
            for (m in ATOB_STRING_REGEX.findAll(unescaped)) {
                val b64 = m.groupValues[1]
                val decoded = runCatching {
                    String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
                }.getOrDefault("")
                if (decoded.startsWith("http", ignoreCase = true) && DIRECT_STREAM_HINT_REGEX.containsMatchIn(decoded)) {
                    val cleanDecoded = decoded.trim()
                    val isM3u8 = cleanDecoded.contains(".m3u8", ignoreCase = true)
                    found.putIfAbsent(
                        cleanDecoded,
                        VodEpisode(
                            label = if (isM3u8) "HLS (JS)" else "MP4 (JS)",
                            url = cleanDecoded,
                            streamType = if (isM3u8) "hls" else "mp4",
                            headers = if (referer.startsWith("http", ignoreCase = true)) mapOf("Referer" to referer) else emptyMap(),
                            skipDefaultReferer = true
                        )
                    )
                    if (found.size >= 4) break
                }
            }
        }
        return found.values.toList()
    }

    private fun extractIframeUrls(html: String, baseUrl: String): List<String> {
        if (html.isBlank()) return emptyList()
        val unescaped = html.replace("\\/", "/")
        val out = LinkedHashSet<String>()
        for (m in IFRAME_SRC_REGEX.findAll(unescaped)) {
            val rawSrc = decodeHtmlEntities(m.groupValues[1].trim())
            if (rawSrc.isBlank() || rawSrc.startsWith("data:") || rawSrc.startsWith("javascript:") || rawSrc == "about:blank") {
                continue
            }
            val resolved = resolveRelativeUrl(baseUrl, rawSrc)
            if (!resolved.startsWith("http://", ignoreCase = true) && !resolved.startsWith("https://", ignoreCase = true)) {
                continue
            }
            if (isSkippedIframeHost(resolved)) continue
            out.add(resolved)
            if (out.size >= 10) break
        }
        return out.toList()
    }

    private fun resolveBloggerVideoUrl(bloggerUrl: String, referer: String): String? {
        return runCatching {
            val html = executeGet(bloggerUrl, referer).takeIf { it.code in 200..299 }?.body.orEmpty()
            if (html.isBlank()) return@runCatching null
            val cfgMatch = BLOGGER_CONFIG_REGEX.find(html) ?: return@runCatching null
            val json = JSONObject(cfgMatch.groupValues[1])
            val streams = json.optJSONArray("streams") ?: return@runCatching null
            var bestUrl: String? = null
            var bestFormat = -1
            for (i in 0 until streams.length()) {
                val s = streams.optJSONObject(i) ?: continue
                val playUrl = s.optString("play_url").trim()
                val fmt = s.optInt("format_id", 0)
                if (playUrl.startsWith("http", ignoreCase = true) && fmt >= bestFormat) {
                    bestFormat = fmt
                    bestUrl = playUrl
                }
            }
            bestUrl
        }.getOrNull()
    }

    private fun isSkippedStreamCandidate(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return "preview" in lower || "trailer" in lower || "sample" in lower && "example" in lower
    }

    private fun isSkippedIframeHost(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return SKIPPED_IFRAME_HOSTS.any { it in lower }
    }

    private fun extractHostShort(url: String): String =
        runCatching { URI(url).host.orEmpty().removePrefix("www.").substringBefore('.') }
            .getOrDefault("")
            .take(14)

    private fun resolveRelativeUrl(baseUrl: String, ref: String): String {
        if (ref.startsWith("//")) return "https:$ref"
        if (ref.startsWith("http://", ignoreCase = true) || ref.startsWith("https://", ignoreCase = true)) return ref
        return runCatching { URI(baseUrl).resolve(ref).toString() }.getOrDefault(ref)
    }

    private data class SimpleHttpResponse(
        val code: Int,
        val body: String,
        val headers: Map<String, String>
    )

    private fun executeGet(url: String, referer: String?): SimpleHttpResponse {
        val b = Request.Builder()
            .url(url)
            .header("User-Agent", MOBILE_UA)
            .header("Accept", "application/json,text/html,application/xhtml+xml,*/*")
        if (!referer.isNullOrBlank()) {
            b.header("Referer", referer)
        }
        client.newCall(b.build()).execute().use { resp ->
            val hMap = LinkedHashMap<String, String>()
            resp.headers.forEach { (k, v) -> hMap[k.lowercase(Locale.US)] = v }
            return SimpleHttpResponse(
                code = resp.code,
                body = resp.body?.string().orEmpty(),
                headers = hMap
            )
        }
    }

    private fun cleanHtmlText(raw: String): String {
        if (raw.isBlank()) return ""
        return raw.replace(HTML_TAG_REGEX, " ")
            .replace("&nbsp;", " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    private fun decodeHtmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&#39;", "'")
        .replace("&#8211;", "–")
        .replace("&#8212;", "—")
        .replace("&#8217;", "'")
        .replace("&#8220;", "\"")
        .replace("&#8221;", "\"")
        .replace("&#038;", "&")
        .replace("&nbsp;", " ")

    private fun encodeQuery(text: String): String = URLEncoder.encode(text, "UTF-8")

    companion object {
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private val PREFERRED_POST_TYPES = listOf(
            "movies", "movie", "videos", "video", "phim", "film", "films", "jav", "episodes", "tvshows"
        )
        private val POSTER_META_KEYS = listOf("poster", "thumb", "thumbnail", "image", "poster_url", "thumb_url")
        private val SKIPPED_IFRAME_HOSTS = listOf(
            "doubleclick", "googlesyndication", "googleadservices", "googletagmanager",
            "facebook.com/plugins", "google.com/recaptcha", "challenges.cloudflare.com",
            "disqus.com", "popads", "popcash", "exoclick", "juicyads", "trafficjunky",
            "adsterra", "propellerads", "hilltopads", "clickadu", "tsyndicate", "realsrv",
            "chaturbate", "stripchat", "mgid.com", "adskeeper", "acscdn"
        )

        private val HTML_TAG_REGEX = Regex("<[^>]+>")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val DIRECT_STREAM_HINT_REGEX = Regex("\\.(m3u8|mp4|mkv|webm)(\\?|$|[\"'])", RegexOption.IGNORE_CASE)
        private val DIRECT_STREAM_URL_REGEX = Regex("https?://[^\\s\"'<>\\\\]+\\.(?:m3u8|mp4|mkv|webm)(?:\\?[^\\s\"'<>\\\\]*)?", RegexOption.IGNORE_CASE)
        private val HTML_IMG_SRC_REGEX = Regex("<img[^>]+(?:data-lazy-src|data-src|src)=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        private val IFRAME_SRC_REGEX = Regex("<iframe[^>]+(?:data-litespeed-src|data-src|src)=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        private val ATOB_STRING_REGEX = Regex("atob\\([\"']([A-Za-z0-9+/=]{16,})[\"']\\)")
        private val BLOGGER_CONFIG_REGEX = Regex("var\\s+VIDEO_CONFIG\\s*=\\s*(\\{.+?\\})\\s*;", setOf(RegexOption.DOT_MATCHES_ALL))
    }
}
