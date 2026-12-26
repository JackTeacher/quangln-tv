package com.quangln.tv.core.vod

import android.webkit.CookieManager
import com.quangln.tv.core.player.StripchatMouflonDecryptor
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

internal data class StripchatHlsVariant(
    val url: String,
    val width: Int,
    val height: Int,
    val bandwidth: Int,
    val label: String
)

internal data class StripchatCamMeta(
    val streamName: String,
    val hlsUrl: String,
    val flashphonerHlsHost: String,
    val isLive: Boolean,
    val status: String,
    val country: String,
    val avatarUrl: String,
    val viewersCount: Int,
    val tags: List<String>,
    val presets: List<String>
)

internal class VodStripchatAdapter(private val client: OkHttpClient) {

    fun fetchCategories(rawUrl: String): List<VodCategory> {
        val origin = normalizeSiteRoot(rawUrl)
        val out = mutableListOf<VodCategory>()
        for (g in GROUPS) {
            val count = fetchCount(origin, g.primaryTag)
            val label = if (count > 0) "${g.label} ($count)" else g.label
            out.add(VodCategory(id = g.categoryId, name = label))
        }
        val dynamicTags = runCatching { fetchSiteFilterGroups(origin, "girls") }
            .getOrDefault(emptyList())
            .flatMap { it.tags }
            .distinctBy { it.slug.lowercase(Locale.US) }
            .take(16)
        if (dynamicTags.isNotEmpty()) {
            for (t in dynamicTags) {
                out.add(VodCategory(id = "${TAG_PREFIX}girls:${t.slug}", name = t.label))
            }
        } else {
            for (t in QUICK_TAGS) {
                out.add(VodCategory(id = "$TAG_PREFIX${t.primaryTag}:${t.slug}", name = t.label))
            }
        }
        return out
    }

    fun fetchSiteFilterGroups(
        rawUrl: String,
        primaryTag: String = "girls"
    ): List<VodStripchatTagGroup> {
        val origin = normalizeSiteRoot(rawUrl)
        val safePrimary = normalizePrimaryTag(primaryTag)
        val fromConfig = getText("$origin/api/front/tags/config/dynamic", origin, attachCookies = true)
        val configGroups = if (fromConfig.trimStart().startsWith("{") || fromConfig.trimStart().startsWith("[")) {
            parseSiteFilterGroupsJson(fromConfig)
        } else {
            emptyList()
        }
        val htmlGroups = if (configGroups.isEmpty()) {
            val html = getText("$origin/$safePrimary", origin, attachCookies = true)
            if (html.isNotEmpty()) parseSiteFilterGroupsFromHtml(html) else emptyList()
        } else {
            emptyList()
        }
        val modelTagGroups = if (configGroups.isEmpty() && htmlGroups.isEmpty()) {
            val body = getText(
                "$origin/api/front/v2/models?limit=$MAX_API_LIMIT&offset=0&primaryTag=$safePrimary",
                origin,
                attachCookies = true
            )
            extractTopTagGroupFromModelsJson(body)
        } else {
            emptyList()
        }
        val dynamic = configGroups.ifEmpty { htmlGroups }.ifEmpty { modelTagGroups }
        return mergeWithFallbackGroups(dynamic)
    }

    fun fetchList(
        rawUrl: String,
        page: Int,
        categoryId: String?,
        keyword: String,
        countrySlug: String = "all",
        filter: StripchatFilterState = StripchatFilterState()
    ): VodPage {
        val origin = normalizeSiteRoot(rawUrl)
        val safePage = page.coerceAtLeast(1)
        val kw = keyword.trim()
        if (kw.isNotEmpty()) {
            if (safePage > 1) return VodPage(emptyList(), safePage, 1, 0)
            val enc = URLEncoder.encode(kw, "UTF-8")
            val primary = resolvePrimaryTag(categoryId, filter)
            val body = getText("$origin/api/front/v1/search?primaryTag=$primary&query=$enc", origin, attachCookies = true)
            if (body.isEmpty()) error("Không tìm kiếm được trên Live Cam")
            val parsed = parseSearchJson(body, origin)
            return applyLocalFiltersAndSort(parsed, filter, countryTag = "", isSearch = true)
        }

        val primary = resolvePrimaryTag(categoryId, filter)
        val tagFromCategory = parseTagFromCategoryId(categoryId)
        val countryTag = resolveCountryTagSlug(countrySlug)
        val activeTag = tagFromCategory ?: filter.selectedTagSlug.trim().lowercase(Locale.US)
        val desiredTags = buildList {
            if (activeTag.isNotBlank()) add(activeTag)
            if (countryTag.isNotBlank() && countryTag !in this) add(countryTag)
            if (filter.onlyHd && isEmpty()) add("hd")
        }

        val offset = (safePage - 1) * MAX_API_LIMIT
        val canTryFilteredApi = desiredTags.isNotEmpty() || safePage > 1 || filter.sort != VodStripchatSort.POPULAR
        if (canTryFilteredApi) {
            val tagParam = if (desiredTags.isNotEmpty()) {
                val encGroups = URLEncoder.encode(buildFilterGroupTagsJson(desiredTags), "UTF-8")
                "&filterGroupTags=$encGroups"
            } else {
                ""
            }
            val apiUrl = "$origin/api/front/models?limit=$MAX_API_LIMIT&offset=$offset" +
                "&primaryTag=$primary&sortBy=${filter.sort.apiSortBy}$tagParam"
            val apiBody = getText(apiUrl, origin, attachCookies = true)
            val apiParsed = if (apiBody.trimStart().startsWith("{")) {
                parseModelsArrayJson(apiBody, origin, safePage)
            } else {
                null
            }
            if (apiParsed != null && apiParsed.items.isNotEmpty()) {
                return applyLocalFiltersAndSort(apiParsed, filter, countryTag = "")
            }
            if (safePage > 1) return VodPage(emptyList(), safePage, safePage - 1, 0)
        }

        val ssrTag = activeTag.ifBlank { countryTag }
        if (ssrTag.isNotBlank()) {
            val html = getText("$origin/$primary/$ssrTag", origin, attachCookies = true)
            if (html.isNotEmpty()) {
                val parsed = parseTagPageHtml(html, origin)
                if (parsed.items.isNotEmpty()) {
                    return applyLocalFiltersAndSort(parsed, filter, countryTag = "")
                }
            }
        }

        if (safePage > 1) return VodPage(emptyList(), safePage, 1, 0)
        val body = getText(
            "$origin/api/front/v2/models?limit=$MAX_API_LIMIT&offset=0&primaryTag=$primary",
            origin,
            attachCookies = true
        )
        if (body.isEmpty()) {
            error("Không kết nối được nguồn Live Cam (nhà mạng có thể đang chặn hoặc timeout)")
        }
        val parsed = parseBlocksJson(body, origin)
        if (parsed.items.isEmpty()) {
            error("Nguồn Live Cam không trả về phòng trực tiếp nào (có thể bị chặn IP hoặc đổi API)")
        }
        val filtered = applyLocalFiltersAndSort(parsed, filter, countryTag = countryTag)
        val count = if (desiredTags.isEmpty() && !filter.onlyHd && !filter.onlyPublic) {
            fetchCount(origin, primary).takeIf { it > 0 } ?: filtered.items.size
        } else {
            filtered.items.size
        }
        return filtered.copy(total = count, pageCount = 1)
    }

    fun fetchDetail(rawUrl: String, item: VodItem): VodItem {
        val origin = normalizeSiteRoot(rawUrl)
        val username = item.id.removePrefix(ITEM_ID_PREFIX).ifBlank { item.modelSlug }.trim()
        if (username.isEmpty()) return item
        val pageUrl = "$origin/$username"
        val embedFallback = listOf(
            VodEpisode(
                label = "Web Live",
                url = pageUrl,
                streamType = "embed",
                headers = mapOf("Referer" to "$origin/"),
                skipDefaultReferer = true
            )
        )

        // Tier 1: official cam JSON API
        val camApiJson = getText(
            "$origin/api/front/v2/models/username/${URLEncoder.encode(username, "UTF-8")}/cam",
            origin,
            attachCookies = true
        )
        var meta = if (camApiJson.trimStart().startsWith("{")) parseCamApiJson(camApiJson) else null

        // Tier 2: SSR room page HTML
        if (meta == null || (meta.streamName.isBlank() && meta.hlsUrl.isBlank())) {
            val html = getText(pageUrl, origin, attachCookies = true)
            val ssrMeta = if (html.isNotEmpty()) parseCamFromSsrHtml(html) else null
            if (ssrMeta != null) meta = ssrMeta
        }

        val updatedTags = meta?.tags?.takeIf { it.isNotEmpty() } ?: item.tags
        val updatedArea = meta?.country?.takeIf { it.isNotBlank() }?.uppercase(Locale.US) ?: item.area
        val updatedPoster = meta?.avatarUrl?.let { absThumbUrl(it) }?.takeIf { it.isNotBlank() } ?: item.posterUrl
        val enrichedItem = item.copy(
            posterUrl = updatedPoster,
            area = updatedArea,
            tags = updatedTags.take(10),
            siteName = "Stripchat",
            referer = pageUrl
        )

        if (meta != null && !meta.isLive) {
            return enrichedItem.copy(
                episodes = emptyList(),
                remarks = "OFF",
                categoryName = "Ngoại tuyến"
            )
        }
        val status = meta?.status.orEmpty()
        if (isLockedStatus(status)) {
            return enrichedItem.copy(
                title = if (item.title.startsWith(LOCK_PREFIX)) item.title else "$LOCK_PREFIX $username",
                remarks = "$LOCK_PREFIX Khóa",
                categoryName = "Phòng khóa ($status)",
                episodes = listOf(
                    VodEpisode(
                        label = "$LOCK_PREFIX Mở phòng Web",
                        url = pageUrl,
                        streamType = "embed",
                        headers = mapOf("Referer" to "$origin/"),
                        skipDefaultReferer = true
                    )
                )
            )
        }

        var streamId = meta?.streamName?.ifBlank { item.modelId }.orEmpty().ifBlank { item.modelId }.trim()
        if (streamId.isEmpty()) {
            val userIdBody = getText(
                "$origin/api/front/users/user-ids/${URLEncoder.encode(username, "UTF-8")}",
                origin,
                attachCookies = true
            )
            if (userIdBody.trimStart().startsWith("{")) {
                streamId = parseJsonObjectOrNull(userIdBody)?.jStr("id")?.trim().orEmpty()
            }
        }
        val candidates = LinkedHashSet<String>()
        meta?.hlsUrl?.trim()?.takeIf { it.startsWith("http") && ".m3u8" in it }?.let { candidates.add(it) }
        if (streamId.isNotEmpty()) {
            for (cdnHost in CDN_HOSTS) {
                candidates.add("https://edge-hls.$cdnHost/hls/$streamId/master/${streamId}_auto.m3u8")
            }
            val flashphoner = meta?.flashphonerHlsHost?.trim().orEmpty()
            if (flashphoner.isNotEmpty()) {
                for (cdnHost in CDN_HOSTS) {
                    candidates.add(
                        "https://media-hls.$cdnHost/$flashphoner/$streamId/$streamId.m3u8?playlistType=standard&preferredVideoCodec=h264"
                    )
                }
            }
        }

        val hlsHeaders = mapOf(
            "Origin" to origin,
            "Referer" to "$origin/",
            "User-Agent" to DESKTOP_CHROME_UA
        )

        for (candidateUrl in candidates) {
            val playlistBody = getText(candidateUrl, origin, attachCookies = false)
            if (playlistBody.isBlank() || "#EXTM3U" !in playlistBody) continue
            if (isAdvertPlaylist(playlistBody)) continue

            if (playlistBody.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
                val schemes = StripchatMouflonDecryptor.parseSchemes(playlistBody)
                val resolvedScheme = if (schemes.isNotEmpty()) {
                    StripchatMouflonDecryptor.resolveSchemeWithKey(schemes, client, origin)?.first
                        ?: continue
                } else {
                    null
                }
                val sortedVariants = parseHlsVariantsSortedByQuality(playlistBody, candidateUrl)
                val topVariant = sortedVariants.firstOrNull()
                if (topVariant != null) {
                    val topVariantUrl = if (resolvedScheme != null) {
                        StripchatMouflonDecryptor.appendMouflonQuery(
                            topVariant.url,
                            resolvedScheme.version,
                            resolvedScheme.pkey
                        )
                    } else {
                        topVariant.url
                    }
                    val vBody = getText(topVariantUrl, origin, attachCookies = false)
                    if (vBody.isBlank() || isAdvertPlaylist(vBody)) {
                        continue
                    }
                    val tx = StripchatMouflonDecryptor.decryptMediaPlaylist(vBody, topVariantUrl, client, origin)
                    if (tx is StripchatMouflonDecryptor.TransformResult.KeyMissing) {
                        continue
                    }
                    if (tx is StripchatMouflonDecryptor.TransformResult.Unchanged &&
                        StripchatMouflonDecryptor.isDecoyOnlyPlaylist(vBody)
                    ) {
                        continue
                    }
                    val bestQualityLabel = topVariant.label.ifBlank { "HD" }
                    val updatedRemarks = formatLiveRemarks(
                        locked = false,
                        live = true,
                        viewers = meta?.viewersCount ?: 0,
                        qualityHint = bestQualityLabel
                    )
                    return enrichedItem.copy(
                        remarks = updatedRemarks,
                        episodes = listOf(
                            VodEpisode(
                                label = "LIVE $bestQualityLabel (Cao nhất)",
                                url = topVariantUrl,
                                streamType = "hls",
                                headers = hlsHeaders,
                                skipDefaultReferer = true
                            ),
                            VodEpisode(
                                label = "LIVE Auto (HLS)",
                                url = candidateUrl,
                                streamType = "hls",
                                headers = hlsHeaders,
                                skipDefaultReferer = true
                            ),
                            VodEpisode(
                                label = "Web Live (Dự phòng)",
                                url = pageUrl,
                                streamType = "embed",
                                headers = mapOf("Referer" to "$origin/"),
                                skipDefaultReferer = true
                            )
                        )
                    )
                }
                continue
            }

            val tx = StripchatMouflonDecryptor.decryptMediaPlaylist(playlistBody, candidateUrl, client, origin)
            if (tx is StripchatMouflonDecryptor.TransformResult.KeyMissing) continue
            if (tx is StripchatMouflonDecryptor.TransformResult.Unchanged &&
                StripchatMouflonDecryptor.isDecoyOnlyPlaylist(playlistBody)
            ) {
                continue
            }

            return enrichedItem.copy(
                episodes = listOf(
                    VodEpisode(
                        label = "LIVE Cao nhất (HLS)",
                        url = candidateUrl,
                        streamType = "hls",
                        headers = hlsHeaders,
                        skipDefaultReferer = true
                    ),
                    VodEpisode(
                        label = "Web Live (Dự phòng)",
                        url = pageUrl,
                        streamType = "embed",
                        headers = mapOf("Referer" to "$origin/"),
                        skipDefaultReferer = true
                    )
                )
            )
        }

        // All direct HLS candidates returned advert/obfuscated/blocked -> open clean WebView directly
        return enrichedItem.copy(episodes = embedFallback)
    }

    fun syncWebFollowedModels(
        rawUrl: String,
        capturedHtml: String? = null,
        capturedPageUrl: String? = null
    ): WebFollowSyncResult {
        val origin = normalizeSiteRoot(rawUrl)
        val cookieStr = readWebViewCookies(capturedPageUrl ?: "$origin/favorites", origin)
        val userIdCookie = extractCookieValue(cookieStr, "stripchat_com_userId")
            .ifBlank { extractCookieValue(cookieStr, "userId") }

        var accountUsername = ""
        val merged = LinkedHashMap<String, VodFollowedModel>()
        var sawLoggedInSignal = cookieStr.contains("isLoggedIn=1") ||
            cookieStr.contains("isLoggedIn=true") ||
            userIdCookie.isNotBlank()

        fun absorb(rawPayload: String, markLoggedIfFound: Boolean) {
            if (rawPayload.isBlank()) return
            val (acct, models) = parseFavoritesPayload(rawPayload, origin)
            if (acct.isNotBlank()) {
                accountUsername = acct
                sawLoggedInSignal = true
            }
            if (models.isNotEmpty() && markLoggedIfFound) {
                sawLoggedInSignal = true
            }
            models.forEach { m ->
                val k = m.slug.lowercase(Locale.US)
                val existing = merged[k]
                if (existing == null || (existing.avatarUrl.isBlank() && m.avatarUrl.isNotBlank())) {
                    merged[k] = m
                }
            }
        }

        if (!capturedHtml.isNullOrBlank()) {
            absorb(capturedHtml, markLoggedIfFound = true)
        }

        val endpoints = buildList {
            add("$origin/api/front/v2/models/favorites?limit=100&offset=0")
            add("$origin/api/front/models/favorites?limit=100&offset=0")
            if (userIdCookie.isNotBlank()) {
                add("$origin/api/front/v2/users/$userIdCookie/favorites?limit=100&offset=0")
            }
        }
        for (ep in endpoints) {
            val body = getText(ep, origin, attachCookies = true)
            if (body.trimStart().startsWith("{") || body.trimStart().startsWith("[")) {
                absorb(body, markLoggedIfFound = true)
                if (merged.isNotEmpty()) break
            }
        }
        if (merged.isEmpty()) {
            val favHtml = getText("$origin/favorites", origin, attachCookies = true)
            if (favHtml.isNotEmpty()) absorb(favHtml, markLoggedIfFound = sawLoggedInSignal)
        }

        if (!sawLoggedInSignal && merged.isEmpty()) {
            return WebFollowSyncResult(
                loggedIn = false,
                message = "Chưa đăng nhập tài khoản. Hãy bấm \"Đăng nhập Web\", đăng nhập rồi mở mục Yêu thích và bấm \"✓ Đồng bộ\"."
            )
        }
        val acctPart = if (accountUsername.isNotBlank()) " @$accountUsername" else ""
        return WebFollowSyncResult(
            loggedIn = true,
            models = merged.values.toList(),
            discoveredFollowingUrl = "$origin/favorites",
            message = if (merged.isNotEmpty()) {
                "Đã đồng bộ ${merged.size} model từ tài khoản$acctPart"
            } else {
                "Đã nhận diện phiên đăng nhập$acctPart nhưng chưa có model yêu thích."
            }
        )
    }

    fun fetchFollowedLiveFeed(
        rawUrl: String,
        models: List<VodFollowedModel>
    ): List<VodItem> {
        val origin = normalizeSiteRoot(rawUrl)
        val bySlug = LinkedHashMap<String, VodItem>()

        // 1. Authenticated favorites feed gives live status & viewers in 1 shot.
        val apiEndpoints = listOf(
            "$origin/api/front/v2/models/favorites?limit=100&offset=0",
            "$origin/api/front/models/favorites?limit=100&offset=0"
        )
        for (ep in apiEndpoints) {
            val body = getText(ep, origin, attachCookies = true)
            if (body.trimStart().startsWith("{")) {
                val parsed = parseModelsArrayJson(body, origin, 1)
                if (parsed.items.isNotEmpty()) {
                    parsed.items.forEach { it ->
                        bySlug[it.modelSlug.lowercase(Locale.US)] = it
                    }
                    break
                }
            }
        }

        // 2. Merge locally followed models; refresh live status for missing ones (up to 10).
        var checkedMissing = 0
        for (m in models) {
            val slug = m.slug.trim()
            if (slug.isEmpty()) continue
            val key = slug.lowercase(Locale.US)
            if (bySlug.containsKey(key)) continue
            var foundItem: VodItem? = null
            if (checkedMissing < 10) {
                checkedMissing++
                val enc = URLEncoder.encode(slug, "UTF-8")
                val body = getText("$origin/api/front/v1/search?primaryTag=girls&query=$enc", origin, attachCookies = true)
                if (body.trimStart().startsWith("{")) {
                    foundItem = parseSearchJson(body, origin).items.firstOrNull {
                        it.modelSlug.equals(slug, ignoreCase = true)
                    }
                }
            }
            bySlug[key] = foundItem ?: VodItem(
                id = "$ITEM_ID_PREFIX$slug",
                sourceMode = VodSourceMode.CUSTOM_MACCMS,
                title = m.displayName.ifBlank { slug },
                posterUrl = m.avatarUrl,
                categoryName = "Ngoại tuyến",
                remarks = "OFF",
                siteName = "Stripchat",
                referer = "$origin/$slug",
                modelId = m.modelId,
                modelSlug = slug
            )
        }

        return bySlug.values.sortedWith(
            compareBy<VodItem> { item ->
                when {
                    item.categoryName == "Đang phát trực tiếp" -> 0
                    item.categoryName.startsWith("Phòng khóa") -> 1
                    else -> 2
                }
            }.thenByDescending { parseViewersFromRemarks(it.remarks) }
        )
    }

    private fun fetchCount(origin: String, primaryTag: String): Int {
        val body = getText("$origin/api/front/models/count?primaryTag=$primaryTag", origin, attachCookies = true)
        if (!body.trimStart().startsWith("{")) return 0
        return parseJsonObjectOrNull(body)?.jInt("count", 0) ?: 0
    }

    private fun readWebViewCookies(url: String, origin: String): String = runCatching {
        val cm = CookieManager.getInstance()
        val parts = LinkedHashMap<String, String>()
        listOf(url, "$origin/", "https://stripchat.com/", "https://stripchat.global/")
            .distinct()
            .forEach { target ->
                val raw = cm.getCookie(target).orEmpty()
                raw.split(';').forEach { pair ->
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

    private fun getText(url: String, origin: String, attachCookies: Boolean): String {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_CHROME_UA)
            .header("Accept", "application/json, text/html;q=0.9, */*;q=0.8")
            .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Referer", "$origin/")
        if (attachCookies) {
            val cookies = readWebViewCookies(url, origin)
            if (cookies.isNotBlank()) builder.header("Cookie", cookies)
        }
        val req = builder.build()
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

    private data class GroupSpec(val categoryId: String, val primaryTag: String, val label: String)
    private data class TagSpec(val primaryTag: String, val slug: String, val label: String)

    companion object {
        internal const val ITEM_ID_PREFIX = "sc_"
        internal const val TAG_PREFIX = "sctag:"
        internal const val LOCK_PREFIX = "🔒"
        internal const val THUMB_CDN_BASE = "https://static-proxy.strpst.com"
        internal const val SC_STATE_MARKER_START = "<!--QLN_SC_STATE:"
        internal const val SC_STATE_MARKER_END = "-->"
        private const val MAX_API_LIMIT = 60
        private const val DESKTOP_CHROME_UA = VodPornhubAdapter.DESKTOP_CHROME_UA

        private val VIEWERS_REGEX = Regex("""(\d+)\s*xem""")
        private val RESOLUTION_REGEX = Regex("""RESOLUTION\s*=\s*(\d+)\s*x\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val BANDWIDTH_REGEX = Regex("""BANDWIDTH\s*=\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val NAME_ATTR_REGEX = Regex("""NAME\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
        private val HEIGHT_FROM_TEXT_REGEX = Regex("""\b(2160|1440|1080|960|720|540|480|360|240|160)p?\b""", RegexOption.IGNORE_CASE)
        private val HTML_FAV_ANCHOR_REGEX = Regex(
            """<a[^>]+href=["'](?:https?://[^/"']+)?/([a-zA-Z0-9._-]{2,40})(?:[/?#"']|$)[^>]*>([\s\S]{0,600}?)</a>""",
            RegexOption.IGNORE_CASE
        )
        private val HTML_IMG_SRC_REGEX = Regex("""(?:src|data-src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

        private val RESERVED_PATHS = setOf(
            "girls", "couples", "trans", "men", "favorites", "login", "signup", "settings",
            "privacy", "terms", "support", "help", "about", "categories", "tags", "models",
            "videos", "photos", "club", "search", "explore", "vr", "mobile", "api", "static",
            "billing", "tokens", "messages", "notifications", "studio", "dmca", "contact", "faq",
            "affiliates", "press", "blog", "feed", "recommended", "best", "new", "hd"
        )

        private val GROUPS = listOf(
            GroupSpec("all", "girls", "Cô gái"),
            GroupSpec("sc:couples", "couples", "Cặp đôi"),
            GroupSpec("sc:trans", "trans", "Trans"),
            GroupSpec("sc:men", "men", "Nam")
        )

        private val QUICK_TAGS = listOf(
            TagSpec("girls", "vietnamese", "Việt Nam"),
            TagSpec("girls", "asian", "Châu Á"),
            TagSpec("girls", "japanese", "Nhật Bản"),
            TagSpec("girls", "korean", "Hàn Quốc"),
            TagSpec("girls", "chinese", "Trung Quốc"),
            TagSpec("girls", "milf", "Milf"),
            TagSpec("girls", "teen", "Teen 18+"),
            TagSpec("girls", "blonde", "Tóc vàng"),
            TagSpec("girls", "big-tits", "Big tits"),
            TagSpec("girls", "latina", "Latina"),
            TagSpec("girls", "ebony", "Ebony"),
            TagSpec("girls", "hd", "HD")
        )

        val STRIPCHAT_COUNTRIES: List<VodCountryFilter> = listOf(
            VodCountryFilter("all", "Tất cả", "Tất cả"),
            VodCountryFilter("vietnamese", "Việt Nam", "Việt Nam"),
            VodCountryFilter("asian", "Châu Á", "Châu Á"),
            VodCountryFilter("japanese", "Nhật Bản", "Nhật Bản"),
            VodCountryFilter("korean", "Hàn Quốc", "Hàn Quốc"),
            VodCountryFilter("chinese", "Trung Quốc", "Trung Quốc"),
            VodCountryFilter("thai", "Thái Lan", "Thái Lan"),
            VodCountryFilter("american", "Mỹ (USA)", "Mỹ"),
            VodCountryFilter("latina", "Latina", "Latina"),
            VodCountryFilter("russian", "Nga", "Nga"),
            VodCountryFilter("ukrainian", "Ukraine", "Ukraine"),
            VodCountryFilter("colombian", "Colombia", "Colombia"),
            VodCountryFilter("european", "Châu Âu", "Châu Âu"),
            VodCountryFilter("british", "Anh", "Anh"),
            VodCountryFilter("french", "Pháp", "Pháp"),
            VodCountryFilter("german", "Đức", "Đức"),
            VodCountryFilter("spanish", "Tây Ban Nha", "TBN"),
            VodCountryFilter("brazilian", "Brazil", "Brazil"),
            VodCountryFilter("indian", "Ấn Độ", "Ấn Độ")
        )

        private val FALLBACK_FILTER_GROUPS: List<VodStripchatTagGroup> = listOf(
            VodStripchatTagGroup(
                id = "popular",
                title = "Phổ biến / Nổi bật",
                tags = listOf(
                    VodStripchatTagOption("new", "Mới lên sóng"),
                    VodStripchatTagOption("hd", "HD / Sắc nét"),
                    VodStripchatTagOption("vr", "VR 360°"),
                    VodStripchatTagOption("mobile", "Phát từ điện thoại"),
                    VodStripchatTagOption("lovense", "Tương tác Lovense"),
                    VodStripchatTagOption("private-show", "Show riêng")
                )
            ),
            VodStripchatTagGroup(
                id = "region",
                title = "Quốc gia & Khu vực",
                tags = STRIPCHAT_COUNTRIES.drop(1).map { VodStripchatTagOption(it.slug, it.label) }
            ),
            VodStripchatTagGroup(
                id = "age",
                title = "Độ tuổi",
                tags = listOf(
                    VodStripchatTagOption("teen", "Teen 18+"),
                    VodStripchatTagOption("young", "Trẻ (22+)"),
                    VodStripchatTagOption("milf", "MILF"),
                    VodStripchatTagOption("mature", "Trưởng thành")
                )
            ),
            VodStripchatTagGroup(
                id = "appearance",
                title = "Ngoại hình",
                tags = listOf(
                    VodStripchatTagOption("blonde", "Tóc vàng"),
                    VodStripchatTagOption("brunette", "Tóc nâu"),
                    VodStripchatTagOption("redhead", "Tóc đỏ"),
                    VodStripchatTagOption("petite", "Nhỏ nhắn"),
                    VodStripchatTagOption("curvy", "Đầy đặn"),
                    VodStripchatTagOption("bbw", "BBW"),
                    VodStripchatTagOption("big-tits", "Big tits"),
                    VodStripchatTagOption("big-ass", "Big ass"),
                    VodStripchatTagOption("skinny", "Mảnh mai"),
                    VodStripchatTagOption("tattoo", "Hình xăm")
                )
            ),
            VodStripchatTagGroup(
                id = "theme",
                title = "Chủ đề & Tính năng",
                tags = listOf(
                    VodStripchatTagOption("cosplay", "Cosplay"),
                    VodStripchatTagOption("dancing", "Nhảy múa"),
                    VodStripchatTagOption("outdoor", "Ngoài trời"),
                    VodStripchatTagOption("squirt", "Squirt"),
                    VodStripchatTagOption("toys", "Đồ chơi"),
                    VodStripchatTagOption("shower", "Phòng tắm")
                )
            ),
            VodStripchatTagGroup(
                id = "language",
                title = "Ngôn ngữ",
                tags = listOf(
                    VodStripchatTagOption("english", "Tiếng Anh"),
                    VodStripchatTagOption("spanish", "Tây Ban Nha"),
                    VodStripchatTagOption("russian", "Tiếng Nga"),
                    VodStripchatTagOption("chinese", "Tiếng Trung"),
                    VodStripchatTagOption("japanese", "Tiếng Nhật"),
                    VodStripchatTagOption("french", "Tiếng Pháp")
                )
            )
        )

        private val TAG_VI_LABELS: Map<String, String> = mapOf(
            "vietnamese" to "Việt Nam",
            "asian" to "Châu Á",
            "japanese" to "Nhật Bản",
            "korean" to "Hàn Quốc",
            "chinese" to "Trung Quốc",
            "thai" to "Thái Lan",
            "american" to "Mỹ",
            "russian" to "Nga",
            "ukrainian" to "Ukraine",
            "colombian" to "Colombia",
            "european" to "Châu Âu",
            "british" to "Anh",
            "french" to "Pháp",
            "german" to "Đức",
            "spanish" to "Tây Ban Nha",
            "brazilian" to "Brazil",
            "indian" to "Ấn Độ",
            "blonde" to "Tóc vàng",
            "brunette" to "Tóc nâu",
            "redhead" to "Tóc đỏ",
            "petite" to "Nhỏ nhắn",
            "curvy" to "Đầy đặn",
            "mature" to "Trưởng thành",
            "new" to "Mới lên sóng",
            "mobile" to "Di động",
            "outdoor" to "Ngoài trời",
            "dancing" to "Nhảy múa"
        )

        private val CDN_HOSTS = listOf(
            "doppiocdn.media",
            "doppiocdn.org",
            "doppiocdn.com",
            "doppiocdn.net",
            "doppiocdn.live"
        )

        private val LOCKED_STATUSES = setOf(
            "groupshow",
            "private",
            "p2p",
            "ticketshow",
            "spyshow"
        )

        fun isStripchatUrl(rawUrl: String): Boolean {
            val lower = rawUrl.trim().lowercase(Locale.US)
            if (lower.isEmpty()) return false
            val host = runCatching { URI(lower).host.orEmpty() }.getOrDefault("")
            return host == "stripchat.com" || host.endsWith(".stripchat.com") ||
                host == "stripchat.global" || host.endsWith(".stripchat.global") ||
                host == "stripchatgirls.com" || host.endsWith(".stripchatgirls.com")
        }

        fun normalizeSiteRoot(rawUrl: String): String {
            val clean = rawUrl.trim().trimEnd('/')
            return runCatching {
                val uri = URI(clean)
                val scheme = uri.scheme?.takeIf { it.isNotBlank() } ?: "https"
                val host = uri.host?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
                    ?: return@runCatching "https://stripchat.com"
                val portPart = if (uri.port > 0) ":${uri.port}" else ""
                "$scheme://$host$portPart"
            }.getOrDefault("https://stripchat.com")
        }

        internal fun normalizePrimaryTag(raw: String): String = when (raw.trim().lowercase(Locale.US)) {
            "couples", "couple" -> "couples"
            "trans", "tranny" -> "trans"
            "men", "male" -> "men"
            else -> "girls"
        }

        internal fun resolvePrimaryTag(categoryId: String?, filter: StripchatFilterState): String {
            if (!categoryId.isNullOrBlank()) {
                GROUPS.firstOrNull { it.categoryId == categoryId }?.let { return it.primaryTag }
                if (categoryId.startsWith(TAG_PREFIX)) {
                    val p = categoryId.removePrefix(TAG_PREFIX).substringBefore(':', "")
                    if (p.isNotBlank()) return normalizePrimaryTag(p)
                }
            }
            return normalizePrimaryTag(filter.primaryTag)
        }

        internal fun parseTagFromCategoryId(categoryId: String?): String? {
            if (categoryId.isNullOrBlank() || !categoryId.startsWith(TAG_PREFIX)) return null
            val slug = categoryId.removePrefix(TAG_PREFIX).substringAfter(':', "").trim().lowercase(Locale.US)
            return slug.takeIf { it.isNotBlank() }
        }

        internal fun resolveCountryTagSlug(countrySlug: String): String {
            val s = countrySlug.trim().lowercase(Locale.US)
            if (s.isBlank() || s == "all") return ""
            return STRIPCHAT_COUNTRIES.firstOrNull { it.slug == s }?.slug ?: s
        }

        internal fun buildFilterGroupTagsJson(tags: List<String>): String {
            val inner = tags.map { t -> "\"${t.replace("\"", "")}\"" }.joinToString(",")
            return "[[$inner]]"
        }

        internal fun isLockedStatus(status: String?): Boolean =
            status.orEmpty().trim().lowercase(Locale.US) in LOCKED_STATUSES

        internal fun statusOf(model: JsonObject): String =
            model.jStr("status").ifBlank { model.jStr("chatStatus") }

        internal fun absThumbUrl(raw: String): String {
            val s = raw.trim()
            return when {
                s.isEmpty() -> ""
                s.startsWith("http://") || s.startsWith("https://") -> s
                s.startsWith("//") -> "https:$s"
                s.startsWith("/") -> "$THUMB_CDN_BASE$s"
                else -> "$THUMB_CDN_BASE/$s"
            }
        }

        internal fun firstHttpUrl(m3u8: String): String? =
            m3u8.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("http") }

        internal fun isAdvertPlaylist(playlistBody: String): Boolean =
            playlistBody.contains("EXT-X-MOUFLON-ADVERT", ignoreCase = true)

        internal fun isObfuscatedMouflonPlaylist(playlistBody: String): Boolean {
            val hasMouflonTag = playlistBody.contains("#EXT-X-MOUFLON:FILE:", ignoreCase = true) ||
                playlistBody.contains("#EXT-X-MOUFLON:URI:", ignoreCase = true)
            if (!hasMouflonTag) return false
            val hasStandardSegment = playlistBody.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .any { line ->
                    val path = line.substringBefore('?').lowercase(Locale.US)
                    !line.contains("media.mp4", ignoreCase = true) &&
                        (path.endsWith(".ts") || path.endsWith(".m4s") || path.endsWith(".mp4"))
                }
            return !hasStandardSegment
        }

        internal fun parseHlsVariantsSortedByQuality(
            masterBody: String,
            masterUrl: String
        ): List<StripchatHlsVariant> {
            val lines = masterBody.lineSequence().map { it.trim() }.toList()
            val out = mutableListOf<StripchatHlsVariant>()
            var i = 0
            while (i < lines.size) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                    var j = i + 1
                    while (j < lines.size && (lines[j].isEmpty() || lines[j].startsWith("#"))) {
                        j++
                    }
                    if (j < lines.size) {
                        val rawUri = lines[j]
                        val nameAttr = NAME_ATTR_REGEX.find(line)?.groupValues?.getOrNull(1).orEmpty()
                        val isBlurred = rawUri.contains("blurred", ignoreCase = true) ||
                            nameAttr.contains("blurred", ignoreCase = true)
                        if (!isBlurred && rawUri.isNotBlank()) {
                            val absUrl = resolveRelativeUrl(masterUrl, rawUri)
                            val resMatch = RESOLUTION_REGEX.find(line)
                            val w = resMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                            val h = resMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
                            val bw = BANDWIDTH_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                            val inferredH = h.takeIf { it > 0 }
                                ?: HEIGHT_FROM_TEXT_REGEX.find(nameAttr)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: HEIGHT_FROM_TEXT_REGEX.find(rawUri)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: 0
                            val label = when {
                                inferredH >= 2000 -> "4K"
                                inferredH >= 1400 -> "2K"
                                inferredH > 0 -> "${inferredH}p"
                                nameAttr.isNotBlank() -> nameAttr
                                else -> "Source"
                            }
                            out.add(StripchatHlsVariant(absUrl, w, inferredH, bw, label))
                        }
                        i = j + 1
                        continue
                    }
                }
                i++
            }
            return out.sortedWith(
                compareByDescending<StripchatHlsVariant> { it.height }
                    .thenByDescending { it.width }
                    .thenByDescending { it.bandwidth }
            )
        }

        private fun resolveRelativeUrl(baseUrl: String, relative: String): String {
            if (relative.startsWith("http://", true) || relative.startsWith("https://", true)) {
                return relative
            }
            return runCatching { URI(baseUrl).resolve(relative).toString() }.getOrDefault(relative)
        }

        internal fun parseCamApiJson(rawJson: String): StripchatCamMeta? {
            val root = parseJsonObjectOrNull(rawJson) ?: return null
            val cam = root.jObj("cam") ?: root
            val user = root.jObj("user")?.jObj("user") ?: root.jObj("user") ?: root.jObj("model")
            val viewServers = cam.jObj("viewServers")
            val streamName = cam.jStr("streamName")
                .ifBlank { user?.jStr("streamName").orEmpty() }
                .ifBlank { user?.jStr("id").orEmpty() }
                .ifBlank { root.jStr("id") }
                .trim()
            val hlsUrl = cam.jStr("hlsUrl")
                .ifBlank { cam.jStr("hlsPlaylist") }
                .ifBlank { user?.jStr("hlsPlaylist").orEmpty() }
            val flashphoner = viewServers?.jStr("flashphoner-hls").orEmpty()
            val status = user?.let { statusOf(it) }.orEmpty()
                .ifBlank { cam.jStr("status") }
            val isLive = cam.jBool("isCamAvailable", false) ||
                user?.jBool("isLive", false) == true ||
                status.equals("public", ignoreCase = true) ||
                isLockedStatus(status)
            val tags = extractTagStrings(user?.jArr("tags") ?: root.jArr("tags"))
            val presets = extractTagStrings(cam.jArr("presets") ?: user?.jArr("presets"))
            return StripchatCamMeta(
                streamName = streamName,
                hlsUrl = hlsUrl,
                flashphonerHlsHost = flashphoner,
                isLive = isLive,
                status = status,
                country = user?.jStr("country").orEmpty(),
                avatarUrl = user?.jStr("avatarUrl").orEmpty()
                    .ifBlank { user?.jStr("previewUrlThumbBig").orEmpty() }
                    .ifBlank { user?.jStr("previewUrlThumbSmall").orEmpty() },
                viewersCount = cam.jInt("viewersCount", user?.jInt("viewersCount", 0) ?: 0),
                tags = tags,
                presets = presets
            )
        }

        internal fun parseCamFromSsrHtml(html: String): StripchatCamMeta? {
            val state = extractPreloadedState(html) ?: return null
            val viewCam = state.jObj("viewCam") ?: return null
            val model = viewCam.jObj("model") ?: return null
            val cam = viewCam.jObj("cam")
            val status = statusOf(model)
            val isLive = model.jBool("isLive", false) ||
                status.equals("public", ignoreCase = true) ||
                isLockedStatus(status)
            return StripchatCamMeta(
                streamName = model.jStr("streamName").ifBlank { model.jStr("id") }.trim(),
                hlsUrl = cam?.jStr("hlsUrl").orEmpty().ifBlank { model.jStr("hlsPlaylist") },
                flashphonerHlsHost = cam?.jObj("viewServers")?.jStr("flashphoner-hls").orEmpty(),
                isLive = isLive,
                status = status,
                country = model.jStr("country"),
                avatarUrl = model.jStr("avatarUrl").ifBlank { model.jStr("previewUrlThumbBig") },
                viewersCount = model.jInt("viewersCount", 0),
                tags = extractTagStrings(model.jArr("tags")),
                presets = extractTagStrings(model.jArr("presets"))
            )
        }

        internal fun parseSiteFilterGroupsJson(rawJson: String): List<VodStripchatTagGroup> {
            val trimmed = rawJson.trim()
            val groupsOut = mutableListOf<VodStripchatTagGroup>()
            val rootObj = if (trimmed.startsWith("{")) parseJsonObjectOrNull(trimmed) else null
            val rootArr = if (trimmed.startsWith("[")) parseJsonArrayOrNull(trimmed) else null

            val candidateArrays: List<Pair<String, JsonArray>> = buildList {
                val handledKeys = HashSet<String>()
                if (rootArr != null) add("web" to rootArr)
                if (rootObj != null) {
                    listOf("tagGroups", "groups", "categories", "tagsConfig", "items", "data").forEach { key ->
                        rootObj.jArr(key)?.let {
                            handledKeys.add(key)
                            add(key to it)
                        }
                    }
                    // Map-style object: { "region": [ ... ], "age": [ ... ] }
                    rootObj.entries.forEach { (k, v) ->
                        if (k in handledKeys) return@forEach
                        if (v is JsonArray && v.isNotEmpty()) {
                            add(k to v)
                        } else if (v is JsonObject) {
                            v.jArr("tags")?.let { add((v.jStr("name").ifBlank { v.jStr("title").ifBlank { k } }) to it) }
                            v.jArr("items")?.let { add((v.jStr("name").ifBlank { v.jStr("title").ifBlank { k } }) to it) }
                        }
                    }
                }
            }

            val flatTags = mutableListOf<VodStripchatTagOption>()
            val seenGroupIds = HashSet<String>()
            for ((fallbackTitle, arr) in candidateArrays) {
                var parsedSubgroup = false
                for (el in arr) {
                    val obj = el as? JsonObject ?: continue
                    val nestedTags = obj.jArr("tags") ?: obj.jArr("items")
                    if (nestedTags != null) {
                        parsedSubgroup = true
                        val gTitle = obj.jStr("title").ifBlank { obj.jStr("label").ifBlank { obj.jStr("name").ifBlank { fallbackTitle } } }
                        val gId = slugifyTag(obj.jStr("id").ifBlank { obj.jStr("slug").ifBlank { gTitle } })
                        val opts = parseTagOptionsArray(nestedTags)
                        if (opts.isNotEmpty() && seenGroupIds.add(gId)) {
                            groupsOut.add(VodStripchatTagGroup(id = gId, title = prettifyGroupTitle(gTitle), tags = opts.take(36)))
                        }
                    }
                }
                if (!parsedSubgroup) {
                    val opts = parseTagOptionsArray(arr)
                    if (opts.isNotEmpty()) {
                        val gId = slugifyTag(fallbackTitle)
                        if (fallbackTitle != "web" && fallbackTitle != "tags" && fallbackTitle != "items" && seenGroupIds.add(gId)) {
                            groupsOut.add(VodStripchatTagGroup(id = gId, title = prettifyGroupTitle(fallbackTitle), tags = opts.take(36)))
                        } else {
                            flatTags.addAll(opts)
                        }
                    }
                }
            }
            if (flatTags.isNotEmpty() && groupsOut.isEmpty()) {
                groupsOut.add(
                    VodStripchatTagGroup(
                        id = "web_tags",
                        title = "Danh mục từ trang web",
                        tags = flatTags.distinctBy { it.slug }.take(40)
                    )
                )
            }
            return groupsOut
        }

        internal fun parseSiteFilterGroupsFromHtml(html: String): List<VodStripchatTagGroup> {
            val state = extractPreloadedState(html) ?: return emptyList()
            val out = mutableListOf<VodStripchatTagGroup>()
            listOf("tagGroups", "tags", "categories", "sidebar").forEach { k ->
                val el = state[k] ?: return@forEach
                out.addAll(parseSiteFilterGroupsJson(el.toString()))
            }
            if (out.isEmpty()) {
                val blocks = state.jArr("blocks") ?: state.jObj("tagPage")?.jArr("models")
                if (blocks != null) {
                    out.addAll(extractTopTagGroupFromModelsJson(state.toString()))
                }
            }
            return out.distinctBy { it.id }
        }

        private fun extractTopTagGroupFromModelsJson(rawJson: String): List<VodStripchatTagGroup> {
            val root = parseJsonObjectOrNull(rawJson) ?: return emptyList()
            val freq = LinkedHashMap<String, Int>()
            fun countModelTags(model: JsonObject) {
                extractTagStrings(model.jArr("tags")).forEach { t ->
                    val s = slugifyTag(t)
                    if (s.length >= 2) freq[s] = (freq[s] ?: 0) + 1
                }
            }
            root.jArr("models")?.forEach { (it as? JsonObject)?.let(::countModelTags) }
            root.jArr("blocks")?.forEach { b ->
                (b as? JsonObject)?.jArr("models")?.forEach { (it as? JsonObject)?.let(::countModelTags) }
            }
            root.jObj("tagPage")?.jArr("models")?.forEach { (it as? JsonObject)?.let(::countModelTags) }
            if (freq.isEmpty()) return emptyList()
            val top = freq.entries
                .sortedByDescending { it.value }
                .take(28)
                .map { (slug, cnt) -> VodStripchatTagOption(slug = slug, label = formatTagLabel(slug), count = cnt) }
            return listOf(VodStripchatTagGroup("live_tags", "Tag nổi bật trực tiếp", top))
        }

        private fun mergeWithFallbackGroups(dynamic: List<VodStripchatTagGroup>): List<VodStripchatTagGroup> {
            if (dynamic.isEmpty()) return FALLBACK_FILTER_GROUPS
            val seen = dynamic.mapTo(HashSet()) { it.id }
            return dynamic + FALLBACK_FILTER_GROUPS.filter { it.id !in seen }
        }

        private fun parseTagOptionsArray(arr: JsonArray): List<VodStripchatTagOption> {
            val seen = HashSet<String>()
            return buildList {
                for (el in arr) {
                    when (el) {
                        is JsonPrimitive -> if (el !is JsonNull) {
                            val raw = el.content.trim()
                            val slug = slugifyTag(raw)
                            if (slug.length >= 2 && seen.add(slug)) {
                                add(VodStripchatTagOption(slug, formatTagLabel(raw)))
                            }
                        }
                        is JsonObject -> {
                            val rawSlug = el.jStr("slug").ifBlank { el.jStr("tag").ifBlank { el.jStr("id").ifBlank { el.jStr("name") } } }
                            val slug = slugifyTag(rawSlug)
                            val rawLabel = el.jStr("label").ifBlank { el.jStr("name").ifBlank { el.jStr("title").ifBlank { rawSlug } } }
                            val cnt = el.jInt("count", el.jInt("modelsCount", 0))
                            if (slug.length >= 2 && seen.add(slug)) {
                                add(VodStripchatTagOption(slug, formatTagLabel(rawLabel), cnt))
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

        internal fun parseFavoritesPayload(
            rawText: String,
            origin: String
        ): Pair<String, List<VodFollowedModel>> {
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return "" to emptyList()
            var accountUsername = ""
            val models = LinkedHashMap<String, VodFollowedModel>()

            fun addModel(modelObj: JsonObject) {
                val uObj = modelObj.jObj("user") ?: modelObj.jObj("model") ?: modelObj
                val username = uObj.jStr("username").ifBlank { modelObj.jStr("username") }.trim()
                if (username.isEmpty()) return
                val id = uObj.jStr("id").ifBlank { modelObj.jStr("id") }.trim()
                val avatar = listOf("avatarUrl", "previewUrlThumbSmall", "previewUrlThumbBig")
                    .map { absThumbUrl(uObj.jStr(it).ifBlank { modelObj.jStr(it) }) }
                    .firstOrNull { it.isNotEmpty() }
                    .orEmpty()
                val key = "sc:${username.lowercase(Locale.US)}"
                models[key] = VodFollowedModel(
                    key = key,
                    modelId = id,
                    slug = username,
                    displayName = username,
                    site = "Stripchat",
                    category = if (uObj.jBool("isLive", false) || modelObj.jBool("isLive", false)) "Đang phát trực tiếp" else "",
                    sourceBaseUrl = origin,
                    avatarUrl = avatar,
                    followedLocal = false,
                    followedWeb = true,
                    followedAtMs = System.currentTimeMillis()
                )
            }

            fun absorbJsonObj(root: JsonObject) {
                val uName = root.jObj("user")?.jObj("user")?.jStr("username").orEmpty()
                    .ifBlank { root.jObj("user")?.jStr("username").orEmpty() }
                    .ifBlank { root.jObj("currentUser")?.jStr("username").orEmpty() }
                if (uName.isNotBlank() && accountUsername.isBlank()) accountUsername = uName
                listOf("models", "favorites", "favoriteModels", "myFavorites", "items").forEach { k ->
                    when (val el = root[k]) {
                        is JsonArray -> el.forEach { (it as? JsonObject)?.let(::addModel) }
                        is JsonObject -> {
                            el.jArr("models")?.forEach { (it as? JsonObject)?.let(::addModel) }
                            el.jArr("items")?.forEach { (it as? JsonObject)?.let(::addModel) }
                        }
                        else -> Unit
                    }
                }
                root.jArr("blocks")?.forEach { b ->
                    (b as? JsonObject)?.jArr("models")?.forEach { (it as? JsonObject)?.let(::addModel) }
                }
            }

            // 1. Direct JSON payload
            if (trimmed.startsWith("{")) {
                parseJsonObjectOrNull(trimmed)?.let(::absorbJsonObj)
            } else if (trimmed.startsWith("[")) {
                parseJsonArrayOrNull(trimmed)?.forEach { (it as? JsonObject)?.let(::addModel) }
            } else {
                // 2. Slim marker injected by WebView JS
                val mStart = rawText.indexOf(SC_STATE_MARKER_START)
                if (mStart >= 0) {
                    val jStart = mStart + SC_STATE_MARKER_START.length
                    val mEnd = rawText.indexOf(SC_STATE_MARKER_END, jStart)
                    if (mEnd > jStart) {
                        parseJsonObjectOrNull(rawText.substring(jStart, mEnd))?.let(::absorbJsonObj)
                    }
                }
                // 3. Full window.__PRELOADED_STATE__ inside HTML
                extractPreloadedState(rawText)?.let(::absorbJsonObj)

                // 4. DOM fallback for rendered /favorites page
                if (models.isEmpty()) {
                    HTML_FAV_ANCHOR_REGEX.findAll(rawText).forEach { match ->
                        val slug = match.groupValues[1].trim()
                        val lowerSlug = slug.lowercase(Locale.US)
                        if (lowerSlug in RESERVED_PATHS || lowerSlug.startsWith("index.")) return@forEach
                        val inner = match.groupValues[2]
                        if (!inner.contains("<img", ignoreCase = true)) return@forEach
                        val rawSrc = HTML_IMG_SRC_REGEX.find(inner)?.groupValues?.getOrNull(1).orEmpty()
                        val avatar = absThumbUrl(rawSrc)
                        val key = "sc:$lowerSlug"
                        if (!models.containsKey(key)) {
                            models[key] = VodFollowedModel(
                                key = key,
                                modelId = "",
                                slug = slug,
                                displayName = slug,
                                site = "Stripchat",
                                sourceBaseUrl = origin,
                                avatarUrl = avatar,
                                followedLocal = false,
                                followedWeb = true,
                                followedAtMs = System.currentTimeMillis()
                            )
                        }
                    }
                }
            }
            return accountUsername to models.values.toList()
        }

        internal fun parseModelsArrayJson(rawJson: String, origin: String, page: Int): VodPage {
            val root = parseJsonObjectOrNull(rawJson) ?: return VodPage(emptyList(), page, 1, 0)
            val seen = HashSet<String>()
            val items = mutableListOf<VodItem>()
            fun collect(arr: JsonArray) {
                for (mEl in arr) {
                    val model = mEl as? JsonObject ?: continue
                    val uObj = model.jObj("user") ?: model
                    val username = uObj.jStr("username").ifBlank { model.jStr("username") }.trim()
                    if (username.isEmpty() || !seen.add(username.lowercase(Locale.US))) continue
                    items.add(toVodItem(model, username, origin))
                }
            }
            root.jArr("models")?.let(::collect)
            root.jArr("favorites")?.let(::collect)
            root.jArr("blocks")?.forEach { b ->
                (b as? JsonObject)?.jArr("models")?.let(::collect)
            }
            val total = root.jInt("filteredCount", root.jInt("totalCount", root.jInt("total", items.size)))
                .coerceAtLeast(items.size)
            val pageCount = ((total + MAX_API_LIMIT - 1) / MAX_API_LIMIT).coerceAtLeast(page)
            return VodPage(
                items = items,
                page = page,
                pageCount = if (items.size >= MAX_API_LIMIT) pageCount.coerceAtLeast(page + 1) else page,
                total = total
            )
        }

        internal fun parseBlocksJson(rawJson: String, origin: String): VodPage {
            val root = parseJsonObjectOrNull(rawJson) ?: return VodPage(emptyList(), 1, 1, 0)
            val blocks = root.jArr("blocks") ?: return VodPage(emptyList(), 1, 1, 0)
            val seen = HashSet<String>()
            val items = buildList {
                for (b in blocks) {
                    val models = (b as? JsonObject)?.jArr("models") ?: continue
                    for (mEl in models) {
                        val model = mEl as? JsonObject ?: continue
                        val username = model.jStr("username").trim()
                        if (username.isEmpty() || !seen.add(username.lowercase(Locale.US))) continue
                        add(toVodItem(model, username, origin))
                    }
                }
            }
            return VodPage(items = items, page = 1, pageCount = 1, total = items.size)
        }

        internal fun parseSearchJson(rawJson: String, origin: String): VodPage {
            val groups = parseJsonObjectOrNull(rawJson)?.jObj("groups")
                ?: return VodPage(emptyList(), 1, 1, 0)
            val seen = HashSet<String>()
            val liveList = mutableListOf<VodItem>()
            val offlineList = mutableListOf<VodItem>()
            for ((_, groupEl) in groups) {
                val models = (groupEl as? JsonObject)?.jArr("models") ?: continue
                for (mEl in models) {
                    val model = mEl as? JsonObject ?: continue
                    val username = model.jStr("username").trim()
                    if (username.isEmpty() || !seen.add(username.lowercase(Locale.US))) continue
                    val item = toVodItem(model, username, origin)
                    if (item.categoryName != "Ngoại tuyến") liveList.add(item) else offlineList.add(item)
                }
            }
            val combined = liveList + offlineList
            return VodPage(items = combined, page = 1, pageCount = 1, total = combined.size)
        }

        internal fun parseTagPageHtml(html: String, origin: String): VodPage {
            val state = extractPreloadedState(html) ?: return VodPage(emptyList(), 1, 1, 0)
            val models = state.jObj("tagPage")?.jArr("models") ?: return VodPage(emptyList(), 1, 1, 0)
            val seen = HashSet<String>()
            val items = buildList {
                for (mEl in models) {
                    val model = mEl as? JsonObject ?: continue
                    val username = model.jStr("username").trim()
                    if (username.isEmpty() || !seen.add(username.lowercase(Locale.US))) continue
                    add(toVodItem(model, username, origin))
                }
            }
            return VodPage(items = items, page = 1, pageCount = 1, total = items.size)
        }

        internal fun extractPreloadedState(html: String): JsonObject? {
            val marker = "window.__PRELOADED_STATE__"
            val markerIdx = html.indexOf(marker)
            if (markerIdx < 0) return null
            val start = html.indexOf('{', markerIdx)
            if (start < 0) return null
            var depth = 0
            var inStr = false
            var escaped = false
            for (i in start until html.length) {
                val c = html[i]
                if (inStr) {
                    when {
                        escaped -> escaped = false
                        c == '\\' -> escaped = true
                        c == '"' -> inStr = false
                    }
                } else {
                    when (c) {
                        '"' -> inStr = true
                        '{' -> depth++
                        '}' -> {
                            depth--
                            if (depth == 0) {
                                return parseJsonObjectOrNull(html.substring(start, i + 1))
                            }
                        }
                    }
                }
            }
            return null
        }

        private fun applyLocalFiltersAndSort(
            page: VodPage,
            filter: StripchatFilterState,
            countryTag: String,
            isSearch: Boolean = false
        ): VodPage {
            var list = page.items
            if (countryTag.isNotBlank()) {
                val countryFiltered = list.filter { item ->
                    item.tags.any { it.equals(countryTag, ignoreCase = true) } ||
                        item.area.equals(countryTag, ignoreCase = true) ||
                        (countryTag == "vietnamese" && item.area == "VN") ||
                        (countryTag == "japanese" && item.area == "JP") ||
                        (countryTag == "korean" && item.area == "KR") ||
                        (countryTag == "chinese" && item.area == "CN") ||
                        (countryTag == "thai" && item.area == "TH") ||
                        (countryTag == "american" && item.area == "US") ||
                        (countryTag == "russian" && item.area == "RU") ||
                        (countryTag == "ukrainian" && item.area == "UA") ||
                        (countryTag == "colombian" && item.area == "CO") ||
                        (countryTag == "british" && item.area == "GB") ||
                        (countryTag == "french" && item.area == "FR") ||
                        (countryTag == "german" && item.area == "DE") ||
                        (countryTag == "spanish" && item.area == "ES") ||
                        (countryTag == "brazilian" && item.area == "BR") ||
                        (countryTag == "indian" && item.area == "IN")
                }
                if (countryFiltered.isNotEmpty()) list = countryFiltered
            }
            if (filter.onlyPublic) {
                list = list.filterNot { it.title.startsWith(LOCK_PREFIX) || it.categoryName.startsWith("Phòng khóa") }
            }
            if (filter.onlyHd) {
                val hdOnly = list.filter { isHdItem(it) }
                if (hdOnly.isNotEmpty()) list = hdOnly
            }
            if (!isSearch) {
                list = when (filter.sort) {
                    VodStripchatSort.VIEWERS_DESC -> list.sortedByDescending { parseViewersFromRemarks(it.remarks) }
                    VodStripchatSort.HD_FIRST -> list.sortedWith(
                        compareByDescending<VodItem> { isHdItem(it) }
                            .thenByDescending { parseQualityScoreFromRemarks(it.remarks) }
                            .thenByDescending { parseViewersFromRemarks(it.remarks) }
                    )
                    VodStripchatSort.POPULAR, VodStripchatSort.NEW -> list
                }
            }
            return page.copy(items = list, total = if (page.total > list.size && !filter.onlyPublic && !filter.onlyHd) page.total else list.size)
        }

        private fun isHdItem(item: VodItem): Boolean =
            parseQualityScoreFromRemarks(item.remarks) >= 720 ||
                item.tags.any { it.equals("hd", true) || it.equals("4k", true) }

        private fun parseViewersFromRemarks(remarks: String): Int =
            VIEWERS_REGEX.find(remarks)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        private fun parseQualityScoreFromRemarks(remarks: String): Int {
            val lower = remarks.lowercase(Locale.US)
            if ("4k" in lower || "2160" in lower) return 2160
            return HEIGHT_FROM_TEXT_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        }

        private fun extractTagStrings(arr: JsonArray?): List<String> {
            if (arr == null) return emptyList()
            return arr.mapNotNull { el ->
                when (el) {
                    is JsonPrimitive -> if (el !is JsonNull) el.content.trim().takeIf { it.isNotEmpty() } else null
                    is JsonObject -> el.jStr("slug").ifBlank { el.jStr("name") }.trim().takeIf { it.isNotEmpty() }
                    else -> null
                }
            }
        }

        private fun slugifyTag(raw: String): String =
            raw.trim().lowercase(Locale.US)
                .replace(Regex("[^a-z0-9\\-_]+"), "-")
                .trim('-')

        private fun formatTagLabel(raw: String): String {
            val slug = slugifyTag(raw)
            TAG_VI_LABELS[slug]?.let { return it }
            return raw.trim()
                .replace('-', ' ')
                .replace('_', ' ')
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
        }

        private fun prettifyGroupTitle(raw: String): String = when (raw.trim().lowercase(Locale.US)) {
            "region", "ethnicity", "country", "countries" -> "Quốc gia & Khu vực"
            "age" -> "Độ tuổi"
            "appearance", "body", "bodytype", "hair" -> "Ngoại hình"
            "language", "languages" -> "Ngôn ngữ"
            "popular", "featured", "trending" -> "Phổ biến / Nổi bật"
            "theme", "themes", "features", "kinks", "specifics" -> "Chủ đề & Tính năng"
            else -> formatTagLabel(raw)
        }

        private fun extractCookieValue(cookieHeader: String, name: String): String {
            cookieHeader.split(';').forEach { pair ->
                val t = pair.trim()
                val eq = t.indexOf('=')
                if (eq > 0 && t.substring(0, eq).trim().equals(name, ignoreCase = true)) {
                    return t.substring(eq + 1).trim()
                }
            }
            return ""
        }

        private fun formatLiveRemarks(
            locked: Boolean,
            live: Boolean,
            viewers: Int,
            qualityHint: String
        ): String = buildList {
            when {
                locked -> add("$LOCK_PREFIX Khóa")
                live -> add("LIVE")
                else -> add("OFF")
            }
            if (viewers > 0) add("$viewers xem")
            if (qualityHint.isNotEmpty() && !qualityHint.contains("blurred", ignoreCase = true)) {
                add(qualityHint)
            }
        }.joinToString(" • ")

        private fun toVodItem(model: JsonObject, username: String, origin: String): VodItem {
            val uObj = model.jObj("user") ?: model
            val status = statusOf(uObj).ifBlank { statusOf(model) }
            val locked = isLockedStatus(status)
            val live = model.jBool("isLive", false) ||
                uObj.jBool("isLive", false) ||
                status.equals("public", ignoreCase = true) ||
                locked
            val thumb = listOf("previewUrlThumbSmall", "previewUrlThumbBig", "avatarUrl")
                .map { absThumbUrl(model.jStr(it).ifBlank { uObj.jStr(it) }) }
                .firstOrNull { it.isNotEmpty() }
                .orEmpty()
            val viewers = model.jInt("viewersCount", uObj.jInt("viewersCount", 0))
            val bestPreset = (model.jArr("presets") ?: uObj.jArr("presets"))
                ?.mapNotNull { el ->
                    (el as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim()?.takeIf {
                        it.isNotEmpty() && !it.contains("blurred", ignoreCase = true)
                    }
                }
                ?.maxByOrNull { preset ->
                    when {
                        preset.contains("4k", true) || preset.contains("2160") -> 2160
                        preset.contains("source", true) -> 1080
                        else -> HEIGHT_FROM_TEXT_REGEX.find(preset)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    }
                }
                .orEmpty()
            val tags = extractTagStrings(model.jArr("tags") ?: uObj.jArr("tags")).take(8)
            val remarks = formatLiveRemarks(locked, live, viewers, bestPreset)
            val categoryName = when {
                locked -> "Phòng khóa ($status)"
                live -> "Đang phát trực tiếp"
                else -> "Ngoại tuyến"
            }

            return VodItem(
                id = "$ITEM_ID_PREFIX$username",
                sourceMode = VodSourceMode.CUSTOM_MACCMS,
                title = if (locked) "$LOCK_PREFIX $username" else username,
                posterUrl = thumb,
                area = model.jStr("country").ifBlank { uObj.jStr("country") }.trim().uppercase(Locale.US),
                categoryName = categoryName,
                remarks = remarks,
                siteName = "Stripchat",
                tags = tags,
                referer = "$origin/$username",
                modelId = model.jStr("id").ifBlank { uObj.jStr("id") }.trim(),
                modelSlug = username
            )
        }
    }
}
