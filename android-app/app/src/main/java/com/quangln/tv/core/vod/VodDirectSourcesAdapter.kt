package com.quangln.tv.core.vod

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

private val vodDirectJson = Json { ignoreUnknownKeys = true }

private fun parseJsonObjectOrNull(raw: String): JsonObject? =
    runCatching { vodDirectJson.parseToJsonElement(raw) as? JsonObject }.getOrNull()

private fun parseJsonArrayOrNull(raw: String): JsonArray? =
    runCatching { vodDirectJson.parseToJsonElement(raw) as? JsonArray }.getOrNull()

private fun JsonObject.jStr(key: String): String =
    (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content.orEmpty()

private fun JsonObject.jInt(key: String, default: Int = 0): Int =
    jStr(key).toIntOrNull() ?: default

private fun JsonObject.jBool(key: String, default: Boolean = false): Boolean =
    jStr(key).toBooleanStrictOrNull() ?: default

private fun JsonObject.jObj(key: String): JsonObject? = this[key] as? JsonObject

private fun JsonObject.jArr(key: String): JsonArray? = this[key] as? JsonArray

internal class VodVideoLibraryAdapter(private val client: OkHttpClient) {

    fun probeVideoLibrary(rawUrl: String): Boolean {
        val origin = normalizeSiteRoot(rawUrl)
        val body = getText(
            url = "$origin/wp-json/video-library/v1/videos?page=1&per_page=1",
            referer = "$origin/",
            accept = "application/json"
        )
        if (!body.startsWith("{")) return false
        val items = parseJsonObjectOrNull(body)?.jArr("items") ?: return false
        return items.isNotEmpty()
    }

    fun fetchCategories(rawUrl: String): List<VodCategory> {
        val origin = normalizeSiteRoot(rawUrl)
        val body = getText(
            url = "$origin/wp-json/video-library/v1/tags?per_page=60&orderby=count&order=desc",
            referer = "$origin/",
            accept = "application/json"
        )
        val base = mutableListOf(VodCategory("all", "Mới cập nhật"))
        if (!body.startsWith("{")) return base
        val arr = parseJsonObjectOrNull(body)?.jArr("items") ?: return base
        for (el in arr) {
            val o = el as? JsonObject ?: continue
            val slug = o.jStr("slug").trim()
            val name = o.jStr("name").trim()
            val count = o.jInt("video_count", 0)
            if (slug.isEmpty() || name.isEmpty()) continue
            val label = if (count > 0) "$name ($count)" else name
            base.add(VodCategory(id = "$TAG_CATEGORY_PREFIX$slug", name = label))
        }
        return base
    }

    fun fetchList(rawUrl: String, page: Int, categoryId: String?, keyword: String): VodPage {
        val origin = normalizeSiteRoot(rawUrl)
        val safePage = page.coerceAtLeast(1)
        val url = buildString {
            append(origin)
            append("/wp-json/video-library/v1/videos?page=").append(safePage)
            append("&per_page=").append(DEFAULT_PER_PAGE)
            append("&orderby=release_date&order=desc")
            val kw = keyword.trim()
            if (kw.isNotEmpty()) {
                append("&q=").append(URLEncoder.encode(kw, "UTF-8"))
            } else if (!categoryId.isNullOrBlank() && categoryId.startsWith(TAG_CATEGORY_PREFIX)) {
                val slug = categoryId.removePrefix(TAG_CATEGORY_PREFIX).trim()
                if (slug.isNotEmpty()) {
                    append("&tag=").append(URLEncoder.encode(slug, "UTF-8"))
                }
            }
        }
        val body = getText(url = url, referer = "$origin/", accept = "application/json")
        if (!body.startsWith("{")) {
            error("Không tải được dữ liệu VideoAPI (thiếu Referer hoặc máy chủ lỗi)")
        }
        return parseListJson(body, origin, safePage)
    }

    fun fetchDetail(rawUrl: String, item: VodItem): VodItem {
        val origin = normalizeSiteRoot(rawUrl)
        val numericId = item.id.removePrefix(ITEM_ID_PREFIX).trim()
        if (numericId.isEmpty() || numericId.toLongOrNull() == null) {
            return item
        }
        val embedUrl = "$origin/?vl_embed=$numericId"
        val embedHtml = getText(
            url = embedUrl,
            referer = "$origin/",
            accept = "text/html,application/xhtml+xml"
        )
        val refreshUrl = if (embedHtml.isNotEmpty()) extractRefreshUrl(embedHtml) else null
        val directEpisodes = if (!refreshUrl.isNullOrBlank()) {
            val streamJson = getText(
                url = refreshUrl,
                referer = "$origin/",
                accept = "application/json"
            )
            if (streamJson.startsWith("{")) parseStreamEpisodes(streamJson, origin) else emptyList()
        } else {
            emptyList()
        }

        val finalEpisodes = if (directEpisodes.isNotEmpty()) {
            directEpisodes
        } else {
            listOf(
                VodEpisode(
                    label = "Web Embed",
                    url = embedUrl,
                    streamType = "embed",
                    headers = mapOf("Referer" to "$origin/"),
                    skipDefaultReferer = true
                )
            )
        }
        return item.copy(
            episodes = finalEpisodes,
            referer = item.referer.ifBlank { embedUrl }
        )
    }

    private fun getText(url: String, referer: String, accept: String): String = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
            .header("Referer", referer)
            .header("Accept", accept)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
        }
    }.getOrDefault("")

    companion object {
        internal const val ITEM_ID_PREFIX = "vl_"
        internal const val TAG_CATEGORY_PREFIX = "vltag:"
        private const val DEFAULT_PER_PAGE = 24

        private val REFRESH_AUTO_REGEX = Regex("\"refresh\"\\s*:\\s*\\{\\s*\"auto\"\\s*:\\s*\"([^\"]+)\"")
        private val REFRESH_ANY_REGEX = Regex("\"refresh\"\\s*:\\s*\\{[^}]*\"[^\"]+\"\\s*:\\s*\"(https?:[^\"]+)\"")
        private val QUALITY_DIGITS_REGEX = Regex("(\\d{3,4})")

        fun isVideoLibraryUrl(rawUrl: String): Boolean {
            val lower = rawUrl.trim().lowercase(Locale.US)
            if (lower.isEmpty()) return false
            if ("/wp-json/video-library" in lower) return true
            val host = runCatching { URI(lower).host.orEmpty() }.getOrDefault("")
            return "pornapi." in host
        }

        fun normalizeSiteRoot(rawUrl: String): String {
            val clean = rawUrl.trim().trimEnd('/')
            val wpIdx = clean.indexOf("/wp-json", ignoreCase = true)
            val base = if (wpIdx > 0) clean.substring(0, wpIdx).trimEnd('/') else clean
            return runCatching {
                val uri = URI(base)
                val scheme = uri.scheme?.takeIf { it.isNotBlank() } ?: "https"
                val host = uri.host?.takeIf { it.isNotBlank() } ?: return@runCatching base
                val portPart = if (uri.port > 0) ":${uri.port}" else ""
                "$scheme://$host$portPart"
            }.getOrDefault(base)
        }

        internal fun parseListJson(rawJson: String, siteOrigin: String, fallbackPage: Int): VodPage {
            val root = parseJsonObjectOrNull(rawJson)
                ?: return VodPage(emptyList(), fallbackPage, fallbackPage, 0)
            val pg = root.jObj("pagination")
            val arr = root.jArr("items") ?: JsonArray(emptyList())
            val items = buildList {
                for (el in arr) {
                    val o = el as? JsonObject ?: continue
                    val rawId = o.jStr("id").trim()
                    val title = o.jStr("title").trim()
                    if (rawId.isEmpty() || title.isEmpty()) continue

                    val posterLocal = o.jObj("poster")?.jStr("local_url").orEmpty().trim()
                    val previewUrl = o.jObj("preview")?.jStr("url").orEmpty().trim()
                    val posterUrl = when {
                        posterLocal.startsWith("http") -> posterLocal
                        previewUrl.startsWith("http") -> previewUrl
                        else -> ""
                    }
                    val previewPath = previewUrl.substringBefore('?').lowercase(Locale.US)
                    val storyboardUrl = if (
                        previewUrl.startsWith("http") &&
                        (previewPath.endsWith(".jpg") || previewPath.endsWith(".jpeg") ||
                            previewPath.endsWith(".webp") || previewPath.endsWith(".png"))
                    ) {
                        previewUrl
                    } else {
                        ""
                    }

                    val releaseDate = o.jStr("release_date").trim()
                    val year = releaseDate.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()
                    val duration = o.jStr("duration_formatted").trim()
                    val has4k = o.jBool("has_4k", false)
                    val remarks = buildList {
                        if (duration.isNotEmpty()) add(duration)
                        if (has4k) add("4K")
                    }.joinToString(" • ")

                    val tags = buildList {
                        val tagsArr = o.jArr("tags") ?: JsonArray(emptyList())
                        for (tagEl in tagsArr) {
                            val t = (tagEl as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim().orEmpty()
                            if (t.isNotEmpty()) add(t)
                        }
                    }
                    val channelName = o.jObj("channel")?.jStr("name")?.trim().orEmpty()
                        .ifBlank { o.jStr("channel").trim() }
                    val categoryName = tags.take(3).joinToString(" • ").ifBlank { channelName }

                    val actors = buildList {
                        val actorsArr = o.jArr("actors") ?: JsonArray(emptyList())
                        for (entry in actorsArr) {
                            val name = when (entry) {
                                is JsonObject -> entry.jStr("name").trim()
                                is JsonPrimitive -> if (entry !is JsonNull) entry.content.trim() else ""
                                else -> ""
                            }
                            if (name.isNotEmpty()) add(name)
                        }
                    }
                    val rawDesc = o.jStr("description").trim()
                    val description = buildList {
                        if (rawDesc.isNotEmpty()) add(rawDesc)
                        if (channelName.isNotEmpty()) add("Kênh: $channelName")
                        if (actors.isNotEmpty()) add("Diễn viên: ${actors.joinToString(", ")}")
                    }.joinToString("\n")

                    val embedUrl = o.jStr("embed_url").trim()
                    val referer = if (embedUrl.startsWith("http")) embedUrl else "$siteOrigin/?vl_embed=$rawId"

                    add(
                        VodItem(
                            id = "$ITEM_ID_PREFIX$rawId",
                            sourceMode = VodSourceMode.CUSTOM_MACCMS,
                            title = title,
                            posterUrl = posterUrl,
                            year = year,
                            categoryName = categoryName,
                            remarks = remarks,
                            description = description,
                            referer = referer,
                            tags = tags,
                            previewStoryboardUrl = storyboardUrl
                        )
                    )
                }
            }
            val parsedPage = pg?.jInt("page", fallbackPage)?.takeIf { it > 0 } ?: fallbackPage
            val totalPages = pg?.jInt("total_pages", 1)?.takeIf { it > 0 } ?: 1
            val total = pg?.jInt("total", items.size) ?: items.size
            return VodPage(
                items = items,
                page = parsedPage,
                pageCount = totalPages,
                total = total
            )
        }

        internal fun extractRefreshUrl(embedHtml: String): String? {
            val raw = REFRESH_AUTO_REGEX.find(embedHtml)?.groupValues?.get(1)
                ?: REFRESH_ANY_REGEX.find(embedHtml)?.groupValues?.get(1)
                ?: return null
            return raw
                .replace("\\u0026", "&")
                .replace("\\/", "/")
                .replace("&amp;", "&")
                .trim()
                .takeIf { it.startsWith("http") }
        }

        internal fun parseStreamEpisodes(streamJson: String, siteOrigin: String): List<VodEpisode> {
            val arr = parseJsonObjectOrNull(streamJson)?.jArr("sources") ?: return emptyList()
            data class ScoredSource(val score: Int, val episode: VodEpisode)

            val headers = mapOf(
                "Referer" to "$siteOrigin/",
                "User-Agent" to VodWebPageResolver.MOBILE_CHROME_UA
            )
            val scored = buildList {
                for (el in arr) {
                    val o = el as? JsonObject ?: continue
                    val u = o.jStr("u").trim()
                    if (!u.startsWith("http://") && !u.startsWith("https://")) continue
                    val width = o.jInt("w", 0)
                    val rawD = o.jStr("d").trim()
                    val rawQ = o.jStr("q").trim()
                    val parsedQ = QUALITY_DIGITS_REGEX.find(rawQ)?.groupValues?.get(1)?.toIntOrNull()
                        ?: QUALITY_DIGITS_REGEX.find(rawD)?.groupValues?.get(1)?.toIntOrNull()
                        ?: 0
                    val score = if (width > 0) width else parsedQ
                    val isHls = ".m3u8" in u.lowercase(Locale.US)
                    val qualityLabel = when {
                        rawQ.isNotEmpty() && !rawQ.equals("auto", ignoreCase = true) -> rawQ
                        parsedQ > 0 -> "${parsedQ}p"
                        width >= 3800 -> "4K"
                        width >= 1900 -> "1080p"
                        width >= 1200 -> "720p"
                        width >= 800 -> "480p"
                        else -> if (isHls) "Auto HLS" else "Direct MP4"
                    }
                    add(
                        ScoredSource(
                            score = score,
                            episode = VodEpisode(
                                label = qualityLabel,
                                url = u,
                                streamType = if (isHls) "hls" else "mp4",
                                headers = headers,
                                skipDefaultReferer = true
                            )
                        )
                    )
                }
            }
            return scored
                .sortedByDescending { it.score }
                .distinctBy { it.episode.url }
                .map { it.episode }
        }
    }
}

internal class VodPornhubAdapter(private val client: OkHttpClient) {

    fun fetchCategories(rawUrl: String): List<VodCategory> {
        val base = normalizeSiteRoot(rawUrl)
        val html = getText("$base/categories", referer = "$base/")
        if (html.isEmpty()) {
            return listOf(
                VodCategory("all", "Xem nhiều"),
                VodCategory(LATEST_CATEGORY_ID, "Mới nhất")
            )
        }
        return parseCategoriesHtml(html)
    }

    fun fetchList(rawUrl: String, page: Int, categoryId: String?, keyword: String): VodPage {
        val base = normalizeSiteRoot(rawUrl)
        val safePage = page.coerceAtLeast(1)
        val kw = keyword.trim()
        val url = when {
            kw.isNotEmpty() -> "$base/video/search?search=${URLEncoder.encode(kw, "UTF-8")}&page=$safePage"
            categoryId == LATEST_CATEGORY_ID -> "$base/video?o=cm&page=$safePage"
            !categoryId.isNullOrBlank() && categoryId.startsWith(CATEGORY_PREFIX) -> {
                val catId = categoryId.removePrefix(CATEGORY_PREFIX).trim()
                "$base/video?c=${URLEncoder.encode(catId, "UTF-8")}&page=$safePage"
            }
            else -> "$base/video?o=mv&page=$safePage"
        }
        val html = getText(url, referer = "$base/")
        if (html.isEmpty()) {
            error("Không kết nối được Pornhub (nhà mạng có thể đang chặn hoặc timeout)")
        }
        return parseListHtml(html, base, safePage)
    }

    fun fetchDetail(rawUrl: String, item: VodItem): VodItem {
        val base = normalizeSiteRoot(rawUrl)
        val vkey = item.id.removePrefix(ITEM_ID_PREFIX).trim()
        val pageUrl = if (item.referer.startsWith("http")) item.referer else "$base/view_video.php?viewkey=$vkey"
        val html = getText(pageUrl, referer = "$base/")
        val directEpisodes = if (html.isNotEmpty()) extractDirectEpisodesFromHtml(html, base) else emptyList()
        val finalEpisodes = if (directEpisodes.isNotEmpty()) {
            directEpisodes
        } else {
            listOf(
                VodEpisode(
                    label = "Web Embed",
                    url = "$base/embed/$vkey",
                    streamType = "embed",
                    headers = mapOf("Referer" to "$base/"),
                    skipDefaultReferer = true
                )
            )
        }
        return item.copy(
            episodes = finalEpisodes,
            referer = pageUrl
        )
    }

    private fun getText(url: String, referer: String): String = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", referer)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
        }
    }.getOrDefault("")

    companion object {
        internal const val ITEM_ID_PREFIX = "ph_"
        internal const val LATEST_CATEGORY_ID = "ph:latest"
        internal const val CATEGORY_PREFIX = "phcat:"

        private val CATEGORY_LINK_REGEX = Regex(
            "href=\"/video\\?c=(\\d+)\"[^>]*>(.{0,400}?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL)
        )
        private val HTML_TAG_REGEX = Regex("<[^>]+>")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val VIDEO_COUNT_REGEX = Regex("([\\d.,]+)\\s*Videos?", RegexOption.IGNORE_CASE)
        private val TRAILING_VIDEOS_REGEX = Regex("\\s*[\\d.,]+\\s*Videos?\\s*$", RegexOption.IGNORE_CASE)
        private val VKEY_REGEX = Regex("data-video-vkey=\"([^\"]+)\"")
        private val TITLE_REGEX = Regex("title=\"([^\"]+)\"")
        private val THUMB_REGEX = Regex("<img[^>]+(?:src|data-image|data-thumb_url|data-mediumthumb)=\"(https?://[^\"]+)\"")
        private val DURATION_REGEX = Regex("class=\"duration\">\\s*([^<]+?)\\s*<")

        fun isPornhubUrl(rawUrl: String): Boolean {
            val lower = rawUrl.trim().lowercase(Locale.US)
            if (lower.isEmpty()) return false
            val host = runCatching { URI(lower).host.orEmpty() }.getOrDefault("")
            return host == "pornhub.com" || host.endsWith(".pornhub.com") ||
                host == "pornhub.org" || host.endsWith(".pornhub.org")
        }

        fun normalizeSiteRoot(rawUrl: String): String {
            val clean = rawUrl.trim().trimEnd('/')
            return runCatching {
                val uri = URI(clean)
                val scheme = uri.scheme?.takeIf { it.isNotBlank() } ?: "https"
                val rawHost = uri.host?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
                    ?: return@runCatching "https://www.pornhub.com"
                val host = if (rawHost == "pornhub.com") "www.pornhub.com" else rawHost
                "$scheme://$host"
            }.getOrDefault("https://www.pornhub.com")
        }

        internal fun parseCategoriesHtml(html: String): List<VodCategory> {
            data class RawCat(val id: Int, val name: String, val count: Int)

            val map = LinkedHashMap<Int, RawCat>()
            for (m in CATEGORY_LINK_REGEX.findAll(html)) {
                val id = m.groupValues[1].toIntOrNull() ?: continue
                if (map.containsKey(id)) continue
                val stripped = unescapeHtml(m.groupValues[2].replace(HTML_TAG_REGEX, " "))
                    .replace(WHITESPACE_REGEX, " ")
                    .trim()
                val count = VIDEO_COUNT_REGEX.find(stripped)?.groupValues?.get(1)
                    ?.replace(Regex("[.,]"), "")
                    ?.toIntOrNull() ?: 0
                val name = stripped.replace(TRAILING_VIDEOS_REGEX, "").trim()
                if (name.isNotEmpty()) {
                    map[id] = RawCat(id, name, count)
                }
            }
            val result = mutableListOf(
                VodCategory("all", "Xem nhiều"),
                VodCategory(LATEST_CATEGORY_ID, "Mới nhất")
            )
            map.values
                .sortedByDescending { it.count }
                .forEach { result.add(VodCategory(id = "$CATEGORY_PREFIX${it.id}", name = it.name)) }
            return result
        }

        internal fun parseListHtml(html: String, base: String, page: Int): VodPage {
            if (html.isEmpty()) return VodPage(emptyList(), page, page, 0)
            val blocks = html.split("class=\"pcVideoListItem").drop(1)
            val items = blocks.mapNotNull { block ->
                val vk = VKEY_REGEX.find(block)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                val title = TITLE_REGEX.find(block)?.groupValues?.get(1)
                    ?.let(::unescapeHtml)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                val thumb = THUMB_REGEX.find(block)?.groupValues?.get(1)
                    ?.let(::unescapeHtml)
                    ?.trim()
                    .orEmpty()
                val duration = DURATION_REGEX.find(block)?.groupValues?.get(1)?.trim().orEmpty()
                VodItem(
                    id = "$ITEM_ID_PREFIX$vk",
                    sourceMode = VodSourceMode.CUSTOM_MACCMS,
                    title = title,
                    posterUrl = thumb,
                    remarks = duration,
                    referer = "$base/view_video.php?viewkey=$vk"
                )
            }
            return VodPage(
                items = items,
                page = page,
                pageCount = if (items.isEmpty()) page else page + 1,
                total = 0
            )
        }

        internal fun extractMediaDefinitionsArray(html: String): JsonArray? {
            val key = "\"mediaDefinitions\":["
            val idx = html.indexOf(key)
            if (idx < 0) return null
            val start = idx + key.length - 1
            var depth = 0
            var inStr = false
            var escaped = false
            for (j in start until html.length) {
                val c = html[j]
                if (inStr) {
                    when {
                        escaped -> escaped = false
                        c == '\\' -> escaped = true
                        c == '"' -> inStr = false
                    }
                } else {
                    when (c) {
                        '"' -> inStr = true
                        '[' -> depth++
                        ']' -> {
                            depth--
                            if (depth == 0) {
                                return parseJsonArrayOrNull(html.substring(start, j + 1))
                            }
                        }
                    }
                }
            }
            return null
        }

        internal fun extractDirectEpisodesFromHtml(html: String, base: String): List<VodEpisode> {
            val arr = extractMediaDefinitionsArray(html) ?: return emptyList()
            data class Candidate(val quality: Int, val episode: VodEpisode)

            val headers = mapOf(
                "Referer" to "$base/",
                "User-Agent" to VodWebPageResolver.MOBILE_CHROME_UA
            )
            val hlsList = mutableListOf<Candidate>()
            val mp4List = mutableListOf<Candidate>()
            for (el in arr) {
                val o = el as? JsonObject ?: continue
                val format = o.jStr("format").trim().lowercase(Locale.US)
                val url = o.jStr("videoUrl").trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) continue
                if ("/video/get_media" in url) continue
                val q = o.jStr("quality").trim().toIntOrNull() ?: o.jInt("height", 0)
                when (format) {
                    "hls" -> {
                        val label = if (q > 0) "${q}p (HLS)" else "HLS"
                        hlsList.add(
                            Candidate(
                                quality = q,
                                episode = VodEpisode(
                                    label = label,
                                    url = url,
                                    streamType = "hls",
                                    headers = headers,
                                    skipDefaultReferer = true
                                )
                            )
                        )
                    }
                    "mp4" -> {
                        val label = if (q > 0) "${q}p (MP4)" else "MP4"
                        mp4List.add(
                            Candidate(
                                quality = q,
                                episode = VodEpisode(
                                    label = label,
                                    url = url,
                                    streamType = "mp4",
                                    headers = headers,
                                    skipDefaultReferer = true
                                )
                            )
                        )
                    }
                }
            }
            val chosen = if (hlsList.isNotEmpty()) hlsList else mp4List
            return chosen
                .sortedByDescending { it.quality }
                .distinctBy { it.episode.url }
                .map { it.episode }
        }

        private fun unescapeHtml(raw: String): String = raw
            .replace("&amp;", "&")
            .replace("&#038;", "&")
            .replace("&#039;", "'")
            .replace("&#8217;", "\u2019")
            .replace("&quot;", "\"")
    }
}
