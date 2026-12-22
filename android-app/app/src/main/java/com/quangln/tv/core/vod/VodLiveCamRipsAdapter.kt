package com.quangln.tv.core.vod

import android.webkit.CookieManager
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

class LiveCamRipsSessionRequiredException(
    val targetUrl: String,
    val httpCode: Int
) : IllegalStateException("Trang nguồn yêu cầu xác nhận phiên trình duyệt (HTTP $httpCode)")

data class WebFollowSyncResult(
    val loggedIn: Boolean,
    val models: List<VodFollowedModel> = emptyList(),
    val discoveredFollowingUrl: String? = null,
    val sessionRequiredUrl: String? = null,
    val message: String = ""
)

internal class VodLiveCamRipsAdapter(private val client: OkHttpClient) {

    fun categories(): List<VodCategory> = listOf(
        VodCategory("Featured", "Nổi bật"),
        VodCategory("All", "Tất cả"),
        VodCategory("Female", "Female"),
        VodCategory("Couple", "Couple"),
        VodCategory("Trans", "Trans"),
        VodCategory(VOD_LCR_MODELS_CATEGORY_ID, "Danh sách Model")
    )

    fun fetchList(
        baseUrl: String,
        page: Int,
        categoryId: String?,
        keyword: String
    ): VodPage {
        val origin = extractOrigin(baseUrl)
        val safePage = page.coerceAtLeast(1)
        val kw = keyword.trim()
        val cat = categoryId?.trim().orEmpty()

        val (targetUrl, html) = when {
            kw.isNotEmpty() -> {
                val homeHtml = getHtml("$origin/", "$origin/")
                val csrf = extractCsrfToken(homeHtml)
                if (csrf.isBlank()) {
                    throw IllegalStateException("Không lấy được mã phiên tìm kiếm (CSRF). Hãy mở WebView xác nhận phiên rồi thử lại.")
                }
                val searchUrl = "$origin/search"
                val searchHtml = postForm(
                    url = searchUrl,
                    referer = "$origin/",
                    fields = mapOf("_token" to csrf, "search" to kw),
                    csrfToken = csrf
                )
                searchUrl to searchHtml
            }
            cat.startsWith(VOD_LCR_TAG_PREFIX) -> {
                val slug = cat.removePrefix(VOD_LCR_TAG_PREFIX).trim()
                val url = if (safePage > 1) "$origin/tag/$slug/$safePage" else "$origin/tag/$slug"
                url to getHtml(url, "$origin/")
            }
            cat.startsWith(VOD_LCR_MODEL_PREFIX) -> {
                val rest = cat.removePrefix(VOD_LCR_MODEL_PREFIX).trim()
                val url = if (safePage > 1) "$origin/model/$rest?page=$safePage" else "$origin/model/$rest"
                url to getHtml(url, "$origin/")
            }
            else -> {
                val safeCat = when (cat.lowercase(Locale.US)) {
                    "", "all" -> "All"
                    "featured" -> "Featured"
                    "female" -> "Female"
                    "couple" -> "Couple"
                    "trans" -> "Trans"
                    else -> cat.replaceFirstChar { it.uppercaseChar() }
                }
                val url = if (safePage > 1) "$origin/category/$safeCat/$safePage" else "$origin/category/$safeCat"
                url to getHtml(url, "$origin/")
            }
        }

        val items = parseList(html, baseUrl)
        val hasNext = kw.isEmpty() && detectHasNextPage(html, safePage, items.size)
        return VodPage(
            items = items,
            page = safePage,
            pageCount = if (hasNext) safePage + 1 else safePage,
            total = if (hasNext) (safePage + 1) * items.size.coerceAtLeast(16) else items.size.coerceAtLeast(0),
            dynamicCategories = categories()
        )
    }

    fun fetchDetail(baseUrl: String, item: VodItem): VodItem {
        val origin = extractOrigin(baseUrl)
        val rawVideoId = item.id.removePrefix("lcr_").trim()
        if (rawVideoId.isBlank()) return item

        val detailUrl = "$origin/video/$rawVideoId"
        val html = getHtml(detailUrl, "$origin/")
        val parsedTitle = TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?.let { decodeHtmlEntities(it).trim() }
            .orEmpty()
        val embedCode = EMBED_CODE_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
        val posterFallback = UQLOAD_POSTER_REGEX.find(html)?.groupValues?.getOrNull(0).orEmpty()
        val modelMatch = MODEL_LINK_REGEX.find(html)
        val modelId = modelMatch?.groupValues?.getOrNull(1).orEmpty().ifBlank { item.modelId }
        val modelSlug = modelMatch?.groupValues?.getOrNull(2).orEmpty().ifBlank { item.modelSlug }
        val tags = TAG_LINK_REGEX.findAll(html)
            .map { it.groupValues[1].trim().lowercase(Locale.US) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(18)
            .toList()

        val episodes = if (embedCode.isNotBlank()) {
            listOf(
                VodEpisode(
                    label = "Uqload (Web)",
                    url = "https://uqload.vc/embed-$embedCode.html",
                    streamType = "embed",
                    headers = mapOf("Referer" to "$origin/"),
                    skipDefaultReferer = true
                )
            )
        } else {
            emptyList()
        }

        val related = runCatching {
            val relUrl = "$origin/video/$rawVideoId/related?lang=en&type=all"
            val rawRel = getText(
                url = relUrl,
                referer = detailUrl,
                accept = "application/json,text/plain,*/*",
                isAjax = true
            )
            val json = JSONObject(rawRel)
            val recHtml = json.optString("recommended_html")
                .replace("\\/", "/")
                .replace("\\\"", "\"")
            parseList(recHtml, baseUrl).filter { it.id != item.id }.take(12)
        }.getOrDefault(emptyList())

        val siteLabel = item.siteName.ifBlank { item.area }
        val cleanTitle = parsedTitle
            .ifBlank {
                if (modelSlug.isNotBlank()) "$modelSlug — $siteLabel".trimEnd(' ', '—') else item.title
            }
            .take(120)

        return item.copy(
            title = cleanTitle,
            posterUrl = item.posterUrl.ifBlank { posterFallback },
            episodes = episodes,
            referer = detailUrl,
            modelId = modelId,
            modelSlug = modelSlug,
            siteName = siteLabel,
            tags = tags,
            detailRelatedItems = related
        )
    }

    fun fetchDiscoverModels(baseUrl: String, page: Int = 1): List<VodFollowedModel> {
        val origin = extractOrigin(baseUrl)
        val safePage = page.coerceAtLeast(1)
        val url = if (safePage > 1) "$origin/models?page=$safePage" else "$origin/models"
        val html = getHtml(url, "$origin/")
        return extractModelsFromHtml(html, baseUrl, followedLocal = false, followedWeb = false)
    }

    suspend fun fetchFollowingFeed(
        baseUrl: String,
        models: List<VodFollowedModel>,
        filterModelId: String? = null
    ): List<VodItem> = coroutineScope {
        val origin = extractOrigin(baseUrl)
        val targetModels = if (!filterModelId.isNullOrBlank()) {
            models.filter { it.modelId == filterModelId || it.key == filterModelId || it.slug == filterModelId }
        } else {
            models
        }.take(6)
        if (targetModels.isEmpty()) return@coroutineScope emptyList()

        var sessionChallenge: LiveCamRipsSessionRequiredException? = null
        val results = targetModels.map { model ->
            async {
                withTimeoutOrNull(8_000L) {
                    runCatching {
                        val path = if (model.modelId.isNotBlank()) "${model.modelId}/${model.slug}" else model.slug
                        val url = "$origin/model/$path"
                        val html = getHtml(url, "$origin/")
                        parseList(html, baseUrl).take(if (targetModels.size == 1) 24 else 6)
                            .map { it.copy(modelId = it.modelId.ifBlank { model.modelId }, modelSlug = it.modelSlug.ifBlank { model.slug }) }
                    }.onFailure { err ->
                        if (err is LiveCamRipsSessionRequiredException && sessionChallenge == null) {
                            sessionChallenge = err
                        }
                    }.getOrDefault(emptyList())
                }.orEmpty()
            }
        }.awaitAll().flatten()

        if (results.isEmpty() && sessionChallenge != null) {
            throw sessionChallenge!!
        }
        results.distinctBy { it.id }.sortedByDescending { it.year }
    }

    fun syncWebFollowedModels(
        baseUrl: String,
        customFollowingUrl: String? = null
    ): WebFollowSyncResult {
        val origin = extractOrigin(baseUrl)
        val homeHtml = try {
            getHtml("$origin/", "$origin/")
        } catch (ex: LiveCamRipsSessionRequiredException) {
            return WebFollowSyncResult(
                loggedIn = false,
                sessionRequiredUrl = ex.targetUrl,
                message = "Trang nguồn yêu cầu xác nhận phiên (HTTP ${ex.httpCode}) trước khi đồng bộ."
            )
        } catch (ex: Throwable) {
            return WebFollowSyncResult(
                loggedIn = false,
                message = ex.message ?: "Không kết nối được tới $origin"
            )
        }

        val lowerHome = homeHtml.lowercase(Locale.US)
        val navFollowingUrl = DISCOVER_FOLLOWING_LINK_REGEX.find(homeHtml)
            ?.groupValues?.getOrNull(1)
            ?.let { resolveAbsoluteUrl(origin, decodeHtmlEntities(it)) }
        val looksLoggedIn =
            "/logout" in lowerHome ||
                "\"logout\"" in lowerHome ||
                "sign out" in lowerHome ||
                navFollowingUrl != null ||
                "/account" in lowerHome ||
                "/profile" in lowerHome

        val candidateUrls = buildList {
            if (!customFollowingUrl.isNullOrBlank()) add(customFollowingUrl.trim())
            if (!navFollowingUrl.isNullOrBlank()) add(navFollowingUrl)
            add("$origin/following")
            add("$origin/followed")
            add("$origin/subscriptions")
            add("$origin/account/following")
            add("$origin/profile/following")
            add("$origin/favorites")
        }.distinct()

        for (candUrl in candidateUrls) {
            val pageHtml = try {
                getHtml(candUrl, "$origin/")
            } catch (ex: LiveCamRipsSessionRequiredException) {
                return WebFollowSyncResult(
                    loggedIn = looksLoggedIn,
                    discoveredFollowingUrl = navFollowingUrl,
                    sessionRequiredUrl = ex.targetUrl,
                    message = "Cần xác nhận phiên trong WebView (HTTP ${ex.httpCode})."
                )
            } catch (_: Throwable) {
                continue
            }
            val lowerPage = pageHtml.lowercase(Locale.US)
            if (isLoginPageHtml(lowerPage)) continue
            val models = extractModelsFromHtml(pageHtml, baseUrl, followedLocal = false, followedWeb = true)
            if (models.isNotEmpty() || candUrl == customFollowingUrl || candUrl == navFollowingUrl) {
                return WebFollowSyncResult(
                    loggedIn = true,
                    models = models,
                    discoveredFollowingUrl = candUrl,
                    message = if (models.isNotEmpty()) {
                        "Đã đồng bộ ${models.size} model từ tài khoản Web."
                    } else {
                        "Đã kết nối phiên Web nhưng trang chưa có model nào."
                    }
                )
            }
        }

        return if (!looksLoggedIn) {
            WebFollowSyncResult(
                loggedIn = false,
                discoveredFollowingUrl = navFollowingUrl,
                message = "Chưa phát hiện phiên đăng nhập Web. Hãy mở WebView để tự đăng nhập rồi bấm Đồng bộ."
            )
        } else {
            WebFollowSyncResult(
                loggedIn = true,
                discoveredFollowingUrl = navFollowingUrl,
                message = "Đã đăng nhập nhưng chưa tìm thấy đường dẫn danh sách theo dõi. Hãy mở trang Đã theo dõi trong WebView rồi bấm Đồng bộ."
            )
        }
    }

    fun toggleWebFollowInteraction(
        baseUrl: String,
        modelId: String,
        slug: String,
        follow: Boolean
    ): Boolean {
        val origin = extractOrigin(baseUrl)
        val cleanId = modelId.trim()
        val cleanSlug = slug.trim()
        if (cleanId.isBlank() || cleanSlug.isBlank()) return false
        return runCatching {
            val modelUrl = "$origin/model/$cleanId/$cleanSlug"
            val html = getHtml(modelUrl, "$origin/")
            val csrf = extractCsrfToken(html)
            if (csrf.isBlank()) return@runCatching false
            postForm(
                url = "$origin/interactions",
                referer = modelUrl,
                fields = mapOf(
                    "_token" to csrf,
                    "model_id" to cleanId,
                    "action" to if (follow) "follow" else "unfollow",
                    "type" to "follow"
                ),
                csrfToken = csrf
            )
            true
        }.getOrDefault(false)
    }

    fun parseList(html: String, baseUrl: String): List<VodItem> {
        if (html.isBlank()) return emptyList()
        val origin = extractOrigin(baseUrl)
        val clean = html.replace("\\\"", "\"").replace("\\/", "/")
        val matches = FIGURE_START_REGEX.findAll(clean).toList()
        if (matches.isEmpty()) return emptyList()

        val out = ArrayList<VodItem>(matches.size)
        val seenIds = HashSet<String>()
        matches.forEachIndexed { idx, match ->
            val start = match.range.first
            val end = matches.getOrNull(idx + 1)?.range?.first ?: clean.length
            val block = clean.substring(start, end.coerceAtMost(start + 4096))

            val rawId = VIDEO_ID_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()
            if (rawId.isBlank() || !seenIds.add(rawId)) return@forEachIndexed

            val rawThumb = IMG_SRC_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()
            val thumb = when {
                rawThumb.startsWith("http://", true) || rawThumb.startsWith("https://", true) -> rawThumb
                rawThumb.startsWith("//") -> "https:$rawThumb"
                rawThumb.startsWith("/") -> "$origin$rawThumb"
                rawId.length >= 4 -> "https://images.livecamrips.to/${rawId.take(4)}/$rawId.png"
                else -> ""
            }
            val duration = DURATION_REGEX.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val modelMatch = MODEL_LINK_REGEX.find(block)
            val modelId = modelMatch?.groupValues?.getOrNull(1).orEmpty()
            val modelSlug = modelMatch?.groupValues?.getOrNull(2).orEmpty()
            val site = SITE_LINK_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()
            val category = CATEGORY_LINK_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()
            val published = DATE_REGEX.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()

            val displayTitle = when {
                modelSlug.isNotBlank() && site.isNotBlank() -> "$modelSlug — $site"
                modelSlug.isNotBlank() -> modelSlug
                site.isNotBlank() -> "$site #$rawId"
                else -> "LiveCam #$rawId"
            }

            out += VodItem(
                id = "lcr_$rawId",
                sourceMode = VodSourceMode.CUSTOM_MACCMS,
                title = displayTitle,
                posterUrl = thumb,
                year = published.take(10),
                area = site,
                categoryName = category,
                remarks = duration,
                description = listOf(site, category, published).filter { it.isNotBlank() }.joinToString(" • "),
                episodes = emptyList(),
                referer = "$origin/video/$rawId",
                sourceBaseUrl = baseUrl,
                modelId = modelId,
                modelSlug = modelSlug,
                siteName = site
            )
        }
        return out
    }

    private fun extractModelsFromHtml(
        html: String,
        baseUrl: String,
        followedLocal: Boolean,
        followedWeb: Boolean
    ): List<VodFollowedModel> {
        val origin = extractOrigin(baseUrl)
        val clean = html.replace("\\\"", "\"").replace("\\/", "/")
        val out = LinkedHashMap<String, VodFollowedModel>()
        val now = System.currentTimeMillis()
        MODEL_LINK_REGEX.findAll(clean).forEach { match ->
            val modelId = match.groupValues[1].trim()
            val slug = match.groupValues[2].trim()
            if (modelId.isBlank() || slug.isBlank()) return@forEach
            val key = "lcr:$modelId"
            if (out.containsKey(key)) return@forEach

            val ctxStart = (match.range.first - 500).coerceAtLeast(0)
            val ctxEnd = (match.range.last + 300).coerceAtMost(clean.length)
            val ctx = clean.substring(ctxStart, ctxEnd)
            val site = SITE_LINK_REGEX.find(ctx)?.groupValues?.getOrNull(1).orEmpty()
            val category = CATEGORY_LINK_REGEX.find(ctx)?.groupValues?.getOrNull(1).orEmpty()
            val rawAvatar = IMG_SRC_REGEX.find(ctx)?.groupValues?.getOrNull(1).orEmpty()
            val avatar = when {
                rawAvatar.startsWith("http://", true) || rawAvatar.startsWith("https://", true) -> rawAvatar
                rawAvatar.startsWith("//") -> "https:$rawAvatar"
                rawAvatar.startsWith("/") -> "$origin$rawAvatar"
                else -> ""
            }
            out[key] = VodFollowedModel(
                key = key,
                modelId = modelId,
                slug = slug,
                displayName = slug,
                site = site,
                category = category,
                sourceBaseUrl = baseUrl,
                avatarUrl = avatar,
                followedLocal = followedLocal,
                followedWeb = followedWeb,
                followedAtMs = now
            )
        }
        return out.values.toList()
    }

    private fun detectHasNextPage(html: String, currentPage: Int, itemCount: Int): Boolean {
        if (itemCount < 12) return false
        val lower = html.lowercase(Locale.US)
        return "rel=\"next\"" in lower ||
            "/${currentPage + 1}\"" in lower ||
            "page=${currentPage + 1}" in lower ||
            "next page" in lower
    }

    private fun extractCsrfToken(html: String): String {
        META_CSRF_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return it }
        INPUT_CSRF_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return it }
        return ""
    }

    private fun isLoginPageHtml(lowerHtml: String): Boolean =
        "name=\"password\"" in lowerHtml && ("/login" in lowerHtml || "sign in" in lowerHtml || "log in" in lowerHtml)

    private fun readWebViewCookies(url: String): String = runCatching {
        CookieManager.getInstance().getCookie(url).orEmpty()
    }.getOrDefault("")

    private fun getHtml(url: String, referer: String): String =
        getText(
            url = url,
            referer = referer,
            accept = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            isAjax = false
        )

    private fun getText(
        url: String,
        referer: String,
        accept: String,
        isAjax: Boolean
    ): String {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
            .header("Accept", accept)
            .header("Accept-Language", "en-US,en;q=0.9,vi;q=0.8")
            .header("Referer", referer)
        if (isAjax) builder.header("X-Requested-With", "XMLHttpRequest")
        val cookie = readWebViewCookies(url).ifBlank { readWebViewCookies(extractOrigin(url)) }
        if (cookie.isNotBlank()) builder.header("Cookie", cookie)

        client.newCall(builder.build()).execute().use { resp ->
            val code = resp.code
            val cfMitigated = resp.header("cf-mitigated").orEmpty().lowercase(Locale.US)
            val body = resp.body?.string().orEmpty()
            val lower = body.take(4096).lowercase(Locale.US)
            if (code == 403 || code == 503 || cfMitigated == "challenge" ||
                "just a moment" in lower || "challenge-platform" in lower
            ) {
                throw LiveCamRipsSessionRequiredException(url, if (code > 0) code else 403)
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP $code khi tải $url")
            }
            return body
        }
    }

    private fun postForm(
        url: String,
        referer: String,
        fields: Map<String, String>,
        csrfToken: String
    ): String {
        val formBuilder = FormBody.Builder()
        fields.forEach { (k, v) -> formBuilder.add(k, v) }
        val builder = Request.Builder()
            .url(url)
            .post(formBuilder.build())
            .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
            .header("Referer", referer)
            .header("X-Requested-With", "XMLHttpRequest")
        if (csrfToken.isNotBlank()) builder.header("X-CSRF-TOKEN", csrfToken)
        val cookie = readWebViewCookies(url).ifBlank { readWebViewCookies(extractOrigin(url)) }
        if (cookie.isNotBlank()) builder.header("Cookie", cookie)

        client.newCall(builder.build()).execute().use { resp ->
            val code = resp.code
            val cfMitigated = resp.header("cf-mitigated").orEmpty().lowercase(Locale.US)
            val body = resp.body?.string().orEmpty()
            val lower = body.take(4096).lowercase(Locale.US)
            if (code == 403 || code == 503 || cfMitigated == "challenge" ||
                "just a moment" in lower || "challenge-platform" in lower
            ) {
                throw LiveCamRipsSessionRequiredException(url, if (code > 0) code else 403)
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP $code khi gửi yêu cầu tới $url")
            }
            return body
        }
    }

    private fun resolveAbsoluteUrl(origin: String, raw: String): String = when {
        raw.startsWith("http://", true) || raw.startsWith("https://", true) -> raw
        raw.startsWith("//") -> "https:$raw"
        raw.startsWith("/") -> "$origin$raw"
        else -> "$origin/$raw"
    }

    private fun extractOrigin(rawUrl: String): String = runCatching {
        val uri = URI(rawUrl.trim())
        val portPart = if (uri.port > 0) ":${uri.port}" else ""
        "${uri.scheme}://${uri.host}$portPart"
    }.getOrDefault("https://livecamrips.to")

    private fun decodeHtmlEntities(raw: String): String = raw
        .replace("&amp;", "&")
        .replace("&#039;", "'")
        .replace("&apos;", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("\\s+".toRegex(), " ")

    companion object {
        fun isLiveCamRipsUrl(rawUrl: String): Boolean =
            rawUrl.trim().lowercase(Locale.US).let { "livecamrips." in it }

        fun encodeQuery(raw: String): String =
            runCatching { URLEncoder.encode(raw, "UTF-8") }.getOrDefault(raw)

        private val FIGURE_START_REGEX = Regex("<figure[^>]*tm-video-item[^>]*>", RegexOption.IGNORE_CASE)
        private val VIDEO_ID_REGEX = Regex("video-id\\D{0,4}(\\d{5,})", RegexOption.IGNORE_CASE)
        private val IMG_SRC_REGEX = Regex("<img[^>]*src=[\"']+([^\"'\\\\]+)", RegexOption.IGNORE_CASE)
        private val DURATION_REGEX = Regex("tm-bg-dark[^>]*>\\s*([\\d:]+)\\s*<", RegexOption.IGNORE_CASE)
        private val MODEL_LINK_REGEX = Regex("/model/(\\d+)/([a-zA-Z0-9_\\-]+)", RegexOption.IGNORE_CASE)
        private val SITE_LINK_REGEX = Regex("/website/([a-zA-Z0-9_\\-]+)", RegexOption.IGNORE_CASE)
        private val CATEGORY_LINK_REGEX = Regex("/category/([a-zA-Z0-9_\\-]+)", RegexOption.IGNORE_CASE)
        private val DATE_REGEX = Regex("(\\d{4}-\\d{2}-\\d{2}[^<\"\\\\]*)", RegexOption.IGNORE_CASE)

        private val TITLE_REGEX = Regex("<title>([^<]+)</title>", RegexOption.IGNORE_CASE)
        private val EMBED_CODE_REGEX = Regex("embed-([a-z0-9]+)\\.html", RegexOption.IGNORE_CASE)
        private val UQLOAD_POSTER_REGEX = Regex("https://[a-z0-9]+\\.uqload\\.vc/i/[^\"']+\\.jpg", RegexOption.IGNORE_CASE)
        private val TAG_LINK_REGEX = Regex("/tag/([a-z0-9\\-]+)", RegexOption.IGNORE_CASE)

        private val META_CSRF_REGEX = Regex("name=[\"']csrf-token[\"'][^>]*content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        private val INPUT_CSRF_REGEX = Regex("name=[\"']_token[\"'][^>]*value=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        private val DISCOVER_FOLLOWING_LINK_REGEX = Regex(
            "href=[\"']([^\"']*(?:/following|/followed|/subscriptions|/favorites)[^\"']*)[\"']",
            RegexOption.IGNORE_CASE
        )
    }
}
