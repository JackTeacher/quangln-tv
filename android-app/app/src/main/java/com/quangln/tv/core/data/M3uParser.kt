package com.quangln.tv.core.data

import java.net.URI
import java.net.URLDecoder
import java.text.Normalizer

object M3uParser {

    private val attrRegex = Regex("""([\w-]+)\s*=\s*"([^"]*)"""")

    private val palette = listOf(
        "#DC2626", "#0891B2", "#2563EB", "#9333EA", "#16A34A",
        "#EA580C", "#DB2777", "#4F46E5", "#0F766E", "#0284C7"
    )

    fun parsePlaylist(
        content: String,
        defaultGroup: String = "Cá nhân",
        ispTag: String = "",
        sourceId: String = "",
        isAdult18Plus: Boolean = false
    ): List<Channel> {
        val grouped = linkedMapOf<String, Channel>()
        var currentAttrs = emptyMap<String, String>()
        var currentName = ""
        val currentHeaders = mutableMapOf<String, String>()
        val cleanSourceId = sourceId.trim()

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach

            when {
                line.startsWith("#EXTINF:") -> {
                    currentAttrs = attrRegex.findAll(line).associate {
                        it.groupValues[1].lowercase() to it.groupValues[2]
                    }
                    currentName = line.substringAfter(",", "").trim()
                        .ifBlank { currentAttrs["tvg-name"].orEmpty() }
                        .ifBlank { "Kênh IPTV" }
                    currentHeaders.clear()
                }
                line.startsWith("#EXTVLCOPT:") -> {
                    val opt = line.removePrefix("#EXTVLCOPT:").trim()
                    val idx = opt.indexOf('=')
                    if (idx > 0) {
                        val key = opt.substring(0, idx).trim().lowercase()
                        val value = opt.substring(idx + 1).trim()
                        when (key) {
                            "http-referrer", "http-referer" -> currentHeaders["Referer"] = value
                            "http-user-agent" -> currentHeaders["User-Agent"] = value
                            "http-origin" -> currentHeaders["Origin"] = value
                        }
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    if (currentName.isNotBlank()) {
                        val (cleanUrl, pipeHeaders) = parseInlinePipeHeaders(line)
                        if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                            val mergedHeaders = LinkedHashMap(currentHeaders).apply {
                                putAll(pipeHeaders)
                            }
                            val baseId = slugify(currentAttrs["tvg-id"].orEmpty().ifBlank { currentName })
                            val id = if (cleanSourceId.isNotEmpty()) "${cleanSourceId.take(16)}_$baseId" else baseId
                            val rawGroup = currentAttrs["group-title"]
                                ?.split(";")
                                ?.firstOrNull()
                                ?.trim()
                                .orEmpty()
                            val group = localizeGroupToVietnamese(rawGroup, fallback = defaultGroup)
                            val isYouTube = isYouTubeUrl(cleanUrl)
                            val isMpegTs = isMpegTsUrl(cleanUrl)
                            val cleanTag = ispTag.trim().lowercase()
                            val isLan = isPrivateLanUrl(cleanUrl)
                            val tags = buildList {
                                if (cleanTag.isNotEmpty()) add(cleanTag)
                                if (isLan && "home_lan" !in this) add("home_lan")
                            }
                            val stream = StreamSource(
                                type = when {
                                    isYouTube -> "youtube"
                                    isMpegTs -> "mpegts"
                                    else -> "hls"
                                },
                                label = when {
                                    isYouTube -> "YouTube Live"
                                    isMpegTs -> "MPEG-TS Direct"
                                    else -> "M3U Stream"
                                },
                                url = cleanUrl,
                                headers = mergedHeaders,
                                latencyMs = 45,
                                ispTags = tags,
                                lanOnly = isLan
                            )
                            val resolvedAge = if (isAdult18Plus) "18+" else currentAttrs["age-rating"].orEmpty()
                            val existing = grouped[id]
                            if (existing == null) {
                                grouped[id] = Channel(
                                    id = id,
                                    name = currentName,
                                    short = makeShort(currentName),
                                    group = group,
                                    quality = if ("4k" in currentName.lowercase()) "4K" else "1080p",
                                    epgId = currentAttrs["tvg-id"].orEmpty(),
                                    color = palette[kotlin.math.abs(id.hashCode()) % palette.size],
                                    logo = currentAttrs["tvg-logo"].orEmpty(),
                                    ageRating = resolvedAge,
                                    sourceId = cleanSourceId,
                                    streams = listOf(stream)
                                )
                            } else {
                                grouped[id] = existing.copy(
                                    ageRating = if (isAdult18Plus) "18+" else existing.ageRating,
                                    streams = existing.streams + stream
                                )
                            }
                        }
                    }
                    currentName = ""
                    currentAttrs = emptyMap()
                    currentHeaders.clear()
                }
            }
        }
        return grouped.values.toList()
    }

    fun parseRawUrlLines(
        content: String,
        defaultGroup: String = "Cá nhân",
        ispTag: String = "",
        sourceId: String = "",
        isAdult18Plus: Boolean = false
    ): List<Channel> {
        val cleanSourceId = sourceId.trim()
        val result = ArrayList<Channel>()
        val seen = HashSet<String>()
        var idx = 0
        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val (cleanUrl, pipeHeaders) = parseInlinePipeHeaders(line)
            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return@forEach
            if (!seen.add(cleanUrl)) return@forEach
            idx++
            val hostLabel = runCatching {
                URI(cleanUrl).path.orEmpty().substringAfterLast('/').substringBefore('.').trim()
            }.getOrDefault("").ifBlank { "Kênh $idx" }
            val idBase = slugify("${hostLabel}_$idx")
            val id = if (cleanSourceId.isNotEmpty()) "${cleanSourceId.take(16)}_$idBase" else "raw_$idBase"
            val isYt = isYouTubeUrl(cleanUrl)
            val isTs = isMpegTsUrl(cleanUrl)
            val isLan = isPrivateLanUrl(cleanUrl)
            val cleanTag = ispTag.trim().lowercase()
            val tags = buildList {
                if (cleanTag.isNotEmpty()) add(cleanTag)
                if (isLan && "home_lan" !in this) add("home_lan")
            }
            result.add(
                Channel(
                    id = id,
                    name = hostLabel.replace('_', ' ').replace('-', ' ').trim().ifBlank { "Kênh $idx" },
                    short = makeShort(hostLabel),
                    group = defaultGroup,
                    quality = "1080p",
                    color = palette[kotlin.math.abs(id.hashCode()) % palette.size],
                    ageRating = if (isAdult18Plus) "18+" else "",
                    sourceId = cleanSourceId,
                    catchup = false,
                    streams = listOf(
                        StreamSource(
                            type = when {
                                isYt -> "youtube"
                                isTs -> "mpegts"
                                else -> "hls"
                            },
                            label = if (isYt) "YouTube Live" else if (isTs) "MPEG-TS Direct" else "M3U Stream",
                            url = cleanUrl,
                            headers = pipeHeaders,
                            latencyMs = 45,
                            ispTags = tags,
                            lanOnly = isLan
                        )
                    )
                )
            )
        }
        return result
    }

    fun createSingleCustomChannel(
        name: String,
        rawUrl: String,
        group: String,
        referer: String = "",
        userAgent: String = "",
        ispTag: String = "",
        isAdult18Plus: Boolean = false
    ): Channel {
        val (cleanUrl, pipeHeaders) = parseInlinePipeHeaders(rawUrl.trim())
        val headers = LinkedHashMap(pipeHeaders)
        if (referer.isNotBlank()) headers["Referer"] = referer.trim()
        if (userAgent.isNotBlank()) headers["User-Agent"] = userAgent.trim()

        val isYt = isYouTubeUrl(cleanUrl)
        val isTs = isMpegTsUrl(cleanUrl)
        val isLan = isPrivateLanUrl(cleanUrl)
        val cleanTag = ispTag.trim().lowercase()
        val tags = buildList {
            if (cleanTag.isNotEmpty()) add(cleanTag)
            if (isLan && "home_lan" !in this) add("home_lan")
        }
        val id = "custom_${slugify(name)}_${System.currentTimeMillis() % 100000}"
        return Channel(
            id = id,
            name = name.trim(),
            short = makeShort(name),
            group = localizeGroupToVietnamese(group, fallback = "Cá nhân"),
            quality = "1080p",
            color = "#0891B2",
            ageRating = if (isAdult18Plus) "18+" else "",
            catchup = false,
            streams = listOf(
                StreamSource(
                    type = when {
                        isYt -> "youtube"
                        isTs -> "mpegts"
                        else -> "hls"
                    },
                    label = when {
                        isYt -> "YouTube Live (Cá nhân)"
                        isTs -> "MPEG-TS / udpxy"
                        else -> "Custom HLS"
                    },
                    url = cleanUrl,
                    headers = headers,
                    latencyMs = 38,
                    ispTags = tags,
                    lanOnly = isLan
                )
            )
        )
    }

    fun parseInlinePipeHeaders(rawUrl: String): Pair<String, Map<String, String>> {
        val pipeIdx = rawUrl.indexOf('|')
        if (pipeIdx < 0) return rawUrl.trim() to emptyMap()

        val baseUrl = rawUrl.substring(0, pipeIdx).trim()
        val query = rawUrl.substring(pipeIdx + 1)
        val headers = linkedMapOf<String, String>()
        query.split('&').forEach { pair ->
            val eqIdx = pair.indexOf('=')
            if (eqIdx > 0) {
                val k = pair.substring(0, eqIdx).trim().lowercase()
                val v = runCatching { URLDecoder.decode(pair.substring(eqIdx + 1).trim(), "UTF-8") }
                    .getOrDefault(pair.substring(eqIdx + 1).trim())
                when (k) {
                    "referer", "referrer", "http-referrer" -> headers["Referer"] = v
                    "user-agent", "http-user-agent" -> headers["User-Agent"] = v
                    "origin" -> headers["Origin"] = v
                }
            }
        }
        return baseUrl to headers
    }

    fun isYouTubeUrl(url: String): Boolean {
        val lower = url.lowercase()
        return "youtube.com/" in lower || "youtu.be/" in lower
    }

    fun isMpegTsUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (".m3u8" in lower) return false
        return "/udp/" in lower || "/rtp/" in lower || "/stream/channel" in lower || lower.endsWith(".ts")
    }

    fun isPrivateLanUrl(url: String): Boolean {
        val host = runCatching { URI(url).host.orEmpty().lowercase() }.getOrDefault("")
        if (host.isEmpty()) return false
        if (host == "localhost" || host.endsWith(".local")) return true
        if (host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("127.")) return true
        val parts = host.split('.')
        if (parts.size == 4) {
            val a = parts[0].toIntOrNull() ?: -1
            val b = parts[1].toIntOrNull() ?: -1
            if (a == 172 && b in 16..31) return true
            if (a == 100 && b in 64..127) return true
        }
        return false
    }

    fun localizeGroupToVietnamese(rawGroup: String, fallback: String = "Tổng hợp"): String {
        val cleaned = rawGroup.trim()
        if (cleaned.isEmpty()) return fallback
        val norm = normalizeVietnamese(cleaned)
        return when {
            "quoc gia" in norm || "national" in norm || norm == "vtv" -> "Quốc gia"
            "giai tri" in norm || "entertainment" in norm -> "Giải trí"
            "the thao" in norm || "sport" in norm -> "Thể thao"
            "phim truyen" in norm || "movie" in norm || "cinema" in norm -> "Phim truyện"
            "phim bo" in norm || "series" in norm -> "Phim bộ"
            "thieu nhi" in norm || "kid" in norm -> "Thiếu nhi"
            "khoa hoc" in norm || "documentary" in norm || "science" in norm -> "Khoa học"
            "am nhac" in norm || "music" in norm -> "Âm nhạc"
            "dia phuong" in norm || "local" in norm || "regional" in norm -> "Địa phương"
            "tin tuc" in norm || "thoi su" in norm || "news" in norm -> "Tin tức"
            "quoc te" in norm || "international" in norm -> "Quốc tế"
            "han quoc" in norm || "korea" in norm -> "Hàn Quốc"
            "nhat ban" in norm || "japan" in norm -> "Nhật Bản"
            norm == "htv" -> "HTV"
            "ca nhan" in norm || "custom" in norm || "iptv m3u" in norm -> "Cá nhân"
            "tong hop" in norm || "general" in norm || "undefined" in norm || "other" in norm || "misc" in norm -> "Tổng hợp"
            "doi song" in norm || "lifestyle" in norm -> "Đời sống"
            "van hoa" in norm || "culture" in norm -> "Văn hóa"
            "mua sam" in norm || "shop" in norm -> "Mua sắm"
            "ton giao" in norm || "religi" in norm -> "Tôn giáo"
            "giao duc" in norm || "education" in norm -> "Giáo dục"
            "am thuc" in norm || "cook" in norm || "food" in norm -> "Ẩm thực"
            "gia dinh" in norm || "family" in norm -> "Gia đình"
            "kinh te" in norm || "business" in norm || "finance" in norm -> "Kinh tế"
            "kham pha" in norm || "outdoor" in norm || "nature" in norm -> "Khám phá"
            "du lich" in norm || "travel" in norm -> "Du lịch"
            "hoat hinh" in norm || "animation" in norm || "cartoon" in norm -> "Hoạt hình"
            "hai kich" in norm || "comedy" in norm -> "Hài kịch"
            "kinh dien" in norm || "classic" in norm -> "Kinh điển"
            "thoi tiet" in norm || "weather" in norm -> "Thời tiết"
            "xe co" in norm || norm == "auto" -> "Xe cộ"
            "chinh luan" in norm || "legislative" in norm -> "Chính luận"
            "thu gian" in norm || "relax" in norm -> "Thư giãn"
            "suc khoe" in norm || "health" in norm -> "Sức khỏe"
            "cong nghe" in norm || "tech" in norm -> "Công nghệ"
            else -> cleaned
        }
    }

    fun normalizeVietnamese(input: String): String {
        val replaced = input.replace('đ', 'd').replace('Đ', 'D')
        val normalized = Normalizer.normalize(replaced, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase()
    }

    fun belongsToChannelSource(ch: Channel, sourceId: String): Boolean {
        val clean = sourceId.trim()
        if (clean.isEmpty()) return false
        val sid = ch.sourceId.trim()
        return sid == clean || (sid.isEmpty() && ch.id.startsWith("${clean.take(16)}_"))
    }

    fun filterVisibleCustomChannels(
        customChannels: List<Channel>,
        sources: List<CustomChannelSource>
    ): List<Channel> {
        if (customChannels.isEmpty()) return emptyList()
        val disabledSourceIds = sources.asSequence()
            .filterNot { it.enabled }
            .map { it.id.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        val adultSourceIds = sources.asSequence()
            .filter { it.isAdult18Plus }
            .map { it.id.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        if (disabledSourceIds.isEmpty()) {
            return customChannels.map { ch ->
                if (ch.sourceId.trim() in adultSourceIds && !ch.isAdult18Plus) {
                    ch.copy(ageRating = "18+")
                } else {
                    ch
                }
            }
        }
        val disabledPrefixes = disabledSourceIds.map { "${it.take(16)}_" }
        val enabledUrls = HashSet<String>()
        val disabledUrls = HashSet<String>()
        customChannels.forEach { ch ->
            val sid = ch.sourceId.trim()
            val isDisabled = (sid.isNotEmpty() && sid in disabledSourceIds) ||
                (sid.isEmpty() && disabledPrefixes.any { ch.id.startsWith(it) })
            val isOwnedEnabled = sid.isNotEmpty() && sid !in disabledSourceIds
            if (isDisabled || isOwnedEnabled) {
                ch.streams.forEach { st ->
                    val norm = st.url.trim().lowercase()
                    if (norm.isNotEmpty()) {
                        if (isDisabled) disabledUrls.add(norm)
                        if (isOwnedEnabled) enabledUrls.add(norm)
                    }
                }
            }
        }
        return customChannels.filterNot { ch ->
            val sid = ch.sourceId.trim()
            when {
                sid.isNotEmpty() && sid in disabledSourceIds -> true
                sid.isEmpty() && disabledPrefixes.any { ch.id.startsWith(it) } -> true
                sid.isEmpty() && ch.streams.isNotEmpty() && disabledUrls.isNotEmpty() -> {
                    ch.streams.all { st ->
                        val norm = st.url.trim().lowercase()
                        norm.isNotEmpty() && norm in disabledUrls && norm !in enabledUrls
                    }
                }
                else -> false
            }
        }.map { ch ->
            if (ch.sourceId.trim() in adultSourceIds && !ch.isAdult18Plus) {
                ch.copy(ageRating = "18+")
            } else {
                ch
            }
        }
    }

    internal fun slugify(input: String): String {
        val norm = normalizeVietnamese(input)
        return norm.replace(Regex("[^a-z0-9]+"), "").take(24).ifBlank { "custom" }
    }

    private fun makeShort(name: String): String {
        val tokens = normalizeVietnamese(name).uppercase()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() && it !in setOf("HD", "FHD", "SD", "4K", "TV") }
        return when {
            tokens.isEmpty() -> name.take(4).uppercase().ifBlank { "TV" }
            tokens.size == 1 -> tokens[0].take(5)
            else -> (tokens[0].take(3) + tokens[1].take(2)).take(5)
        }
    }
}
