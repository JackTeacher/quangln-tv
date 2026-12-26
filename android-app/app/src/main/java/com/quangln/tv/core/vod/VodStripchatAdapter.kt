package com.quangln.tv.core.vod

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

internal class VodStripchatAdapter(private val client: OkHttpClient) {

    fun fetchCategories(rawUrl: String): List<VodCategory> {
        val origin = normalizeSiteRoot(rawUrl)
        val out = mutableListOf<VodCategory>()
        for (g in GROUPS) {
            val count = fetchCount(origin, g.primaryTag)
            val label = if (count > 0) "${g.label} ($count)" else g.label
            out.add(VodCategory(id = g.categoryId, name = label))
        }
        for (t in QUICK_TAGS) {
            out.add(VodCategory(id = "$TAG_PREFIX${t.primaryTag}:${t.slug}", name = t.label))
        }
        return out
    }

    fun fetchList(rawUrl: String, page: Int, categoryId: String?, keyword: String): VodPage {
        // API v2 ignores offset and SSR tag pages only serve page 1.
        if (page > 1) return VodPage(emptyList(), page, 1, 0)
        val origin = normalizeSiteRoot(rawUrl)
        val kw = keyword.trim()
        if (kw.isNotEmpty()) {
            val enc = URLEncoder.encode(kw, "UTF-8")
            val body = getText("$origin/api/front/v1/search?primaryTag=girls&query=$enc", origin)
            if (body.isEmpty()) error("Không tìm kiếm được trên Stripchat")
            return parseSearchJson(body, origin)
        }
        if (!categoryId.isNullOrBlank() && categoryId.startsWith(TAG_PREFIX)) {
            val rawTag = categoryId.removePrefix(TAG_PREFIX)
            val primary = rawTag.substringBefore(':', "girls").ifBlank { "girls" }
            val slug = rawTag.substringAfter(':', "").trim()
            if (slug.isNotEmpty()) {
                val html = getText("$origin/$primary/$slug", origin)
                if (html.isEmpty()) error("Không tải được tag Stripchat ($slug)")
                val parsed = parseTagPageHtml(html, origin)
                if (parsed.items.isEmpty()) {
                    error("Tag Stripchat chưa có phòng trực tiếp hoặc bị chặn truy cập")
                }
                return parsed
            }
        }
        val group = GROUPS.firstOrNull { it.categoryId == categoryId } ?: GROUPS[0]
        val body = getText("$origin/api/front/v2/models?limit=$MAX_API_LIMIT&offset=0&primaryTag=${group.primaryTag}", origin)
        if (body.isEmpty()) {
            error("Không kết nối được Stripchat (nhà mạng có thể đang chặn hoặc timeout)")
        }
        val parsed = parseBlocksJson(body, origin)
        if (parsed.items.isEmpty()) {
            error("Stripchat không trả về phòng trực tiếp nào (có thể bị chặn IP hoặc đổi API)")
        }
        val count = fetchCount(origin, group.primaryTag).takeIf { it > 0 } ?: parsed.items.size
        return parsed.copy(total = count, pageCount = 1)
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

        val html = getText(pageUrl, origin)
        val state = if (html.isNotEmpty()) extractPreloadedState(html) else null
        val model = state?.jObj("viewCam")?.jObj("model")
            ?: return item.copy(episodes = embedFallback, referer = pageUrl)

        if (!model.jBool("isLive", false)) {
            return item.copy(
                episodes = emptyList(),
                remarks = "OFF",
                categoryName = "Ngoại tuyến",
                referer = pageUrl
            )
        }
        val status = statusOf(model)
        if (isLockedStatus(status)) {
            return item.copy(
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
                ),
                referer = pageUrl
            )
        }

        val streamId = model.jStr("streamName").ifBlank { model.jStr("id") }.trim()
        if (streamId.isEmpty()) {
            return item.copy(episodes = embedFallback, referer = pageUrl)
        }

        for (cdnHost in CDN_HOSTS) {
            val masterUrl = "https://edge-hls.$cdnHost/hls/$streamId/master/${streamId}_auto.m3u8"
            val masterBody = getText(masterUrl, origin)
            if (masterBody.isBlank() || "#EXTM3U" !in masterBody) continue
            val variantUrl = firstHttpUrl(masterBody)
            if (variantUrl != null) {
                val variantBody = getText(variantUrl, origin)
                if (isAdvertPlaylist(variantBody)) {
                    return item.copy(episodes = embedFallback, referer = pageUrl)
                }
            }
            return item.copy(
                episodes = listOf(
                    VodEpisode(
                        label = "LIVE Auto (HLS)",
                        url = masterUrl,
                        streamType = "hls",
                        skipDefaultReferer = true
                    ),
                    VodEpisode(
                        label = "Web Live (Dự phòng)",
                        url = pageUrl,
                        streamType = "embed",
                        headers = mapOf("Referer" to "$origin/"),
                        skipDefaultReferer = true
                    )
                ),
                referer = pageUrl
            )
        }
        return item.copy(episodes = embedFallback, referer = pageUrl)
    }

    private fun fetchCount(origin: String, primaryTag: String): Int {
        val body = getText("$origin/api/front/models/count?primaryTag=$primaryTag", origin)
        if (!body.startsWith("{")) return 0
        return parseJsonObjectOrNull(body)?.jInt("count", 0) ?: 0
    }

    private fun getText(url: String, referer: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_CHROME_UA)
            .header("Accept", "application/json, text/html;q=0.9, */*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", "$referer/")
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

    private data class GroupSpec(val categoryId: String, val primaryTag: String, val label: String)
    private data class TagSpec(val primaryTag: String, val slug: String, val label: String)

    companion object {
        internal const val ITEM_ID_PREFIX = "sc_"
        internal const val TAG_PREFIX = "sctag:"
        internal const val LOCK_PREFIX = "🔒"
        internal const val THUMB_CDN_BASE = "https://static-proxy.strpst.com"
        private const val MAX_API_LIMIT = 60
        private const val DESKTOP_CHROME_UA = VodPornhubAdapter.DESKTOP_CHROME_UA

        private val GROUPS = listOf(
            GroupSpec("all", "girls", "Cô gái"),
            GroupSpec("sc:couples", "couples", "Cặp đôi"),
            GroupSpec("sc:trans", "trans", "Trans"),
            GroupSpec("sc:men", "men", "Nam")
        )

        private val QUICK_TAGS = listOf(
            TagSpec("girls", "vietnamese", "Việt Nam"),
            TagSpec("girls", "asian", "Châu Á"),
            TagSpec("girls", "milf", "Milf"),
            TagSpec("girls", "teen", "Teen 18+"),
            TagSpec("girls", "blonde", "Tóc vàng"),
            TagSpec("girls", "big-tits", "Big tits"),
            TagSpec("girls", "latina", "Latina"),
            TagSpec("girls", "ebony", "Ebony")
        )

        private val CDN_HOSTS = listOf(
            "doppiocdn.media",
            "doppiocdn.org",
            "doppiocdn.com",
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

        private fun toVodItem(model: JsonObject, username: String, origin: String): VodItem {
            val status = statusOf(model)
            val locked = isLockedStatus(status)
            val live = model.jBool("isLive", false) ||
                status.equals("public", ignoreCase = true) ||
                locked
            val thumb = listOf("previewUrlThumbSmall", "previewUrlThumbBig", "avatarUrl")
                .map { absThumbUrl(model.jStr(it)) }
                .firstOrNull { it.isNotEmpty() }
                .orEmpty()
            val viewers = model.jInt("viewersCount", 0)
            val bestPreset = model.jArr("presets")
                ?.mapNotNull { el ->
                    (el as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim()?.takeIf { it.isNotEmpty() }
                }
                ?.firstOrNull()
                .orEmpty()
            val remarks = buildList {
                when {
                    locked -> add("$LOCK_PREFIX Khóa")
                    live -> add("LIVE")
                    else -> add("OFF")
                }
                if (viewers > 0) add("$viewers xem")
                if (bestPreset.isNotEmpty() && !bestPreset.contains("blurred", ignoreCase = true)) {
                    add(bestPreset)
                }
            }.joinToString(" • ")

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
                area = model.jStr("country").trim().uppercase(Locale.US),
                categoryName = categoryName,
                remarks = remarks,
                referer = "$origin/$username",
                modelId = model.jStr("id").trim(),
                modelSlug = username
            )
        }
    }
}
