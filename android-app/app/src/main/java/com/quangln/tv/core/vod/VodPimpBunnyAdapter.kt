package com.quangln.tv.core.vod

import android.webkit.CookieManager
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal class PimpBunnySessionRequiredException(
    val targetUrl: String,
    message: String
) : java.io.IOException(message)

data class PimpBunnyAccountSyncResult(
    val loggedIn: Boolean,
    val userId: String = "",
    val username: String = "",
    val subscribedModels: List<VodFollowedModel> = emptyList(),
    val subscriptionVideos: List<VodItem> = emptyList(),
    val playlists: List<VodPimpBunnyPlaylist> = emptyList(),
    val message: String = ""
)

internal class VodPimpBunnyAdapter(private val client: OkHttpClient) {

    private val categoriesCache = ConcurrentHashMap<String, List<VodCategory>>()
    private val tagsCache = ConcurrentHashMap<String, List<VodFacetOption>>()

    fun fetchCategories(rawUrl: String): List<VodCategory> {
        val origin = normalizeSiteRoot(rawUrl)
        categoriesCache[origin]?.let { if (it.size > 1) return it }
        val html = getHtml("$origin/videos/", origin).ifBlank { getHtml("$origin/categories/", origin) }
        val parsed = if (html.isNotEmpty()) parseCategoriesFromHtml(html) else emptyList()
        if (parsed.size > 1) {
            categoriesCache[origin] = parsed
            return parsed
        }
        return FALLBACK_CATEGORIES
    }

    fun fetchPopularTags(rawUrl: String): List<VodFacetOption> {
        val origin = normalizeSiteRoot(rawUrl)
        tagsCache[origin]?.let { if (it.isNotEmpty()) return it }
        val html = getHtml("$origin/tags/", origin)
        val parsed = if (html.isNotEmpty()) parsePopularTagsFromHtml(html) else emptyList()
        if (parsed.isNotEmpty()) {
            tagsCache[origin] = parsed
            return parsed
        }
        return FALLBACK_POPULAR_TAGS
    }

    fun fetchList(
        rawUrl: String,
        page: Int,
        categoryId: String?,
        keyword: String,
        filter: PimpBunnyFilterState = PimpBunnyFilterState()
    ): VodPage {
        val origin = normalizeSiteRoot(rawUrl)
        val safePage = page.coerceAtLeast(1)
        val url = buildListUrl(origin, safePage, categoryId, keyword, filter)
        val (_, html) = getHtmlWithFinalUrl(url, origin, throwOnChallenge = true)
        if (html.isEmpty()) {
            error("Không kết nối được PimpBunny (có thể bị chặn mạng hoặc HTTP 403)")
        }
        val parsed = parseVideoListHtml(html, origin, safePage)
        if (parsed.dynamicCategories.size > 1) {
            categoriesCache[origin] = parsed.dynamicCategories
        }
        return parsed
    }

    fun fetchModels(
        rawUrl: String,
        modelType: VodPimpBunnyModelType = VodPimpBunnyModelType.VERIFIED,
        page: Int = 1
    ): List<VodFollowedModel> {
        val origin = normalizeSiteRoot(rawUrl)
        val url = buildModelsUrl(origin, modelType, page)
        val html = getHtml(url, origin)
        return if (html.isNotEmpty()) parseModelsListHtml(html, origin) else emptyList()
    }

    fun searchModels(rawUrl: String, query: String): List<VodFollowedModel> {
        val origin = normalizeSiteRoot(rawUrl)
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        val enc = encodeSearchSlug(clean)
        val html = getHtml("$origin/search/$enc/?type=models", origin)
        return if (html.isNotEmpty()) parseModelsListHtml(html, origin) else emptyList()
    }

    fun fetchDetail(rawUrl: String, item: VodItem): VodItem {
        val origin = normalizeSiteRoot(rawUrl)
        val slug = item.id.removePrefix(ITEM_ID_PREFIX).trim().ifBlank {
            item.referer.substringAfter("/videos/", "").trim('/').substringBefore('?')
        }
        if (slug.isEmpty()) return item
        val pageUrl = if (item.referer.startsWith("http") && "/videos/" in item.referer) {
            item.referer
        } else {
            "$origin/videos/$slug/"
        }
        val html = getHtml(pageUrl, origin)
        if (html.isEmpty()) {
            return item.copy(
                episodes = listOf(
                    VodEpisode(
                        label = "WebView (Dự phòng)",
                        url = pageUrl,
                        streamType = "embed",
                        headers = mapOf("Referer" to "$origin/"),
                        skipDefaultReferer = true
                    )
                ),
                referer = pageUrl
            )
        }
        return parseDetailHtml(html, origin, pageUrl, item)
    }

    fun syncAccountData(
        rawUrl: String,
        capturedHtml: String? = null,
        capturedPageUrl: String? = null
    ): PimpBunnyAccountSyncResult {
        val origin = normalizeSiteRoot(rawUrl)
        var userId = ""
        var username = ""
        val models = LinkedHashMap<String, VodFollowedModel>()
        val subVideos = LinkedHashMap<String, VodItem>()
        val playlists = LinkedHashMap<String, VodPimpBunnyPlaylist>()
        var loggedIn = false

        fun absorbUser(html: String) {
            val (uId, uName) = parseUserFromHtml(html)
            if (uId.isNotBlank()) {
                userId = uId
                loggedIn = true
            }
            if (uName.isNotBlank()) {
                username = uName
                loggedIn = true
            }
        }

        if (!capturedHtml.isNullOrBlank()) {
            absorbUser(capturedHtml)
            val pageLower = capturedPageUrl.orEmpty().lowercase(Locale.US)
            if ("/my/subscriptions" in pageLower || "/subscriptions" in pageLower) {
                parseModelsListHtml(capturedHtml, origin).forEach { models[it.key] = it }
                parseVideoListHtml(capturedHtml, origin, 1).items.forEach { subVideos[it.id] = it }
            }
            if ("/playlists" in pageLower) {
                parsePlaylistsHtml(capturedHtml, origin).forEach { playlists[it.id] = it }
            }
        }

        // Fetch /my/subscriptions/ with WebView session cookies
        val (subFinalUrl, subHtml) = getHtmlWithFinalUrl("$origin/my/subscriptions/", origin)
        val subRedirectedToLogin = subFinalUrl.contains("?login", ignoreCase = true)
        if (!subRedirectedToLogin && subHtml.isNotEmpty()) {
            loggedIn = true
            absorbUser(subHtml)
            parseModelsListHtml(subHtml, origin).forEach { m ->
                models[m.key] = m.copy(followedWeb = true, followedLocal = false)
            }
            parseVideoListHtml(subHtml, origin, 1).items.forEach { v -> subVideos[v.id] = v }
        }

        // Fetch /my/playlists/ (fallback /members/{id}/playlists/)
        val (plFinalUrl, plHtml) = getHtmlWithFinalUrl("$origin/my/playlists/", origin)
        if (!plFinalUrl.contains("?login", ignoreCase = true) && plHtml.isNotEmpty()) {
            loggedIn = true
            absorbUser(plHtml)
            parsePlaylistsHtml(plHtml, origin).forEach { playlists[it.id] = it }
        } else if (userId.isNotBlank() && playlists.isEmpty()) {
            val memberPlHtml = getHtml("$origin/members/$userId/playlists/", origin)
            if (memberPlHtml.isNotEmpty()) {
                parsePlaylistsHtml(memberPlHtml, origin).forEach { playlists[it.id] = it }
            }
        }

        if (!loggedIn) {
            return PimpBunnyAccountSyncResult(
                loggedIn = false,
                message = "Chưa đăng nhập tài khoản PimpBunny. Hãy bấm \"Đăng nhập Web\", đăng nhập xong rồi bấm \"✓ Đồng bộ\"."
            )
        }
        val acctPart = if (username.isNotBlank()) " @$username" else if (userId.isNotBlank()) " #$userId" else ""
        return PimpBunnyAccountSyncResult(
            loggedIn = true,
            userId = userId,
            username = username,
            subscribedModels = models.values.toList(),
            subscriptionVideos = subVideos.values.toList(),
            playlists = playlists.values.toList(),
            message = "Đã đồng bộ$acctPart: ${models.size} model • ${subVideos.size} video mới • ${playlists.size} playlist"
        )
    }

    fun fetchAccountSectionVideos(
        rawUrl: String,
        section: String,
        followedModels: List<VodFollowedModel>
    ): List<VodItem> {
        val origin = normalizeSiteRoot(rawUrl)
        if (section.startsWith("playlist:")) {
            val plUrl = section.removePrefix("playlist:").trim()
            if (plUrl.startsWith("http")) {
                val html = getHtml(plUrl, origin)
                return if (html.isNotEmpty()) parseVideoListHtml(html, origin, 1).items else emptyList()
            }
            return emptyList()
        }
        val (finalUrl, html) = getHtmlWithFinalUrl("$origin/my/subscriptions/", origin)
        if (!finalUrl.contains("?login", ignoreCase = true) && html.isNotEmpty()) {
            val items = parseVideoListHtml(html, origin, 1).items
            if (items.isNotEmpty()) return items
        }
        // Local fallback: fetch newest videos from up to 4 locally followed models
        val seen = HashSet<String>()
        val out = mutableListOf<VodItem>()
        followedModels.take(4).forEach { m ->
            val modelPath = m.category.takeIf { it.startsWith("/") && ("models/" in it || "onlyfans-creators/" in it) }
                ?: "/models/${m.slug}/"
            val mHtml = getHtml("$origin${modelPath.trimEnd('/')}/", origin)
            if (mHtml.isNotEmpty()) {
                parseVideoListHtml(mHtml, origin, 1).items.take(8).forEach { v ->
                    if (seen.add(v.id)) out.add(v)
                }
            }
        }
        return out
    }

    fun toggleWebSubscribeModel(rawUrl: String, modelId: String, subscribe: Boolean): Boolean {
        val idLong = modelId.trim().toLongOrNull() ?: return false
        val origin = normalizeSiteRoot(rawUrl)
        val action = if (subscribe) "account.subscribeModel" else "account.unsubscribeModel"
        return postAstroAction(origin, action, """{"id":$idLong}""")
    }

    fun toggleWebFavoriteVideo(rawUrl: String, videoId: String, favorite: Boolean): Boolean {
        val idLong = videoId.trim().toLongOrNull() ?: return false
        val origin = normalizeSiteRoot(rawUrl)
        val action = if (favorite) "account.addVideoToFavorites" else "account.removeVideoFromFavorites"
        return postAstroAction(origin, action, """{"id":$idLong}""")
    }

    private fun readWebViewCookies(url: String, origin: String): String = runCatching {
        val cm = CookieManager.getInstance()
        val parts = LinkedHashMap<String, String>()
        listOf(url, "$origin/", "https://pimpbunny.com/").distinct().forEach { target ->
            cm.getCookie(target).orEmpty().split(';').forEach { pair ->
                val t = pair.trim()
                val eq = t.indexOf('=')
                if (eq > 0) {
                    val k = t.substring(0, eq).trim()
                    if (k.isNotBlank()) parts[k] = t.substring(eq + 1).trim()
                }
            }
        }
        parts.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }.getOrDefault("")

    private fun getHtml(url: String, origin: String): String =
        getHtmlWithFinalUrl(url, origin, throwOnChallenge = false).second

    private fun saveResponseCookies(finalUrl: String, cookies: List<String>) {
        if (cookies.isEmpty()) return
        runCatching {
            val cm = CookieManager.getInstance()
            cookies.forEach { cookie ->
                if (cookie.isNotBlank()) cm.setCookie(finalUrl, cookie)
            }
        }
    }

    private fun getHtmlWithFinalUrl(
        url: String,
        origin: String,
        throwOnChallenge: Boolean = false
    ): Pair<String, String> {
        val cookies = readWebViewCookies(url, origin)
        val primaryUa = if (cookies.isNotBlank()) VodWebPageResolver.MOBILE_CHROME_UA else DESKTOP_CHROME_UA
        val altUa = if (primaryUa == VodWebPageResolver.MOBILE_CHROME_UA) DESKTOP_CHROME_UA else VodWebPageResolver.MOBILE_CHROME_UA
        val uaPlan = listOf(primaryUa, altUa)

        var lastChallengeUrl: String? = null
        for ((attempt, ua) in uaPlan.withIndex()) {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Referer", "$origin/")
            if (cookies.isNotBlank()) builder.header("Cookie", cookies)
            val req = builder.build()
            val outcome = runCatching {
                client.newCall(req).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    val code = resp.code
                    val challengeHdr = resp.header("CDN-Challenge").orEmpty()
                    val setCookies = resp.headers("Set-Cookie")
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful || setCookies.any { it.contains("bunny_shield_id_", ignoreCase = true) }) {
                        saveResponseCookies(finalUrl, setCookies)
                    }
                    when {
                        isBunnyShieldChallenge(code, challengeHdr, body) -> {
                            lastChallengeUrl = finalUrl.ifBlank { url }
                            Triple(finalUrl, "", true)
                        }
                        resp.isSuccessful && body.isNotEmpty() -> {
                            Triple(finalUrl, body, false)
                        }
                        else -> Triple(finalUrl, "", false)
                    }
                }
            }.getOrNull()
            if (outcome != null && outcome.second.isNotEmpty()) {
                return outcome.first to outcome.second
            }
            if (outcome?.third == true) {
                break
            }
            if (attempt == 0) runCatching { Thread.sleep(300L) }
        }
        if (throwOnChallenge && lastChallengeUrl != null) {
            throw PimpBunnySessionRequiredException(
                targetUrl = lastChallengeUrl!!,
                message = "Trang cần xác minh trình duyệt (Bunny Shield) — bấm Mở trình duyệt xác minh để tiếp tục"
            )
        }
        return url to ""
    }

    private fun postAstroAction(origin: String, actionPath: String, jsonBody: String): Boolean {
        val cookies = readWebViewCookies("$origin/", origin)
        if (cookies.isBlank()) return false
        val body = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder()
            .url("$origin/_actions/$actionPath/")
            .post(body)
            .header("User-Agent", DESKTOP_CHROME_UA)
            .header("Accept", "application/json")
            .header("Origin", origin)
            .header("Referer", "$origin/")
            .header("Cookie", cookies)
            .build()
        return runCatching {
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    companion object {
        internal const val ITEM_ID_PREFIX = "pb_"
        private const val DESKTOP_CHROME_UA = VodPornhubAdapter.DESKTOP_CHROME_UA

        private val ASTRO_ISLAND_REGEX = Regex(
            """<astro-island[^>]+component-url="([^"]+)"[^>]*props="([^"]+)"""",
            RegexOption.IGNORE_CASE
        )
        private val CAT_ANCHOR_REGEX = Regex(
            """href="/categories/([a-z0-9\-_]+)/"[^>]*>([\s\S]{0,160}?)</a>""",
            RegexOption.IGNORE_CASE
        )
        private val TAG_ANCHOR_REGEX = Regex(
            """href="/tags/([a-z0-9\-_]+)/"[^>]*>([\s\S]{0,120}?)</a>""",
            RegexOption.IGNORE_CASE
        )
        private val VIDEO_ANCHOR_REGEX = Regex(
            """<a[^>]+href="(?:https?://[^/"']+)?/videos/([a-z0-9\-_]+)/"[^>]*>([\s\S]{0,2200}?)</a>""",
            RegexOption.IGNORE_CASE
        )
        private val MODEL_ANCHOR_REGEX = Regex(
            """<a[^>]+href="(/(?:models|onlyfans-creators|male-models)/([a-z0-9\-_]+)/)"[^>]*>([\s\S]{0,900}?)</a>""",
            RegexOption.IGNORE_CASE
        )
        private val IMG_SRC_REGEX = Regex("""<img[^>]+src="([^"]+)"""", RegexOption.IGNORE_CASE)
        private val IMG_ALT_REGEX = Regex("""<img[^>]+alt="([^"]+)"""", RegexOption.IGNORE_CASE)
        private val TITLE_ATTR_REGEX = Regex("""title="([^"]+)"""", RegexOption.IGNORE_CASE)
        private val DURATION_REGEX = Regex("""_duration_[^"]*"[^>]*>\s*([0-9:]+)\s*<""", RegexOption.IGNORE_CASE)
        private val PREVIEW_URL_REGEX = Regex("""data-preview-url="([^"]+)"""", RegexOption.IGNORE_CASE)
        private val STATS_NUM_REGEX = Regex("""_stats_[\s\S]{0,400}?<span>\s*([0-9.,KMB]+)\s*</span>""", RegexOption.IGNORE_CASE)
        private val PAGINATION_REGEX = Regex("""href="/(?:videos|categories|tags|search|models|onlyfans-creators)[^"]*/(\d+)/?(?:\?[^"]*)?"""")
        private val OPENPLAYER_SRC_REGEX = Regex(
            """\{"name":\[0,"([^"]+)"\],"quality":\[0,(?:"([^"]*)"|null)\],"src":\[0,"([^"]+)"\]\}"""
        )
        private val THUMB_TIMELINE_REGEX = Regex(""""thumbnails":\[0,\{"url":\[0,"([^"]+)"\]""")
        private val ACTION_MODEL_ID_REGEX = Regex(""""id":\[0,(\d+)\],"name":\[0,"([^"]+)"\]""")
        private val USER_MEMBER_LINK_REGEX = Regex("""href="/members/(\d+)/"[^>]*>""")
        private val PLAYLIST_LINK_REGEX = Regex(
            """href="(/(?:my|members/\d+)/playlists/([^/"?]+)/?)"[^>]*>([\s\S]{0,300}?)</a>""",
            RegexOption.IGNORE_CASE
        )
        private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
        private val RESOLUTION_NUM_REGEX = Regex("""(\d{3,4})""")

        private val FALLBACK_CATEGORIES = listOf(
            VodCategory("all", "Tất cả"),
            VodCategory("pbcat:4k", "4K"),
            VodCategory("pbcat:exclusive", "Exclusive"),
            VodCategory("pbcat:asian", "Asian"),
            VodCategory("pbcat:big-boobs", "Big Boobs"),
            VodCategory("pbcat:blowjob", "Blowjob"),
            VodCategory("pbcat:cosplay", "Cosplay"),
            VodCategory("pbcat:latina", "Latina"),
            VodCategory("pbcat:lesbian", "Lesbian"),
            VodCategory("pbcat:milf", "MILF"),
            VodCategory("pbcat:anal", "Anal"),
            VodCategory("pbcat:outdoor", "Outdoor")
        )

        internal val FALLBACK_POPULAR_TAGS: List<VodFacetOption> = listOf(
            VodFacetOption("4k", "4K"),
            VodFacetOption("exclusive", "Exclusive"),
            VodFacetOption("asian", "Asian"),
            VodFacetOption("big-boobs", "Big Boobs"),
            VodFacetOption("blowjob", "Blowjob"),
            VodFacetOption("cosplay", "Cosplay"),
            VodFacetOption("latina", "Latina"),
            VodFacetOption("lesbian", "Lesbian"),
            VodFacetOption("milf", "MILF"),
            VodFacetOption("anal", "Anal"),
            VodFacetOption("outdoor", "Outdoor"),
            VodFacetOption("teen", "Teen"),
            VodFacetOption("blonde", "Blonde"),
            VodFacetOption("brunette", "Brunette"),
            VodFacetOption("pov", "POV"),
            VodFacetOption("solo", "Solo"),
            VodFacetOption("threesome", "Threesome"),
            VodFacetOption("creampie", "Creampie"),
            VodFacetOption("lingerie", "Lingerie"),
            VodFacetOption("massage", "Massage"),
            VodFacetOption("redhead", "Redhead"),
            VodFacetOption("petite", "Petite"),
            VodFacetOption("ebony", "Ebony"),
            VodFacetOption("squirt", "Squirt")
        )

        internal fun isBunnyShieldChallenge(
            statusCode: Int,
            challengeHeader: String,
            body: String
        ): Boolean {
            if (challengeHeader.trim().equals("true", ignoreCase = true)) return true
            if (statusCode != 403) return false
            val lower = body.lowercase(Locale.US)
            return "bunny-shield" in lower ||
                "shield-challenge" in lower ||
                "establishing a secure connection" in lower
        }

        fun isPimpBunnyUrl(rawUrl: String): Boolean {
            val lower = rawUrl.trim().lowercase(Locale.US)
            if (lower.isEmpty()) return false
            val host = runCatching { URI(lower).host.orEmpty() }.getOrDefault("")
            return host == "pimpbunny.com" || host.endsWith(".pimpbunny.com")
        }

        fun normalizeSiteRoot(rawUrl: String): String {
            val clean = rawUrl.trim().trimEnd('/')
            return runCatching {
                val uri = URI(clean)
                val scheme = uri.scheme?.takeIf { it.isNotBlank() } ?: "https"
                val host = uri.host?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
                    ?: return@runCatching "https://pimpbunny.com"
                val portPart = if (uri.port > 0) ":${uri.port}" else ""
                "$scheme://$host$portPart"
            }.getOrDefault("https://pimpbunny.com")
        }

        internal fun encodeSearchSlug(query: String): String =
            URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")

        internal fun buildListUrl(
            origin: String,
            page: Int,
            categoryId: String?,
            keyword: String,
            filter: PimpBunnyFilterState = PimpBunnyFilterState()
        ): String {
            val safePage = page.coerceAtLeast(1)
            val kw = keyword.trim()
            val basePath = when {
                kw.isNotEmpty() -> "/search/${encodeSearchSlug(kw)}/"
                filter.selectedModelPath.isNotBlank() -> "/${filter.selectedModelPath.trim('/')}/"
                filter.selectedTagSlug.isNotBlank() -> "/tags/${filter.selectedTagSlug.trim('/')}/"
                !categoryId.isNullOrBlank() && categoryId.startsWith("pbcat:") ->
                    "/categories/${categoryId.removePrefix("pbcat:").trim('/')}/"
                else -> "/videos/"
            }
            val pagedPath = if (safePage > 1) "${basePath.trimEnd('/')}/$safePage/" else basePath
            val params = buildList {
                if (filter.sort != VodPimpBunnySort.LATEST) {
                    add("sort_by=${filter.sort.apiValue}")
                }
                if (filter.duration != VodPimpBunnyDuration.ANY && filter.duration.apiValue.isNotBlank()) {
                    add("duration=${URLEncoder.encode(filter.duration.apiValue, "UTF-8")}")
                }
            }
            return if (params.isEmpty()) "$origin$pagedPath" else "$origin$pagedPath?${params.joinToString("&")}"
        }

        internal fun buildModelsUrl(
            origin: String,
            modelType: VodPimpBunnyModelType,
            page: Int
        ): String {
            val base = modelType.path
            return if (page <= 1) {
                "$origin$base"
            } else if ("?" in base) {
                val p = base.substringBefore('?').trimEnd('/')
                val q = base.substringAfter('?')
                "$origin$p/$page/?$q"
            } else {
                "$origin${base.trimEnd('/')}/$page/"
            }
        }

        internal fun parseCategoriesFromHtml(html: String): List<VodCategory> {
            val out = mutableListOf(VodCategory("all", "Tất cả"))
            val seen = HashSet<String>()
            // Primary: Astro sidebar island containing full 29 categories + totals
            ASTRO_ISLAND_REGEX.findAll(html).forEach { m ->
                val rawProps = unescapeHtml(m.groupValues[2])
                if (!rawProps.contains("\"/categories/\"")) return@forEach
                val obj = parseJsonObjectOrNull(rawProps) ?: return@forEach
                val itemsTuple = obj["items"] as? JsonArray ?: return@forEach
                val listArr = itemsTuple.getOrNull(1) as? JsonArray ?: return@forEach
                for (entry in listArr) {
                    val itemObj = (entry as? JsonArray)?.getOrNull(1) as? JsonObject ?: continue
                    val name = astroTupleStr(itemObj["name"]).trim()
                    val slug = astroTupleStr(itemObj["slug"]).trim().lowercase(Locale.US)
                    val total = astroTupleInt(itemObj["total"])
                    if (slug.isNotEmpty() && name.isNotEmpty() && seen.add(slug)) {
                        val label = if (total > 0) "$name (${formatCompactCount(total)})" else name
                        out.add(VodCategory(id = "pbcat:$slug", name = label))
                    }
                }
            }
            if (out.size <= 1) {
                CAT_ANCHOR_REGEX.findAll(html).forEach { m ->
                    val slug = m.groupValues[1].trim().lowercase(Locale.US)
                    val text = unescapeHtml(m.groupValues[2].replace(HTML_TAG_REGEX, " ")).trim()
                        .replace(Regex("""\s+[\d,]+\s*$"""), "")
                        .replace(Regex("""\s+"""), " ")
                    if (slug.isNotEmpty() && text.isNotEmpty() && seen.add(slug)) {
                        out.add(VodCategory(id = "pbcat:$slug", name = text))
                    }
                }
            }
            return out
        }

        internal fun parsePopularTagsFromHtml(html: String): List<VodFacetOption> {
            val seen = HashSet<String>()
            return buildList {
                TAG_ANCHOR_REGEX.findAll(html).forEach { m ->
                    if (size >= 60) return@forEach
                    val slug = m.groupValues[1].trim().lowercase(Locale.US)
                    if (slug == "albums" || !seen.add(slug)) return@forEach
                    val label = unescapeHtml(m.groupValues[2].replace(HTML_TAG_REGEX, " "))
                        .trim()
                        .replace(Regex("""\s+"""), " ")
                        .ifBlank { slug.replace('-', ' ') }
                    add(VodFacetOption(slug = slug, name = label))
                }
            }
        }

        internal fun parseVideoListHtml(html: String, origin: String, page: Int): VodPage {
            val seen = HashSet<String>()
            val items = mutableListOf<VodItem>()
            VIDEO_ANCHOR_REGEX.findAll(html).forEach { m ->
                val slug = m.groupValues[1].trim().lowercase(Locale.US)
                val inner = m.groupValues[2]
                // Skip non-card nav links that don't wrap an image
                if (!inner.contains("<img", ignoreCase = true)) return@forEach
                if (slug.isEmpty() || !seen.add(slug)) return@forEach
                val poster = unescapeHtml(IMG_SRC_REGEX.find(inner)?.groupValues?.getOrNull(1).orEmpty())
                    .let { normalizeAbsUrl(it, origin) }
                val title = unescapeHtml(
                    IMG_ALT_REGEX.find(inner)?.groupValues?.getOrNull(1).orEmpty()
                        .ifBlank { TITLE_ATTR_REGEX.find(inner)?.groupValues?.getOrNull(1).orEmpty() }
                ).trim().ifBlank { slug.replace('-', ' ') }
                val duration = DURATION_REGEX.find(inner)?.groupValues?.getOrNull(1).orEmpty()
                val previewUrl = unescapeHtml(PREVIEW_URL_REGEX.find(inner)?.groupValues?.getOrNull(1).orEmpty())
                val afterEnd = (m.range.last + 1).coerceAtMost(html.length)
                val tailChunk = html.substring(afterEnd, (afterEnd + 700).coerceAtMost(html.length))
                val modelMatch = MODEL_ANCHOR_REGEX.find(tailChunk)
                val modelPath = modelMatch?.groupValues?.getOrNull(1).orEmpty()
                val modelName = modelMatch?.let {
                    unescapeHtml(it.groupValues[3].replace(HTML_TAG_REGEX, " ")).trim()
                }.orEmpty()
                val views = STATS_NUM_REGEX.find(tailChunk)?.groupValues?.getOrNull(1).orEmpty()
                val remarks = buildList {
                    if (duration.isNotBlank()) add(duration)
                    if (views.isNotBlank()) add("$views xem")
                }.joinToString(" • ")

                items.add(
                    VodItem(
                        id = "$ITEM_ID_PREFIX$slug",
                        sourceMode = VodSourceMode.CUSTOM_MACCMS,
                        title = title,
                        posterUrl = poster,
                        categoryName = "PimpBunny",
                        remarks = remarks,
                        referer = "$origin/videos/$slug/",
                        siteName = "PimpBunny",
                        modelSlug = modelPath.trim('/').substringAfterLast('/'),
                        actors = if (modelName.isNotBlank()) listOf(modelName) else emptyList(),
                        channelName = modelName,
                        previewStoryboardUrl = previewUrl
                    )
                )
            }
            val maxPage = PAGINATION_REGEX.findAll(html)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .filter { it in 1..20000 }
                .maxOrNull() ?: page
            val pageCount = maxOf(page, maxPage).let {
                if (items.size >= 24 && it <= page) page + 1 else it
            }
            val cats = parseCategoriesFromHtml(html)
            return VodPage(
                items = items,
                page = page,
                pageCount = pageCount,
                total = items.size,
                dynamicCategories = if (cats.size > 1) cats else emptyList()
            )
        }

        internal fun parseModelsListHtml(html: String, origin: String): List<VodFollowedModel> {
            val seen = HashSet<String>()
            return buildList {
                MODEL_ANCHOR_REGEX.findAll(html).forEach { m ->
                    val path = m.groupValues[1].trim()
                    val slug = m.groupValues[2].trim().lowercase(Locale.US)
                    val inner = m.groupValues[3]
                    if (!inner.contains("<img", ignoreCase = true)) return@forEach
                    if (slug.isEmpty() || !seen.add(slug)) return@forEach
                    val avatar = unescapeHtml(IMG_SRC_REGEX.find(inner)?.groupValues?.getOrNull(1).orEmpty())
                        .let { normalizeAbsUrl(it, origin) }
                    val name = unescapeHtml(
                        IMG_ALT_REGEX.find(inner)?.groupValues?.getOrNull(1).orEmpty()
                            .ifBlank { inner.replace(HTML_TAG_REGEX, " ") }
                    ).trim().replace(Regex("""\s+"""), " ").ifBlank { slug }
                    add(
                        VodFollowedModel(
                            key = "pb:$slug",
                            modelId = "",
                            slug = slug,
                            displayName = name,
                            site = "PimpBunny",
                            category = path,
                            sourceBaseUrl = origin,
                            avatarUrl = avatar,
                            followedLocal = false,
                            followedWeb = false,
                            followedAtMs = System.currentTimeMillis()
                        )
                    )
                }
            }
        }

        internal fun parseOpenPlayerSources(html: String, origin: String): List<VodEpisode> {
            val unescaped = unescapeHtml(html)
            val rawPairs = mutableListOf<Triple<String, String, Int>>()
            OPENPLAYER_SRC_REGEX.findAll(unescaped).forEach { m ->
                val name = m.groupValues[1].trim()
                val qualityTag = m.groupValues[2].trim()
                val src = m.groupValues[3].trim()
                if (src.startsWith("http", ignoreCase = true)) {
                    val score = qualityRank(name, qualityTag, src)
                    rawPairs.add(Triple(name.ifBlank { "${score}p" }, src, score))
                }
            }
            val headers = mapOf(
                "Referer" to "$origin/",
                "User-Agent" to DESKTOP_CHROME_UA
            )
            return rawPairs
                .distinctBy { it.second }
                .sortedByDescending { it.third }
                .map { (label, url, _) ->
                    VodEpisode(
                        label = "$label (MP4)",
                        url = url,
                        streamType = if (".m3u8" in url.lowercase(Locale.US)) "hls" else "mp4",
                        headers = headers,
                        skipDefaultReferer = true
                    )
                }
        }

        internal fun parseDetailHtml(html: String, origin: String, pageUrl: String, baseItem: VodItem): VodItem {
            val directEps = parseOpenPlayerSources(html, origin)
            val embedFallback = VodEpisode(
                label = "WebView (Dự phòng)",
                url = pageUrl,
                streamType = "embed",
                headers = mapOf("Referer" to "$origin/"),
                skipDefaultReferer = true
            )
            val allEps = if (directEps.isNotEmpty()) directEps + embedFallback else listOf(embedFallback)

            val unescaped = unescapeHtml(html)
            val thumbBase = THUMB_TIMELINE_REGEX.find(unescaped)?.groupValues?.getOrNull(1).orEmpty()
            val storyboard = if (thumbBase.startsWith("http")) "${thumbBase.trimEnd('/')}/1.jpg" else baseItem.previewStoryboardUrl

            val actionMatch = ACTION_MODEL_ID_REGEX.find(unescaped)
            val modelId = actionMatch?.groupValues?.getOrNull(1).orEmpty().ifBlank { baseItem.modelId }
            val modelName = actionMatch?.groupValues?.getOrNull(2).orEmpty()
            val tags = TAG_ANCHOR_REGEX.findAll(html)
                .map { it.groupValues[1].trim().lowercase(Locale.US) }
                .filter { it.isNotBlank() && it != "albums" }
                .distinct()
                .take(12)
                .toList()
            val related = parseVideoListHtml(html, origin, 1).items
                .filterNot { it.id == baseItem.id }
                .take(12)

            return baseItem.copy(
                episodes = allEps,
                referer = pageUrl,
                siteName = "PimpBunny",
                modelId = modelId,
                actors = if (modelName.isNotBlank()) listOf(modelName) else baseItem.actors,
                channelName = modelName.ifBlank { baseItem.channelName },
                tags = tags.ifEmpty { baseItem.tags },
                previewStoryboardUrl = storyboard,
                detailRelatedItems = related
            )
        }

        internal fun parseUserFromHtml(html: String): Pair<String, String> {
            ASTRO_ISLAND_REGEX.findAll(html).forEach { m ->
                val rawProps = unescapeHtml(m.groupValues[2])
                if (!rawProps.contains("\"user\":[0,{")) return@forEach
                val obj = parseJsonObjectOrNull(rawProps) ?: return@forEach
                val userObj = (obj["user"] as? JsonArray)?.getOrNull(1) as? JsonObject ?: return@forEach
                val id = astroTupleStr(userObj["id"]).ifBlank { astroTupleInt(userObj["id"]).takeIf { it > 0 }?.toString().orEmpty() }
                val name = astroTupleStr(userObj["username"])
                    .ifBlank { astroTupleStr(userObj["name"]) }
                    .ifBlank { astroTupleStr(userObj["displayName"]) }
                if (id.isNotBlank() || name.isNotBlank()) return id to name
            }
            val memberId = USER_MEMBER_LINK_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
            return memberId to ""
        }

        internal fun parsePlaylistsHtml(html: String, origin: String): List<VodPimpBunnyPlaylist> {
            val seen = HashSet<String>()
            return buildList {
                PLAYLIST_LINK_REGEX.findAll(html).forEach { m ->
                    val path = m.groupValues[1].trim()
                    val pid = m.groupValues[2].trim().lowercase(Locale.US)
                    if (pid.isEmpty() || !seen.add(pid)) return@forEach
                    val title = unescapeHtml(m.groupValues[3].replace(HTML_TAG_REGEX, " "))
                        .trim()
                        .replace(Regex("""\s+"""), " ")
                        .ifBlank { pid.replace('-', ' ').replaceFirstChar { it.uppercaseChar() } }
                    add(
                        VodPimpBunnyPlaylist(
                            id = pid,
                            title = title,
                            url = normalizeAbsUrl(path, origin)
                        )
                    )
                }
            }
        }

        private fun qualityRank(name: String, qualityTag: String, src: String): Int {
            val hay = "$name $qualityTag $src".lowercase(Locale.US)
            if ("4k" in hay || "2160" in hay) return 2160
            if ("2k" in hay || "1440" in hay) return 1440
            val m = RESOLUTION_NUM_REGEX.find(name)
            m?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
            return when {
                "1080" in hay -> 1080
                "720" in hay -> 720
                "480" in hay -> 480
                "360" in hay -> 360
                else -> 400
            }
        }

        private fun astroTupleStr(el: JsonElement?): String {
            val arr = el as? JsonArray ?: return ""
            val prim = arr.getOrNull(1) as? JsonPrimitive ?: return ""
            return if (prim is JsonNull) "" else prim.content
        }

        private fun astroTupleInt(el: JsonElement?): Int {
            val arr = el as? JsonArray ?: return 0
            val prim = arr.getOrNull(1) as? JsonPrimitive ?: return 0
            return if (prim is JsonNull) 0 else prim.content.toIntOrNull() ?: 0
        }

        private fun formatCompactCount(n: Int): String = when {
            n >= 1000 -> String.format(Locale.US, "%.1fk", n / 1000f).replace(".0k", "k")
            else -> n.toString()
        }

        private fun normalizeAbsUrl(raw: String, origin: String): String {
            val s = raw.trim()
            return when {
                s.isEmpty() -> ""
                s.startsWith("http://", true) || s.startsWith("https://", true) -> s
                s.startsWith("//") -> "https:$s"
                s.startsWith("/") -> "$origin$s"
                else -> "$origin/$s"
            }
        }

        private fun unescapeHtml(raw: String): String =
            raw.replace("&quot;", "\"")
                .replace("&#34;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
    }
}
