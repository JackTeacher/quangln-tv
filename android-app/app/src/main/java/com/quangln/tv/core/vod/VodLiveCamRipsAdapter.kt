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
import java.net.URLDecoder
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

data class FollowingFeedPage(
    val items: List<VodItem>,
    val discoveredModels: List<VodFollowedModel>,
    val page: Int,
    val nextPageUrl: String?,
    val hasMore: Boolean,
    val resolvedFollowingUrl: String? = null,
    val htmlHash: Int = 0
)

data class DiscoverModelsPage(
    val models: List<VodFollowedModel>,
    val page: Int,
    val hasMore: Boolean
)

data class ModelVideosPage(
    val items: List<VodItem>,
    val page: Int,
    val nextPageUrl: String?,
    val hasMore: Boolean,
    val htmlHash: Int = 0
)

private data class HtmlFetchResult(
    val body: String,
    val finalUrl: String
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

        val html = when {
            kw.isNotEmpty() -> {
                val url = buildPagedUrl("$origin/search/${encodePathSegment(kw)}", safePage)
                getHtml(url, "$origin/")
            }
            cat.startsWith(VOD_LCR_TAG_PREFIX) -> {
                val slug = cat.removePrefix(VOD_LCR_TAG_PREFIX).trim()
                val url = buildPagedUrl("$origin/tag/$slug", safePage)
                getHtml(url, "$origin/")
            }
            cat.startsWith(VOD_LCR_WEBSITE_PREFIX) -> {
                val site = cat.removePrefix(VOD_LCR_WEBSITE_PREFIX).trim().trim('/')
                val url = buildPagedUrl("$origin/website/${encodePathSegment(site)}", safePage)
                getHtml(url, "$origin/")
            }
            cat.startsWith(VOD_LCR_MODEL_PREFIX) -> {
                val rest = cat.removePrefix(VOD_LCR_MODEL_PREFIX).trim().trim('/')
                val url = buildPagedUrl("$origin/model/$rest", safePage)
                val primaryHtml = try {
                    getHtml(url, "$origin/")
                } catch (ex: LiveCamRipsSessionRequiredException) {
                    throw ex
                } catch (_: Throwable) {
                    ""
                }
                val fallbackSlug = rest.substringAfterLast('/').trim()
                if (fallbackSlug.isNotBlank() && (primaryHtml.isBlank() || (safePage == 1 && parseList(primaryHtml, baseUrl).isEmpty()))) {
                    val searchUrl = buildPagedUrl("$origin/search/${encodePathSegment(fallbackSlug)}", safePage)
                    try {
                        getHtml(searchUrl, "$origin/")
                    } catch (ex: LiveCamRipsSessionRequiredException) {
                        throw ex
                    } catch (_: Throwable) {
                        if (primaryHtml.isNotBlank()) primaryHtml else throw IllegalStateException("Không tải được video của model $fallbackSlug")
                    }
                } else {
                    if (primaryHtml.isBlank()) throw IllegalStateException("Không tải được video của model $rest")
                    primaryHtml
                }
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
                val url = buildPagedUrl("$origin/category/$safeCat", safePage)
                getHtml(url, "$origin/")
            }
        }

        val parsedItems = parseList(html, baseUrl)
        val items = if (cat.startsWith(VOD_LCR_MODEL_PREFIX)) {
            val rest = cat.removePrefix(VOD_LCR_MODEL_PREFIX).trim().trim('/')
            val parts = rest.split('/').filter { it.isNotBlank() }
            val fallbackId = parts.firstOrNull()?.takeIf { it.all(Char::isDigit) }.orEmpty()
            val fallbackSlug = when {
                parts.size >= 2 -> parts.drop(1).joinToString("/")
                parts.size == 1 && !parts[0].all(Char::isDigit) -> parts[0]
                else -> ""
            }
            parsedItems.map {
                it.copy(
                    modelId = it.modelId.ifBlank { fallbackId },
                    modelSlug = it.modelSlug.ifBlank { fallbackSlug }
                )
            }
        } else if (cat.startsWith(VOD_LCR_WEBSITE_PREFIX)) {
            val site = cat.removePrefix(VOD_LCR_WEBSITE_PREFIX).trim().trim('/')
            parsedItems.map {
                it.copy(
                    siteName = it.siteName.ifBlank { site },
                    area = it.area.ifBlank { site }
                )
            }
        } else {
            parsedItems
        }
        val hasNext = detectHasNextPage(html, safePage, items.size)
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
        val parsedTitle = extractDetailTitle(html)
        val embedUrl = extractEmbedUrl(origin, html)
        val topic = extractVideoTopic(html)
        val posterFallback = buildCanonicalThumbUrl("https://images.livecamrips.to", rawVideoId)
            .ifBlank { UQLOAD_POSTER_REGEX.find(html)?.groupValues?.getOrNull(0).orEmpty() }
        val modelMatch = MODEL_LINK_REGEX.find(html)
        val modelId = modelMatch?.groupValues?.getOrNull(1).orEmpty().ifBlank { item.modelId }
        val modelSlug = modelMatch?.groupValues?.getOrNull(2).orEmpty().ifBlank { item.modelSlug }
        val tags = TAG_LINK_REGEX.findAll(html)
            .map { it.groupValues[1].trim().lowercase(Locale.US) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(18)
            .toList()

        val hostLbl = embedHostLabel(embedUrl)
        val direct = if (embedUrl.isNotBlank()) {
            VodEmbedStreamExtractor.resolveDirectStream(client, embedUrl, "$origin/", hostLbl)
        } else {
            null
        }
        val episodes = buildList {
            if (direct != null) {
                add(
                    VodEpisode(
                        label = direct.label,
                        url = direct.url,
                        streamType = direct.streamType,
                        headers = direct.headers,
                        skipDefaultReferer = true
                    )
                )
            }
            if (embedUrl.isNotBlank()) {
                add(
                    VodEpisode(
                        label = "$hostLbl (Web)",
                        url = embedUrl,
                        streamType = "embed",
                        headers = mapOf("Referer" to "$origin/"),
                        skipDefaultReferer = true
                    )
                )
            }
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
                .ifBlank { json.optString("html") }
                .replace("\\/", "/")
                .replace("\\\"", "\"")
            parseList(recHtml, baseUrl).filter { it.id != item.id }.take(12)
        }.getOrDefault(emptyList())

        val siteLabel = item.siteName.ifBlank { item.area }
        val cleanTitle = parsedTitle
            .ifBlank {
                if (modelSlug.isNotBlank()) "$modelSlug — $siteLabel".trimEnd(' ', '—') else item.title
            }
            .take(160)
        val baseDescription = item.description.ifBlank {
            listOf(siteLabel, item.categoryName, item.year)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
        }
        val description = listOf(topic, baseDescription)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")

        val storyboardHint = UQLOAD_POSTER_REGEX.find(html)?.groupValues?.getOrNull(0).orEmpty()
        return item.copy(
            title = cleanTitle,
            posterUrl = item.posterUrl.ifBlank { posterFallback },
            description = description,
            episodes = episodes,
            referer = detailUrl,
            modelId = modelId,
            modelSlug = modelSlug,
            siteName = siteLabel,
            tags = tags,
            detailRelatedItems = related,
            previewStoryboardUrl = storyboardHint
        )
    }

    fun fetchDiscoverModels(baseUrl: String, page: Int = 1): List<VodFollowedModel> =
        fetchDiscoverModelsPage(baseUrl, page).models

    fun fetchDiscoverModelsPage(baseUrl: String, page: Int = 1): DiscoverModelsPage {
        val origin = extractOrigin(baseUrl)
        val safePage = page.coerceAtLeast(1)
        val url = if (safePage > 1) "$origin/models/featured/$safePage" else "$origin/models"
        val html = getHtml(url, "$origin/")
        val models = extractModelsFromHtml(html, baseUrl, followedLocal = false, followedWeb = false)
        val hasMore = models.isNotEmpty() && detectHasNextPage(html, safePage, models.size)
        return DiscoverModelsPage(
            models = models,
            page = safePage,
            hasMore = hasMore
        )
    }

    fun searchModels(baseUrl: String, query: String): List<VodFollowedModel> {
        val cleanQ = query.trim()
        if (cleanQ.isBlank()) return emptyList()
        val origin = extractOrigin(baseUrl)
        val out = LinkedHashMap<String, VodFollowedModel>()

        fun addAll(list: List<VodFollowedModel>) {
            list.forEach { m ->
                val existing = out[m.key]
                out[m.key] = if (existing == null) m else mergeModel(existing, m)
            }
        }

        // Public route verified: GET /search/<query> redirects to /model/<id>/<slug>
        // for an exact model match or renders the model search results grid.
        val url = "$origin/search/${encodePathSegment(cleanQ)}"
        val html = getHtml(url, "$origin/")
        if (!isLoginPageHtml(html.lowercase(Locale.US))) {
            addAll(extractModelsFromHtml(html, baseUrl, followedLocal = false, followedWeb = false))
            parseList(html, baseUrl).forEach { item ->
                item.toFollowedModel(followedLocal = false, followedWeb = false)?.let { m ->
                    val existing = out[m.key]
                    out[m.key] = if (existing == null) m else mergeModel(existing, m)
                }
            }
        }

        val sepRegex = Regex("[\\s_-]+")
        fun normalizeForMatch(raw: String): String = sepRegex.replace(raw.lowercase(Locale.US), " ").trim()
        val spacedNeedle = normalizeForMatch(cleanQ)
        val compactNeedle = spacedNeedle.replace(" ", "")
        val tokens = spacedNeedle.split(' ').filter { it.isNotBlank() }
        fun rankOf(m: VodFollowedModel): Int {
            val name = normalizeForMatch(m.displayName)
            val slug = normalizeForMatch(m.slug)
            val nameCompact = name.replace(" ", "")
            val slugCompact = slug.replace(" ", "")
            return when {
                compactNeedle.isEmpty() -> 3
                name == spacedNeedle || slug == spacedNeedle ||
                    nameCompact == compactNeedle || slugCompact == compactNeedle -> 0
                name.startsWith(spacedNeedle) || slug.startsWith(spacedNeedle) ||
                    nameCompact.startsWith(compactNeedle) || slugCompact.startsWith(compactNeedle) -> 1
                spacedNeedle in name || spacedNeedle in slug ||
                    compactNeedle in nameCompact || compactNeedle in slugCompact -> 2
                tokens.isNotEmpty() && tokens.all { it in name || it in slug || it in nameCompact || it in slugCompact } -> 2
                else -> 3
            }
        }
        return out.values
            .map { it to rankOf(it) }
            .filter { (_, rank) -> rank < 3 }
            .sortedWith(compareBy<Pair<VodFollowedModel, Int>> { it.second }.thenBy { it.first.displayName.lowercase(Locale.US) })
            .map { it.first }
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
        }.take(15)
        if (targetModels.isEmpty()) return@coroutineScope emptyList()

        var sessionChallenge: LiveCamRipsSessionRequiredException? = null
        val collected = mutableListOf<VodItem>()
        for (batch in targetModels.chunked(5)) {
            val batchResults = batch.map { model ->
                async {
                    withTimeoutOrNull(8_000L) {
                        runCatching {
                            val path = if (model.modelId.isNotBlank() && model.slug.isNotBlank()) {
                                "${model.modelId}/${model.slug}"
                            } else {
                                model.modelId.ifBlank { model.slug }
                            }
                            val url = "$origin/model/$path"
                            val html = getHtml(url, "$origin/")
                            parseList(html, baseUrl).take(if (targetModels.size == 1) 24 else 4)
                                .map { it.copy(modelId = it.modelId.ifBlank { model.modelId }, modelSlug = it.modelSlug.ifBlank { model.slug }) }
                        }.onFailure { err ->
                            if (err is LiveCamRipsSessionRequiredException && sessionChallenge == null) {
                                sessionChallenge = err
                            }
                        }.getOrDefault(emptyList())
                    }.orEmpty()
                }
            }.awaitAll().flatten()
            collected.addAll(batchResults)
        }

        if (collected.isEmpty() && sessionChallenge != null) {
            throw sessionChallenge!!
        }
        collected.distinctBy { it.id }.sortedByDescending { it.year }
    }

    fun fetchModelVideosPage(
        baseUrl: String,
        model: VodFollowedModel,
        page: Int = 1,
        nextPageUrl: String? = null,
        previousHtmlHash: Int? = null
    ): ModelVideosPage {
        val origin = extractOrigin(baseUrl)
        val safePage = page.coerceAtLeast(1)
        val path = if (model.modelId.isNotBlank() && model.slug.isNotBlank()) {
            "${model.modelId}/${model.slug}"
        } else {
            model.modelId.ifBlank { model.slug }
        }
        val baseModelUrl = "$origin/model/$path"
        val primaryUrl = if (safePage > 1 && !nextPageUrl.isNullOrBlank()) {
            nextPageUrl.trim()
        } else {
            buildPagedUrl(baseModelUrl, safePage)
        }
        val candidates = LinkedHashSet<String>()
        candidates += primaryUrl
        if (safePage > 1) candidates += alternatePagedUrls(baseModelUrl, safePage)

        var html = ""
        var curHash = 0
        var items: List<VodItem> = emptyList()
        var lastFailure: Throwable? = null
        for (candUrl in candidates) {
            val res = try {
                getHtmlWithUrl(candUrl, "$origin/")
            } catch (ex: LiveCamRipsSessionRequiredException) {
                throw ex
            } catch (ex: Throwable) {
                if (lastFailure == null) lastFailure = ex
                continue
            }
            if (isLoginPageHtml(res.body.lowercase(Locale.US))) {
                throw LiveCamRipsSessionRequiredException(baseModelUrl, 401)
            }
            val finalPath = runCatching { URI(res.finalUrl).path.orEmpty().trimEnd('/').lowercase(Locale.US) }
                .getOrDefault("")
            if (safePage > 1 && !finalPath.startsWith("/model/")) continue
            val candHash = res.body.hashCode()
            if (previousHtmlHash != null && candHash == previousHtmlHash) continue
            val candItems = parseList(res.body, baseUrl).map {
                it.copy(
                    modelId = it.modelId.ifBlank { model.modelId },
                    modelSlug = it.modelSlug.ifBlank { model.slug }
                )
            }
            if (candItems.isEmpty() && safePage > 1 && html.isNotBlank()) continue
            html = res.body
            curHash = candHash
            items = candItems
            if (candItems.isNotEmpty() || safePage <= 1) break
        }
        if (html.isBlank()) {
            if (lastFailure != null && safePage <= 1) throw lastFailure!!
            return ModelVideosPage(items = emptyList(), page = safePage, nextPageUrl = null, hasMore = false, htmlHash = previousHtmlHash ?: 0)
        }
        val discoveredNext = if (items.isEmpty()) null else findNextPageUrl(origin, baseModelUrl, html, safePage, items.size)
        return ModelVideosPage(
            items = items,
            page = safePage,
            nextPageUrl = discoveredNext,
            hasMore = discoveredNext != null && items.isNotEmpty(),
            htmlHash = curHash
        )
    }

    fun syncWebFollowedModels(
        baseUrl: String,
        customFollowingUrl: String? = null,
        capturedHtml: String? = null,
        capturedPageUrl: String? = null
    ): WebFollowSyncResult {
        val origin = extractOrigin(baseUrl)
        val normalizedCustomUrl = customFollowingUrl
            ?.trim()
            ?.takeIf { it.isNotBlank() && isFollowingPageUrl(it) }
            ?.let { buildPagedUrl(it, 1) }

        val capturedHttpUrl = capturedPageUrl?.trim()?.takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }
        val capturedIsFollowing = capturedHttpUrl != null && isFollowingPageUrl(capturedHttpUrl)

        // 0. If user pressed Sync while viewing a valid Following page in WebView, parse live DOM HTML first!
        if (!capturedHtml.isNullOrBlank()) {
            val lowerCaptured = capturedHtml.lowercase(Locale.US)
            val canUseDomCapture = when {
                capturedHttpUrl != null -> capturedIsFollowing
                else -> normalizedCustomUrl != null
            }
            val domModels = if (canUseDomCapture && !isLoginPageHtml(lowerCaptured)) {
                val targetUrl = when {
                    capturedIsFollowing -> buildPagedUrl(capturedHttpUrl!!, 1)
                    normalizedCustomUrl != null -> normalizedCustomUrl
                    else -> "$origin/followed"
                }
                crawlModelsAcrossPages(
                    origin = origin,
                    startUrl = targetUrl,
                    firstHtml = capturedHtml,
                    baseUrl = baseUrl,
                    maxPages = 5
                )
            } else {
                emptyList()
            }
            if (domModels.isNotEmpty()) {
                val targetUrl = when {
                    capturedIsFollowing -> buildPagedUrl(capturedHttpUrl!!, 1)
                    normalizedCustomUrl != null -> normalizedCustomUrl
                    else -> "$origin/followed"
                }
                return WebFollowSyncResult(
                    loggedIn = true,
                    models = domModels,
                    discoveredFollowingUrl = targetUrl,
                    message = "Đã đồng bộ ${domModels.size} model trực tiếp từ WebView."
                )
            }
        }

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
        val navFollowingUrls = DISCOVER_FOLLOWING_LINK_REGEX.findAll(homeHtml)
            .map { resolveAbsoluteUrl(origin, decodeHtmlEntities(it.groupValues[1])) }
            .filter { isFollowingPageUrl(it) }
            .distinct()
            .toList()
        val navFollowingUrl = navFollowingUrls.firstOrNull { "/followed" in it.lowercase(Locale.US) }
            ?: navFollowingUrls.firstOrNull()
        val looksLoggedIn =
            ("/logout" in lowerHome) ||
                ("logout" in lowerHome) ||
                ("sign out" in lowerHome) ||
                (
                    ("/account" in lowerHome || "/profile" in lowerHome) &&
                        !Regex("href=[\"'][^\"']*/login[\"']").containsMatchIn(lowerHome)
                )

        val candidateUrls = buildList {
            if (normalizedCustomUrl != null) add(normalizedCustomUrl)
            add("$origin/followed")
            addAll(navFollowingUrls.filter { "/followed" in it.lowercase(Locale.US) })
            addAll(navFollowingUrls)
            add("$origin/following")
            add("$origin/subscriptions")
            add("$origin/favorites")
        }.distinct()

        var firstValidEmptyUrl: String? = null
        for (candUrl in candidateUrls) {
            val pageRes = try {
                getHtmlWithUrl(candUrl, "$origin/")
            } catch (ex: LiveCamRipsSessionRequiredException) {
                return WebFollowSyncResult(
                    loggedIn = looksLoggedIn,
                    discoveredFollowingUrl = navFollowingUrl ?: "$origin/followed",
                    sessionRequiredUrl = ex.targetUrl,
                    message = "Cần xác nhận phiên trong WebView (HTTP ${ex.httpCode})."
                )
            } catch (_: Throwable) {
                continue
            }
            if (!isFollowingPageUrl(pageRes.finalUrl)) continue
            val lowerPage = pageRes.body.lowercase(Locale.US)
            if (isLoginPageHtml(lowerPage)) continue
            val resolvedStartUrl = buildPagedUrl(pageRes.finalUrl, 1)
            val models = crawlModelsAcrossPages(
                origin = origin,
                startUrl = resolvedStartUrl,
                firstHtml = pageRes.body,
                baseUrl = baseUrl,
                maxPages = 5
            )
            if (models.isNotEmpty()) {
                return WebFollowSyncResult(
                    loggedIn = true,
                    models = models,
                    discoveredFollowingUrl = resolvedStartUrl,
                    message = "Đã đồng bộ ${models.size} model từ tài khoản Web."
                )
            }
            if (firstValidEmptyUrl == null && (candUrl == normalizedCustomUrl || resolvedStartUrl.endsWith("/followed", true))) {
                firstValidEmptyUrl = resolvedStartUrl
            }
        }

        if (firstValidEmptyUrl != null) {
            return WebFollowSyncResult(
                loggedIn = true,
                models = emptyList(),
                discoveredFollowingUrl = firstValidEmptyUrl,
                message = "Đã mở được $firstValidEmptyUrl nhưng chưa thấy thẻ video model đang theo dõi. Hãy mở đúng trang Đã theo dõi trong WebView rồi bấm Đồng bộ."
            )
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
        if (cleanId.isBlank()) return false
        return runCatching {
            val modelUrl = if (cleanSlug.isNotBlank()) {
                "$origin/model/$cleanId/$cleanSlug"
            } else {
                "$origin/model/$cleanId"
            }
            val html = getHtml(modelUrl, "$origin/")
            val csrf = extractCsrfToken(html)
            if (csrf.isBlank()) return@runCatching false
            // Website JS: POST /interactions with type=follow, action=true|false, modelid=<id>
            // and X-CSRF-TOKEN header (form-urlencoded).
            postForm(
                url = "$origin/interactions",
                referer = modelUrl,
                fields = mapOf(
                    "type" to "follow",
                    "action" to follow.toString(),
                    "modelid" to cleanId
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
            val nextStart = matches.getOrNull(idx + 1)?.range?.first ?: clean.length
            val block = sliceFigureCardBlock(clean, start, nextStart)

            val rawVideoId = VIDEO_ID_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()
            if (rawVideoId.isBlank() || !seenIds.add(rawVideoId)) return@forEachIndexed

            val rawThumb = extractImageUrl(block, origin)
            val canonicalThumb = buildCanonicalThumbUrl(block, rawVideoId)
            val thumb = canonicalThumb.ifBlank { rawThumb }
            val duration = DURATION_REGEX.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val modelMatch = MODEL_LINK_REGEX.find(block)
            val modelId = modelMatch?.groupValues?.getOrNull(1).orEmpty()
            val modelSlug = decodeHtmlEntities(modelMatch?.groupValues?.getOrNull(2).orEmpty()).trim()
            val site = decodeHtmlEntities(SITE_LINK_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()).trim()
            val category = decodeHtmlEntities(CATEGORY_LINK_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()).trim()
            val published = DATE_REGEX.find(block)?.groupValues?.getOrNull(1)?.trim()?.take(16).orEmpty()

            val displayTitle = when {
                modelSlug.isNotBlank() && site.isNotBlank() -> "$modelSlug — $site"
                modelSlug.isNotBlank() -> modelSlug
                site.isNotBlank() -> "$site #$rawVideoId"
                else -> "LiveCam #$rawVideoId"
            }

            out += VodItem(
                id = "lcr_$rawVideoId",
                sourceMode = VodSourceMode.CUSTOM_MACCMS,
                title = displayTitle,
                posterUrl = thumb,
                year = published.take(10),
                area = site,
                categoryName = category,
                remarks = duration,
                description = listOf(site, category, published).filter { it.isNotBlank() }.joinToString(" • "),
                episodes = emptyList(),
                referer = "$origin/video/$rawVideoId",
                sourceBaseUrl = baseUrl,
                modelId = modelId,
                modelSlug = modelSlug,
                siteName = site
            )
        }
        return out
    }

    fun fetchWebFollowingFeedPage(
        baseUrl: String,
        followingUrl: String,
        page: Int = 1,
        nextPageUrl: String? = null,
        previousHtmlHash: Int? = null
    ): FollowingFeedPage {
        val origin = extractOrigin(baseUrl)
        val safePage = page.coerceAtLeast(1)
        val baseSectionUrl = buildPagedUrl(followingUrl.trim(), 1)
        val primaryUrl = if (safePage > 1 && !nextPageUrl.isNullOrBlank()) {
            nextPageUrl.trim()
        } else {
            buildPagedUrl(baseSectionUrl, safePage)
        }
        val candidates = LinkedHashSet<String>()
        candidates += primaryUrl
        if (safePage > 1) candidates += alternatePagedUrls(baseSectionUrl, safePage)

        var html = ""
        var curHash = 0
        var items: List<VodItem> = emptyList()
        var lastFailure: Throwable? = null
        for (candUrl in candidates) {
            val candRes = try {
                getHtmlWithUrl(candUrl, "$origin/")
            } catch (ex: LiveCamRipsSessionRequiredException) {
                throw ex
            } catch (ex: Throwable) {
                if (lastFailure == null) lastFailure = ex
                continue
            }
            if (isLoginPageHtml(candRes.body.lowercase(Locale.US))) {
                throw LiveCamRipsSessionRequiredException(followingUrl.trim(), 401)
            }
            if (!isFollowingPageUrl(candRes.finalUrl)) continue
            val candHash = candRes.body.hashCode()
            val repeated = previousHtmlHash != null && candHash == previousHtmlHash
            if (repeated) continue
            val candItems = parseList(candRes.body, baseUrl)
            if (candItems.isEmpty() && safePage > 1 && html.isNotBlank()) continue
            html = candRes.body
            curHash = candHash
            items = candItems
            if (candItems.isNotEmpty() || safePage <= 1) break
        }
        if (html.isBlank()) {
            if (lastFailure != null && safePage <= 1) throw lastFailure!!
            if (safePage > 1) {
                return FollowingFeedPage(
                    items = emptyList(),
                    discoveredModels = emptyList(),
                    page = safePage,
                    nextPageUrl = null,
                    hasMore = false,
                    resolvedFollowingUrl = baseSectionUrl,
                    htmlHash = previousHtmlHash ?: 0
                )
            }
            val fallbackRes = getHtmlWithUrl(primaryUrl, "$origin/")
            if (isLoginPageHtml(fallbackRes.body.lowercase(Locale.US))) {
                throw LiveCamRipsSessionRequiredException(followingUrl.trim(), 401)
            }
            if (!isFollowingPageUrl(fallbackRes.finalUrl)) {
                return FollowingFeedPage(
                    items = emptyList(),
                    discoveredModels = emptyList(),
                    page = safePage,
                    nextPageUrl = null,
                    hasMore = false,
                    resolvedFollowingUrl = baseSectionUrl,
                    htmlHash = 0
                )
            }
            html = fallbackRes.body
            curHash = html.hashCode()
            items = parseList(html, baseUrl)
        }
        val models = extractModelsFromHtml(html, baseUrl, followedLocal = false, followedWeb = true, figureCardsOnly = true)
        val discoveredNext = findNextPageUrl(origin, baseSectionUrl, html, safePage, items.size)
        return FollowingFeedPage(
            items = items,
            discoveredModels = models,
            page = safePage,
            nextPageUrl = discoveredNext,
            hasMore = discoveredNext != null,
            resolvedFollowingUrl = baseSectionUrl,
            htmlHash = curHash
        )
    }

    fun scanFollowingModelsBatch(
        baseUrl: String,
        followingUrl: String,
        startPage: Int,
        batchSize: Int = 5
    ): Pair<List<VodFollowedModel>, Int> {
        val origin = extractOrigin(baseUrl)
        val baseSectionUrl = buildPagedUrl(followingUrl.trim(), 1)
        val cleanStart = startPage.coerceAtLeast(1)
        val safeBatch = batchSize.coerceIn(1, 10)
        val collected = LinkedHashMap<String, VodFollowedModel>()
        var lastScanned = cleanStart - 1
        var nextUrl: String? = null
        var lastHash = 0

        for (offset in 0 until safeBatch) {
            val pageNum = cleanStart + offset
            val targetUrl = if (offset > 0 && !nextUrl.isNullOrBlank()) {
                nextUrl!!
            } else {
                buildPagedUrl(baseSectionUrl, pageNum)
            }
            val candidates = LinkedHashSet<String>()
            candidates += targetUrl
            if (pageNum > 1) candidates += alternatePagedUrls(baseSectionUrl, pageNum)
            var html = ""
            var curHash = 0
            var models: List<VodFollowedModel> = emptyList()
            var itemsCount = 0
            for (candUrl in candidates) {
                val candRes = runCatching { getHtmlWithUrl(candUrl, "$origin/") }.getOrNull() ?: continue
                if (candRes.body.isBlank()) continue
                if (isLoginPageHtml(candRes.body.lowercase(Locale.US))) {
                    throw LiveCamRipsSessionRequiredException(followingUrl.trim(), 401)
                }
                if (!isFollowingPageUrl(candRes.finalUrl)) continue
                val candHash = candRes.body.hashCode()
                if (pageNum > 1 && candHash == lastHash) continue
                val candModels = extractModelsFromHtml(
                    candRes.body,
                    baseUrl,
                    followedLocal = false,
                    followedWeb = true,
                    figureCardsOnly = true
                )
                val candItemCount = parseList(candRes.body, baseUrl).size
                html = candRes.body
                curHash = candHash
                models = candModels
                itemsCount = candItemCount
                if (candModels.isNotEmpty() || candItemCount > 0 || pageNum <= 1) break
            }
            if (html.isBlank()) break
            lastHash = curHash
            models.forEach { m ->
                val existing = collected[m.key]
                if (existing == null) collected[m.key] = m
                else if (existing.avatarUrl.isBlank() && m.avatarUrl.isNotBlank()) {
                    collected[m.key] = existing.copy(avatarUrl = m.avatarUrl)
                }
            }
            lastScanned = pageNum
            nextUrl = findNextPageUrl(origin, baseSectionUrl, html, pageNum, itemsCount)
            if (nextUrl == null) break
        }
        return collected.values.toList() to lastScanned.coerceAtLeast(cleanStart - 1)
    }

    private fun buildPagedUrl(baseUrl: String, page: Int): String {
        val cleanRaw = baseUrl.substringBefore('#').trim()
        val origin = extractOrigin(cleanRaw)
        val (rawPath, rawQuery) = splitUrlPathQuery(cleanRaw)
        val strippedPath = stripPagingFromPath(rawPath.ifBlank { "/" })
        val strippedQuery = rawQuery
            .split('&')
            .filter { it.isNotBlank() && !it.matches(Regex("page=\\d+", RegexOption.IGNORE_CASE)) }
            .joinToString("&")
        val base = if (strippedQuery.isBlank()) "$origin$strippedPath" else "$origin$strippedPath?$strippedQuery"
        if (page <= 1) return base
        val pathLower = strippedPath.trimEnd('/').lowercase(Locale.US).ifBlank { "/" }
        val pathPaged = strippedQuery.isBlank() && (
            pathLower.startsWith("/category/") ||
                pathLower.startsWith("/model/") ||
                pathLower.startsWith("/tag/") ||
                pathLower.startsWith("/website/") ||
                pathLower.startsWith("/models") ||
                pathLower == "/followed" || pathLower.startsWith("/followed/") ||
                pathLower == "/liked" || pathLower.startsWith("/liked/") ||
                pathLower == "/favorites" || pathLower.startsWith("/favorites/") ||
                pathLower == "/following" || pathLower.startsWith("/following/")
            )
        return if (pathPaged) {
            val pathOnly = if (pathLower == "/models") "/models/featured" else strippedPath
            "$origin${pathOnly.trimEnd('/')}/$page"
        } else {
            val sep = if ('?' in base) '&' else '?'
            "${base}${sep}page=$page"
        }
    }

    private fun alternatePagedUrls(baseUrl: String, page: Int): List<String> {
        if (page <= 1) return emptyList()
        val clean = buildPagedUrl(baseUrl, 1)
        val origin = extractOrigin(clean)
        val (rawPath, rawQuery) = splitUrlPathQuery(clean)
        val strippedPath = stripPagingFromPath(rawPath.ifBlank { "/" })
        val querySuffix = if (rawQuery.isBlank()) "" else "?$rawQuery"
        val pathStyle = "$origin${strippedPath.trimEnd('/')}/$page$querySuffix"
        val sep = if ('?' in clean) '&' else '?'
        val queryStyle = "${clean}${sep}page=$page"
        return listOf(pathStyle, queryStyle).distinct()
    }

    private fun splitUrlPathQuery(url: String): Pair<String, String> {
        val clean = url.substringBefore('#').trim()
        val schemeIdx = clean.indexOf("://")
        val pathStart = if (schemeIdx >= 0) clean.indexOf('/', schemeIdx + 3) else 0
        val pathAndQuery = if (pathStart > 0) clean.substring(pathStart) else clean
        val qIdx = pathAndQuery.indexOf('?')
        return if (qIdx >= 0) {
            val q = pathAndQuery.substring(qIdx + 1)
            val path = pathAndQuery.substring(0, qIdx)
            (if (path.isBlank()) "/" else path) to q
        } else {
            (if (pathAndQuery.isBlank()) "/" else pathAndQuery) to ""
        }
    }

    private fun stripPagingFromPath(rawPath: String): String {
        var p = rawPath.trim().trimEnd('/')
        if (p.isBlank()) return "/"
        val segments = p.trimStart('/').split('/').filter { it.isNotBlank() }
        if (segments.firstOrNull()?.equals("model", ignoreCase = true) == true) {
            val secondLast = segments.getOrNull(segments.size - 2)?.lowercase(Locale.US)
            if (segments.size <= 3 && secondLast != "page") {
                return p
            }
        }
        p = p.replace(Regex("/(?:page/)?\\d+$", RegexOption.IGNORE_CASE), "").trimEnd('/')
        return p.ifBlank { "/" }
    }

    private fun findNextPageUrl(
        origin: String,
        baseSectionUrl: String,
        html: String,
        currentPage: Int,
        itemCount: Int
    ): String? {
        REL_NEXT_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { raw ->
            val abs = normalizePageUrl(resolveAbsoluteUrl(origin, decodeHtmlEntities(raw)))
            if (abs.startsWith(origin, true)) return abs
        }
        HREF_BEFORE_REL_NEXT_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { raw ->
            val abs = normalizePageUrl(resolveAbsoluteUrl(origin, decodeHtmlEntities(raw)))
            if (abs.startsWith(origin, true)) return abs
        }
        val lowerHtml = html.lowercase(Locale.US)
        if ("tm-btn-next" in lowerHtml && !hasEnabledPagingNext(lowerHtml)) return null
        val nextPageNum = currentPage + 1
        val sectionPath = runCatching { URI(baseSectionUrl).path.orEmpty().trimEnd('/').lowercase(Locale.US) }
            .getOrDefault("")
        val exactNextQuery = Regex("(?:^|&)page=$nextPageNum(?:$|&)")
        val exactNextPath = Regex("^/(?:page/)?$nextPageNum$")
        HREF_REGEX.findAll(html).forEach { hm ->
            val raw = decodeHtmlEntities(hm.groupValues[1])
            if (raw.isBlank() || raw.startsWith("#") || raw.startsWith("javascript:", true)) return@forEach
            val abs = normalizePageUrl(resolveAbsoluteUrl(origin, raw))
            if (!abs.startsWith(origin, true)) return@forEach
            val parsed = runCatching { URI(abs) }.getOrNull() ?: return@forEach
            val pathLower = parsed.path.orEmpty().trimEnd('/').lowercase(Locale.US)
            val queryLower = parsed.query.orEmpty().lowercase(Locale.US)
            val sameSection = sectionPath.isBlank() || pathLower == sectionPath || pathLower.startsWith("$sectionPath/")
            if (!sameSection) return@forEach
            if (exactNextQuery.containsMatchIn(queryLower) ||
                (sectionPath.isNotBlank() && exactNextPath.matches(pathLower.removePrefix(sectionPath)))
            ) {
                return abs
            }
        }
        return if (itemCount >= 12) buildPagedUrl(baseSectionUrl, nextPageNum) else null
    }

    private fun crawlModelsAcrossPages(
        origin: String,
        startUrl: String,
        firstHtml: String,
        baseUrl: String,
        maxPages: Int = 15
    ): List<VodFollowedModel> {
        val merged = LinkedHashMap<String, VodFollowedModel>()
        val visited = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()

        fun addModels(list: List<VodFollowedModel>) {
            list.forEach { m ->
                val existing = merged[m.key]
                if (existing == null) {
                    merged[m.key] = m
                } else if (existing.avatarUrl.isBlank() && m.avatarUrl.isNotBlank()) {
                    merged[m.key] = existing.copy(
                        avatarUrl = m.avatarUrl,
                        site = existing.site.ifBlank { m.site },
                        category = existing.category.ifBlank { m.category }
                    )
                }
            }
        }

        val normalizedStart = normalizePageUrl(startUrl)
        visited.add(normalizedStart)
        addModels(extractModelsFromHtml(firstHtml, baseUrl, followedLocal = false, followedWeb = true, figureCardsOnly = true))

        // Enqueue secondary tabs that specifically list followed models (e.g. /following/models, ?tab=models)
        val startPathPrefix = runCatching {
            URI(startUrl).path.orEmpty().trimEnd('/').substringBefore('?')
        }.getOrDefault("")
        SUB_MODELS_TAB_REGEX.findAll(firstHtml).forEach { m ->
            val rawHref = decodeHtmlEntities(m.groupValues[1])
            val abs = normalizePageUrl(resolveAbsoluteUrl(origin, rawHref))
            val l = abs.lowercase(Locale.US)
            if (abs !in visited && ("follow" in l || "subscrib" in l || "favorit" in l || "my-models" in l || "tab=model" in l || "type=model" in l)) {
                queue.addLast(abs)
            }
        }

        fun enqueuePaginationLinks(html: String, currentUrl: String) {
            val basePrefix = startPathPrefix.ifBlank {
                runCatching { URI(currentUrl).path.orEmpty().trimEnd('/') }.getOrDefault("")
            }.lowercase(Locale.US)
            REL_NEXT_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { raw ->
                val abs = normalizePageUrl(resolveAbsoluteUrl(origin, decodeHtmlEntities(raw)))
                if (abs !in visited && !queue.contains(abs) && abs.startsWith(origin, true)) {
                    queue.addLast(abs)
                }
            }
            HREF_BEFORE_REL_NEXT_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { raw ->
                val abs = normalizePageUrl(resolveAbsoluteUrl(origin, decodeHtmlEntities(raw)))
                if (abs !in visited && !queue.contains(abs) && abs.startsWith(origin, true)) {
                    queue.addLast(abs)
                }
            }
            HREF_REGEX.findAll(html).forEach { hm ->
                val raw = decodeHtmlEntities(hm.groupValues[1])
                if (raw.isBlank() || raw.startsWith("#") || raw.startsWith("javascript:", true)) return@forEach
                val abs = normalizePageUrl(resolveAbsoluteUrl(origin, raw))
                if (abs in visited || queue.contains(abs) || !abs.startsWith(origin, true)) return@forEach
                val parsed = runCatching { URI(abs) }.getOrNull() ?: return@forEach
                val pathLower = parsed.path.orEmpty().trimEnd('/').lowercase(Locale.US)
                val queryLower = parsed.query.orEmpty().lowercase(Locale.US)
                val sameSection = basePrefix.isBlank() || pathLower == basePrefix || pathLower.startsWith("$basePrefix/")
                if (!sameSection) return@forEach
                val isPageQuery = PAGE_QUERY_REGEX.containsMatchIn(queryLower)
                val isPagePath = basePrefix.isNotBlank() && pathLower.removePrefix(basePrefix).matches(PAGE_PATH_SUFFIX_REGEX)
                if (isPageQuery || isPagePath) {
                    queue.addLast(abs)
                }
            }
        }

        enqueuePaginationLinks(firstHtml, startUrl)
        var lastHash = firstHtml.hashCode()
        while (queue.isNotEmpty() && visited.size < maxPages) {
            val nextUrl = queue.removeFirst()
            if (!visited.add(nextUrl)) continue
            val nextRes = runCatching { getHtmlWithUrl(nextUrl, startUrl) }.getOrNull() ?: continue
            if (nextRes.body.isBlank() || !isFollowingPageUrl(nextRes.finalUrl)) continue
            val nextHash = nextRes.body.hashCode()
            if (nextHash == lastHash) continue
            lastHash = nextHash
            if (isLoginPageHtml(nextRes.body.lowercase(Locale.US))) continue
            addModels(extractModelsFromHtml(nextRes.body, baseUrl, followedLocal = false, followedWeb = true, figureCardsOnly = true))
            enqueuePaginationLinks(nextRes.body, nextUrl)
        }
        return merged.values.toList()
    }

    private fun normalizePageUrl(rawUrl: String): String =
        rawUrl.substringBefore('#').trimEnd('/')

    private fun sliceFigureCardBlock(clean: String, start: Int, nextFigureStart: Int): String {
        val rawEnd = nextFigureStart.coerceAtMost(start + 1800)
        val raw = clean.substring(start, rawEnd)
        val figClose = raw.indexOf("</figure>", ignoreCase = true)
        if (figClose < 0) return raw
        val afterClose = raw.substring(figClose + 9)
        val footerCut = listOf("<footer", "tm-paging", "pagination", "<section", "<aside")
            .map { marker -> afterClose.indexOf(marker, ignoreCase = true) }
            .filter { it >= 0 }
            .minOrNull()
        return if (footerCut != null) {
            raw.substring(0, figClose + 9 + footerCut)
        } else {
            raw
        }
    }

    private fun extractModelsFromHtml(
        html: String,
        baseUrl: String,
        followedLocal: Boolean,
        followedWeb: Boolean,
        figureCardsOnly: Boolean = false
    ): List<VodFollowedModel> {
        val origin = extractOrigin(baseUrl)
        val clean = html.replace("\\\"", "\"").replace("\\/", "/")
        val out = LinkedHashMap<String, VodFollowedModel>()
        val now = System.currentTimeMillis()

        fun decodeSlug(raw: String): String {
            val entityDecoded = decodeHtmlEntities(raw).trim().trimEnd('/', '.', ',')
            return runCatching { URLDecoder.decode(entityDecoded, "UTF-8") }.getOrDefault(entityDecoded)
                .trim()
                .trimEnd('/', '.', ',')
        }

        fun addModel(
            key: String,
            modelId: String,
            rawSlug: String,
            slug: String,
            site: String,
            category: String,
            avatar: String
        ) {
            val incoming = VodFollowedModel(
                key = key,
                modelId = modelId,
                slug = rawSlug,
                displayName = slug.ifBlank { rawSlug },
                site = site,
                category = category,
                sourceBaseUrl = baseUrl,
                avatarUrl = avatar,
                followedLocal = followedLocal,
                followedWeb = followedWeb,
                followedAtMs = now
            )
            val existing = out[key]
            out[key] = if (existing == null) incoming else mergeModel(existing, incoming)
        }

        val figureMatches = FIGURE_START_REGEX.findAll(clean).toList()
        val figureRanges = ArrayList<IntRange>(figureMatches.size)
        figureMatches.forEachIndexed { idx, figMatch ->
            val start = figMatch.range.first
            val nextStart = figureMatches.getOrNull(idx + 1)?.range?.first ?: clean.length
            figureRanges += start until nextStart
            val block = sliceFigureCardBlock(clean, start, nextStart)
            val modelMatch = MODEL_LINK_REGEX.find(block) ?: return@forEachIndexed
            val modelId = modelMatch.groupValues[1].trim()
            val rawSlug = modelMatch.groupValues[2].trim().trimEnd('/', '.', ',')
            val slug = decodeSlug(rawSlug)
            if (modelId.isBlank() || slug.isBlank()) return@forEachIndexed
            val closeIdx = block.indexOf("</figure>", ignoreCase = true)
            val figurePart = if (closeIdx >= 0) block.substring(0, closeIdx) else block
            val figureId = VIDEO_ID_REGEX.find(figurePart)?.groupValues?.getOrNull(1).orEmpty()
            val canonicalAvatar = buildCanonicalThumbUrl(figurePart, figureId)
            val avatar = canonicalAvatar.ifBlank { extractImageUrl(figurePart, origin) }
            val site = decodeHtmlEntities(SITE_LINK_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()).trim()
            val category = decodeHtmlEntities(CATEGORY_LINK_REGEX.find(block)?.groupValues?.getOrNull(1).orEmpty()).trim()
            addModel(
                key = "lcr:$modelId",
                modelId = modelId,
                rawSlug = rawSlug,
                slug = slug,
                site = site,
                category = category,
                avatar = avatar
            )
        }

        if (figureCardsOnly) {
            return out.values.toList()
        }

        // Model links outside video/model cards (e.g. profile heading, avatar lists).
        MODEL_LINK_REGEX.findAll(clean).forEach { match ->
            val at = match.range.first
            if (figureRanges.any { at in it }) return@forEach
            val modelId = match.groupValues[1].trim()
            val rawSlug = match.groupValues[2].trim().trimEnd('/', '.', ',')
            val slug = decodeSlug(rawSlug)
            if (modelId.isBlank() || slug.isBlank()) return@forEach
            val key = "lcr:$modelId"
            if (out.containsKey(key)) return@forEach
            val anchorSnippet = enclosingAnchorSnippet(clean, at)
            val avatar = extractImageUrl(anchorSnippet, origin)
            val ctxStart = (at - 120).coerceAtLeast(0)
            val ctxEnd = (match.range.last + 180).coerceAtMost(clean.length)
            val ctx = clean.substring(ctxStart, ctxEnd)
            val site = decodeHtmlEntities(SITE_LINK_REGEX.find(ctx)?.groupValues?.getOrNull(1).orEmpty()).trim()
            val category = decodeHtmlEntities(CATEGORY_LINK_REGEX.find(ctx)?.groupValues?.getOrNull(1).orEmpty()).trim()
            addModel(
                key = key,
                modelId = modelId,
                rawSlug = rawSlug,
                slug = slug,
                site = site,
                category = category,
                avatar = avatar
            )
        }

        // Fallback for links like /model/<slug> without numeric ID.
        val reservedSlugs = setOf("following", "followed", "all", "search", "page", "category", "popular", "new", "top")
        MODEL_SLUG_ONLY_REGEX.findAll(clean).forEach { match ->
            val rawSlug = match.groupValues[1].trim().trimEnd('/', '.', ',')
            val lowerSlug = rawSlug.lowercase(Locale.US)
            if (rawSlug.isBlank() || lowerSlug in reservedSlugs || rawSlug.all(Char::isDigit)) return@forEach
            val slug = decodeSlug(rawSlug)
            if (slug.isBlank()) return@forEach
            if (out.values.any { it.slug.equals(rawSlug, true) || it.slug.equals(slug, true) || it.displayName.equals(slug, true) }) {
                return@forEach
            }
            val key = "slug:$lowerSlug"
            if (out.containsKey(key)) return@forEach
            val at = match.range.first
            val anchorSnippet = enclosingAnchorSnippet(clean, at)
            val avatar = extractImageUrl(anchorSnippet, origin)
            val ctxStart = (at - 120).coerceAtLeast(0)
            val ctxEnd = (match.range.last + 180).coerceAtMost(clean.length)
            val ctx = clean.substring(ctxStart, ctxEnd)
            val site = decodeHtmlEntities(SITE_LINK_REGEX.find(ctx)?.groupValues?.getOrNull(1).orEmpty()).trim()
            val category = decodeHtmlEntities(CATEGORY_LINK_REGEX.find(ctx)?.groupValues?.getOrNull(1).orEmpty()).trim()
            addModel(
                key = key,
                modelId = "",
                rawSlug = rawSlug,
                slug = slug,
                site = site,
                category = category,
                avatar = avatar
            )
        }
        return out.values.toList()
    }

    private fun encodePathSegment(raw: String): String =
        runCatching { URLEncoder.encode(raw.trim(), "UTF-8") }
            .getOrDefault(raw.trim())
            .replace("+", "%20")

    private fun buildCanonicalThumbUrl(htmlOrBase: String, rawVideoId: String): String {
        val digits = rawVideoId.trim().filter(Char::isDigit)
        if (digits.isEmpty()) return ""
        val idNumber = digits.toLongOrNull() ?: return ""
        val trimmed = htmlOrBase.trim().trimEnd('/')
        val directBase = trimmed.takeIf {
            it.startsWith("http://", true) || it.startsWith("https://", true)
        }
        val attrBase = if (directBase == null) {
            IMG_TAG_REGEX.findAll(htmlOrBase).asSequence()
                .map { parseTagAttributes(it.value)["data-image-base"].orEmpty().trim().trimEnd('/') }
                .firstOrNull { it.startsWith("http://", true) || it.startsWith("https://", true) }
        } else null
        val imageBase = directBase ?: attrBase ?: "https://images.livecamrips.to"
        val bucket = idNumber / 10000L
        return "$imageBase/$bucket/$digits.png"
    }

    private fun mergeModel(existing: VodFollowedModel, incoming: VodFollowedModel): VodFollowedModel =
        existing.copy(
            modelId = existing.modelId.ifBlank { incoming.modelId },
            slug = existing.slug.ifBlank { incoming.slug },
            displayName = existing.displayName.ifBlank { incoming.displayName },
            site = existing.site.ifBlank { incoming.site },
            category = existing.category.ifBlank { incoming.category },
            sourceId = existing.sourceId.ifBlank { incoming.sourceId },
            sourceBaseUrl = existing.sourceBaseUrl.ifBlank { incoming.sourceBaseUrl },
            avatarUrl = existing.avatarUrl.ifBlank { incoming.avatarUrl },
            followedLocal = existing.followedLocal || incoming.followedLocal,
            followedWeb = existing.followedWeb || incoming.followedWeb,
            followedAtMs = maxOf(existing.followedAtMs, incoming.followedAtMs)
        )

    private fun extractDetailTitle(html: String): String {
        val rawTitle = TITLE_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
        val cleanTitle = decodeHtmlEntities(rawTitle)
            .replace(Regex("^\\s*livecamrips\\.to\\s*[\\-–—:|]?\\s*", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleanTitle.isNotBlank()) return cleanTitle
        val rawH1 = H1_TAG_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
        return decodeHtmlEntities(rawH1.replace(TAG_STRIP_REGEX, " "))
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractEmbedUrl(origin: String, html: String): String {
        val clean = html.replace("\\/", "/").replace("\\\"", "\"")
        val iframes = IFRAME_TAG_REGEX.findAll(clean)
            .map { parseTagAttributes(it.value) }
            .toList()
        val target = iframes.firstOrNull { attrs ->
            attrs["id"] == "iframe-video" && !attrs["src"].isNullOrBlank()
        } ?: iframes.firstOrNull { attrs ->
            attrs["src"].orEmpty().contains("/embed", true)
        } ?: iframes.firstOrNull { attrs ->
            val src = attrs["src"].orEmpty().lowercase(Locale.US)
            src.isNotBlank() && "doubleclick" !in src && "googlesyndication" !in src
        }
        val resolved = normalizeImageUrl(origin, target?.get("src").orEmpty())
        if (resolved.isNotBlank()) return resolved
        val code = EMBED_CODE_REGEX.find(clean)?.groupValues?.getOrNull(1).orEmpty()
        return if (code.isNotBlank()) "https://uqload.vc/embed-$code.html" else ""
    }

    private fun extractVideoTopic(html: String): String {
        val captionHtml = VIDEO_CAPTION_REGEX.find(html)?.groupValues?.getOrNull(1) ?: return ""
        val text = decodeHtmlEntities(captionHtml.replace(TAG_STRIP_REGEX, " "))
            .replace(Regex("\\s+"), " ")
            .trim()
        return text.replace(Regex("^Topic\\s*:\\s*", RegexOption.IGNORE_CASE), "").trim()
    }

    private fun embedHostLabel(embedUrl: String): String {
        val host = runCatching { URI(embedUrl).host.orEmpty() }
            .getOrDefault("")
            .lowercase(Locale.US)
            .removePrefix("www.")
        if (host.isBlank()) return "Embed"
        return when {
            "uqload" in host -> "Uqload"
            "streamcash" in host -> "StreamCash"
            "abstream" in host -> "AbStream"
            "vidara" in host || "ogbnequ" in host -> "Vidara"
            "mixdrop" in host || "mixdroop" in host || "m1xdrop" in host || "mxdrop" in host || "mdzsmut" in host -> "MixDrop"
            "dood" in host -> "DoodStream"
            else -> host.substringBefore('.').replaceFirstChar { it.uppercaseChar() }
        }
    }

    private fun normalizeImageUrl(origin: String, raw: String): String {
        val clean = decodeHtmlEntities(raw).trim().trim('"', '\'')
        if (clean.isBlank() || clean.startsWith("data:", true) || clean.startsWith("javascript:", true)) return ""
        return when {
            clean.startsWith("http://", true) || clean.startsWith("https://", true) -> clean
            clean.startsWith("//") -> "https:$clean"
            clean.startsWith("/") -> "$origin$clean"
            else -> ""
        }
    }

    private fun parseTagAttributes(tag: String): Map<String, String> {
        val attrs = LinkedHashMap<String, String>()
        TAG_ATTR_REGEX.findAll(tag).forEach { m ->
            val name = m.groupValues[1].lowercase(Locale.US)
            val rawValue = m.groupValues[2].ifBlank { m.groupValues.getOrNull(3).orEmpty() }
            val value = decodeHtmlEntities(rawValue.trim())
            if (name.isNotBlank() && value.isNotBlank() && !attrs.containsKey(name)) {
                attrs[name] = value
            }
        }
        return attrs
    }

    private fun extractImageUrl(snippet: String, origin: String): String {
        if (snippet.isBlank()) return ""
        val candidates = ArrayList<String>()
        IMG_TAG_REGEX.findAll(snippet).forEach { imgMatch ->
            val attrs = parseTagAttributes(imgMatch.value)
            val rawCandidates = listOf(
                attrs["data-src"].orEmpty(),
                attrs["data-original"].orEmpty(),
                attrs["data-lazy-src"].orEmpty(),
                attrs["src"].orEmpty(),
                attrs["srcset"].orEmpty().substringBefore(',').trim().substringBefore(' ')
            )
            rawCandidates.forEach { raw ->
                val resolved = normalizeImageUrl(origin, raw)
                if (resolved.isNotBlank() && !candidates.contains(resolved)) candidates += resolved
            }
        }
        fun usable(url: String): Boolean {
            val lower = url.lowercase(Locale.US)
            return !lower.endsWith("/default.png") &&
                "/media/caps/default" !in lower &&
                "/ico/" !in lower &&
                "logo" !in lower
        }
        return candidates.firstOrNull { usable(it) && "images.livecamrips.to" in it.lowercase(Locale.US) }
            ?: candidates.firstOrNull { usable(it) }
            ?: ""
    }

    private fun enclosingAnchorSnippet(html: String, index: Int): String {
        val safeIndex = index.coerceIn(0, html.length)
        val anchorStart = html.lastIndexOf("<a", safeIndex)
        val start = if (anchorStart >= 0 && safeIndex - anchorStart <= 1500) {
            anchorStart
        } else {
            (safeIndex - 200).coerceAtLeast(0)
        }
        val anchorEnd = html.indexOf("</a>", safeIndex)
        val end = if (anchorEnd >= 0 && anchorEnd - safeIndex <= 1500) {
            anchorEnd + 4
        } else {
            (safeIndex + 400).coerceAtMost(html.length)
        }
        return html.substring(start, end.coerceAtLeast(start))
    }

    private fun hasEnabledPagingNext(lowerHtml: String): Boolean {
        val idx = lowerHtml.indexOf("tm-btn-next")
        if (idx < 0) return false
        val tagStart = lowerHtml.lastIndexOf('<', idx)
        val tagEnd = lowerHtml.indexOf('>', idx)
        if (tagStart < 0 || tagEnd < 0) return true
        val tag = lowerHtml.substring(tagStart, tagEnd + 1)
        if ("disabled" in tag) return false
        return !Regex("href=[\"']#[\"']").containsMatchIn(tag)
    }

    private fun detectHasNextPage(html: String, currentPage: Int, itemCount: Int): Boolean {
        if (itemCount <= 0) return false
        val lower = html.lowercase(Locale.US)
        if ("rel=\"next\"" in lower || "rel='next'" in lower) return true
        if (hasEnabledPagingNext(lower)) return true
        if ("tm-btn-next" in lower) return false
        val next = currentPage + 1
        val hasPagingMarker = "tm-paging" in lower || "pagination" in lower
        if (!hasPagingMarker) return false
        return Regex("href=[\"'][^\"']*/(?:page/)?$next[\"']").containsMatchIn(lower) ||
            Regex("href=[\"'][^\"']*[?&]page=$next(?:&|[\"'])").containsMatchIn(lower)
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
        getHtmlWithUrl(url, referer).body

    private fun getHtmlWithUrl(url: String, referer: String): HtmlFetchResult =
        getTextWithUrl(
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
    ): String = getTextWithUrl(url, referer, accept, isAjax).body

    private fun getTextWithUrl(
        url: String,
        referer: String,
        accept: String,
        isAjax: Boolean
    ): HtmlFetchResult {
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
            return HtmlFetchResult(body = body, finalUrl = resp.request.url.toString())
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

        fun isFollowingPageUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) return false
            val path = runCatching {
                URI(trimmed).path.orEmpty().trim('/').lowercase(Locale.US)
            }.getOrDefault("")
            if (path.isBlank()) return false
            return path == "followed" || path.startsWith("followed/") ||
                path == "following" || path.startsWith("following/") ||
                path == "subscriptions" || path.startsWith("subscriptions/") ||
                path == "favorites" || path.startsWith("favorites/") ||
                path == "liked" || path.startsWith("liked/") ||
                path == "my-models" || path.startsWith("my-models/") ||
                path.startsWith("account/follow") ||
                path.startsWith("profile/follow")
        }

        fun encodeQuery(raw: String): String =
            runCatching { URLEncoder.encode(raw, "UTF-8") }.getOrDefault(raw)

        private val FIGURE_START_REGEX = Regex("<figure[^>]*tm-video-item[^>]*>", RegexOption.IGNORE_CASE)
        private val VIDEO_ID_REGEX = Regex("video-id\\D{0,4}(\\d{5,})", RegexOption.IGNORE_CASE)
        private val IMG_TAG_REGEX = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
        private val IFRAME_TAG_REGEX = Regex("<iframe\\b[^>]*>", RegexOption.IGNORE_CASE)
        private val TAG_ATTR_REGEX = Regex("([a-zA-Z_:][a-zA-Z0-9_:\\-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")
        private val TAG_STRIP_REGEX = Regex("<[^>]+>")
        private val H1_TAG_REGEX = Regex("<h1[^>]*>([\\s\\S]*?)</h1>", RegexOption.IGNORE_CASE)
        private val VIDEO_CAPTION_REGEX = Regex(
            "<div[^>]*class=[\"'][^\"']*video-caption[^\"']*[\"'][^>]*>([\\s\\S]*?)</div>",
            RegexOption.IGNORE_CASE
        )
        private val DURATION_REGEX = Regex("tm-bg-dark[^>]*>\\s*([\\d:]+)\\s*<", RegexOption.IGNORE_CASE)
        private val MODEL_LINK_REGEX = Regex("/model/(\\d+)/([^\"'\\s<>/?#\\\\]+)", RegexOption.IGNORE_CASE)
        private val MODEL_SLUG_ONLY_REGEX = Regex("/model/([a-zA-Z][a-zA-Z0-9_.\\-]{1,60})(?:[\"'\\s<>/?#\\\\]|$)", RegexOption.IGNORE_CASE)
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
            "href=[\"']([^\"']*(?:/following|/followed|/subscriptions|/favorites|/my-models|/models/following|/following/models|/account|/profile)[^\"']*)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val SUB_MODELS_TAB_REGEX = Regex(
            "href=[\"']([^\"']*(?:/following/models|/models/following|tab=models?|type=models?)[^\"']*)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val REL_NEXT_REGEX = Regex(
            "<a[^>]*rel=[\"']next[\"'][^>]*href=[\"']([^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val HREF_BEFORE_REL_NEXT_REGEX = Regex(
            "<a[^>]*href=[\"']([^\"']+)[\"'][^>]*rel=[\"']next[\"']",
            RegexOption.IGNORE_CASE
        )
        private val HREF_REGEX = Regex("href=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        private val PAGE_QUERY_REGEX = Regex("(?:^|&)page=(?:[2-9]|\\d{2,})(?:$|&)")
        private val PAGE_PATH_SUFFIX_REGEX = Regex("^/(?:page/)?(?:[2-9]|\\d{2,})$")
    }
}
