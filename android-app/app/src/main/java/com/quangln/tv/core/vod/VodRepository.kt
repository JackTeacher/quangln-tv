package com.quangln.tv.core.vod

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

    fun detectProtocolLabelSync(rawUrl: String): String {
        val lower = rawUrl.trim().lowercase(Locale.US)
        return when {
            "manifest.json" in lower || "stremio" in lower -> "Stremio"
            "nguonc" in lower || "/api/films" in lower || "/api/film" in lower -> "NguonC"
            "phimapi.com" in lower -> "KKPhim"
            "ophim" in lower -> "OPhim"
            "provide/vod" in lower || "api.php" in lower || "ac=" in lower -> "MacCMS"
            else -> ""
        }
    }

    suspend fun probeSource(source: VodApiSource): VodSourceHealth = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val syncTag = detectProtocolLabelSync(source.baseUrl)
        val result = fetchCustomList(source.baseUrl, 1, "all", "")
        val ping = (System.currentTimeMillis() - started).toInt().coerceAtLeast(1)
        result.fold(
            onSuccess = { page ->
                val protoLabel = syncTag.ifBlank {
                    when (protocolCache[normalizeBaseUrl(source.baseUrl)]) {
                        CustomVodProtocol.NGUONC_REST -> "NguonC"
                        CustomVodProtocol.KKPHIM_REST -> "KKPhim"
                        CustomVodProtocol.MACCMS -> "MacCMS"
                        CustomVodProtocol.STREMIO_ADDON -> "Stremio"
                        null -> "REST"
                    }
                }
                val resolvedCats = if (page.dynamicCategories.size > 1) {
                    page.dynamicCategories
                } else {
                    fetchCustomCategories(source.baseUrl).getOrNull().orEmpty()
                }
                val isAdultProbe = VodAdultContentFilter.isAdultUrl(source.baseUrl) ||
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
        val suggested = when {
            manifestTitle.isNotBlank() -> manifestTitle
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
        VodUrlProbeResult(
            url = clean,
            ok = health.status == VodHealthStatus.ALIVE || health.status == VodHealthStatus.SLOW,
            protocolLabel = health.protocolLabel,
            suggestedName = suggested,
            pingMs = health.pingMs,
            totalItems = health.totalItems,
            categoryCount = health.categoryCount,
            errorMessage = health.errorMessage,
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
                    val proto = optCleanString(o, "protocol").ifBlank {
                        detectProtocolLabelSync(rawSourceUrl).ifBlank { "HTTP" }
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
        if (kidsOnly) return@withContext Result.success(emptyList())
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
            }
        }
    }

    suspend fun fetchCustomList(
        baseUrl: String,
        page: Int,
        categoryId: String?,
        keyword: String
    ): Result<VodPage> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeBaseUrl(baseUrl)
            when (resolveProtocol(clean)) {
                CustomVodProtocol.MACCMS -> fetchMacCmsList(clean, page, categoryId, keyword).getOrThrow()
                CustomVodProtocol.KKPHIM_REST -> fetchKkPhimList(normalizeKkPhimRoot(clean), page, categoryId, keyword)
                CustomVodProtocol.NGUONC_REST -> fetchNguonCList(normalizeNguonCApiBase(clean), page, categoryId, keyword)
                CustomVodProtocol.STREMIO_ADDON -> fetchStremioList(normalizeStremioRoot(clean), page, categoryId, keyword)
            }
        }
    }

    suspend fun fetchCustomDetail(baseUrl: String, item: VodItem): Result<VodItem> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeBaseUrl(baseUrl)
            when (resolveProtocol(clean)) {
                CustomVodProtocol.MACCMS -> fetchMacCmsDetail(clean, item).getOrThrow()
                CustomVodProtocol.KKPHIM_REST -> fetchKkPhimDetail(normalizeKkPhimRoot(clean), item)
                CustomVodProtocol.NGUONC_REST -> fetchNguonCDetail(normalizeNguonCApiBase(clean), item)
                CustomVodProtocol.STREMIO_ADDON -> fetchStremioDetail(normalizeStremioRoot(clean), item)
            }
        }
    }

    private fun resolveProtocol(cleanBase: String): CustomVodProtocol {
        protocolCache[cleanBase]?.let { return it }
        val lower = cleanBase.lowercase(Locale.US)
        val detected = when {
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
        val baseProbe = runCatching { executeGet(cleanBase, cleanBase) }.getOrNull()?.trim().orEmpty()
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
                    if (slug.isNotBlank() && name.isNotBlank()) {
                        add(VodCategory(id = "genre:$slug", name = name))
                    }
                    if (size >= 16) break
                }
            }
        }.getOrDefault(emptyList())
        return (base + genreCats).distinctBy { it.id }
    }

    private fun fetchKkPhimList(
        root: String,
        page: Int,
        categoryId: String?,
        keyword: String
    ): VodPage {
        val safePage = page.coerceAtLeast(1)
        val kw = keyword.trim()
        val cat = categoryId?.trim().orEmpty()
        val body = when {
            kw.isNotEmpty() ->
                executeGet("$root/v1/api/tim-kiem?keyword=${encodeQuery(kw)}&page=$safePage&limit=24", root)
            cat.startsWith("list:") -> {
                val slug = cat.removePrefix("list:")
                executeGet("$root/v1/api/danh-sach/${encodePathSegment(slug)}?page=$safePage&limit=24", root)
            }
            cat.startsWith("genre:") -> {
                val slug = cat.removePrefix("genre:")
                executeGet("$root/v1/api/the-loai/${encodePathSegment(slug)}?page=$safePage&limit=24", root)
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
        keyword: String
    ): VodPage {
        val safePage = page.coerceAtLeast(1)
        val kw = keyword.trim()
        val cat = categoryId?.trim().orEmpty()
        val url = when {
            kw.isNotEmpty() ->
                "$apiBase/films/search?keyword=${encodeQuery(kw)}&page=$safePage"
            cat.startsWith("list:") ->
                "$apiBase/films/danh-sach/${encodePathSegment(cat.removePrefix("list:"))}?page=$safePage"
            cat.startsWith("genre:") ->
                "$apiBase/films/the-loai/${encodePathSegment(cat.removePrefix("genre:"))}?page=$safePage"
            cat.startsWith("lang:") ->
                "$apiBase/films/ngon-ngu/${encodePathSegment(cat.removePrefix("lang:"))}?page=$safePage"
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

    private fun normalizeStremioRoot(raw: String): String {
        val clean = normalizeBaseUrl(raw).trimEnd('/')
        return if (clean.endsWith("/manifest.json", ignoreCase = true)) {
            clean.substring(0, clean.length - "/manifest.json".length).trimEnd('/')
        } else {
            clean
        }
    }

    private fun fetchStremioManifest(root: String): JSONObject {
        stremioManifestCache[root]?.let { return it }
        val body = executeGet("$root/manifest.json", root)
        val obj = JSONObject(body)
        stremioManifestCache[root] = obj
        return obj
    }

    private fun fetchStremioCategories(root: String): List<VodCategory> {
        val manifest = fetchStremioManifest(root)
        val catalogs = manifest.optJSONArray("catalogs") ?: return listOf(VodCategory("all", "Tất cả"))
        val cats = buildList {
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
        return if (cats.isEmpty()) listOf(VodCategory("all", "Tất cả")) else cats
    }

    private fun fetchStremioList(
        root: String,
        page: Int,
        categoryId: String?,
        keyword: String
    ): VodPage {
        val manifest = fetchStremioManifest(root)
        val catalogsArr = manifest.optJSONArray("catalogs") ?: JSONArray()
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
        if (kw.isNotEmpty()) {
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
            val first = catalogsArr.optJSONObject(0)
            targetType = optCleanString(first, "type").ifBlank { "movie" }
            targetCid = optCleanString(first, "id").ifBlank { "top" }
        }

        val safePage = page.coerceAtLeast(1)
        val url = when {
            kw.isNotEmpty() -> "$root/catalog/${encodePathSegment(targetType)}/${encodePathSegment(targetCid)}/search=${encodePathSegment(kw)}.json"
            safePage > 1 -> "$root/catalog/${encodePathSegment(targetType)}/${encodePathSegment(targetCid)}/skip=${(safePage - 1) * 20}.json"
            else -> "$root/catalog/${encodePathSegment(targetType)}/${encodePathSegment(targetCid)}.json"
        }

        val body = executeGet(url, root)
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

    private data class StremioStreamParseResult(
        val episodes: List<VodEpisode>,
        val rawStreamCount: Int
    )

    private fun extractStremioHttpEpisodes(streamUrl: String, labelPrefix: String): StremioStreamParseResult {
        val body = runCatching { executeGet(streamUrl, streamUrl) }.getOrNull()?.trim().orEmpty()
        if (!body.startsWith("{")) return StremioStreamParseResult(emptyList(), 0)
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return StremioStreamParseResult(emptyList(), 0)
        val streams = root.optJSONArray("streams") ?: return StremioStreamParseResult(emptyList(), 0)
        val eps = buildList {
            for (i in 0 until streams.length()) {
                val s = streams.optJSONObject(i) ?: continue
                val directUrl = optCleanString(s, "url")
                if (!directUrl.startsWith("http://") && !directUrl.startsWith("https://")) continue
                val pathOnly = directUrl.substringBefore("?").lowercase(Locale.US)
                val streamType = if (pathOnly.endsWith(".mp4") || pathOnly.endsWith(".mkv") || pathOnly.endsWith(".webm")) {
                    "mp4"
                } else {
                    "hls"
                }
                val sName = optCleanString(s, "title").ifBlank { optCleanString(s, "name") }
                    .lineSequence().firstOrNull().orEmpty().take(26)
                val label = when {
                    labelPrefix.isNotBlank() && sName.isNotBlank() -> "$labelPrefix ($sName)"
                    labelPrefix.isNotBlank() -> labelPrefix
                    sName.isNotBlank() -> sName
                    else -> "Server ${i + 1}"
                }
                add(VodEpisode(label = label, url = directUrl, streamType = streamType))
            }
        }.distinctBy { it.url }
        return StremioStreamParseResult(eps, streams.length())
    }

    private suspend fun fetchStremioDetail(root: String, item: VodItem): VodItem {
        val (metaType, metaId) = if ('|' in item.id) {
            item.id.substringBefore('|') to item.id.substringAfter('|')
        } else {
            "movie" to item.id
        }
        val metaObj = runCatching {
            val body = executeGet("$root/meta/${encodePathSegment(metaType)}/${encodePathSegment(metaId)}.json", root)
            JSONObject(body).optJSONObject("meta")
        }.getOrNull()

        val title = optCleanString(metaObj, "name").ifBlank { item.title }
        val poster = optCleanString(metaObj, "poster").ifBlank { item.posterUrl }
        val year = optCleanString(metaObj, "releaseInfo").ifBlank { item.year }
        val genres = readJsonString(metaObj?.opt("genres")).ifBlank { item.categoryName }
        val desc = cleanHtmlText(optCleanString(metaObj, "description")).ifBlank { item.description }

        val videosArr = metaObj?.optJSONArray("videos")
        val episodes: List<VodEpisode>
        var totalRawStreams = 0

        if (videosArr != null && videosArr.length() > 0) {
            val targets = buildList {
                for (i in 0 until videosArr.length().coerceAtMost(12)) {
                    val v = videosArr.optJSONObject(i) ?: continue
                    val vid = optCleanString(v, "id")
                    if (vid.isBlank()) continue
                    val season = v.optInt("season", 0)
                    val epNum = v.optInt("episode", i + 1)
                    val epTitle = optCleanString(v, "title").ifBlank { optCleanString(v, "name") }
                    val prefix = if (season > 0) "S${season}E${epNum}" else "Tập $epNum"
                    val fullPrefix = if (epTitle.isNotBlank()) "$prefix - ${epTitle.take(20)}" else prefix
                    add(vid to fullPrefix)
                }
            }
            val resolved = coroutineScope {
                targets.map { (vid, labelPrefix) ->
                    async {
                        withTimeoutOrNull(4_500L) {
                            extractStremioHttpEpisodes(
                                "$root/stream/${encodePathSegment(metaType)}/${encodePathSegment(vid)}.json",
                                labelPrefix
                            )
                        } ?: StremioStreamParseResult(emptyList(), 0)
                    }
                }.awaitAll()
            }
            totalRawStreams = resolved.sumOf { it.rawStreamCount }
            episodes = resolved.flatMap { it.episodes }.distinctBy { it.url }
        } else {
            val res = extractStremioHttpEpisodes(
                "$root/stream/${encodePathSegment(metaType)}/${encodePathSegment(metaId)}.json",
                ""
            )
            totalRawStreams = res.rawStreamCount
            episodes = res.episodes
        }

        if (episodes.isEmpty() && totalRawStreams > 0) {
            error("Addon này chỉ cung cấp torrent/P2P, chưa hỗ trợ link phát HTTP trực tiếp (.m3u8/.mp4)")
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
            val root = JSONObject(executeGet(url, cleanBase))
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

            val root = JSONObject(executeGet(url, cleanBase))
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
            val root = JSONObject(executeGet(url, cleanBase))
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

    private fun decodeSafePath(path: String): String =
        path.split('/').joinToString("/") { part -> encodePathSegment(part) }

    private fun encodeFilePath(fileName: String): String = decodeSafePath(fileName)

    companion object {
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
