package com.quangln.tv.core.vod

import com.quangln.tv.core.player.VodStreamHttpUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

class VodRepository {

    private val protocolCache = ConcurrentHashMap<String, CustomVodProtocol>()
    private val stremioManifestCache = ConcurrentHashMap<String, JSONObject>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val wpRestAdapter by lazy { VodWpRestAdapter(client) }
    private val webPageResolver by lazy { VodWebPageResolver(client) }
    private val liveCamRipsAdapter by lazy { VodLiveCamRipsAdapter(client) }
    private val videoLibraryAdapter by lazy { VodVideoLibraryAdapter(client) }
    private val pornhubAdapter by lazy { VodPornhubAdapter(client) }
    private val stripchatAdapter by lazy { VodStripchatAdapter(client) }
    private val pimpBunnyAdapter by lazy { VodPimpBunnyAdapter(client) }

    fun isHtmlNativeSource(source: VodApiSource?): Boolean =
        source != null && VodLiveCamRipsAdapter.isLiveCamRipsUrl(source.baseUrl)

    fun isVideoLibrarySource(source: VodApiSource?): Boolean {
        if (source == null) return false
        return VodVideoLibraryAdapter.isVideoLibraryUrl(source.baseUrl) ||
            protocolCache[normalizeBaseUrl(source.baseUrl)] == CustomVodProtocol.VIDEO_LIBRARY_REST
    }

    fun isStripchatSource(source: VodApiSource?): Boolean =
        source != null && VodStripchatAdapter.isStripchatUrl(source.baseUrl)

    fun isPimpBunnySource(source: VodApiSource?): Boolean =
        source != null && VodPimpBunnyAdapter.isPimpBunnyUrl(source.baseUrl)

    suspend fun fetchPimpBunnyModels(
        baseUrl: String,
        modelType: VodPimpBunnyModelType = VodPimpBunnyModelType.VERIFIED,
        page: Int = 1
    ): List<VodFollowedModel> = withContext(Dispatchers.IO) {
        runCatching { pimpBunnyAdapter.fetchModels(normalizeBaseUrl(baseUrl), modelType, page) }
            .getOrDefault(emptyList())
    }

    suspend fun searchPimpBunnyModels(baseUrl: String, query: String): List<VodFollowedModel> =
        withContext(Dispatchers.IO) {
            runCatching { pimpBunnyAdapter.searchModels(normalizeBaseUrl(baseUrl), query) }
                .getOrDefault(emptyList())
        }

    suspend fun fetchPimpBunnyPopularTags(baseUrl: String): List<VodFacetOption> =
        withContext(Dispatchers.IO) {
            runCatching { pimpBunnyAdapter.fetchPopularTags(normalizeBaseUrl(baseUrl)) }
                .getOrDefault(emptyList())
        }

    suspend fun syncPimpBunnyAccount(
        baseUrl: String,
        capturedHtml: String? = null,
        capturedPageUrl: String? = null
    ): PimpBunnyAccountSyncResult = withContext(Dispatchers.IO) {
        runCatching {
            pimpBunnyAdapter.syncAccountData(normalizeBaseUrl(baseUrl), capturedHtml, capturedPageUrl)
        }.getOrElse { err ->
            PimpBunnyAccountSyncResult(loggedIn = false, message = err.message ?: "Không đồng bộ được tài khoản")
        }
    }

    suspend fun fetchPimpBunnyAccountFeed(
        baseUrl: String,
        section: String,
        models: List<VodFollowedModel>
    ): Result<List<VodItem>> = withContext(Dispatchers.IO) {
        runCatching { pimpBunnyAdapter.fetchAccountSectionVideos(normalizeBaseUrl(baseUrl), section, models) }
    }

    suspend fun togglePimpBunnyWebSubscribe(baseUrl: String, modelId: String, subscribe: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            runCatching { pimpBunnyAdapter.toggleWebSubscribeModel(normalizeBaseUrl(baseUrl), modelId, subscribe) }
                .getOrDefault(false)
        }

    suspend fun togglePimpBunnyWebFavorite(baseUrl: String, videoId: String, favorite: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            runCatching { pimpBunnyAdapter.toggleWebFavoriteVideo(normalizeBaseUrl(baseUrl), videoId, favorite) }
                .getOrDefault(false)
        }

    suspend fun fetchStripchatFilterGroups(
        baseUrl: String,
        primaryTag: String = "girls"
    ): List<VodStripchatTagGroup> = withContext(Dispatchers.IO) {
        runCatching { stripchatAdapter.fetchSiteFilterGroups(normalizeBaseUrl(baseUrl), primaryTag) }
            .getOrDefault(emptyList())
    }

    suspend fun syncStripchatWebFollowing(
        baseUrl: String,
        capturedHtml: String? = null,
        capturedPageUrl: String? = null
    ): WebFollowSyncResult = withContext(Dispatchers.IO) {
        runCatching {
            stripchatAdapter.syncWebFollowedModels(
                rawUrl = normalizeBaseUrl(baseUrl),
                capturedHtml = capturedHtml,
                capturedPageUrl = capturedPageUrl
            )
        }.getOrElse { err ->
            WebFollowSyncResult(loggedIn = false, message = err.message ?: "Không đồng bộ được tài khoản")
        }
    }

    suspend fun fetchStripchatFollowingFeed(
        baseUrl: String,
        models: List<VodFollowedModel>
    ): Result<List<VodItem>> = withContext(Dispatchers.IO) {
        runCatching { stripchatAdapter.fetchFollowedLiveFeed(normalizeBaseUrl(baseUrl), models) }
    }

    suspend fun fetchVideoLibraryFacets(
        baseUrl: String
    ): Triple<List<VodFacetOption>, List<VodFacetOption>, List<VodFacetOption>> = withContext(Dispatchers.IO) {
        val clean = normalizeBaseUrl(baseUrl)
        coroutineScope {
            val actorsDef = async { runCatching { videoLibraryAdapter.fetchActors(clean) }.getOrDefault(emptyList()) }
            val channelsDef = async { runCatching { videoLibraryAdapter.fetchChannels(clean) }.getOrDefault(emptyList()) }
            val networksDef = async { runCatching { videoLibraryAdapter.fetchNetworks(clean) }.getOrDefault(emptyList()) }
            Triple(actorsDef.await(), channelsDef.await(), networksDef.await())
        }
    }

    suspend fun searchVideoLibraryActors(baseUrl: String, query: String): List<VodFacetOption> =
        withContext(Dispatchers.IO) {
            runCatching { videoLibraryAdapter.fetchActors(normalizeBaseUrl(baseUrl), query = query) }
                .getOrDefault(emptyList())
        }

    suspend fun fetchLiveCamRipsModels(baseUrl: String, page: Int = 1): Result<List<VodFollowedModel>> =
        withContext(Dispatchers.IO) {
            runCatching { liveCamRipsAdapter.fetchDiscoverModels(normalizeBaseUrl(baseUrl), page) }
        }

    suspend fun fetchLiveCamRipsModelsPage(baseUrl: String, page: Int = 1): Result<DiscoverModelsPage> =
        withContext(Dispatchers.IO) {
            runCatching { liveCamRipsAdapter.fetchDiscoverModelsPage(normalizeBaseUrl(baseUrl), page) }
        }

    suspend fun searchLiveCamRipsModels(baseUrl: String, query: String): Result<List<VodFollowedModel>> =
        withContext(Dispatchers.IO) {
            runCatching { liveCamRipsAdapter.searchModels(normalizeBaseUrl(baseUrl), query) }
        }

    suspend fun fetchLiveCamRipsFollowingFeed(
        baseUrl: String,
        models: List<VodFollowedModel>,
        filterModelId: String? = null
    ): Result<List<VodItem>> = withContext(Dispatchers.IO) {
        runCatching { liveCamRipsAdapter.fetchFollowingFeed(normalizeBaseUrl(baseUrl), models, filterModelId) }
    }

    suspend fun fetchLiveCamRipsModelVideosPage(
        baseUrl: String,
        model: VodFollowedModel,
        page: Int = 1,
        nextPageUrl: String? = null,
        previousHtmlHash: Int? = null
    ): Result<ModelVideosPage> = withContext(Dispatchers.IO) {
        runCatching {
            liveCamRipsAdapter.fetchModelVideosPage(
                baseUrl = normalizeBaseUrl(baseUrl),
                model = model,
                page = page,
                nextPageUrl = nextPageUrl,
                previousHtmlHash = previousHtmlHash
            )
        }
    }

    suspend fun fetchLiveCamRipsWebFollowingPage(
        baseUrl: String,
        followingUrl: String,
        page: Int = 1,
        nextPageUrl: String? = null,
        previousHtmlHash: Int? = null
    ): Result<FollowingFeedPage> = withContext(Dispatchers.IO) {
        runCatching {
            liveCamRipsAdapter.fetchWebFollowingFeedPage(
                baseUrl = normalizeBaseUrl(baseUrl),
                followingUrl = followingUrl,
                page = page,
                nextPageUrl = nextPageUrl,
                previousHtmlHash = previousHtmlHash
            )
        }
    }

    suspend fun scanLiveCamRipsFollowingBatch(
        baseUrl: String,
        followingUrl: String,
        startPage: Int,
        batchSize: Int = 5
    ): Result<Pair<List<VodFollowedModel>, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            liveCamRipsAdapter.scanFollowingModelsBatch(
                baseUrl = normalizeBaseUrl(baseUrl),
                followingUrl = followingUrl,
                startPage = startPage,
                batchSize = batchSize
            )
        }
    }

    suspend fun syncLiveCamRipsWebFollowing(
        baseUrl: String,
        customFollowingUrl: String? = null,
        capturedHtml: String? = null,
        capturedPageUrl: String? = null
    ): WebFollowSyncResult = withContext(Dispatchers.IO) {
        liveCamRipsAdapter.syncWebFollowedModels(normalizeBaseUrl(baseUrl), customFollowingUrl, capturedHtml, capturedPageUrl)
    }

    suspend fun toggleLiveCamRipsWebFollow(
        baseUrl: String,
        modelId: String,
        slug: String,
        follow: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        liveCamRipsAdapter.toggleWebFollowInteraction(normalizeBaseUrl(baseUrl), modelId, slug, follow)
    }

    fun isWebSpaHint(protocolHint: String): Boolean {
        val norm = protocolHint.trim().lowercase(Locale.US)
        return norm == "webview" || norm == "web_spa" || norm == "web-spa" || norm == "spa"
    }

    fun isWebSpaSource(source: VodApiSource?): Boolean {
        if (source == null) return false
        if (VodLiveCamRipsAdapter.isLiveCamRipsUrl(source.baseUrl)) return false
        if (VodVideoLibraryAdapter.isVideoLibraryUrl(source.baseUrl)) return false
        if (VodPornhubAdapter.isPornhubUrl(source.baseUrl)) return false
        if (VodStripchatAdapter.isStripchatUrl(source.baseUrl)) return false
        if (VodPimpBunnyAdapter.isPimpBunnyUrl(source.baseUrl)) return false
        if (isWebSpaHint(source.protocolHint)) return true
        return protocolCache[normalizeBaseUrl(source.baseUrl)] == CustomVodProtocol.WEB_SPA
    }

    suspend fun resolveWebSpaDetail(source: VodApiSource, detailUrl: String): VodItem = withContext(Dispatchers.IO) {
        val resolved = webPageResolver.resolveUrl(detailUrl)
        val episodes = resolved.map { play ->
            when (play) {
                is WebResolvedPlay.Direct -> VodEpisode(
                    label = play.label,
                    url = play.url,
                    streamType = play.streamType,
                    headers = if (!play.referer.isNullOrBlank()) mapOf("Referer" to play.referer) else emptyMap(),
                    skipDefaultReferer = true
                )
                is WebResolvedPlay.Embed -> VodEpisode(
                    label = play.label,
                    url = play.url,
                    streamType = "embed",
                    headers = if (!play.referer.isNullOrBlank()) mapOf("Referer" to play.referer) else emptyMap(),
                    skipDefaultReferer = true
                )
            }
        }
        val title = VodWebPageResolver.titleFromUrl(detailUrl, source.name)
        VodItem(
            id = "spa_${detailUrl.hashCode().toUInt()}",
            sourceMode = VodSourceMode.CUSTOM_MACCMS,
            title = title,
            posterUrl = "",
            categoryName = source.name,
            remarks = if (episodes.any { !it.isEmbed }) "Direct HLS" else "",
            episodes = episodes,
            referer = detailUrl,
            sourceId = source.id,
            sourceName = source.name,
            sourceBaseUrl = source.baseUrl
        )
    }

    fun detectProtocolLabelSync(rawUrl: String): String {
        val lower = rawUrl.trim().lowercase(Locale.US)
        return when {
            VodLiveCamRipsAdapter.isLiveCamRipsUrl(lower) -> "HTML Native"
            VodVideoLibraryAdapter.isVideoLibraryUrl(lower) -> "VideoAPI"
            VodPornhubAdapter.isPornhubUrl(lower) -> "Direct HLS"
            VodStripchatAdapter.isStripchatUrl(lower) -> "Live Cam"
            VodPimpBunnyAdapter.isPimpBunnyUrl(lower) -> "Direct MP4"
            "/wp-json" in lower -> "WP-REST"
            "manifest.json" in lower || "stremio" in lower -> "Stremio"
            "nguonc" in lower || "/api/films" in lower || "/api/film" in lower -> "NguonC"
            "phimapi.com" in lower -> "KKPhim"
            "ophim" in lower -> "OPhim"
            "provide/vod" in lower || "api.php" in lower || "ac=" in lower -> "MacCMS"
            else -> ""
        }
    }

    private fun probeHttpRaw(url: String): Triple<Int, String, String> = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", VodWebPageResolver.MOBILE_CHROME_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
            .build()
        client.newCall(req).execute().use { resp ->
            val code = resp.code
            val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
            val body = resp.body?.string().orEmpty().take(4096)
            Triple(code, contentType, body)
        }
    }.getOrDefault(Triple(0, "", ""))

    suspend fun probeSource(source: VodApiSource): VodSourceHealth = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        if (VodLiveCamRipsAdapter.isLiveCamRipsUrl(source.baseUrl)) {
            val clean = normalizeBaseUrl(source.baseUrl)
            protocolCache[clean] = CustomVodProtocol.LIVECAMRIPS_HTML
            return@withContext try {
                val page = liveCamRipsAdapter.fetchList(clean, 1, "Featured", "")
                val ping = (System.currentTimeMillis() - started).toInt().coerceAtLeast(1)
                VodSourceHealth(
                    sourceId = source.id,
                    status = if (ping <= 1500) VodHealthStatus.ALIVE else VodHealthStatus.SLOW,
                    pingMs = ping,
                    protocolLabel = "HTML Native",
                    totalItems = page.total.coerceAtLeast(page.items.size),
                    categoryCount = liveCamRipsAdapter.categories().size,
                    checkedAtMs = System.currentTimeMillis(),
                    isAdultSampled = true
                )
            } catch (_: LiveCamRipsSessionRequiredException) {
                val ping = (System.currentTimeMillis() - started).toInt().coerceAtLeast(1)
                VodSourceHealth(
                    sourceId = source.id,
                    status = VodHealthStatus.ALIVE,
                    pingMs = ping,
                    protocolLabel = "HTML Native",
                    categoryCount = liveCamRipsAdapter.categories().size,
                    checkedAtMs = System.currentTimeMillis(),
                    isAdultSampled = true
                )
            } catch (err: Throwable) {
                VodSourceHealth(
                    sourceId = source.id,
                    status = VodHealthStatus.ERROR,
                    pingMs = -1,
                    protocolLabel = "HTML Native",
                    errorMessage = err.message ?: "Không kết nối được nguồn HTML",
                    checkedAtMs = System.currentTimeMillis(),
                    isAdultSampled = true
                )
            }
        }
        if (isWebSpaHint(source.protocolHint)) {
            val (code, contentType, body) = probeHttpRaw(normalizeBaseUrl(source.baseUrl))
            val lowerBody = body.lowercase(Locale.US)
            val looksHtml = "text/html" in contentType || "<!doctype" in lowerBody || "<html" in lowerBody
            val ok = code in 200..299 || ((code == 403 || code == 503) && looksHtml)
            val ping = (System.currentTimeMillis() - started).toInt().coerceAtLeast(1)
            if (ok) {
                protocolCache[normalizeBaseUrl(source.baseUrl)] = CustomVodProtocol.WEB_SPA
                return@withContext VodSourceHealth(
                    sourceId = source.id,
                    status = if (ping <= 1200) VodHealthStatus.ALIVE else VodHealthStatus.SLOW,
                    pingMs = ping,
                    protocolLabel = "WebView",
                    checkedAtMs = System.currentTimeMillis(),
                    isAdultSampled = VodAdultContentFilter.isAdultSource(source) || VodAdultContentFilter.isAdultUrl(source.baseUrl)
                )
            }
            return@withContext VodSourceHealth(
                sourceId = source.id,
                status = VodHealthStatus.ERROR,
                pingMs = -1,
                protocolLabel = "WebView",
                errorMessage = if (code > 0) "Trang web trả về HTTP $code" else "Không mở được trang web nguồn",
                checkedAtMs = System.currentTimeMillis()
            )
        }
        val syncTag = detectProtocolLabelSync(source.baseUrl)
        val result = fetchCustomList(source.baseUrl, 1, "all", "")
        val ping = (System.currentTimeMillis() - started).toInt().coerceAtLeast(1)
        result.fold(
            onSuccess = { page ->
                val detectedProto = protocolCache[normalizeBaseUrl(source.baseUrl)]
                val protoLabel = syncTag.ifBlank {
                    when (detectedProto) {
                        CustomVodProtocol.NGUONC_REST -> "NguonC"
                        CustomVodProtocol.KKPHIM_REST -> "KKPhim"
                        CustomVodProtocol.MACCMS -> "MacCMS"
                        CustomVodProtocol.STREMIO_ADDON -> "Stremio"
                        CustomVodProtocol.WP_REST -> "WP-REST"
                        CustomVodProtocol.WEB_SPA -> "WebView"
                        CustomVodProtocol.LIVECAMRIPS_HTML -> "HTML Native"
                        CustomVodProtocol.VIDEO_LIBRARY_REST -> "VideoAPI"
                        CustomVodProtocol.PORNHUB_HTML -> "Direct HLS"
                        CustomVodProtocol.STRIPCHAT_LIVE -> "Live Cam"
                        CustomVodProtocol.PIMPBUNNY_ASTRO -> "Direct MP4"
                        null -> "REST"
                    }
                }
                val resolvedCats = if (page.dynamicCategories.size > 1) {
                    page.dynamicCategories
                } else {
                    fetchCustomCategories(source.baseUrl).getOrNull().orEmpty()
                }
                if (page.items.isEmpty() && page.total == 0 && resolvedCats.size <= 1 &&
                    detectedProto != CustomVodProtocol.STREMIO_ADDON
                ) {
                    val errMsg = if (detectedProto == CustomVodProtocol.WEB_SPA) {
                        "Trang HTML không có API phim — hãy bật chế độ WebView"
                    } else {
                        "Nguồn không trả về danh sách phim"
                    }
                    return@fold VodSourceHealth(
                        sourceId = source.id,
                        status = VodHealthStatus.ERROR,
                        pingMs = -1,
                        protocolLabel = protoLabel,
                        errorMessage = errMsg,
                        checkedAtMs = System.currentTimeMillis(),
                        isAdultSampled = detectedProto == CustomVodProtocol.VIDEO_LIBRARY_REST ||
                            detectedProto == CustomVodProtocol.PORNHUB_HTML ||
                            detectedProto == CustomVodProtocol.STRIPCHAT_LIVE ||
                            detectedProto == CustomVodProtocol.PIMPBUNNY_ASTRO ||
                            VodAdultContentFilter.isAdultUrl(source.baseUrl)
                    )
                }
                val isAdultProbe = detectedProto == CustomVodProtocol.VIDEO_LIBRARY_REST ||
                    detectedProto == CustomVodProtocol.PORNHUB_HTML ||
                    detectedProto == CustomVodProtocol.STRIPCHAT_LIVE ||
                    detectedProto == CustomVodProtocol.PIMPBUNNY_ASTRO ||
                    VodAdultContentFilter.isAdultUrl(source.baseUrl) ||
                    VodAdultContentFilter.isPagePredominantlyAdult(resolvedCats, page.items)
                VodSourceHealth(
                    sourceId = source.id,
                    status = if (ping <= 950) VodHealthStatus.ALIVE else VodHealthStatus.SLOW,
                    pingMs = ping,
                    protocolLabel = protoLabel,
                    totalItems = page.total.coerceAtLeast(page.items.size),
                    categoryCount = resolvedCats.size,
                    checkedAtMs = System.currentTimeMillis(),
                    isAdultSampled = isAdultProbe
                )
            },
            onFailure = { err ->
                VodSourceHealth(
                    sourceId = source.id,
                    status = VodHealthStatus.ERROR,
                    pingMs = -1,
                    protocolLabel = syncTag.ifBlank { "API" },
                    errorMessage = err.message ?: "Không kết nối được",
                    checkedAtMs = System.currentTimeMillis()
                )
            }
        )
    }

    suspend fun probeUrl(rawUrl: String): VodUrlProbeResult = withContext(Dispatchers.IO) {
        val clean = rawUrl.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            return@withContext VodUrlProbeResult(
                url = clean,
                ok = false,
                protocolLabel = "",
                suggestedName = "",
                errorMessage = "URL phải bắt đầu bằng http:// hoặc https://"
            )
        }
        val lowerClean = clean.lowercase(Locale.US)
        val looksLikeRepo = lowerClean.endsWith("repo.json") || "vod_repo" in lowerClean
        if (looksLikeRepo) {
            val started = System.currentTimeMillis()
            val repoRes = fetchVodRepoPreview(clean)
            val ping = (System.currentTimeMillis() - started).toInt().coerceAtLeast(1)
            return@withContext repoRes.fold(
                onSuccess = { preview ->
                    VodUrlProbeResult(
                        url = clean,
                        ok = true,
                        protocolLabel = "Repo JSON",
                        suggestedName = preview.repoName,
                        pingMs = ping,
                        totalItems = preview.entries.size,
                        suggestedGroupId = VodSourceGroup.CUSTOM.id,
                        isRepoUrl = true
                    )
                },
                onFailure = { err ->
                    VodUrlProbeResult(
                        url = clean,
                        ok = false,
                        protocolLabel = "Repo",
                        suggestedName = "",
                        errorMessage = err.message ?: "Không đọc được file Repo JSON",
                        suggestedGroupId = VodSourceGroup.CUSTOM.id,
                        isRepoUrl = true
                    )
                }
            )
        }

        val temp = VodApiSource(id = "probe_tmp", name = "", baseUrl = clean)
        val health = probeSource(temp)
        val host = runCatching { URI(clean).host.orEmpty() }.getOrDefault("")
            .removePrefix("www.")
        val manifestTitle = if (health.protocolLabel == "Stremio") {
            val root = normalizeStremioRoot(clean)
            stremioManifestCache[root]?.let { optCleanString(it, "name") }.orEmpty()
        } else {
            ""
        }
        val stremioConfigRequired = if (health.protocolLabel == "Stremio") {
            val root = normalizeStremioRoot(clean)
            isStremioConfigRequired(stremioManifestCache[root])
        } else {
            false
        }
        val suggested = when {
            manifestTitle.isNotBlank() -> manifestTitle
            VodPornhubAdapter.isPornhubUrl(clean) -> "Pornhub"
            VodStripchatAdapter.isStripchatUrl(clean) -> "Stripchat (Live)"
            "pornapi." in host.lowercase(Locale.US) -> "Pimp Bunny (VideoAPI)"
            health.protocolLabel == "WP-REST" -> wpRestAdapter.fetchSiteTitle(clean).ifBlank {
                host.substringBefore('.').replaceFirstChar { it.uppercaseChar() }.ifBlank { "WP-REST" }
            }
            health.protocolLabel == "NguonC" -> "Nguồn C (NguonC)"
            health.protocolLabel == "KKPhim" -> "KKPhim"
            health.protocolLabel == "OPhim" -> "OPhim"
            else -> host.substringBefore('.').replaceFirstChar { it.uppercaseChar() }.ifBlank { "API Phim" }
        }
        val suggestedGroup = when {
            health.isAdultSampled -> VodSourceGroup.ADULT18.id
            health.protocolLabel == "Stremio" -> VodSourceGroup.ADDON.id
            else -> VodSourceGroup.inferForUrl(clean).id
        }
        val finalErrorMsg = if (stremioConfigRequired) {
            "Addon yêu cầu cấu hình trước trên trang của addon rồi dán link manifest.json đã cấu hình"
        } else {
            health.errorMessage
        }
        VodUrlProbeResult(
            url = clean,
            ok = !stremioConfigRequired && (health.status == VodHealthStatus.ALIVE || health.status == VodHealthStatus.SLOW),
            protocolLabel = health.protocolLabel,
            suggestedName = suggested,
            pingMs = health.pingMs,
            totalItems = health.totalItems,
            categoryCount = health.categoryCount,
            errorMessage = finalErrorMsg,
            suggestedGroupId = suggestedGroup,
            isAdultDetected = health.isAdultSampled
        )
    }

    suspend fun fetchVodRepoPreview(rawRepoUrl: String): Result<VodRepoPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = rawRepoUrl.trim()
            if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
                error("URL Repo phải bắt đầu bằng http:// hoặc https://")
            }
            val body = executeGet(clean, clean).trim()
            if (!body.startsWith("{")) {
                error("URL Repo không trả về dữ liệu JSON hợp lệ")
            }
            val root = JSONObject(body)
            if (
                root.has("pluginLists") ||
                body.contains(".cs3", ignoreCase = true) ||
                (body.contains("cloudstream", ignoreCase = true) && !root.has("sources"))
            ) {
                error("Repo CloudStream (.cs3) dùng bytecode DEX không tương thích chuẩn HTTP JSON thuần. Hãy dùng vod_repo.json hoặc Stremio manifest.json.")
            }
            val host = runCatching { URI(clean).host.orEmpty() }.getOrDefault("")
                .removePrefix("www.")
                .ifBlank { "Kho VOD" }

            // Support pasting a Stremio manifest.json directly into the Repo importer
            if (!root.has("sources") && root.has("catalogs") && root.has("id")) {
                val addonName = optCleanString(root, "name").ifBlank { host }
                stremioManifestCache[normalizeStremioRoot(clean)] = root
                return@runCatching VodRepoPreview(
                    repoName = addonName,
                    repoUrl = clean,
                    entries = listOf(
                        VodRepoSourceEntry(
                            name = addonName,
                            baseUrl = clean,
                            groupId = VodSourceGroup.ADDON.id,
                            protocolLabel = "Stremio",
                            tags = listOf("HTTP Addon")
                        )
                    )
                )
            }

            // Support Vietnam WebView survey JSON schema (B_lay_duoc_stream_truc_tiep + A_phai_dung_webview)
            if (!root.has("sources") && !root.has("items") &&
                (root.has("A_phai_dung_webview") || root.has("B_lay_duoc_stream_truc_tiep"))
            ) {
                val parsedEntries = mutableListOf<VodRepoSourceEntry>()
                val directArr = root.optJSONArray("B_lay_duoc_stream_truc_tiep") ?: JSONArray()
                for (i in 0 until directArr.length()) {
                    val o = directArr.optJSONObject(i) ?: continue
                    val rawHost = optCleanString(o, "host").removePrefix("https://").removePrefix("http://").trim().trimEnd('/')
                    if (rawHost.isBlank()) continue
                    val apiUrl = optCleanString(o, "api").trim()
                    val isWp = "/wp-json" in apiUrl.lowercase(Locale.US)
                    val baseUrl = "https://$rawHost"
                    val name = optCleanString(o, "ten").ifBlank { rawHost }
                    val tags = buildList {
                        if (isWp) add("WP-REST") else add("Direct HLS")
                        add("18+")
                    }
                    parsedEntries += VodRepoSourceEntry(
                        name = name,
                        baseUrl = baseUrl,
                        groupId = VodSourceGroup.ADULT18.id,
                        protocolLabel = if (isWp) "WP-REST" else "WebView",
                        tags = tags
                    )
                }
                val webArr = root.optJSONArray("A_phai_dung_webview") ?: JSONArray()
                for (i in 0 until webArr.length()) {
                    val o = webArr.optJSONObject(i) ?: continue
                    val rawHost = optCleanString(o, "host").removePrefix("https://").removePrefix("http://").trim().trimEnd('/')
                    if (rawHost.isBlank()) continue
                    val baseUrl = "https://$rawHost"
                    val name = optCleanString(o, "ten").ifBlank { rawHost }
                    val player = optCleanString(o, "player").take(24)
                    val tags = buildList {
                        add("WebView")
                        if (player.isNotBlank()) add(player)
                        add("18+")
                    }
                    parsedEntries += VodRepoSourceEntry(
                        name = name,
                        baseUrl = baseUrl,
                        groupId = VodSourceGroup.ADULT18.id,
                        protocolLabel = "WebView",
                        tags = tags
                    )
                }
                val deduped = parsedEntries.distinctBy { it.baseUrl.lowercase(Locale.US) }
                if (deduped.isEmpty()) {
                    error("File JSON WebView chưa có host hợp lệ nào")
                }
                val repoName = optCleanString(root, "ten")
                    .ifBlank { optCleanString(root, "repoName") }
                    .ifBlank { host }
                return@runCatching VodRepoPreview(repoName = repoName, repoUrl = clean, entries = deduped)
            }

            val arr = root.optJSONArray("sources") ?: root.optJSONArray("items") ?: JSONArray()
            val entries = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val rawSourceUrl = optCleanString(o, "baseUrl").ifBlank { optCleanString(o, "url") }
                        .trim().trimEnd('/')
                    if (!rawSourceUrl.startsWith("http://") && !rawSourceUrl.startsWith("https://")) continue
                    if (rawSourceUrl.contains("archive.org", ignoreCase = true)) continue
                    val srcHost = runCatching { URI(rawSourceUrl).host.orEmpty() }.getOrDefault("")
                        .removePrefix("www.")
                    val srcName = optCleanString(o, "name").ifBlank { srcHost.ifBlank { "Nguồn #${i + 1}" } }
                    val rawGroup = optCleanString(o, "group").ifBlank { optCleanString(o, "groupId") }
                    val resolvedGroup = VodSourceGroup.fromId(rawGroup, rawSourceUrl).id
                    val rawProto = optCleanString(o, "protocol")
                    val proto = when (rawProto.lowercase(Locale.US)) {
                        "wp_rest", "wprest", "wordpress", "wp-rest" -> "WP-REST"
                        "web_spa", "web-spa", "webview", "spa" -> "WebView"
                        "" -> detectProtocolLabelSync(rawSourceUrl).ifBlank { "HTTP" }
                        else -> rawProto
                    }
                    val tagsArr = o.optJSONArray("tags")
                    val tags = buildList {
                        if (tagsArr != null) {
                            for (j in 0 until tagsArr.length()) {
                                val t = tagsArr.optString(j).trim()
                                if (t.isNotBlank()) add(t)
                            }
                        }
                    }
                    add(
                        VodRepoSourceEntry(
                            name = srcName,
                            baseUrl = rawSourceUrl,
                            groupId = resolvedGroup,
                            protocolLabel = proto,
                            tags = tags
                        )
                    )
                }
            }.distinctBy { it.baseUrl.lowercase(Locale.US) }

            if (entries.isEmpty()) {
                error("File repo JSON chưa có nguồn phim HTTP hợp lệ nào")
            }
            val repoName = optCleanString(root, "repoName")
                .ifBlank { optCleanString(root, "name") }
                .ifBlank { host }
            VodRepoPreview(repoName = repoName, repoUrl = clean, entries = entries)
        }
    }

    suspend fun searchInSource(
        source: VodApiSource,
        keyword: String,
        kidsOnly: Boolean
    ): Result<List<VodItem>> = withContext(Dispatchers.IO) {
        if (kidsOnly || isWebSpaSource(source) || isHtmlNativeSource(source)) return@withContext Result.success(emptyList())
        fetchCustomList(source.baseUrl, 1, "all", keyword).map { page ->
            page.items.map { item ->
                item.copy(
                    sourceId = source.id,
                    sourceName = source.name,
                    sourceBaseUrl = source.baseUrl
                )
            }
        }
    }

    suspend fun fetchCustomCategories(baseUrl: String): Result<List<VodCategory>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeBaseUrl(baseUrl)
            when (resolveProtocol(clean)) {
                CustomVodProtocol.MACCMS -> fetchMacCmsCategories(clean).getOrThrow()
                CustomVodProtocol.KKPHIM_REST -> fetchKkPhimCategories(normalizeKkPhimRoot(clean))
                CustomVodProtocol.NGUONC_REST -> NGUONC_CATEGORIES
                CustomVodProtocol.STREMIO_ADDON -> fetchStremioCategories(normalizeStremioRoot(clean))
                CustomVodProtocol.WP_REST -> wpRestAdapter.fetchCategories(clean)
                CustomVodProtocol.WEB_SPA -> listOf(VodCategory("all", "Duyệt Web"))
                CustomVodProtocol.LIVECAMRIPS_HTML -> liveCamRipsAdapter.categories()
                CustomVodProtocol.VIDEO_LIBRARY_REST -> videoLibraryAdapter.fetchCategories(clean)
                CustomVodProtocol.PORNHUB_HTML -> pornhubAdapter.fetchCategories(clean)
                CustomVodProtocol.STRIPCHAT_LIVE -> stripchatAdapter.fetchCategories(clean)
                CustomVodProtocol.PIMPBUNNY_ASTRO -> pimpBunnyAdapter.fetchCategories(clean)
            }
        }
    }

    suspend fun fetchCustomCountries(baseUrl: String): Result<List<VodCountryFilter>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeBaseUrl(baseUrl)
            when (resolveProtocol(clean)) {
                CustomVodProtocol.KKPHIM_REST -> fetchKkPhimCountries(normalizeKkPhimRoot(clean))
                CustomVodProtocol.VIDEO_LIBRARY_REST -> VodVideoLibraryAdapter.VIDEO_LIBRARY_COUNTRIES
                CustomVodProtocol.STRIPCHAT_LIVE -> VodStripchatAdapter.STRIPCHAT_COUNTRIES
                CustomVodProtocol.NGUONC_REST,
                CustomVodProtocol.MACCMS,
                CustomVodProtocol.STREMIO_ADDON,
                CustomVodProtocol.WP_REST,
                CustomVodProtocol.WEB_SPA,
                CustomVodProtocol.LIVECAMRIPS_HTML,
                CustomVodProtocol.PORNHUB_HTML,
                CustomVodProtocol.PIMPBUNNY_ASTRO -> DEFAULT_VOD_COUNTRIES
            }
        }
    }

    fun resolveCachedOrInferredProtocol(baseUrl: String): CustomVodProtocol? {
        val clean = normalizeBaseUrl(baseUrl)
        protocolCache[clean]?.let { return it }
        val lower = clean.lowercase(Locale.US)
        return when {
            VodLiveCamRipsAdapter.isLiveCamRipsUrl(lower) -> CustomVodProtocol.LIVECAMRIPS_HTML
            VodVideoLibraryAdapter.isVideoLibraryUrl(lower) -> CustomVodProtocol.VIDEO_LIBRARY_REST
            VodPornhubAdapter.isPornhubUrl(lower) -> CustomVodProtocol.PORNHUB_HTML
            VodStripchatAdapter.isStripchatUrl(lower) -> CustomVodProtocol.STRIPCHAT_LIVE
            VodPimpBunnyAdapter.isPimpBunnyUrl(lower) -> CustomVodProtocol.PIMPBUNNY_ASTRO
            "/wp-json" in lower -> CustomVodProtocol.WP_REST
            "manifest.json" in lower -> CustomVodProtocol.STREMIO_ADDON
            "provide/vod" in lower || "api.php" in lower || "ac=" in lower -> CustomVodProtocol.MACCMS
            "nguonc" in lower || "/api/films" in lower || "/api/film" in lower -> CustomVodProtocol.NGUONC_REST
            "phimapi.com" in lower || "ophim" in lower || "/danh-sach/" in lower || "/v1/api" in lower ->
                CustomVodProtocol.KKPHIM_REST
            else -> null
        }
    }

    fun supportsServerCountryFilterSync(baseUrl: String): Boolean {
        val proto = resolveCachedOrInferredProtocol(baseUrl)
        return proto == CustomVodProtocol.KKPHIM_REST ||
            proto == CustomVodProtocol.NGUONC_REST ||
            proto == CustomVodProtocol.VIDEO_LIBRARY_REST ||
            proto == CustomVodProtocol.STRIPCHAT_LIVE
    }

    fun inferSourceSearchTargetLang(baseUrl: String): String = when (resolveCachedOrInferredProtocol(baseUrl)) {
        CustomVodProtocol.MACCMS -> "zh-CN"
        CustomVodProtocol.STREMIO_ADDON -> "en"
        CustomVodProtocol.WP_REST,
        CustomVodProtocol.KKPHIM_REST,
        CustomVodProtocol.NGUONC_REST,
        CustomVodProtocol.WEB_SPA,
        CustomVodProtocol.LIVECAMRIPS_HTML,
        CustomVodProtocol.VIDEO_LIBRARY_REST,
        CustomVodProtocol.PORNHUB_HTML,
        CustomVodProtocol.STRIPCHAT_LIVE,
        CustomVodProtocol.PIMPBUNNY_ASTRO -> "en"
        null -> "zh-CN"
    }

    suspend fun fetchCustomList(
        baseUrl: String,
        page: Int,
        categoryId: String?,
        keyword: String,
        countrySlug: String = "all",
        yearFilter: String = "all",
        videoLibraryFilter: VideoLibraryFilterState = VideoLibraryFilterState(),
        stripchatFilter: StripchatFilterState = StripchatFilterState(),
        pimpBunnyFilter: PimpBunnyFilterState = PimpBunnyFilterState()
    ): Result<VodPage> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeBaseUrl(baseUrl)
            when (resolveProtocol(clean)) {
                CustomVodProtocol.MACCMS -> fetchMacCmsList(clean, page, categoryId, keyword).getOrThrow()
                CustomVodProtocol.KKPHIM_REST -> fetchKkPhimList(
                    normalizeKkPhimRoot(clean),
                    page,
                    categoryId,
                    keyword,
                    countrySlug,
                    yearFilter
                )
                CustomVodProtocol.NGUONC_REST -> fetchNguonCList(
                    normalizeNguonCApiBase(clean),
                    page,
                    categoryId,
                    keyword,
                    countrySlug,
                    yearFilter
                )
                CustomVodProtocol.STREMIO_ADDON -> fetchStremioList(normalizeStremioRoot(clean), page, categoryId, keyword)
                CustomVodProtocol.WP_REST -> wpRestAdapter.fetchList(clean, page, categoryId, keyword)
                CustomVodProtocol.WEB_SPA -> VodPage(emptyList(), page, 1, 0)
                CustomVodProtocol.LIVECAMRIPS_HTML -> liveCamRipsAdapter.fetchList(clean, page, categoryId, keyword)
                CustomVodProtocol.VIDEO_LIBRARY_REST -> videoLibraryAdapter.fetchList(
                    clean,
                    page,
                    categoryId,
                    keyword,
                    countrySlug = countrySlug,
                    filter = videoLibraryFilter
                )
                CustomVodProtocol.PORNHUB_HTML -> pornhubAdapter.fetchList(clean, page, categoryId, keyword)
                CustomVodProtocol.STRIPCHAT_LIVE -> stripchatAdapter.fetchList(
                    clean,
                    page,
                    categoryId,
                    keyword,
                    countrySlug = countrySlug,
                    filter = stripchatFilter
                )
                CustomVodProtocol.PIMPBUNNY_ASTRO -> pimpBunnyAdapter.fetchList(
                    clean,
                    page,
                    categoryId,
                    keyword,
                    filter = pimpBunnyFilter
                )
            }
        }
    }

    suspend fun fetchCustomDetail(
        baseUrl: String,
        item: VodItem,
        extraStremioSources: List<VodApiSource> = emptyList()
    ): Result<VodItem> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeBaseUrl(baseUrl)
            when (resolveProtocol(clean)) {
                CustomVodProtocol.MACCMS -> fetchMacCmsDetail(clean, item).getOrThrow()
                CustomVodProtocol.KKPHIM_REST -> fetchKkPhimDetail(normalizeKkPhimRoot(clean), item)
                CustomVodProtocol.NGUONC_REST -> fetchNguonCDetail(normalizeNguonCApiBase(clean), item)
                CustomVodProtocol.STREMIO_ADDON -> fetchStremioDetail(normalizeStremioRoot(clean), item, extraStremioSources)
                CustomVodProtocol.WP_REST -> wpRestAdapter.fetchDetail(clean, item)
                CustomVodProtocol.WEB_SPA -> item
                CustomVodProtocol.LIVECAMRIPS_HTML -> liveCamRipsAdapter.fetchDetail(clean, item)
                CustomVodProtocol.VIDEO_LIBRARY_REST -> videoLibraryAdapter.fetchDetail(clean, item)
                CustomVodProtocol.PORNHUB_HTML -> pornhubAdapter.fetchDetail(clean, item)
                CustomVodProtocol.STRIPCHAT_LIVE -> stripchatAdapter.fetchDetail(clean, item)
                CustomVodProtocol.PIMPBUNNY_ASTRO -> pimpBunnyAdapter.fetchDetail(clean, item)
            }
        }
    }

    private fun resolveProtocol(cleanBase: String): CustomVodProtocol {
        protocolCache[cleanBase]?.let { return it }
        val lower = cleanBase.lowercase(Locale.US)
        val detected = when {
            VodLiveCamRipsAdapter.isLiveCamRipsUrl(lower) -> CustomVodProtocol.LIVECAMRIPS_HTML
            VodVideoLibraryAdapter.isVideoLibraryUrl(lower) -> CustomVodProtocol.VIDEO_LIBRARY_REST
            VodPornhubAdapter.isPornhubUrl(lower) -> CustomVodProtocol.PORNHUB_HTML
            VodStripchatAdapter.isStripchatUrl(lower) -> CustomVodProtocol.STRIPCHAT_LIVE
            VodPimpBunnyAdapter.isPimpBunnyUrl(lower) -> CustomVodProtocol.PIMPBUNNY_ASTRO
            "/wp-json" in lower -> CustomVodProtocol.WP_REST
            "manifest.json" in lower -> CustomVodProtocol.STREMIO_ADDON
            "provide/vod" in lower || "api.php" in lower || "ac=" in lower -> CustomVodProtocol.MACCMS
            "nguonc" in lower || "/api/films" in lower || "/api/film" in lower -> CustomVodProtocol.NGUONC_REST
            "phimapi.com" in lower || "ophim" in lower || "/danh-sach/" in lower || "/v1/api" in lower ->
                CustomVodProtocol.KKPHIM_REST
            else -> probeRemoteProtocol(cleanBase)
        }
        protocolCache[cleanBase] = detected
        return detected
    }

    private fun probeRemoteProtocol(cleanBase: String): CustomVodProtocol {
        val (rawCode, rawContentType, baseProbeRaw) = probeHttpRaw(cleanBase)
        val baseProbe = if (rawCode in 200..299) baseProbeRaw.trim() else ""
        if (baseProbe.startsWith("{")) {
            val root = runCatching { JSONObject(baseProbe) }.getOrNull()
            if (root != null) {
                if (root.has("catalogs") && (root.has("id") || root.has("resources"))) {
                    stremioManifestCache[normalizeStremioRoot(cleanBase)] = root
                    return CustomVodProtocol.STREMIO_ADDON
                }
                val epText = root.optJSONArray("endpoints")?.toString().orEmpty()
                if ("/api/films" in epText || (root.has("paginate") && root.has("items"))) {
                    return CustomVodProtocol.NGUONC_REST
                }
                if (root.has("list") || root.has("class")) {
                    return CustomVodProtocol.MACCMS
                }
                if (root.has("items") || root.optJSONObject("data")?.has("items") == true) {
                    return CustomVodProtocol.KKPHIM_REST
                }
            }
        }
        val stremioRoot = normalizeStremioRoot(cleanBase)
        val stremioProbe = runCatching { executeGet("$stremioRoot/manifest.json", stremioRoot) }.getOrNull()?.trim().orEmpty()
        if (stremioProbe.startsWith("{")) {
            val root = runCatching { JSONObject(stremioProbe) }.getOrNull()
            if (root != null && root.has("catalogs")) {
                stremioManifestCache[stremioRoot] = root
                return CustomVodProtocol.STREMIO_ADDON
            }
        }
        val origin = extractOrigin(cleanBase)
        val kkProbe = runCatching { executeGet("$origin/danh-sach/phim-moi-cap-nhat?page=1", origin) }.getOrNull()?.trim().orEmpty()
        if (kkProbe.startsWith("{")) {
            val root = runCatching { JSONObject(kkProbe) }.getOrNull()
            if (root != null && (root.has("items") || root.optJSONObject("data")?.has("items") == true)) {
                return CustomVodProtocol.KKPHIM_REST
            }
        }
        val ncProbe = runCatching { executeGet("$origin/api/films/phim-moi-cap-nhat?page=1", origin) }.getOrNull()?.trim().orEmpty()
        if (ncProbe.startsWith("{")) {
            val root = runCatching { JSONObject(ncProbe) }.getOrNull()
            if (root != null && root.has("items") && root.has("paginate")) {
                return CustomVodProtocol.NGUONC_REST
            }
        }
        if (runCatching { videoLibraryAdapter.probeVideoLibrary(cleanBase) }.getOrDefault(false)) {
            return CustomVodProtocol.VIDEO_LIBRARY_REST
        }
        if (runCatching { wpRestAdapter.probeWpSite(cleanBase) }.getOrDefault(false)) {
            return CustomVodProtocol.WP_REST
        }
        val lowerPreview = baseProbeRaw.lowercase(Locale.US)
        val looksHtml = "text/html" in rawContentType || "<!doctype" in lowerPreview || "<html" in lowerPreview
        if (looksHtml && (rawCode in 200..299 || rawCode == 403 || rawCode == 503)) {
            return CustomVodProtocol.WEB_SPA
        }
        return CustomVodProtocol.MACCMS
    }

    private fun normalizeKkPhimRoot(raw: String): String {
        val clean = normalizeBaseUrl(raw)
        return clean.replace(Regex("/(v1/api|danh-sach|the-loai|phim|tim-kiem)(/.*)?$"), "")
            .trimEnd('/')
    }

    private fun fetchKkPhimCategories(root: String): List<VodCategory> {
        val base = listOf(
            VodCategory("all", "Mới cập nhật"),
            VodCategory("list:phim-le", "Phim Lẻ"),
            VodCategory("list:phim-bo", "Phim Bộ"),
            VodCategory("list:hoat-hinh", "Hoạt Hình"),
            VodCategory("list:tv-shows", "TV Shows")
        )
        val genreCats = runCatching {
            val body = executeGet("$root/the-loai", root).trim()
            val arr = when {
                body.startsWith("[") -> JSONArray(body)
                body.startsWith("{") -> {
                    val obj = JSONObject(body)
                    obj.optJSONObject("data")?.optJSONArray("items") ?: obj.optJSONArray("items")
                }
                else -> null
            } ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val slug = optCleanString(item, "slug")
                    val name = optCleanString(item, "name")
                    val isQuayLen = slug.contains("quay-len", ignoreCase = true) ||
                        VodVietnameseTranslator.isQuayLenText(name)
                    if (slug.isNotBlank() && name.isNotBlank() && (size < 20 || isQuayLen)) {
                        add(VodCategory(id = "genre:$slug", name = name))
                    }
                }
            }
        }.getOrDefault(emptyList())
        return (base + genreCats).distinctBy { it.id }
    }

    private fun fetchKkPhimCountries(root: String): List<VodCountryFilter> {
        val defaultsBySlug = DEFAULT_VOD_COUNTRIES.associateBy { it.slug }
        val remoteCountries = runCatching {
            val body = executeGet("$root/quoc-gia", root).trim()
            val arr = when {
                body.startsWith("[") -> JSONArray(body)
                body.startsWith("{") -> {
                    val obj = JSONObject(body)
                    obj.optJSONObject("data")?.optJSONArray("items") ?: obj.optJSONArray("items")
                }
                else -> null
            } ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val slug = optCleanString(item, "slug").lowercase(Locale.US)
                    val name = optCleanString(item, "name")
                    if (slug.isBlank() || name.isBlank()) continue
                    val existing = defaultsBySlug[slug]
                    add(
                        existing ?: VodCountryFilter(
                            slug = slug,
                            label = name,
                            shortLabel = name,
                            aliases = listOf(name.lowercase(Locale.getDefault()), slug.replace('-', ' '))
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
        if (remoteCountries.isEmpty()) return DEFAULT_VOD_COUNTRIES
        val remoteSlugs = remoteCountries.mapTo(HashSet()) { it.slug }
        val curatedFirst = DEFAULT_VOD_COUNTRIES.filter { it.slug == "all" || it.slug in remoteSlugs }
        val extras = remoteCountries.filterNot { it.slug in defaultsBySlug }
        return (curatedFirst + extras).distinctBy { it.slug }.take(20)
    }

    private fun fetchKkPhimList(
        root: String,
        page: Int,
        categoryId: String?,
        keyword: String,
        countrySlug: String = "all",
        yearFilter: String = "all"
    ): VodPage {
        val safePage = page.coerceAtLeast(1)
        val kw = keyword.trim()
        val cat = categoryId?.trim().orEmpty()
        val country = countrySlug.trim().takeIf { it.isNotBlank() && it != "all" }
        val year = yearFilter.trim().takeIf { it.isNotBlank() && it != "all" }
        fun appendFilters(base: String, includeCountry: Boolean = true): String {
            val sb = StringBuilder(base)
            if (includeCountry && country != null) sb.append("&country=").append(encodeQuery(country))
            if (year != null) sb.append("&year=").append(encodeQuery(year))
            return sb.toString()
        }
        val body = when {
            kw.isNotEmpty() ->
                executeGet(appendFilters("$root/v1/api/tim-kiem?keyword=${encodeQuery(kw)}&page=$safePage&limit=24"), root)
            cat.startsWith("list:") -> {
                val slug = cat.removePrefix("list:")
                executeGet(appendFilters("$root/v1/api/danh-sach/${encodePathSegment(slug)}?page=$safePage&limit=24"), root)
            }
            cat.startsWith("genre:") -> {
                val slug = cat.removePrefix("genre:")
                executeGet(appendFilters("$root/v1/api/the-loai/${encodePathSegment(slug)}?page=$safePage&limit=24"), root)
            }
            country != null ->
                executeGet(
                    appendFilters(
                        "$root/v1/api/quoc-gia/${encodePathSegment(country)}?page=$safePage&limit=24",
                        includeCountry = false
                    ),
                    root
                )
            year != null -> runCatching {
                executeGet("$root/v1/api/nam/${encodePathSegment(year)}?page=$safePage&limit=24", root)
            }.getOrElse {
                executeGet("$root/v1/api/danh-sach/phim-moi-cap-nhat?page=$safePage&limit=24&year=${encodeQuery(year)}", root)
            }
            else -> runCatching {
                executeGet("$root/danh-sach/phim-moi-cap-nhat?page=$safePage", root)
            }.getOrElse {
                executeGet("$root/v1/api/danh-sach/phim-moi-cap-nhat?page=$safePage", root)
            }
        }

        val json = JSONObject(body)
        val dataObj = json.optJSONObject("data")
        val itemsArr = json.optJSONArray("items") ?: dataObj?.optJSONArray("items") ?: JSONArray()
        val cdnBase = optCleanString(dataObj, "APP_DOMAIN_CDN_IMAGE")
            .ifBlank { optCleanString(json, "pathImage") }
        val pagObj = json.optJSONObject("pagination")
            ?: dataObj?.optJSONObject("params")?.optJSONObject("pagination")
            ?: dataObj?.optJSONObject("pagination")

        val items = buildList {
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                val slug = optCleanString(obj, "slug").ifBlank { optCleanString(obj, "_id") }
                if (slug.isBlank()) continue
                val title = optCleanString(obj, "name")
                    .ifBlank { optCleanString(obj, "origin_name") }
                    .ifBlank { slug }
                val rawPic = optCleanString(obj, "poster_url").ifBlank { optCleanString(obj, "thumb_url") }
                val poster = resolveImageUrl(rawPic, cdnBase)
                val year = optCleanString(obj, "year")
                val remarks = listOf(
                    optCleanString(obj, "episode_current"),
                    optCleanString(obj, "quality"),
                    optCleanString(obj, "lang")
                ).filter { it.isNotBlank() }.distinct().joinToString(" • ")
                val area = joinNamedObjects(obj.optJSONArray("country"))
                val catName = joinNamedObjects(obj.optJSONArray("category"))
                add(
                    VodItem(
                        id = slug,
                        sourceMode = VodSourceMode.CUSTOM_MACCMS,
                        title = title,
                        posterUrl = poster,
                        year = year,
                        area = area,
                        categoryName = catName,
                        remarks = remarks,
                        description = cleanHtmlText(optCleanString(obj, "content")),
                        episodes = emptyList(),
                        referer = root
                    )
                )
            }
        }

        val curPage = pagObj?.optInt("currentPage", safePage)?.takeIf { it > 0 } ?: safePage
        val totalItems = pagObj?.optInt("totalItems", items.size) ?: items.size
        val perPage = pagObj?.optInt("totalItemsPerPage", 24)?.takeIf { it > 0 } ?: 24
        val totalPages = pagObj?.optInt("totalPages", 0)?.takeIf { it > 0 }
            ?: ceil(totalItems.toDouble() / perPage).toInt().coerceAtLeast(1)

        return VodPage(
            items = items,
            page = curPage,
            pageCount = totalPages,
            total = totalItems
        )
    }

    private fun fetchKkPhimDetail(root: String, item: VodItem): VodItem {
        val slug = encodePathSegment(item.id)
        val body = runCatching { executeGet("$root/phim/$slug", root) }
            .getOrElse { executeGet("$root/v1/api/phim/$slug", root) }
        val json = JSONObject(body)
        val dataObj = json.optJSONObject("data")
        val movie = json.optJSONObject("movie") ?: dataObj?.optJSONObject("item")
        val epsArr = json.optJSONArray("episodes") ?: movie?.optJSONArray("episodes") ?: JSONArray()
        val cdnBase = optCleanString(dataObj, "APP_DOMAIN_CDN_IMAGE")

        val parsedEpisodes = buildList {
            val multiServer = epsArr.length() > 1
            for (i in 0 until epsArr.length()) {
                val srv = epsArr.optJSONObject(i) ?: continue
                val srvPrefix = optCleanString(srv, "server_name").substringBefore("(").trim().take(18)
                val dataList = srv.optJSONArray("server_data") ?: srv.optJSONArray("items") ?: continue
                for (j in 0 until dataList.length()) {
                    val ep = dataList.optJSONObject(j) ?: continue
                    val rawName = optCleanString(ep, "name").ifBlank { "Tập ${j + 1}" }
                    val baseLabel = if (multiServer && srvPrefix.isNotBlank()) "[$srvPrefix] $rawName" else rawName
                    val m3u8 = optCleanString(ep, "link_m3u8").ifBlank { optCleanString(ep, "m3u8") }
                    val embed = optCleanString(ep, "link_embed").ifBlank { optCleanString(ep, "embed") }
                    when {
                        m3u8.startsWith("http://") || m3u8.startsWith("https://") ->
                            add(VodEpisode(label = baseLabel, url = m3u8, streamType = "hls"))
                        embed.startsWith("http://") || embed.startsWith("https://") ->
                            add(VodEpisode(label = "$baseLabel (Web)", url = embed, streamType = "embed"))
                    }
                }
            }
        }.distinctBy { it.url }

        val rawPoster = optCleanString(movie, "poster_url").ifBlank { optCleanString(movie, "thumb_url") }
        val enrichedPoster = resolveImageUrl(rawPoster, cdnBase).ifBlank { item.posterUrl }
        val enrichedDesc = cleanHtmlText(optCleanString(movie, "content")).ifBlank { item.description }
        val enrichedYear = optCleanString(movie, "year").ifBlank { item.year }
        val enrichedArea = joinNamedObjects(movie?.optJSONArray("country")).ifBlank { item.area }
        val enrichedCat = joinNamedObjects(movie?.optJSONArray("category")).ifBlank { item.categoryName }
        val enrichedRemarks = listOf(
            optCleanString(movie, "episode_current"),
            optCleanString(movie, "quality"),
            optCleanString(movie, "lang")
        ).filter { it.isNotBlank() }.distinct().joinToString(" • ").ifBlank { item.remarks }

        return item.copy(
            title = optCleanString(movie, "name").ifBlank { item.title },
            posterUrl = enrichedPoster,
            year = enrichedYear,
            area = enrichedArea,
            categoryName = enrichedCat,
            remarks = enrichedRemarks,
            description = enrichedDesc,
            episodes = parsedEpisodes,
            referer = root
        )
    }

    private fun normalizeNguonCApiBase(raw: String): String {
        val clean = normalizeBaseUrl(raw)
            .replace(Regex("/(films|film)(/.*)?$"), "")
            .trimEnd('/')
        return if (clean.endsWith("/api")) clean else "$clean/api"
    }

    private fun fetchNguonCList(
        apiBase: String,
        page: Int,
        categoryId: String?,
        keyword: String,
        countrySlug: String = "all",
        yearFilter: String = "all"
    ): VodPage {
        val safePage = page.coerceAtLeast(1)
        val kw = keyword.trim()
        val cat = categoryId?.trim().orEmpty()
        val country = countrySlug.trim().takeIf { it.isNotBlank() && it != "all" }
        val year = yearFilter.trim().takeIf { it.isNotBlank() && it != "all" }
        val url = when {
            kw.isNotEmpty() ->
                "$apiBase/films/search?keyword=${encodeQuery(kw)}&page=$safePage"
            country != null ->
                "$apiBase/films/quoc-gia/${encodePathSegment(country)}?page=$safePage"
            cat.startsWith("list:") ->
                "$apiBase/films/danh-sach/${encodePathSegment(cat.removePrefix("list:"))}?page=$safePage"
            cat.startsWith("genre:") ->
                "$apiBase/films/the-loai/${encodePathSegment(cat.removePrefix("genre:"))}?page=$safePage"
            cat.startsWith("lang:") ->
                "$apiBase/films/ngon-ngu/${encodePathSegment(cat.removePrefix("lang:"))}?page=$safePage"
            year != null ->
                "$apiBase/films/nam-phat-hanh/${encodePathSegment(year)}?page=$safePage"
            else ->
                "$apiBase/films/phim-moi-cap-nhat?page=$safePage"
        }

        val root = JSONObject(executeGet(url, apiBase))
        val itemsArr = root.optJSONArray("items") ?: JSONArray()
        val pagObj = root.optJSONObject("paginate")

        val items = buildList {
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                val slug = optCleanString(obj, "slug").ifBlank { optCleanString(obj, "id") }
                if (slug.isBlank()) continue
                val title = optCleanString(obj, "name")
                    .ifBlank { optCleanString(obj, "original_name") }
                    .ifBlank { slug }
                val poster = optCleanString(obj, "thumb_url").ifBlank { optCleanString(obj, "poster_url") }
                val remarks = listOf(
                    optCleanString(obj, "current_episode"),
                    optCleanString(obj, "quality"),
                    optCleanString(obj, "language")
                ).filter { it.isNotBlank() }.distinct().joinToString(" • ")
                add(
                    VodItem(
                        id = slug,
                        sourceMode = VodSourceMode.CUSTOM_MACCMS,
                        title = title,
                        posterUrl = poster,
                        year = optCleanString(obj, "year"),
                        area = "",
                        categoryName = "",
                        remarks = remarks,
                        description = cleanHtmlText(optCleanString(obj, "description")),
                        episodes = emptyList(),
                        referer = apiBase
                    )
                )
            }
        }

        val curPage = pagObj?.optInt("current_page", safePage)?.takeIf { it > 0 } ?: safePage
        val totalPages = pagObj?.optInt("total_page", 1)?.takeIf { it > 0 } ?: 1
        val totalItems = pagObj?.optInt("total_items", items.size) ?: items.size

        return VodPage(
            items = items,
            page = curPage,
            pageCount = totalPages,
            total = totalItems
        )
    }

    private fun fetchNguonCDetail(apiBase: String, item: VodItem): VodItem {
        val body = executeGet("$apiBase/film/${encodePathSegment(item.id)}", apiBase)
        val root = JSONObject(body)
        val movie = root.optJSONObject("movie") ?: error("Không tìm thấy chi tiết phim")
        val epsArr = movie.optJSONArray("episodes") ?: JSONArray()

        val parsedEpisodes = buildList {
            val multiServer = epsArr.length() > 1
            for (i in 0 until epsArr.length()) {
                val srv = epsArr.optJSONObject(i) ?: continue
                val srvPrefix = optCleanString(srv, "server_name").take(18)
                val itemsArr = srv.optJSONArray("items") ?: srv.optJSONArray("server_data") ?: continue
                for (j in 0 until itemsArr.length()) {
                    val ep = itemsArr.optJSONObject(j) ?: continue
                    val rawName = optCleanString(ep, "name").ifBlank { "Tập ${j + 1}" }
                    val baseLabel = if (multiServer && srvPrefix.isNotBlank()) "[$srvPrefix] $rawName" else rawName
                    val m3u8 = optCleanString(ep, "m3u8").ifBlank { optCleanString(ep, "link_m3u8") }
                    val embed = optCleanString(ep, "embed").ifBlank { optCleanString(ep, "link_embed") }
                    when {
                        m3u8.startsWith("http://") || m3u8.startsWith("https://") ->
                            add(VodEpisode(label = baseLabel, url = m3u8, streamType = "hls"))
                        embed.startsWith("http://") || embed.startsWith("https://") ->
                            add(VodEpisode(label = "$baseLabel (Web)", url = embed, streamType = "embed"))
                    }
                }
            }
        }.distinctBy { it.url }

        val enrichedCats = extractNguonCCategories(movie.optJSONObject("category"))
        val enrichedRemarks = listOf(
            optCleanString(movie, "current_episode"),
            optCleanString(movie, "quality"),
            optCleanString(movie, "language")
        ).filter { it.isNotBlank() }.distinct().joinToString(" • ").ifBlank { item.remarks }

        return item.copy(
            title = optCleanString(movie, "name").ifBlank { item.title },
            posterUrl = optCleanString(movie, "thumb_url")
                .ifBlank { optCleanString(movie, "poster_url") }
                .ifBlank { item.posterUrl },
            year = optCleanString(movie, "year").ifBlank { item.year },
            categoryName = enrichedCats.ifBlank { item.categoryName },
            remarks = enrichedRemarks,
            description = cleanHtmlText(optCleanString(movie, "description")).ifBlank { item.description },
            episodes = parsedEpisodes,
            referer = apiBase
        )
    }

    private fun extractNguonCCategories(catObj: JSONObject?): String {
        if (catObj == null) return ""
        val names = mutableListOf<String>()
        val keys = catObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val entry = catObj.optJSONObject(k) ?: continue
            val listArr = entry.optJSONArray("list") ?: continue
            for (i in 0 until listArr.length()) {
                val item = listArr.optJSONObject(i) ?: continue
                val n = optCleanString(item, "name")
                if (n.isNotBlank()) names.add(n)
            }
        }
        return names.distinct().take(4).joinToString(", ")
    }

    private fun normalizeStremioRoot(raw: String): String =
        VodStremioHelper.normalizeRoot(raw, ::normalizeBaseUrl)

    fun invalidateStremioManifestCache(rawUrl: String) {
        stremioManifestCache.remove(normalizeStremioRoot(rawUrl))
    }

    private fun fetchStremioManifest(root: String): JSONObject {
        stremioManifestCache[root]?.let { return it }
        val body = executeGet("$root/manifest.json", root)
        val obj = JSONObject(body)
        stremioManifestCache[root] = obj
        return obj
    }

    data class StremioStreamResolveResult(
        val episodes: List<VodEpisode>,
        val diagnosticMessage: String? = null,
        val configureUrl: String? = null
    )

    private data class StremioAddonStreamResult(
        val addonName: String,
        val episodes: List<VodEpisode>,
        val rawStreamCount: Int,
        val torrentCount: Int,
        val httpErrorCode: Int? = null,
        val timedOut: Boolean = false
    )

    private fun isStremioConfigRequired(manifest: JSONObject?): Boolean =
        VodStremioHelper.isConfigRequired(manifest)

    private fun stremioAddonAcceptsId(manifest: JSONObject?, videoId: String): Boolean =
        VodStremioHelper.addonAcceptsId(manifest, videoId)

    private fun fetchStremioCategories(root: String): List<VodCategory> {
        val manifest = fetchStremioManifest(root)
        val catalogs = manifest.optJSONArray("catalogs")
        val cats = if (catalogs != null && catalogs.length() > 0) {
            buildList {
                for (i in 0 until catalogs.length()) {
                    val c = catalogs.optJSONObject(i) ?: continue
                    val type = optCleanString(c, "type")
                    val cid = optCleanString(c, "id")
                    val name = optCleanString(c, "name").ifBlank { "$type • $cid" }
                    if (type.isNotBlank() && cid.isNotBlank()) {
                        add(VodCategory(id = "stremio:$type:$cid", name = name))
                    }
                }
            }.distinctBy { it.id }
        } else {
            emptyList()
        }
        if (cats.isNotEmpty()) return cats
        return if (stremioManifestSupportsResource(manifest, "stream")) {
            listOf(
                VodCategory("stremio:movie:top", "Phim lẻ phổ biến"),
                VodCategory("stremio:series:top", "Phim bộ phổ biến"),
                VodCategory("stremio:movie:year", "Phim lẻ mới"),
                VodCategory("stremio:series:year", "Phim bộ mới")
            )
        } else {
            listOf(VodCategory("all", "Tất cả"))
        }
    }

    private fun fetchStremioList(
        root: String,
        page: Int,
        categoryId: String?,
        keyword: String
    ): VodPage {
        val manifest = fetchStremioManifest(root)
        val catalogsArr = manifest.optJSONArray("catalogs") ?: JSONArray()
        val useCinemetaCatalog = catalogsArr.length() == 0 && stremioManifestSupportsResource(manifest, "stream")
        val catalogRoot = if (useCinemetaCatalog) STREMIO_CINEMETA_BASE else root
        val cats = fetchStremioCategories(root)

        var targetType = ""
        var targetCid = ""
        val reqCat = categoryId?.trim().orEmpty()
        if (reqCat.startsWith("stremio:")) {
            val parts = reqCat.removePrefix("stremio:").split(":", limit = 2)
            if (parts.size == 2) {
                targetType = parts[0]
                targetCid = parts[1]
            }
        }
        val kw = keyword.trim()
        if (kw.isNotEmpty() && !useCinemetaCatalog) {
            for (i in 0 until catalogsArr.length()) {
                val c = catalogsArr.optJSONObject(i) ?: continue
                val extra = c.optJSONArray("extra") ?: continue
                val supportsSearch = (0 until extra.length()).any { idx ->
                    extra.optJSONObject(idx)?.optString("name").equals("search", ignoreCase = true)
                }
                if (supportsSearch) {
                    val t = optCleanString(c, "type")
                    val id = optCleanString(c, "id")
                    if (t.isNotBlank() && id.isNotBlank()) {
                        targetType = t
                        targetCid = id
                        break
                    }
                }
            }
        }
        if (targetType.isBlank() || targetCid.isBlank()) {
            if (useCinemetaCatalog) {
                targetType = "movie"
                targetCid = "top"
            } else {
                val first = catalogsArr.optJSONObject(0)
                targetType = optCleanString(first, "type").ifBlank { "movie" }
                targetCid = optCleanString(first, "id").ifBlank { "top" }
            }
        }

        val safePage = page.coerceAtLeast(1)
        val url = when {
            kw.isNotEmpty() -> "$catalogRoot/catalog/${encodeStremioSegment(targetType)}/${encodeStremioSegment(targetCid)}/search=${encodeStremioSegment(kw)}.json"
            safePage > 1 -> "$catalogRoot/catalog/${encodeStremioSegment(targetType)}/${encodeStremioSegment(targetCid)}/skip=${(safePage - 1) * 20}.json"
            else -> "$catalogRoot/catalog/${encodeStremioSegment(targetType)}/${encodeStremioSegment(targetCid)}.json"
        }

        val body = executeGet(url, catalogRoot)
        val json = JSONObject(body)
        val metas = json.optJSONArray("metas") ?: JSONArray()
        val items = buildList {
            for (i in 0 until metas.length()) {
                val obj = metas.optJSONObject(i) ?: continue
                val mId = optCleanString(obj, "id")
                if (mId.isBlank()) continue
                val mType = optCleanString(obj, "type").ifBlank { targetType }
                val title = optCleanString(obj, "name").ifBlank { mId }
                val poster = optCleanString(obj, "poster")
                val year = optCleanString(obj, "releaseInfo")
                val genres = readJsonString(obj.opt("genres"))
                val rating = optCleanString(obj, "imdbRating").let { if (it.isNotBlank()) "IMDb $it" else "" }
                val remarks = listOf(rating, if (mType == "series") "Phim bộ" else "Phim lẻ")
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                add(
                    VodItem(
                        id = "$mType|$mId",
                        sourceMode = VodSourceMode.CUSTOM_MACCMS,
                        title = title,
                        posterUrl = poster,
                        year = year,
                        area = "",
                        categoryName = genres,
                        remarks = remarks,
                        description = cleanHtmlText(optCleanString(obj, "description")),
                        episodes = emptyList(),
                        referer = root
                    )
                )
            }
        }
        return VodPage(
            items = items,
            page = safePage,
            pageCount = if (items.size >= 20 && kw.isEmpty()) safePage + 1 else safePage,
            total = items.size,
            dynamicCategories = cats
        )
    }

    private fun parseStremioStreamsArray(
        addonName: String,
        streams: JSONArray,
        metaType: String,
        videoId: String,
        episodeLabel: String
    ): Pair<List<VodEpisode>, Int> =
        VodStremioHelper.parseStreamsArray(addonName, streams, metaType, videoId, episodeLabel)

    private fun extractStremioHttpEpisodesDetailed(
        addonName: String,
        streamUrl: String,
        metaType: String,
        videoId: String,
        episodeLabel: String
    ): StremioAddonStreamResult {
        var httpErrCode: Int? = null
        val body = try {
            val req = Request.Builder()
                .url(streamUrl)
                .header("User-Agent", MOBILE_UA)
                .header("Accept", "application/json,text/plain,*/*")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    httpErrCode = resp.code
                    return StremioAddonStreamResult(addonName, emptyList(), 0, 0, httpErrorCode = httpErrCode)
                }
                resp.body?.string().orEmpty().trim()
            }
        } catch (_: Exception) {
            return StremioAddonStreamResult(addonName, emptyList(), 0, 0, httpErrorCode = httpErrCode)
        }

        if (!body.startsWith("{")) return StremioAddonStreamResult(addonName, emptyList(), 0, 0)
        val root = runCatching { JSONObject(body) }.getOrNull()
            ?: return StremioAddonStreamResult(addonName, emptyList(), 0, 0)
        val streams = root.optJSONArray("streams")
            ?: return StremioAddonStreamResult(addonName, emptyList(), 0, 0)

        val (eps, torrentCount) = parseStremioStreamsArray(addonName, streams, metaType, videoId, episodeLabel)
        return StremioAddonStreamResult(addonName, eps, streams.length(), torrentCount)
    }

    suspend fun fetchStremioStreamsAcrossAddons(
        primaryBaseUrl: String,
        extraSources: List<VodApiSource>,
        metaType: String,
        videoId: String,
        episodeLabel: String
    ): StremioStreamResolveResult = withContext(Dispatchers.IO) {
        val candidateRoots = LinkedHashMap<String, String>()
        val primaryRoot = normalizeStremioRoot(primaryBaseUrl)
        candidateRoots[primaryRoot] = ""
        extraSources.filter { it.enabled }.forEach { src ->
            val lower = src.baseUrl.trim().lowercase(Locale.US)
            val proto = resolveCachedOrInferredProtocol(src.baseUrl)
            if (proto == CustomVodProtocol.STREMIO_ADDON || "manifest.json" in lower || "stremio" in lower) {
                val r = normalizeStremioRoot(src.baseUrl)
                if (r !in candidateRoots) candidateRoots[r] = src.name
            }
        }

        val limited = candidateRoots.entries.take(6)
        var configRequiredCount = 0
        var configRequiredRoot: String? = null
        var streamSupportingCount = 0

        val runnable = mutableListOf<Pair<String, String>>()
        for ((r, fallbackName) in limited) {
            val manifest = runCatching { fetchStremioManifest(r) }.getOrNull()
            val name = fallbackName.ifBlank { optCleanString(manifest, "name") }
                .ifBlank { r.substringAfter("://").substringBefore('/') }
            if (isStremioConfigRequired(manifest) && !hasStremioConfigPathSegment(r)) {
                configRequiredCount++
                if (configRequiredRoot == null) configRequiredRoot = r
                continue
            }
            if (!stremioManifestSupportsResource(manifest, "stream")) {
                continue
            }
            streamSupportingCount++
            if (!stremioAddonAcceptsId(manifest, videoId)) {
                continue
            }
            runnable.add(r to name)
        }

        if (runnable.isEmpty()) {
            val msg = when {
                configRequiredCount > 0 ->
                    "Addon Stremio yêu cầu cấu hình trước trên web của addon rồi dán lại link manifest.json đã cấu hình"
                streamSupportingCount == 0 ->
                    "Addon này chỉ cung cấp danh mục (Catalog). Hãy bật thêm 1 Stremio Stream Addon HTTP để phát phim"
                else ->
                    "Các Stremio Stream Addon đang bật không hỗ trợ mã phim này ($videoId)"
            }
            val cfgUrl = if (configRequiredCount > 0) configRequiredRoot?.let { buildStremioConfigureUrl(it) } else null
            return@withContext StremioStreamResolveResult(emptyList(), msg, configureUrl = cfgUrl)
        }

        val results = coroutineScope {
            runnable.map { (addonRoot, addonName) ->
                async {
                    val streamUrl = "$addonRoot/stream/${encodeStremioSegment(metaType)}/${encodeStremioSegment(videoId)}.json"
                    withTimeoutOrNull(STREMIO_STREAM_TIMEOUT_MS) {
                        extractStremioHttpEpisodesDetailed(addonName, streamUrl, metaType, videoId, episodeLabel)
                    } ?: StremioAddonStreamResult(addonName, emptyList(), 0, 0, timedOut = true)
                }
            }.awaitAll()
        }

        val mergedEps = results.flatMap { it.episodes }
            .distinctBy { it.url }
            .sortedBy { if (it.isEmbed) 1 else 0 }

        if (mergedEps.isNotEmpty()) {
            return@withContext StremioStreamResolveResult(mergedEps, null)
        }

        val totalTorrents = results.sumOf { it.torrentCount }
        val httpCodes = results.mapNotNull { it.httpErrorCode }.distinct()
        val anyTimeout = results.any { it.timedOut }
        val authConfigureUrl = if (401 in httpCodes || 403 in httpCodes) {
            buildStremioConfigureUrl(primaryRoot)
        } else {
            null
        }

        val diagnostic = when {
            totalTorrents > 0 ->
                "Các addon chỉ trả về torrent/P2P ($totalTorrents nguồn), chưa có link phát HTTP (.m3u8/.mp4)"
            429 in httpCodes ->
                "Addon đang giới hạn tốc độ (HTTP 429). Vui lòng chờ vài giây rồi thử lại"
            403 in httpCodes ->
                "Addon từ chối truy cập (HTTP 403). Kiểm tra lại link manifest.json đã cấu hình"
            401 in httpCodes ->
                "Addon yêu cầu đăng nhập / cấu hình lại (HTTP 401)"
            httpCodes.isNotEmpty() ->
                "Addon trả về lỗi HTTP ${httpCodes.joinToString("/")} khi lấy nguồn phát"
            anyTimeout ->
                "Hết thời gian chờ khi lấy nguồn phát từ Stremio Addon (${STREMIO_STREAM_TIMEOUT_MS / 1000}s)"
            else ->
                "Chưa có nguồn phát khả dụng cho ${episodeLabel.ifBlank { "phim này" }} trên ${runnable.size} Stremio Addon đang bật"
        }
        StremioStreamResolveResult(emptyList(), diagnostic, configureUrl = authConfigureUrl)
    }

    suspend fun fetchStremioSubtitlesAcrossAddons(
        primaryBaseUrl: String,
        extraSources: List<VodApiSource>,
        metaType: String,
        videoId: String
    ): List<VodSubtitleTrackOption> = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext emptyList()
        val roots = LinkedHashSet<String>()
        roots.add(normalizeStremioRoot(primaryBaseUrl))
        extraSources.filter { it.enabled }.forEach { src ->
            val lower = src.baseUrl.trim().lowercase(Locale.US)
            val proto = resolveCachedOrInferredProtocol(src.baseUrl)
            if (proto == CustomVodProtocol.STREMIO_ADDON || "manifest.json" in lower || "stremio" in lower) {
                roots.add(normalizeStremioRoot(src.baseUrl))
            }
        }
        val queryRoots = roots.filter { r ->
            val m = runCatching { fetchStremioManifest(r) }.getOrNull()
            !isStremioConfigRequired(m) && stremioManifestSupportsResource(m, "subtitles")
        }.take(3).toMutableList()
        if (STREMIO_IMDB_ID_REGEX.matches(videoId.substringBefore(':')) && STREMIO_OPENSUBTITLES_BASE !in queryRoots) {
            queryRoots.add(STREMIO_OPENSUBTITLES_BASE)
        }

        val allTracks = coroutineScope {
            queryRoots.map { subRoot ->
                async {
                    withTimeoutOrNull(7_000L) {
                        runCatching {
                            val subUrl = "$subRoot/subtitles/${encodeStremioSegment(metaType)}/${encodeStremioSegment(videoId)}.json"
                            val body = executeGet(subUrl, subRoot).trim()
                            if (!body.startsWith("{")) return@runCatching emptyList()
                            val arr = JSONObject(body).optJSONArray("subtitles") ?: return@runCatching emptyList()
                            buildList {
                                for (i in 0 until arr.length()) {
                                    val s = arr.optJSONObject(i) ?: continue
                                    val url = optCleanString(s, "url")
                                    if (!url.startsWith("http://") && !url.startsWith("https://")) continue
                                    val rawLang = optCleanString(s, "lang").lowercase(Locale.US)
                                    val isVi = rawLang == "vie" || rawLang == "vi" || rawLang.startsWith("vi-") || "viet" in rawLang
                                    val langLabel = when {
                                        isVi -> "Tiếng Việt"
                                        rawLang.startsWith("eng") || rawLang == "en" -> "Tiếng Anh"
                                        rawLang.startsWith("zho") || rawLang.startsWith("chi") || rawLang.startsWith("zh") -> "Tiếng Trung"
                                        rawLang.startsWith("kor") || rawLang == "ko" -> "Tiếng Hàn"
                                        rawLang.startsWith("jpn") || rawLang == "ja" -> "Tiếng Nhật"
                                        rawLang.startsWith("tha") || rawLang == "th" -> "Tiếng Thái"
                                        rawLang.startsWith("fra") || rawLang == "fr" -> "Tiếng Pháp"
                                        else -> rawLang.uppercase(Locale.US).ifBlank { "SUB" }
                                    }
                                    val subId = optCleanString(s, "id").ifBlank { "${rawLang}_$i" }
                                    val fmt = if (url.substringBefore("?").endsWith(".vtt", true)) "vtt" else "srt"
                                    val srcTag = subRoot.substringAfter("://").substringBefore('/').take(14)
                                    add(
                                        VodSubtitleTrackOption(
                                            id = "stremio_${subId.hashCode()}_$i",
                                            fileName = "$langLabel ($srcTag) #$i.$fmt",
                                            languageCode = rawLang.ifBlank { "en" },
                                            languageLabel = langLabel,
                                            downloadUrl = url,
                                            isVietnamese = isVi,
                                            format = fmt
                                        )
                                    )
                                }
                            }
                        }.getOrDefault(emptyList())
                    }.orEmpty()
                }
            }.awaitAll().flatten()
        }

        allTracks.distinctBy { it.downloadUrl }
            .sortedWith(
                compareByDescending<VodSubtitleTrackOption> { it.isVietnamese }
                    .thenByDescending { it.languageCode.startsWith("en") }
            )
            .take(20)
    }

    private fun stremioManifestSupportsResource(manifest: JSONObject?, resource: String): Boolean =
        VodStremioHelper.manifestSupportsResource(manifest, resource)

    private fun fetchStremioMetaWithCinemetaFallback(
        root: String,
        metaType: String,
        metaId: String
    ): Pair<JSONObject?, JSONObject?> {
        val isImdbId = STREMIO_IMDB_ID_REGEX.matches(metaId.trim())
        val isCinemetaType = metaType.equals("series", ignoreCase = true) ||
            metaType.equals("movie", ignoreCase = true)
        val canUseCinemeta = isImdbId && isCinemetaType
        val manifest = runCatching { fetchStremioManifest(root) }.getOrNull()
        val addonSupportsMeta = stremioManifestSupportsResource(manifest, "meta")
        val direct = if (addonSupportsMeta || !canUseCinemeta) {
            runCatching {
                val body = executeGet(
                    "$root/meta/${encodeStremioSegment(metaType)}/${encodeStremioSegment(metaId)}.json",
                    root
                )
                JSONObject(body).optJSONObject("meta")
            }.getOrNull()
        } else {
            null
        }
        val directVideoCount = direct?.optJSONArray("videos")?.length() ?: 0
        val needsSeriesVideos = metaType.equals("series", ignoreCase = true) && directVideoCount == 0
        val fallback = if (canUseCinemeta && (direct == null || needsSeriesVideos)) {
            runCatching {
                val body = executeGet(
                    "$STREMIO_CINEMETA_BASE/meta/${encodeStremioSegment(metaType)}/${encodeStremioSegment(metaId)}.json",
                    STREMIO_CINEMETA_BASE
                )
                JSONObject(body).optJSONObject("meta")
            }.getOrNull()
        } else {
            null
        }
        return direct to fallback
    }

    private suspend fun fetchStremioDetail(
        root: String,
        item: VodItem,
        extraStremioSources: List<VodApiSource> = emptyList()
    ): VodItem {
        val (metaType, metaId) = if ('|' in item.id) {
            item.id.substringBefore('|') to item.id.substringAfter('|')
        } else {
            "movie" to item.id
        }
        val (addonMeta, cinemetaMeta) = fetchStremioMetaWithCinemetaFallback(root, metaType, metaId)

        val title = optCleanString(addonMeta, "name")
            .ifBlank { optCleanString(cinemetaMeta, "name") }
            .ifBlank { item.title }
        val poster = optCleanString(addonMeta, "poster")
            .ifBlank { optCleanString(cinemetaMeta, "poster") }
            .ifBlank { item.posterUrl }
        val year = optCleanString(addonMeta, "releaseInfo")
            .ifBlank { optCleanString(cinemetaMeta, "releaseInfo") }
            .ifBlank { item.year }
        val genres = readJsonString(addonMeta?.opt("genres"))
            .ifBlank { readJsonString(cinemetaMeta?.opt("genres")) }
            .ifBlank { item.categoryName }
        val desc = cleanHtmlText(optCleanString(addonMeta, "description"))
            .ifBlank { cleanHtmlText(optCleanString(cinemetaMeta, "description")) }
            .ifBlank { item.description }

        val videosArr = addonMeta?.optJSONArray("videos")?.takeIf { it.length() > 0 }
            ?: cinemetaMeta?.optJSONArray("videos")?.takeIf { it.length() > 0 }
        val episodes: List<VodEpisode>

        if (videosArr != null && videosArr.length() > 0) {
            data class RawStremioVideo(
                val vid: String,
                val season: Int,
                val epNum: Int,
                val rawTitle: String,
                val inlineStreams: JSONArray?
            )
            val parsed = buildList {
                for (i in 0 until videosArr.length()) {
                    val v = videosArr.optJSONObject(i) ?: continue
                    val vid = optCleanString(v, "id")
                    if (vid.isBlank()) continue
                    val season = v.optInt("season", 0)
                    val epNum = v.optInt("episode", i + 1)
                    val rawTitle = optCleanString(v, "title").ifBlank { optCleanString(v, "name") }
                    add(RawStremioVideo(vid, season, epNum, rawTitle, v.optJSONArray("streams")))
                }
            }
            val hasAnySeason = parsed.any { it.season > 0 }
            val singleInline = if (parsed.size == 1 && parsed[0].inlineStreams != null && parsed[0].inlineStreams!!.length() > 0) {
                parseStremioStreamsArray(
                    addonName = optCleanString(addonMeta, "name").ifBlank { root.substringAfter("://").substringBefore('/') },
                    streams = parsed[0].inlineStreams!!,
                    metaType = metaType,
                    videoId = parsed[0].vid,
                    episodeLabel = "Full"
                ).first
            } else {
                emptyList()
            }
            if (singleInline.isNotEmpty()) {
                episodes = singleInline
            } else {
                val rawEps = parsed.map { rv ->
                    val label = formatStremioVideoLabel(
                        season = rv.season,
                        episodeNumber = rv.epNum,
                        rawTitle = rv.rawTitle,
                        movieTitle = title,
                        metaType = metaType,
                        totalVideos = parsed.size,
                        hasAnySeason = hasAnySeason
                    )
                    VodEpisode(
                        label = label,
                        url = "",
                        streamType = "auto",
                        season = rv.season,
                        episodeNumber = rv.epNum,
                        stremioMetaType = metaType,
                        stremioVideoId = rv.vid,
                        skipDefaultReferer = true
                    )
                }
                // Sort regular seasons (>= 1) first, Specials (season 0) last!
                episodes = rawEps.sortedWith(
                    compareBy<VodEpisode> { if (it.season > 0) 0 else 1 }
                        .thenBy { it.season }
                        .thenBy { it.episodeNumber }
                )
            }
        } else {
            val streamRes = fetchStremioStreamsAcrossAddons(
                primaryBaseUrl = root,
                extraSources = extraStremioSources,
                metaType = metaType,
                videoId = metaId,
                episodeLabel = ""
            )
            if (streamRes.episodes.isEmpty() && streamRes.diagnosticMessage != null) {
                if (streamRes.configureUrl != null) {
                    throw StremioConfigRequiredException(
                        streamRes.diagnosticMessage,
                        streamRes.configureUrl,
                        root
                    )
                }
                error(streamRes.diagnosticMessage)
            }
            episodes = streamRes.episodes
        }

        return item.copy(
            title = title,
            posterUrl = poster,
            year = year,
            categoryName = genres,
            description = desc,
            episodes = episodes,
            referer = root
        )
    }

    private fun joinNamedObjects(arr: JSONArray?): String {
        if (arr == null || arr.length() == 0) return ""
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val n = optCleanString(obj, "name")
                if (n.isNotBlank()) add(n)
            }
        }.take(4).joinToString(", ")
    }

    private fun resolveImageUrl(raw: String, cdnBase: String): String {
        val clean = raw.trim()
        if (clean.isBlank()) return ""
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        val base = cdnBase.trim().trimEnd('/')
        return if (base.startsWith("http")) "$base/${clean.trimStart('/')}" else ""
    }

    private fun optCleanString(obj: JSONObject?, key: String): String {
        if (obj == null || obj.isNull(key)) return ""
        return obj.optString(key).trim().let { if (it.equals("null", ignoreCase = true)) "" else it }
    }

    private fun extractOrigin(cleanUrl: String): String {
        return runCatching {
            val uri = URI(cleanUrl)
            val portPart = if (uri.port > 0) ":${uri.port}" else ""
            "${uri.scheme}://${uri.host}$portPart"
        }.getOrElse {
            cleanUrl.substringBefore("/", cleanUrl)
        }
    }

    private fun normalizeBaseUrl(raw: String): String {
        val clean = raw.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            error("URL API phải bắt đầu bằng http:// hoặc https://")
        }
        return clean.trimEnd('&', '?', '/')
    }

    suspend fun fetchMacCmsCategories(baseUrl: String): Result<List<VodCategory>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeMacCmsBase(baseUrl)
            val url = appendQuery(cleanBase, "ac=list")
            val rawBody = executeGet(url, cleanBase).trim()
            if (!rawBody.startsWith("{")) {
                error("Trang trả về HTML (không phải JSON API) — hãy bật chế độ WebView")
            }
            val root = JSONObject(rawBody)
            val clsArr = root.optJSONArray("class") ?: JSONArray()
            val cats = buildList {
                add(VodCategory("all", "Tất cả", ""))
                for (i in 0 until clsArr.length()) {
                    val obj = clsArr.optJSONObject(i) ?: continue
                    val tid = obj.optString("type_id").trim()
                    val tname = obj.optString("type_name").trim()
                    if (tid.isNotBlank() && tname.isNotBlank()) {
                        add(VodCategory(id = tid, name = tname))
                    }
                }
            }
            cats
        }
    }

    suspend fun fetchMacCmsList(
        baseUrl: String,
        page: Int,
        typeId: String?,
        keyword: String
    ): Result<VodPage> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeMacCmsBase(baseUrl)
            val safePage = page.coerceAtLeast(1)
            val query = buildString {
                append("ac=detail&pg=").append(safePage)
                val tid = typeId?.trim().orEmpty()
                if (tid.isNotEmpty() && tid != "all") append("&t=").append(encodeQuery(tid))
                val kw = keyword.trim()
                if (kw.isNotEmpty()) append("&wd=").append(encodeQuery(kw))
            }
            val url = appendQuery(cleanBase, query)

            val rawBody = executeGet(url, cleanBase).trim()
            if (!rawBody.startsWith("{")) {
                error("Trang trả về HTML (không phải JSON API) — hãy bật chế độ WebView")
            }
            val root = JSONObject(rawBody)
            val listArr = root.optJSONArray("list") ?: JSONArray()
            val code = root.optInt("code", 1)
            if (code != 1 && listArr.length() == 0) {
                error(root.optString("msg").ifBlank { "API trả về mã $code" })
            }
            val items = buildList {
                for (i in 0 until listArr.length()) {
                    val obj = listArr.optJSONObject(i) ?: continue
                    add(parseMacCmsItem(obj, cleanBase))
                }
            }
            val dynamicCats = parseInlineClasses(root.optJSONArray("class"))
            val parsedPage = root.optInt("page", safePage).let { if (it > 0) it else safePage }
            val pageCount = root.optInt("pagecount", 1).let { if (it > 0) it else 1 }
            val total = root.optInt("total", items.size)

            VodPage(
                items = items,
                page = parsedPage,
                pageCount = pageCount,
                total = total,
                dynamicCategories = dynamicCats
            )
        }
    }

    suspend fun fetchMacCmsDetail(baseUrl: String, item: VodItem): Result<VodItem> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeMacCmsBase(baseUrl)
            val url = appendQuery(cleanBase, "ac=detail&ids=${encodeQuery(item.id)}")
            val rawBody = executeGet(url, cleanBase).trim()
            if (!rawBody.startsWith("{")) {
                error("Trang trả về HTML (không phải JSON API) — hãy bật chế độ WebView")
            }
            val root = JSONObject(rawBody)
            val arr = root.optJSONArray("list") ?: JSONArray()
            val code = root.optInt("code", 1)
            if (code != 1 && arr.length() == 0) {
                error(root.optString("msg").ifBlank { "API trả về mã $code" })
            }
            if (arr.length() == 0) error("Không tìm thấy phim #${item.id}")
            var matched: JSONObject? = null
            for (i in 0 until arr.length()) {
                val cand = arr.optJSONObject(i) ?: continue
                if (cand.optString("vod_id") == item.id) {
                    matched = cand
                    break
                }
            }
            parseMacCmsItem(matched ?: arr.getJSONObject(0), cleanBase)
        }
    }

    private fun parseInlineClasses(arr: JSONArray?): List<VodCategory> {
        if (arr == null || arr.length() == 0) return emptyList()
        return buildList {
            add(VodCategory("all", "Tất cả", ""))
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tid = obj.optString("type_id").trim()
                val tname = obj.optString("type_name").trim()
                if (tid.isNotBlank() && tname.isNotBlank()) {
                    add(VodCategory(id = tid, name = tname))
                }
            }
        }
    }

    private fun parseMacCmsItem(obj: JSONObject, referer: String): VodItem {
        val vodId = obj.optString("vod_id").ifBlank { obj.optInt("vod_id", 0).toString() }
        val playFrom = obj.optString("vod_play_from")
        val playUrl = obj.optString("vod_play_url")
        val rawDesc = obj.optString("vod_content").ifBlank { obj.optString("vod_blurb") }
        return VodItem(
            id = vodId,
            sourceMode = VodSourceMode.CUSTOM_MACCMS,
            title = obj.optString("vod_name").ifBlank { "Phim #$vodId" },
            posterUrl = obj.optString("vod_pic").trim(),
            year = obj.optString("vod_year").trim(),
            area = obj.optString("vod_area").trim(),
            categoryName = obj.optString("type_name").trim(),
            remarks = obj.optString("vod_remarks").trim(),
            description = cleanHtmlText(rawDesc),
            episodes = parseMacCmsEpisodes(playFrom, playUrl),
            referer = referer
        )
    }

    private fun parseMacCmsEpisodes(playFrom: String, playUrl: String): List<VodEpisode> {
        if (playUrl.isBlank()) return emptyList()
        val fromGroups = playFrom.split("$$$")
        val urlGroups = playUrl.split("$$$")

        val bestIdx = urlGroups.indices.maxByOrNull { idx ->
            val grp = urlGroups[idx]
            val isM3u8Group = grp.contains(".m3u8", ignoreCase = true) ||
                fromGroups.getOrNull(idx)?.contains("m3u8", ignoreCase = true) == true
            val count = grp.split("#").count { it.contains("http") }
            (if (isM3u8Group) 10_000 else 0) + count
        } ?: 0

        val selectedGroup = urlGroups.getOrNull(bestIdx).orEmpty()
        return selectedGroup.split("#")
            .mapNotNull { entry ->
                val clean = entry.trim()
                if (clean.isBlank()) return@mapNotNull null
                val parts = clean.split("$", limit = 2)
                val (label, link) = if (parts.size == 2) {
                    parts[0].trim().ifBlank { "Phát ngay" } to parts[1].trim()
                } else {
                    "Phát ngay" to parts[0].trim()
                }
                if (!link.startsWith("http://") && !link.startsWith("https://")) return@mapNotNull null
                val pathOnly = link.substringBefore("?").lowercase(Locale.US)
                val type = when {
                    pathOnly.endsWith(".mp4") || pathOnly.endsWith(".mkv") || pathOnly.endsWith(".webm") -> "mp4"
                    else -> "hls"
                }
                VodEpisode(label = label, url = link, streamType = type)
            }
            .distinctBy { it.url }
    }

    private fun normalizeMacCmsBase(raw: String): String {
        val clean = raw.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            error("URL API phải bắt đầu bằng http:// hoặc https://")
        }
        return clean.trimEnd('&', '?')
    }

    private fun appendQuery(base: String, query: String): String {
        val sep = if ('?' in base) "&" else "?"
        return "$base$sep$query"
    }

    private fun executeGet(url: String, referer: String?): String {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", MOBILE_UA)
            .header("Accept", "application/json,text/plain,*/*")
        if (!referer.isNullOrBlank()) {
            reqBuilder.header("Referer", referer)
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun readJsonString(value: Any?): String {
        return when (value) {
            null, JSONObject.NULL -> ""
            is JSONArray -> buildList {
                for (i in 0 until value.length()) {
                    val s = value.optString(i).trim()
                    if (s.isNotBlank()) add(s)
                }
            }.joinToString(", ")
            else -> value.toString().trim()
        }
    }

    private fun cleanHtmlText(raw: String): String {
        if (raw.isBlank()) return ""
        return raw.replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun encodeQuery(text: String): String = URLEncoder.encode(text, "UTF-8")

    private fun encodePathSegment(seg: String): String =
        URLEncoder.encode(seg, "UTF-8").replace("+", "%20")

    private fun encodeStremioSegment(seg: String): String = VodStremioHelper.encodeSegment(seg)

    private fun decodeSafePath(path: String): String =
        path.split('/').joinToString("/") { part -> encodePathSegment(part) }

    private fun encodeFilePath(fileName: String): String = decodeSafePath(fileName)

    companion object {
        private const val STREMIO_CINEMETA_BASE = VodStremioHelper.CINEMETA_BASE
        private const val STREMIO_OPENSUBTITLES_BASE = VodStremioHelper.OPENSUBTITLES_BASE
        private const val STREMIO_STREAM_TIMEOUT_MS = VodStremioHelper.STREAM_TIMEOUT_MS
        private val STREMIO_IMDB_ID_REGEX = VodStremioHelper.IMDB_ID_REGEX

        internal fun buildStremioConfigureUrl(rawBaseUrl: String): String =
            VodStremioHelper.buildConfigureUrl(rawBaseUrl)

        internal fun hasStremioConfigPathSegment(normalizedRoot: String): Boolean =
            VodStremioHelper.hasConfigPathSegment(normalizedRoot)

        internal fun extractConfiguredStremioManifestUrl(
            currentUrl: String,
            pageHtml: String,
            expectedHost: String
        ): String? = VodStremioHelper.extractConfiguredManifestUrl(currentUrl, pageHtml, expectedHost)

        internal fun formatStremioVideoLabel(
            season: Int,
            episodeNumber: Int,
            rawTitle: String,
            movieTitle: String,
            metaType: String,
            totalVideos: Int,
            hasAnySeason: Boolean
        ): String = VodStremioHelper.formatVideoLabel(
            season, episodeNumber, rawTitle, movieTitle, metaType, totalVideos, hasAnySeason
        )

        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private val NGUONC_CATEGORIES: List<VodCategory> = listOf(
            VodCategory("all", "Mới cập nhật"),
            VodCategory("list:phim-le", "Phim Lẻ"),
            VodCategory("list:phim-bo", "Phim Bộ"),
            VodCategory("list:tv-shows", "TV Shows"),
            VodCategory("genre:hoat-hinh", "Hoạt Hình"),
            VodCategory("lang:vietsub", "Vietsub"),
            VodCategory("lang:thuyet-minh", "Thuyết Minh"),
            VodCategory("lang:long-tieng", "Lồng Tiếng"),
            VodCategory("genre:hanh-dong", "Hành Động"),
            VodCategory("genre:tinh-cam", "Tình Cảm"),
            VodCategory("genre:kinh-di", "Kinh Dị"),
            VodCategory("genre:khoa-hoc-vien-tuong", "Viễn Tưởng")
        )
    }
}
