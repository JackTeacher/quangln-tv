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

internal val vodDirectJson = Json { ignoreUnknownKeys = true }

internal fun parseJsonObjectOrNull(raw: String): JsonObject? =
    runCatching { vodDirectJson.parseToJsonElement(raw) as? JsonObject }.getOrNull()

internal fun parseJsonArrayOrNull(raw: String): JsonArray? =
    runCatching { vodDirectJson.parseToJsonElement(raw) as? JsonArray }.getOrNull()

internal fun JsonObject.jStr(key: String): String =
    (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content.orEmpty()

internal fun JsonObject.jInt(key: String, default: Int = 0): Int =
    jStr(key).toIntOrNull() ?: default

internal fun JsonObject.jBool(key: String, default: Boolean = false): Boolean =
    jStr(key).toBooleanStrictOrNull() ?: default

internal fun JsonObject.jObj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.jArr(key: String): JsonArray? = this[key] as? JsonArray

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

    fun fetchActors(rawUrl: String, query: String = "", perPage: Int = 60): List<VodFacetOption> {
        val origin = normalizeSiteRoot(rawUrl)
        val cleanQ = query.trim()
        val safePerPage = perPage.coerceIn(1, 100)
        val url = buildString {
            append(origin).append("/wp-json/video-library/v1/actors?per_page=").append(safePerPage)
            append("&orderby=count&order=desc")
            if (cleanQ.isNotEmpty()) {
                append("&q=").append(URLEncoder.encode(cleanQ, "UTF-8"))
            }
        }
        val body = getText(url = url, referer = "$origin/", accept = "application/json")
        if (!body.startsWith("{")) return emptyList()
        val parsed = parseFacetOptionsJson(body)
        return if (cleanQ.isEmpty()) {
            parsed
        } else {
            val matched = parsed.filter {
                it.name.contains(cleanQ, ignoreCase = true) || it.slug.contains(cleanQ, ignoreCase = true)
            }
            if (matched.isNotEmpty()) matched else parsed
        }
    }

    fun fetchChannels(rawUrl: String, perPage: Int = 60): List<VodFacetOption> {
        val origin = normalizeSiteRoot(rawUrl)
        val safePerPage = perPage.coerceIn(1, 100)
        val body = getText(
            url = "$origin/wp-json/video-library/v1/channels?per_page=$safePerPage&orderby=count&order=desc",
            referer = "$origin/",
            accept = "application/json"
        )
        if (!body.startsWith("{")) return emptyList()
        return parseFacetOptionsJson(body)
    }

    fun fetchNetworks(rawUrl: String, perPage: Int = 60): List<VodFacetOption> {
        val origin = normalizeSiteRoot(rawUrl)
        val safePerPage = perPage.coerceIn(1, 100)
        val body = getText(
            url = "$origin/wp-json/video-library/v1/networks?per_page=$safePerPage&orderby=count&order=desc",
            referer = "$origin/",
            accept = "application/json"
        )
        if (!body.startsWith("{")) return emptyList()
        return parseFacetOptionsJson(body)
    }

    fun fetchList(
        rawUrl: String,
        page: Int,
        categoryId: String?,
        keyword: String,
        countrySlug: String = "all",
        filter: VideoLibraryFilterState = VideoLibraryFilterState()
    ): VodPage {
        val origin = normalizeSiteRoot(rawUrl)
        val safePage = page.coerceAtLeast(1)
        val url = buildVideosUrl(
            origin = origin,
            page = safePage,
            categoryId = categoryId,
            keyword = keyword,
            countrySlug = countrySlug,
            filter = filter
        )
        val body = getText(url = url, referer = "$origin/", accept = "application/json")
        if (!body.startsWith("{")) {
            error("Không tải được dữ liệu VideoAPI (thiếu Referer hoặc máy chủ lỗi)")
        }
        val parsed = parseListJson(body, origin, safePage)
        // Fallback: if ?actor=<slug> returns 0 items on page 1, search by actor name once.
        if (safePage == 1 && parsed.items.isEmpty() &&
            filter.selectedActorSlug.isNotBlank() &&
            filter.selectedActorName.isNotBlank() &&
            keyword.isBlank()
        ) {
            val fallbackUrl = buildVideosUrl(
                origin = origin,
                page = 1,
                categoryId = categoryId,
                keyword = filter.selectedActorName,
                countrySlug = countrySlug,
                filter = filter.copy(selectedActorSlug = "", selectedActorName = "")
            )
            val fbBody = getText(url = fallbackUrl, referer = "$origin/", accept = "application/json")
            if (fbBody.startsWith("{")) {
                return parseListJson(fbBody, origin, 1)
            }
        }
        return parsed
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

    private fun getText(url: String, referer: String, accept: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
            .header("Referer", referer)
            .header("Accept", accept)
            .build()
        for (attempt in 0..1) {
            val res = runCatching {
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        resp.body?.string().orEmpty()
                    } else if (resp.code in 500..599 && attempt == 0) {
                        null
                    } else {
                        ""
                    }
                }
            }.getOrNull()
            if (res != null) return res
            if (attempt == 0) {
                runCatching { Thread.sleep(300L) }
            }
        }
        return ""
    }

    companion object {
        internal const val ITEM_ID_PREFIX = "vl_"
        internal const val TAG_CATEGORY_PREFIX = "vltag:"
        private const val DEFAULT_PER_PAGE = 24

        private val REFRESH_AUTO_REGEX = Regex("\"refresh\"\\s*:\\s*\\{\\s*\"auto\"\\s*:\\s*\"([^\"]+)\"")
        private val REFRESH_ANY_REGEX = Regex("\"refresh\"\\s*:\\s*\\{[^}]*\"[^\"]+\"\\s*:\\s*\"(https?:[^\"]+)\"")
        private val QUALITY_DIGITS_REGEX = Regex("(\\d{3,4})")

        val VIDEO_LIBRARY_COUNTRIES: List<VodCountryFilter> = listOf(
            VodCountryFilter("all", "Tất cả", "Tất cả"),
            VodCountryFilter("vietnamese", "Việt Nam", "Việt Nam", listOf("vietnam", "vn", "vietnamese")),
            VodCountryFilter("japanese", "Nhật Bản", "Nhật Bản", listOf("japan", "jp", "japanese", "jav")),
            VodCountryFilter("korean", "Hàn Quốc", "Hàn Quốc", listOf("korea", "kr", "korean")),
            VodCountryFilter("chinese", "Trung Quốc", "Trung Quốc", listOf("china", "cn", "chinese")),
            VodCountryFilter("asian", "Châu Á", "Châu Á", listOf("asia", "asian")),
            VodCountryFilter("thai", "Thái Lan", "Thái Lan", listOf("thailand", "th", "thai")),
            VodCountryFilter("indian", "Ấn Độ", "Ấn Độ", listOf("india", "in", "indian")),
            VodCountryFilter("american", "Âu Mỹ", "Âu Mỹ", listOf("usa", "american", "us")),
            VodCountryFilter("british", "Anh", "Anh", listOf("uk", "british", "england")),
            VodCountryFilter("french", "Pháp", "Pháp", listOf("france", "french")),
            VodCountryFilter("german", "Đức", "Đức", listOf("germany", "german")),
            VodCountryFilter("russian", "Nga", "Nga", listOf("russia", "russian")),
            VodCountryFilter("latina", "Latina", "Latina", listOf("latina", "latin")),
            VodCountryFilter("european", "Châu Âu", "Châu Âu", listOf("europe", "european")),
            VodCountryFilter("czech", "Séc", "Séc", listOf("czech"))
        )

        internal fun resolveCountryTagSlug(countrySlug: String): String? =
            when (countrySlug.trim().lowercase(Locale.US)) {
                "", "all" -> null
                "viet-nam", "vietnamese", "vn" -> "vietnamese"
                "nhat-ban", "japanese", "jp" -> "japanese"
                "han-quoc", "korean", "kr" -> "korean"
                "trung-quoc", "chinese", "cn" -> "chinese"
                "chau-a", "asian" -> "asian"
                "thai-lan", "thai", "th" -> "thai"
                "an-do", "indian", "in" -> "indian"
                "au-my", "american", "usa" -> "american"
                "anh", "british", "uk" -> "british"
                "phap", "french", "fr" -> "french"
                "duc", "german", "de" -> "german"
                "nga", "russian", "ru" -> "russian"
                "latina" -> "latina"
                "european" -> "european"
                "czech" -> "czech"
                else -> slugifyFacet(countrySlug).takeIf { it.isNotEmpty() }
            }

        internal fun slugifyFacet(raw: String): String = raw
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')

        internal fun buildVideosUrl(
            origin: String,
            page: Int,
            categoryId: String?,
            keyword: String,
            countrySlug: String,
            filter: VideoLibraryFilterState
        ): String {
            val safePage = page.coerceAtLeast(1)
            val tags = LinkedHashSet<String>()
            if (!categoryId.isNullOrBlank() && categoryId.startsWith(TAG_CATEGORY_PREFIX)) {
                val catSlug = categoryId.removePrefix(TAG_CATEGORY_PREFIX).trim().lowercase(Locale.US)
                if (catSlug.isNotEmpty()) tags.add(catSlug)
            }
            resolveCountryTagSlug(countrySlug)?.let { tags.add(it) }
            if (filter.only4k) tags.add("4k")

            return buildString {
                append(origin)
                append("/wp-json/video-library/v1/videos?page=").append(safePage)
                append("&per_page=").append(DEFAULT_PER_PAGE)
                append("&orderby=").append(filter.sort.orderBy)
                append("&order=").append(filter.sort.order)
                if (tags.isNotEmpty()) {
                    append("&tag=").append(URLEncoder.encode(tags.joinToString(","), "UTF-8"))
                }
                val kw = keyword.trim()
                if (kw.isNotEmpty()) {
                    append("&q=").append(URLEncoder.encode(kw, "UTF-8"))
                }
                if (filter.selectedActorSlug.isNotBlank()) {
                    append("&actor=").append(URLEncoder.encode(filter.selectedActorSlug.trim(), "UTF-8"))
                }
                if (filter.selectedChannelSlug.isNotBlank()) {
                    append("&channel=").append(URLEncoder.encode(filter.selectedChannelSlug.trim(), "UTF-8"))
                }
                if (filter.selectedNetworkSlug.isNotBlank()) {
                    append("&network=").append(URLEncoder.encode(filter.selectedNetworkSlug.trim(), "UTF-8"))
                }
            }
        }

        internal fun parseFacetOptionsJson(rawJson: String): List<VodFacetOption> {
            val root = parseJsonObjectOrNull(rawJson) ?: return emptyList()
            val arr = root.jArr("items") ?: return emptyList()
            return buildList {
                for (el in arr) {
                    val o = el as? JsonObject ?: continue
                    val name = o.jStr("name").trim()
                    val slug = o.jStr("slug").trim().ifBlank { slugifyFacet(name) }
                    if (slug.isEmpty() || name.isEmpty()) continue
                    val count = o.jInt("video_count", o.jInt("count", 0))
                    add(VodFacetOption(slug = slug, name = name, count = count))
                }
            }
        }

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
                            previewStoryboardUrl = storyboardUrl,
                            actors = actors,
                            channelName = channelName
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
        val parsed = parseListHtml(html, base, safePage)
        if (safePage == 1 && kw.isEmpty() && parsed.items.isEmpty()) {
            error("Pornhub trả về trang xác minh tuổi / chặn truy cập hoặc không parse được danh sách")
        }
        return parsed
    }

    fun fetchDetail(rawUrl: String, item: VodItem): VodItem {
        val base = normalizeSiteRoot(rawUrl)
        val vkey = item.id.removePrefix(ITEM_ID_PREFIX).trim()
        val pageUrl = if (item.referer.startsWith("http")) item.referer else "$base/view_video.php?viewkey=$vkey"
        val html = getText(pageUrl, referer = "$base/")
        var directEpisodes = if (html.isNotEmpty()) extractDirectEpisodesFromHtml(html, base) else emptyList()
        if (directEpisodes.isEmpty() && html.isNotEmpty()) {
            val getMediaUrl = extractGetMediaUrl(html)
            if (!getMediaUrl.isNullOrBlank()) {
                val mediaJson = getText(getMediaUrl, referer = pageUrl)
                val arr = parseJsonArrayOrNull(mediaJson.trim())
                if (arr != null) {
                    directEpisodes = parseMediaDefinitionsArray(arr, base)
                }
            }
        }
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

    private fun getText(url: String, referer: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_CHROME_UA)
            .header("Cookie", AGE_BYPASS_COOKIE)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", referer)
            .build()
        for (attempt in 0..1) {
            val res = runCatching {
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        resp.body?.string().orEmpty()
                    } else if (resp.code in 500..599 && attempt == 0) {
                        null
                    } else {
                        ""
                    }
                }
            }.getOrNull()
            if (!res.isNullOrEmpty()) return res
            if (attempt == 0) {
                runCatching { Thread.sleep(300L) }
            }
        }
        return ""
    }

    companion object {
        internal const val ITEM_ID_PREFIX = "ph_"
        internal const val LATEST_CATEGORY_ID = "ph:latest"
        internal const val CATEGORY_PREFIX = "phcat:"
        internal const val DESKTOP_CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        internal const val AGE_BYPASS_COOKIE = "accessAgeDisclaimerPH=1; platform=pc; hasVisited=1"

        private val CATEGORY_LINK_REGEX = Regex(
            "href=\"/video\\?c=(\\d+)\"[^>]*>(.{0,400}?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL)
        )
        private val CATEGORY_SLUG_REGEX = Regex(
            "href=\"/categories/([a-z0-9-]+)\"[^>]*>(.{0,300}?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        private val HTML_TAG_REGEX = Regex("<[^>]+>")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val VIDEO_COUNT_REGEX = Regex("([\\d.,]+)\\s*Videos?", RegexOption.IGNORE_CASE)
        private val TRAILING_VIDEOS_REGEX = Regex("\\s*[\\d.,]+\\s*Videos?\\s*$", RegexOption.IGNORE_CASE)
        private val VKEY_REGEX = Regex("data-video-vkey=\"([a-zA-Z0-9]+)\"")
        private val VIEW_VIDEO_HREF_REGEX = Regex("href=\"(?:/(?:[a-z]{2}/)?)view_video\\.php\\?viewkey=([a-zA-Z0-9]+)\"")
        private val TITLE_REGEX = Regex("title=\"([^\"]+)\"")
        private val ALT_REGEX = Regex("alt=\"([^\"]+)\"")
        private val ANCHOR_TEXT_REGEX = Regex("<a[^>]+view_video\\.php[^>]*>([^<]{2,180})</a>", RegexOption.IGNORE_CASE)
        private val THUMB_ATTR_REGEX = Regex(
            "(?:data-thumb_url|data-mediumthumb|data-image|data-src|src)=\"(https?://[^\"]+)\"",
            RegexOption.IGNORE_CASE
        )
        private val DURATION_REGEX = Regex(
            "class=\"[^\"]*duration[^\"]*\"[^>]*>\\s*([^<]+?)\\s*<",
            RegexOption.IGNORE_CASE
        )
        private val MEDIA_DEFS_START_REGEX = Regex("(?:\"mediaDefinitions\"|mediaDefinitions)\\s*[:=]\\s*\\[")
        private val QUALITY_INT_REGEX = Regex("(\\d{3,4})")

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
            data class RawCat(val id: String, val name: String, val count: Int)

            val map = LinkedHashMap<String, RawCat>()
            for (m in CATEGORY_LINK_REGEX.findAll(html)) {
                val id = m.groupValues[1].trim()
                if (id.isEmpty() || map.containsKey(id)) continue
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
            if (map.isEmpty()) {
                for (m in CATEGORY_SLUG_REGEX.findAll(html)) {
                    val slug = m.groupValues[1].trim().lowercase(Locale.US)
                    if (slug.isEmpty() || map.containsKey(slug)) continue
                    val stripped = unescapeHtml(m.groupValues[2].replace(HTML_TAG_REGEX, " "))
                        .replace(WHITESPACE_REGEX, " ")
                        .trim()
                    val name = stripped.replace(TRAILING_VIDEOS_REGEX, "").trim()
                        .ifBlank { slug.replace('-', ' ').replaceFirstChar { it.uppercaseChar() } }
                    if (name.isNotEmpty()) {
                        map[slug] = RawCat(slug, name, 0)
                    }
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

        private fun extractCardItem(vkey: String, snippet: String, base: String): VodItem? {
            val title = TITLE_REGEX.find(snippet)?.groupValues?.get(1)
                ?.let(::unescapeHtml)?.trim()?.takeIf { it.length >= 2 }
                ?: ALT_REGEX.find(snippet)?.groupValues?.get(1)
                    ?.let(::unescapeHtml)?.trim()?.takeIf { it.length >= 2 }
                ?: ANCHOR_TEXT_REGEX.find(snippet)?.groupValues?.get(1)
                    ?.let(::unescapeHtml)?.trim()?.takeIf { it.length >= 2 }
                ?: return null
            val thumb = THUMB_ATTR_REGEX.findAll(snippet)
                .map { unescapeHtml(it.groupValues[1]).trim() }
                .firstOrNull { url ->
                    val low = url.lowercase(Locale.US)
                    url.startsWith("http") &&
                        "data:image" !in low &&
                        "pixel" !in low &&
                        "blank." !in low &&
                        ("/videos/" in low || "phncdn" in low || ".jpg" in low || ".jpeg" in low || ".webp" in low || ".png" in low)
                }
                .orEmpty()
            val duration = DURATION_REGEX.find(snippet)?.groupValues?.get(1)?.trim().orEmpty()
            return VodItem(
                id = "$ITEM_ID_PREFIX$vkey",
                sourceMode = VodSourceMode.CUSTOM_MACCMS,
                title = title,
                posterUrl = thumb,
                remarks = duration,
                referer = "$base/view_video.php?viewkey=$vkey"
            )
        }

        internal fun parseListHtml(html: String, base: String, page: Int): VodPage {
            if (html.isEmpty()) return VodPage(emptyList(), page, page, 0)

            // Tier 1: Desktop pcVideoListItem block split
            val tier1Items = html.split("class=\"pcVideoListItem").drop(1).mapNotNull { block ->
                val vk = VKEY_REGEX.find(block)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                extractCardItem(vk, block.take(3000), base)
            }.distinctBy { it.id }

            // Tier 2: Any data-video-vkey card (desktop/mobile layout variations)
            val resolvedItems = if (tier1Items.isNotEmpty()) {
                tier1Items
            } else {
                val seen = HashSet<String>()
                val tier2 = buildList {
                    for (m in VKEY_REGEX.findAll(html)) {
                        val vk = m.groupValues[1].trim()
                        if (vk.isEmpty() || !seen.add(vk)) continue
                        val start = (m.range.first - 350).coerceAtLeast(0)
                        val end = (m.range.last + 2200).coerceAtMost(html.length)
                        extractCardItem(vk, html.substring(start, end), base)?.let(::add)
                    }
                }
                if (tier2.isNotEmpty()) {
                    tier2
                } else {
                    // Tier 3: Generic view_video.php?viewkey= anchor fallback
                    seen.clear()
                    buildList {
                        for (m in VIEW_VIDEO_HREF_REGEX.findAll(html)) {
                            val vk = m.groupValues[1].trim()
                            if (vk.isEmpty() || !seen.add(vk)) continue
                            val start = (m.range.first - 250).coerceAtLeast(0)
                            val end = (m.range.last + 1800).coerceAtMost(html.length)
                            extractCardItem(vk, html.substring(start, end), base)?.let(::add)
                        }
                    }
                }
            }

            return VodPage(
                items = resolvedItems,
                page = page,
                pageCount = if (resolvedItems.isEmpty()) page else page + 1,
                total = 0
            )
        }

        internal fun extractMediaDefinitionsArray(html: String): JsonArray? {
            val match = MEDIA_DEFS_START_REGEX.find(html) ?: return null
            val start = match.range.last // index of '['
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

        private fun parseQualityInt(obj: JsonObject): Int {
            val rawEl = obj["quality"]
            when (rawEl) {
                is JsonPrimitive -> {
                    val v = if (rawEl !is JsonNull) rawEl.content.trim() else ""
                    v.toIntOrNull()?.let { return it }
                    QUALITY_INT_REGEX.findAll(v).mapNotNull { it.groupValues[1].toIntOrNull() }.maxOrNull()?.let { return it }
                }
                is JsonArray -> {
                    rawEl.mapNotNull { el ->
                        (el as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim()?.toIntOrNull()
                    }.maxOrNull()?.let { return it }
                }
                else -> Unit
            }
            return obj.jInt("height", 0)
        }

        internal fun extractGetMediaUrl(html: String): String? {
            val arr = extractMediaDefinitionsArray(html) ?: return null
            for (el in arr) {
                val o = el as? JsonObject ?: continue
                val url = o.jStr("videoUrl").trim()
                if (url.startsWith("http") && "/video/get_media" in url) {
                    return url
                }
            }
            return null
        }

        internal fun parseMediaDefinitionsArray(arr: JsonArray, base: String): List<VodEpisode> {
            data class Candidate(val quality: Int, val episode: VodEpisode)

            val headers = mapOf(
                "Referer" to "$base/",
                "User-Agent" to DESKTOP_CHROME_UA
            )
            val hlsList = mutableListOf<Candidate>()
            val mp4List = mutableListOf<Candidate>()
            for (el in arr) {
                val o = el as? JsonObject ?: continue
                val format = o.jStr("format").trim().lowercase(Locale.US)
                val url = o.jStr("videoUrl").trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) continue
                if ("/video/get_media" in url) continue
                val q = parseQualityInt(o)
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

        internal fun extractDirectEpisodesFromHtml(html: String, base: String): List<VodEpisode> {
            val arr = extractMediaDefinitionsArray(html) ?: return emptyList()
            return parseMediaDefinitionsArray(arr, base)
        }

        private fun unescapeHtml(raw: String): String = raw
            .replace("&amp;", "&")
            .replace("&#038;", "&")
            .replace("&#039;", "'")
            .replace("&#8217;", "\u2019")
            .replace("&quot;", "\"")
    }
}
