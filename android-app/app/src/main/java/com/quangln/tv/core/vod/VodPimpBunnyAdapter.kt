package com.quangln.tv.core.vod

import android.webkit.CookieManager
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

internal class PimpBunnySessionRequiredException(
    val targetUrl: String,
    message: String
) : java.io.IOException(message)

data class PimpBunnyModelsPage(
    val models: List<VodFollowedModel>,
    val page: Int,
    val pageCount: Int
)

data class PimpBunnyModelCategoriesResult(
    val groups: List<VodPimpBunnyModelCategoryGroup>,
    val fromLive: Boolean
)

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
    private val modelCategoryGroupsCache = ConcurrentHashMap<String, List<VodPimpBunnyModelCategoryGroup>>()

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

    fun fetchModelCategoryGroups(
        rawUrl: String,
        forceRefresh: Boolean = false
    ): PimpBunnyModelCategoriesResult {
        val origin = normalizeSiteRoot(rawUrl)
        if (!forceRefresh) {
            modelCategoryGroupsCache[origin]?.let { cached ->
                if (cached.isNotEmpty()) {
                    return PimpBunnyModelCategoriesResult(cached, fromLive = true)
                }
            }
        }
        val rawBody = postPublicAstroAction(
            origin = origin,
            actionPath = "model.fetchAllCategories",
            jsonBody = "{}",
            referer = "$origin/onlyfans-creators/?sort_by=video_viewed_count"
        )
        val parsed = if (rawBody.isNotEmpty()) parseModelCategoryGroupsResponse(rawBody) else emptyList()
        if (parsed.isNotEmpty()) {
            modelCategoryGroupsCache[origin] = parsed
            return PimpBunnyModelCategoriesResult(parsed, fromLive = true)
        }
        return PimpBunnyModelCategoriesResult(FALLBACK_MODEL_CATEGORY_GROUPS, fromLive = false)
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
        if (keyword.isBlank() &&
            filter.selectedModelPath.isBlank() &&
            filter.selectedTagSlug.isBlank() &&
            filter.selectedModelCategorySlugs.isNotEmpty()
        ) {
            return fetchVideosByModelCategories(origin, safePage, filter)
        }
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

    private fun fetchVideosByModelCategories(
        origin: String,
        page: Int,
        filter: PimpBunnyFilterState
    ): VodPage {
        val modelsUrl = buildModelsUrl(
            origin = origin,
            modelType = filter.modelType,
            page = page,
            categorySlugs = filter.selectedModelCategorySlugs,
            modelSort = filter.modelSort
        )
        val (_, html) = getHtmlWithFinalUrl(modelsUrl, origin, throwOnChallenge = true)
        if (html.isEmpty()) {
            error("Không tải được danh sách Model theo bộ lọc đã chọn")
        }
        val modelsPage = parseModelsPageHtml(html, origin, page)
        val parsedCats = parseCategoriesFromHtml(html)
        if (parsedCats.size > 1) {
            categoriesCache[origin] = parsedCats
        }
        val picked = modelsPage.models.take(4)
        val seen = HashSet<String>()
        val collected = mutableListOf<VodItem>()
        if (picked.size <= 1) {
            picked.forEach { m ->
                val modelPath = m.category.ifBlank { "/models/${m.slug}/" }
                val mUrl = "$origin/${modelPath.trim('/')}/"
                val (_, mHtml) = getHtmlWithFinalUrl(mUrl, origin, throwOnChallenge = true)
                if (mHtml.isNotEmpty()) {
                    parseVideoListHtml(mHtml, origin, 1).items.take(8).forEach { v ->
                        if (seen.add(v.id)) collected.add(v)
                    }
                }
            }
        } else {
            val pool = Executors.newFixedThreadPool(picked.size.coerceAtMost(4))
            try {
                val futures = picked.map { m ->
                    CompletableFuture.supplyAsync({
                        val modelPath = m.category.ifBlank { "/models/${m.slug}/" }
                        val mUrl = "$origin/${modelPath.trim('/')}/"
                        val (_, mHtml) = getHtmlWithFinalUrl(mUrl, origin, throwOnChallenge = true)
                        if (mHtml.isNotEmpty()) parseVideoListHtml(mHtml, origin, 1).items.take(8) else emptyList()
                    }, pool)
                }
                for (f in futures) {
                    val items = try {
                        f.join()
                    } catch (e: java.util.concurrent.CompletionException) {
                        val cause = e.cause
                        if (cause is PimpBunnySessionRequiredException) throw cause
                        emptyList()
                    }
                    items.forEach { v ->
                        if (seen.add(v.id)) collected.add(v)
                    }
                }
            } finally {
                pool.shutdownNow()
            }
        }
        return VodPage(
            items = collected,
            page = page,
            pageCount = modelsPage.pageCount,
            total = collected.size,
            dynamicCategories = if (parsedCats.size > 1) parsedCats else emptyList()
        )
    }

    fun fetchModels(
        rawUrl: String,
        modelType: VodPimpBunnyModelType = VodPimpBunnyModelType.VERIFIED,
        page: Int = 1,
        categorySlugs: List<String> = emptyList(),
        modelSort: VodPimpBunnyModelSort = VodPimpBunnyModelSort.MOST_VIEWED
    ): List<VodFollowedModel> = fetchModelsPage(rawUrl, modelType, page, categorySlugs, modelSort).models

    fun fetchModelsPage(
        rawUrl: String,
        modelType: VodPimpBunnyModelType = VodPimpBunnyModelType.VERIFIED,
        page: Int = 1,
        categorySlugs: List<String> = emptyList(),
        modelSort: VodPimpBunnyModelSort = VodPimpBunnyModelSort.MOST_VIEWED
    ): PimpBunnyModelsPage {
        val origin = normalizeSiteRoot(rawUrl)
        val safePage = page.coerceAtLeast(1)
        val url = buildModelsUrl(origin, modelType, safePage, categorySlugs, modelSort)
        val html = getHtml(url, origin)
        return if (html.isNotEmpty()) {
            parseModelsPageHtml(html, origin, safePage)
        } else {
            PimpBunnyModelsPage(emptyList(), safePage, safePage)
        }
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

    private fun postPublicAstroAction(
        origin: String,
        actionPath: String,
        jsonBody: String,
        referer: String
    ): String {
        val cookies = readWebViewCookies(referer, origin)
        val primaryUa = if (cookies.isNotBlank()) VodWebPageResolver.MOBILE_CHROME_UA else DESKTOP_CHROME_UA
        val endpoints = listOf(
            "$origin/_actions/$actionPath/",
            "$origin/_actions/$actionPath"
        )
        for (endpoint in endpoints) {
            val body = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
            val builder = Request.Builder()
                .url(endpoint)
                .post(body)
                .header("User-Agent", primaryUa)
                .header("Accept", "application/json, application/json+devalue, */*")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Content-Type", "application/json")
                .header("Origin", origin)
                .header("Referer", referer)
            if (cookies.isNotBlank()) builder.header("Cookie", cookies)
            val result = runCatching {
                client.newCall(builder.build()).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    val setCookies = resp.headers("Set-Cookie")
                    val text = resp.body?.string().orEmpty()
                    val challengeHdr = resp.header("CDN-Challenge").orEmpty()
                    if (resp.isSuccessful || setCookies.any { it.contains("bunny_shield_id_", ignoreCase = true) }) {
                        saveResponseCookies(finalUrl, setCookies)
                    }
                    when {
                        isBunnyShieldChallenge(resp.code, challengeHdr, text) -> "SHIELD" to ""
                        resp.isSuccessful && text.isNotBlank() -> "OK" to text
                        else -> "ERR" to ""
                    }
                }
            }.getOrNull() ?: continue
            if (result.first == "OK") return result.second
            if (result.first == "SHIELD") return ""
        }
        return ""
    }

    companion object {
        internal const val ITEM_ID_PREFIX = "pb_"
        internal const val MAX_MODEL_CATEGORIES = 5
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
        private val PAGINATION_REGEX = Regex("""href="/(?:videos|categories|tags|search|models|onlyfans-creators|male-models)[^"]*/(\d+)/?(?:\?[^"]*)?"""")
        private val PAGINATION_QUERY_REGEX = Regex("""href="[^"]*[?&]page=(\d+)(?:[&#"]|$)""", RegexOption.IGNORE_CASE)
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

        internal val FALLBACK_MODEL_CATEGORY_GROUPS: List<VodPimpBunnyModelCategoryGroup> = listOf(
            VodPimpBunnyModelCategoryGroup(
                id = "location",
                name = "LOCATION",
                total = 0,
                categories = listOf(
                    VodFacetOption("american", "American"),
                    VodFacetOption("asian", "Asian"),
                    VodFacetOption("australian", "Australian"),
                    VodFacetOption("brazilian", "Brazilian"),
                    VodFacetOption("british", "British"),
                    VodFacetOption("canadian", "Canadian"),
                    VodFacetOption("colombian", "Colombian"),
                    VodFacetOption("czech", "Czech"),
                    VodFacetOption("french", "French"),
                    VodFacetOption("german", "German"),
                    VodFacetOption("italian", "Italian"),
                    VodFacetOption("japanese", "Japanese"),
                    VodFacetOption("korean", "Korean"),
                    VodFacetOption("latina", "Latina"),
                    VodFacetOption("mexican", "Mexican"),
                    VodFacetOption("polish", "Polish"),
                    VodFacetOption("russian", "Russian"),
                    VodFacetOption("spanish", "Spanish"),
                    VodFacetOption("thai", "Thai"),
                    VodFacetOption("ukrainian", "Ukrainian"),
                    VodFacetOption("vietnamese", "Vietnamese")
                )
            ),
            VodPimpBunnyModelCategoryGroup(
                id = "appearance",
                name = "APPEARANCE",
                total = 0,
                categories = listOf(
                    VodFacetOption("big-ass", "Big Ass"),
                    VodFacetOption("big-boobs", "Big Boobs"),
                    VodFacetOption("blonde", "Blonde"),
                    VodFacetOption("brunette", "Brunette"),
                    VodFacetOption("curvy", "Curvy"),
                    VodFacetOption("ebony", "Ebony"),
                    VodFacetOption("fit", "Fit"),
                    VodFacetOption("milf", "MILF"),
                    VodFacetOption("natural-tits", "Natural Tits"),
                    VodFacetOption("petite", "Petite"),
                    VodFacetOption("pierced", "Pierced"),
                    VodFacetOption("redhead", "Redhead"),
                    VodFacetOption("skinny", "Skinny"),
                    VodFacetOption("small-tits", "Small Tits"),
                    VodFacetOption("tattooed", "Tattooed"),
                    VodFacetOption("teen", "Teen"),
                    VodFacetOption("thick", "Thick")
                )
            ),
            VodPimpBunnyModelCategoryGroup(
                id = "other",
                name = "OTHER",
                total = 0,
                categories = listOf(
                    VodFacetOption("alt", "Alt"),
                    VodFacetOption("amateur", "Amateur"),
                    VodFacetOption("bgg", "BGG"),
                    VodFacetOption("cosplay", "Cosplay"),
                    VodFacetOption("couple", "Couple"),
                    VodFacetOption("e-girl", "E-Girl"),
                    VodFacetOption("fetish", "Fetish"),
                    VodFacetOption("gamer", "Gamer"),
                    VodFacetOption("goth", "Goth"),
                    VodFacetOption("lesbian", "Lesbian"),
                    VodFacetOption("lingerie", "Lingerie"),
                    VodFacetOption("outdoor", "Outdoor"),
                    VodFacetOption("pov", "POV"),
                    VodFacetOption("solo", "Solo"),
                    VodFacetOption("verified", "Verified")
                )
            )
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
            page: Int,
            categorySlugs: List<String> = emptyList(),
            modelSort: VodPimpBunnyModelSort = VodPimpBunnyModelSort.DEFAULT
        ): String {
            val safePage = page.coerceAtLeast(1)
            val cleanSlugs = categorySlugs
                .map { it.trim().lowercase(Locale.US) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(MAX_MODEL_CATEGORIES)

            val (rawBase, existingQuery) = when {
                cleanSlugs.size == 1 -> "/onlyfans-creators/category/${cleanSlugs[0]}/" to ""
                cleanSlugs.size > 1 -> "/onlyfans-creators/" to ""
                "?" in modelType.path -> modelType.path.substringBefore('?') to modelType.path.substringAfter('?')
                else -> modelType.path to ""
            }
            val normalizedBase = "/" + rawBase.trim('/') + "/"
            val pagedPath = if (safePage > 1) "${normalizedBase.trimEnd('/')}/$safePage/" else normalizedBase

            val params = LinkedHashMap<String, String>()
            if (existingQuery.isNotBlank()) {
                existingQuery.split('&').forEach { pair ->
                    val eq = pair.indexOf('=')
                    if (eq > 0) {
                        val k = pair.substring(0, eq).trim()
                        val v = pair.substring(eq + 1).trim()
                        if (k.isNotEmpty() && v.isNotEmpty()) params[k] = v
                    }
                }
            }
            if (cleanSlugs.size > 1) {
                params["categories"] = cleanSlugs.joinToString(",")
            }
            if (modelSort.apiValue.isNotBlank()) {
                params["sort_by"] = modelSort.apiValue
            }
            return if (params.isEmpty()) {
                "$origin$pagedPath"
            } else {
                val qs = params.entries.joinToString("&") { "${it.key}=${it.value}" }
                "$origin$pagedPath?$qs"
            }
        }

        internal fun parseModelCategoryGroupsResponse(raw: String): List<VodPimpBunnyModelCategoryGroup> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return emptyList()
            val rootElement = runCatching { vodDirectJson.parseToJsonElement(trimmed) }.getOrNull() ?: return emptyList()
            val resolvedRoot = when (rootElement) {
                is JsonArray -> resolveAstroDevalue(rootElement, 0, 0)
                else -> rootElement
            }
            val rootObj = resolvedRoot as? JsonObject ?: return emptyList()
            val itemsArr = (rootObj["items"] as? JsonArray)
                ?: ((rootObj["data"] as? JsonObject)?.get("items") as? JsonArray)
                ?: return emptyList()

            return buildList {
                itemsArr.forEachIndexed { idx, el ->
                    val groupObj = el as? JsonObject ?: return@forEachIndexed
                    val rawId = jsonStr(groupObj["id"]).trim().ifBlank { "group_$idx" }
                    val rawName = jsonStr(groupObj["name"]).trim().ifBlank { rawId.uppercase(Locale.US) }
                    val catsArr = groupObj["categories"] as? JsonArray ?: JsonArray(emptyList())
                    val seenSlugs = HashSet<String>()
                    val options = buildList {
                        for (cEl in catsArr) {
                            val cObj = cEl as? JsonObject ?: continue
                            val slug = jsonStr(cObj["slug"]).trim().lowercase(Locale.US)
                            val name = jsonStr(cObj["name"]).trim().ifBlank { slug.replace('-', ' ') }
                            if (slug.isNotEmpty() && seenSlugs.add(slug)) {
                                add(VodFacetOption(slug = slug, name = name))
                            }
                        }
                    }
                    if (options.isNotEmpty()) {
                        val total = jsonInt(groupObj["total"]).takeIf { it > 0 } ?: options.size
                        add(
                            VodPimpBunnyModelCategoryGroup(
                                id = rawId.lowercase(Locale.US),
                                name = rawName,
                                total = total,
                                categories = options
                            )
                        )
                    }
                }
            }
        }

        private fun resolveAstroDevalue(pool: JsonArray, index: Int, depth: Int): JsonElement {
            if (depth > 12 || index < 0 || index >= pool.size) return JsonNull
            return when (val el = pool[index]) {
                is JsonPrimitive -> el
                is JsonArray -> JsonArray(el.map { child ->
                    val refIdx = (child as? JsonPrimitive)?.intOrNull
                    if (refIdx != null) {
                        if (refIdx < 0) JsonNull else resolveAstroDevalue(pool, refIdx, depth + 1)
                    } else child
                })
                is JsonObject -> JsonObject(el.mapValues { (_, child) ->
                    val refIdx = (child as? JsonPrimitive)?.intOrNull
                    if (refIdx != null) {
                        if (refIdx < 0) JsonNull else resolveAstroDevalue(pool, refIdx, depth + 1)
                    } else child
                })
            }
        }

        private fun jsonStr(el: JsonElement?): String {
            val prim = el as? JsonPrimitive ?: return ""
            return if (prim is JsonNull) "" else prim.content
        }

        private fun jsonInt(el: JsonElement?): Int {
            val prim = el as? JsonPrimitive ?: return 0
            return if (prim is JsonNull) 0 else prim.content.toIntOrNull() ?: 0
        }

        internal fun extractMaxPage(
            html: String,
            currentPage: Int,
            itemCount: Int,
            fullPageThreshold: Int = 24
        ): Int {
            val safePage = currentPage.coerceAtLeast(1)
            val fromPath = PAGINATION_REGEX.findAll(html)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .filter { it in 1..20000 }
                .maxOrNull() ?: safePage
            val fromQuery = PAGINATION_QUERY_REGEX.findAll(html)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .filter { it in 1..20000 }
                .maxOrNull() ?: safePage
            val best = maxOf(safePage, fromPath, fromQuery)
            return if (itemCount >= fullPageThreshold && best <= safePage) safePage + 1 else best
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
            val pageCount = extractMaxPage(html, page, items.size, fullPageThreshold = 24)
            val cats = parseCategoriesFromHtml(html)
            return VodPage(
                items = items,
                page = page,
                pageCount = pageCount,
                total = items.size,
                dynamicCategories = if (cats.size > 1) cats else emptyList()
            )
        }

        internal fun parseModelsPageHtml(html: String, origin: String, page: Int): PimpBunnyModelsPage {
            val safePage = page.coerceAtLeast(1)
            val models = parseModelsListHtml(html, origin)
            val pageCount = extractMaxPage(html, safePage, models.size, fullPageThreshold = 24)
            return PimpBunnyModelsPage(
                models = models,
                page = safePage,
                pageCount = pageCount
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
