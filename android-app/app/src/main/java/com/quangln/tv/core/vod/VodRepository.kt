package com.quangln.tv.core.vod

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

class VodRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun fetchArchiveList(
        page: Int,
        category: VodCategory,
        keyword: String,
        kidsOnly: Boolean
    ): Result<VodPage> = withContext(Dispatchers.IO) {
        runCatching {
            val safePage = page.coerceAtLeast(1)
            val baseFilter = when {
                kidsOnly && !category.kidsSafe -> "collection:(animationandcartoons OR Comedy_Films OR prelinger OR nasa)"
                category.queryFilter.isNotBlank() -> category.queryFilter
                else -> "collection:(feature_films OR animationandcartoons)"
            }
            val cleanKw = keyword.trim().replace(Regex("[\"'():]"), " ")
            val query = buildString {
                append("(").append(baseFilter).append(") AND mediatype:(movies) AND format:(\"MPEG4\" OR \"h.264\") -title:(sex)")
                if (cleanKw.isNotBlank()) {
                    append(" AND (").append(cleanKw).append(")")
                }
            }
            val rows = 24
            val url = buildString {
                append("https://archive.org/advancedsearch.php?q=").append(encodeQuery(query))
                append("&fl[]=identifier&fl[]=title&fl[]=year&fl[]=description&fl[]=runtime")
                append("&sort[]=downloads+desc")
                append("&rows=").append(rows)
                append("&page=").append(safePage)
                append("&output=json")
            }

            val root = JSONObject(executeGet(url, null))
            val resp = root.optJSONObject("response") ?: JSONObject()
            val numFound = resp.optInt("numFound", 0)
            val docs = resp.optJSONArray("docs") ?: JSONArray()

            val items = buildList {
                for (i in 0 until docs.length()) {
                    val doc = docs.optJSONObject(i) ?: continue
                    val id = doc.optString("identifier").trim()
                    if (id.isBlank()) continue
                    val rawTitle = readJsonString(doc.opt("title")).ifBlank { id }
                    val rawYear = readJsonString(doc.opt("year"))
                    val rawRuntime = readJsonString(doc.opt("runtime"))
                    val rawDesc = cleanHtmlText(readJsonString(doc.opt("description")))
                    add(
                        VodItem(
                            id = id,
                            sourceMode = VodSourceMode.ARCHIVE_ORG,
                            title = rawTitle,
                            posterUrl = "https://archive.org/services/img/${encodePathSegment(id)}",
                            year = rawYear,
                            area = "Public Domain",
                            categoryName = category.name,
                            remarks = rawRuntime,
                            description = rawDesc,
                            episodes = emptyList(),
                            referer = ""
                        )
                    )
                }
            }

            val totalPages = if (numFound > 0) ceil(numFound.toDouble() / rows).toInt().coerceAtLeast(1) else 1
            VodPage(
                items = items,
                page = safePage,
                pageCount = totalPages,
                total = numFound
            )
        }
    }

    suspend fun fetchArchiveDetail(item: VodItem): Result<VodItem> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://archive.org/metadata/${encodePathSegment(item.id)}"
            val root = JSONObject(executeGet(url, null))
            val files = root.optJSONArray("files") ?: JSONArray()
            val metadata = root.optJSONObject("metadata")

            val normalMp4s = mutableListOf<String>()
            val lowResMp4s = mutableListOf<String>()
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name").trim()
                if (!name.lowercase(Locale.US).endsWith(".mp4")) continue
                if (name.lowercase(Locale.US).endsWith("_512kb.mp4")) {
                    lowResMp4s.add(name)
                } else {
                    normalMp4s.add(name)
                }
            }

            val chosenFiles = (normalMp4s.ifEmpty { lowResMp4s }).distinct().take(20)
            if (chosenFiles.isEmpty()) {
                error("Mục này chưa có tệp MP4 phát trực tiếp trên Archive.org")
            }

            val encodedId = encodePathSegment(item.id)
            val episodes = chosenFiles.mapIndexed { idx, fileName ->
                val cleanLabel = fileName.substringAfterLast('/').substringBeforeLast('.')
                    .replace('_', ' ')
                    .ifBlank { "Phần ${idx + 1}" }
                    .take(28)
                val label = if (chosenFiles.size == 1) "Phát phim (MP4)" else "${idx + 1}. $cleanLabel"
                VodEpisode(
                    label = label,
                    url = "https://archive.org/download/$encodedId/${encodeFilePath(fileName)}",
                    streamType = "mp4"
                )
            }

            val enrichedDesc = item.description.ifBlank {
                cleanHtmlText(readJsonString(metadata?.opt("description")))
            }
            val enrichedYear = item.year.ifBlank {
                readJsonString(metadata?.opt("year"))
            }

            item.copy(
                year = enrichedYear,
                description = enrichedDesc,
                episodes = episodes
            )
        }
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
    }
}
