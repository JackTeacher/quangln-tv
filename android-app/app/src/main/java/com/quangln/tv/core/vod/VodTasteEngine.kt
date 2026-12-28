package com.quangln.tv.core.vod

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.roundToInt

data class VodCapabilityFilter(
    val only4k: Boolean = false,
    val exoOnly: Boolean = false,
    val vietsubOnly: Boolean = false,
    val hideWatched: Boolean = false
) {
    val activeCount: Int
        get() = (if (only4k) 1 else 0) +
            (if (exoOnly) 1 else 0) +
            (if (vietsubOnly) 1 else 0) +
            (if (hideWatched) 1 else 0)

    val hasAnyActive: Boolean
        get() = activeCount > 0

    fun clear(): VodCapabilityFilter = VodCapabilityFilter()

    fun toggle(flag: String): VodCapabilityFilter = when (flag.trim().lowercase(Locale.US)) {
        "4k", "only4k" -> copy(only4k = !only4k)
        "exo", "exoonly" -> copy(exoOnly = !exoOnly)
        "vietsub", "vietsubonly" -> copy(vietsubOnly = !vietsubOnly)
        "hide_watched", "hidewatched", "unwatched" -> copy(hideWatched = !hideWatched)
        else -> this
    }
}

@Serializable
data class VodPinnedFilterShelf(
    val id: String,
    val label: String,
    val sourceId: String = "",
    val sourceName: String = "",
    val categoryId: String = "all",
    val categoryLabel: String = "",
    val countrySlug: String = "all",
    val countryLabel: String = "",
    val year: String = "all",
    val only4k: Boolean = false,
    val exoOnly: Boolean = false,
    val vietsubOnly: Boolean = false,
    val hideWatched: Boolean = false,
    val pbSortId: String = "",
    val pbDurationId: String = "",
    val pbModelCatSlugs: List<String> = emptyList(),
    val pbModelCatLabels: Map<String, String> = emptyMap(),
    val vlSortId: String = "",
    val createdAtMs: Long = 0L
) {
    fun toCapabilityFilter(): VodCapabilityFilter = VodCapabilityFilter(
        only4k = only4k,
        exoOnly = exoOnly,
        vietsubOnly = vietsubOnly,
        hideWatched = hideWatched
    )

    fun summaryTokens(): List<String> = buildList {
        if (categoryId != "all" && categoryLabel.isNotBlank()) add(categoryLabel)
        if (countrySlug != "all" && countryLabel.isNotBlank()) add(countryLabel)
        if (year != "all" && year.isNotBlank()) add(year)
        if (only4k) add("4K")
        if (exoOnly) add("ExoPlayer")
        if (vietsubOnly) add("Vietsub")
        if (hideWatched) add("Chưa xem")
        if (pbDurationId.isNotBlank() && pbDurationId != VodPimpBunnyDuration.ANY.id) {
            VodPimpBunnyDuration.entries.firstOrNull { it.id == pbDurationId }?.let { add(it.label) }
        }
        if (pbSortId.isNotBlank() && pbSortId != VodPimpBunnySort.LATEST.id) {
            VodPimpBunnySort.entries.firstOrNull { it.id == pbSortId }?.let { add(it.label) }
        }
        if (pbModelCatSlugs.isNotEmpty()) {
            add("${pbModelCatSlugs.size} tiêu chí")
        }
        if (vlSortId.isNotBlank() && vlSortId != VodVideoLibrarySort.LATEST.id) {
            VodVideoLibrarySort.entries.firstOrNull { it.id == vlSortId }?.let { add(it.label) }
        }
    }

    fun filterSignature(): String = listOf(
        sourceId,
        categoryId,
        countrySlug,
        year,
        only4k,
        exoOnly,
        vietsubOnly,
        hideWatched,
        pbSortId,
        pbDurationId,
        pbModelCatSlugs.sorted().joinToString(","),
        vlSortId
    ).joinToString("|")
}

data class VodTasteMatch(
    val item: VodItem,
    val scorePercent: Int,
    val reason: String
)

enum class VodDecisionTimeBucket(val id: String, val label: String, val subtitle: String) {
    SHORT("short", "< 30 phút", "Clip / Ngắn"),
    MOVIE("movie", "90–120 phút", "Phim lẻ"),
    SERIES("series", "Phim bộ", "Nhiều tập")
}

enum class VodDecisionPace(val id: String, val label: String) {
    CALM("calm", "Nhẹ nhàng"),
    BALANCED("balanced", "Cân bằng"),
    INTENSE("intense", "Kịch tính")
}

enum class VodDecisionPref(val id: String, val label: String) {
    ANY("any", "Mọi loại"),
    ONLY_4K("4k", "Chỉ 4K / HD+"),
    UNWATCHED("unwatched", "Chưa xem"),
    VIETSUB("vietsub", "Có Vietsub")
}

data class VodBentoTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val categoryId: String,
    val countrySlug: String = "all",
    val badge: String = "",
    val previewPosterUrl: String = "",
    val previewReferer: String = "",
    val itemCount: Int = 0
)

data class VodPortraitEntity(
    val id: String,
    val name: String,
    val subtitle: String,
    val avatarUrl: String,
    val referer: String,
    val kind: String,
    val slug: String,
    val followedModel: VodFollowedModel? = null
)

object VodTasteEngine {

    private val FOUR_K_REGEX = Regex(
        """(?<![a-z0-9])(4k|2160p|uhd|1440p|2k)(?![a-z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val FHD_REGEX = Regex(
        """(?<![a-z0-9])(1080p|fhd|full\s*hd|hd\+|bluray|blu-ray)(?![a-z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val VIETSUB_REGEX = Regex(
        """(vietsub|thuyết minh|thuyet minh|lồng tiếng|long tieng|phụ đề|phu de|sub việt|sub viet|(?<![a-z0-9])tm(?![a-z0-9])|(?<![a-z0-9])lt(?![a-z0-9]))""",
        RegexOption.IGNORE_CASE
    )
    private val EMBED_ONLY_REGEX = Regex(
        """(webview|embed\s*only|trình duyệt)""",
        RegexOption.IGNORE_CASE
    )
    private val DIRECT_HINT_REGEX = Regex(
        """(hls|mp4|m3u8|4k|2160p|1080p|fhd|hd|vietsub|thuyết minh|full)""",
        RegexOption.IGNORE_CASE
    )
    private val CLOCK_DURATION_REGEX = Regex("""(\d{1,2}):(\d{2})(?::(\d{2}))?""")
    private val MINUTES_REGEX = Regex("""(\d{1,3})\s*(?:phút|phut|min|m\b)""", RegexOption.IGNORE_CASE)
    private val SERIES_HINT_REGEX = Regex(
        """(tập\s*\d+|tap\s*\d+|ep\s*\d+|season\s*\d+|s\d{1,2}e\d{1,2}|phim\s*bộ|phim\s*bo|hoàn\s*tất\s*\(\d+/\d+\)|/\d+)""",
        RegexOption.IGNORE_CASE
    )
    private val YEAR_REGEX = Regex("""(19\d{2}|20\d{2})""")
    private val TOKEN_SPLIT_REGEX = Regex("""[,/|•·;]+""")

    private val CALM_KEYWORDS = listOf(
        "tâm lý", "tam ly", "tình cảm", "tinh cam", "hài", "hai", "gia đình", "gia dinh",
        "hoạt hình", "hoat hinh", "anime", "tài liệu", "tai lieu", "drama", "romance",
        "comedy", "family", "slice of life", "chữa lành", "học đường", "hoc duong", "cổ trang"
    )
    private val INTENSE_KEYWORDS = listOf(
        "hành động", "hanh dong", "hình sự", "hinh su", "kinh dị", "kinh di",
        "trinh thám", "trinh tham", "chiến tranh", "chien tranh", "viễn tưởng", "vien tuong",
        "sci-fi", "võ thuật", "vo thuat", "giật gân", "giat gan", "action", "thriller",
        "horror", "crime", "mystery", "war", "tội phạm", "toi pham", "phiêu lưu"
    )
    private val GENERIC_STOP_TOKENS = setOf(
        "tất cả", "tat ca", "all", "phim", "video", "khác", "khac", "mới", "moi", "full", "hd", "fhd", "4k"
    )

    fun isItem4kOrHighRes(item: VodItem): Boolean {
        if (FOUR_K_REGEX.containsMatchIn(item.remarks) ||
            FOUR_K_REGEX.containsMatchIn(item.title) ||
            FOUR_K_REGEX.containsMatchIn(item.categoryName)
        ) return true
        if (item.tags.any { FOUR_K_REGEX.containsMatchIn(it) }) return true
        return item.episodes.any { FOUR_K_REGEX.containsMatchIn(it.label) }
    }

    fun isItemExoPlayable(item: VodItem): Boolean {
        if (item.episodes.isNotEmpty()) {
            return item.episodes.any { !it.isEmbed }
        }
        val rem = item.remarks.trim()
        if (rem.isEmpty()) return true
        return !EMBED_ONLY_REGEX.containsMatchIn(rem) || DIRECT_HINT_REGEX.containsMatchIn(rem)
    }

    fun isItemVietsub(item: VodItem): Boolean {
        if (VIETSUB_REGEX.containsMatchIn(item.remarks) ||
            VIETSUB_REGEX.containsMatchIn(item.title) ||
            VIETSUB_REGEX.containsMatchIn(item.categoryName) ||
            VIETSUB_REGEX.containsMatchIn(item.sourceName)
        ) return true
        return item.tags.any { VIETSUB_REGEX.containsMatchIn(it) }
    }

    fun isItemWatched(item: VodItem, watchHistory: List<VodWatchProgress>): Boolean {
        if (watchHistory.isEmpty()) return false
        val itemKey = VodWatchProgressRules.progressKey(item)
        return watchHistory.any { entry ->
            (entry.isCompleted || entry.progressFraction >= 0.88f) &&
                (entry.itemId == item.id || (itemKey.isNotBlank() && entry.key == itemKey))
        }
    }

    fun applyCapabilityFilter(
        items: List<VodItem>,
        filter: VodCapabilityFilter,
        watchHistory: List<VodWatchProgress> = emptyList()
    ): List<VodItem> {
        if (!filter.hasAnyActive || items.isEmpty()) return items
        return items.filter { item ->
            (!filter.only4k || isItem4kOrHighRes(item)) &&
                (!filter.exoOnly || isItemExoPlayable(item)) &&
                (!filter.vietsubOnly || isItemVietsub(item)) &&
                (!filter.hideWatched || !isItemWatched(item, watchHistory))
        }
    }

    fun recommendForProfile(
        catalog: List<VodItem>,
        favorites: List<VodFavorite>,
        watchHistory: List<VodWatchProgress>,
        followedModels: List<VodFollowedModel> = emptyList(),
        limit: Int = 10
    ): List<VodTasteMatch> {
        if (catalog.isEmpty() || limit <= 0) return emptyList()

        val genreWeights = LinkedHashMap<String, Double>()
        val areaWeights = LinkedHashMap<String, Double>()
        val actorWeights = LinkedHashMap<String, Double>()
        val displayLabels = LinkedHashMap<String, String>()

        favorites.forEach { fav ->
            addTokens(genreWeights, displayLabels, fav.categoryName, 1.0)
            addTokens(areaWeights, displayLabels, fav.area, 1.0)
        }
        val maxTs = watchHistory.maxOfOrNull { it.updatedAtMs } ?: 0L
        watchHistory.forEach { entry ->
            val recencyFactor = if (maxTs > 0L && entry.updatedAtMs > 0L) {
                val ageDays = ((maxTs - entry.updatedAtMs).coerceAtLeast(0L)) / 86_400_000.0
                (1.0 / (1.0 + ageDays / 14.0)).coerceIn(0.35, 1.0)
            } else 0.75
            addTokens(genreWeights, displayLabels, entry.categoryName, 0.85 * recencyFactor)
        }
        followedModels.filter { it.isActiveFollow }.forEach { model ->
            addTokens(actorWeights, displayLabels, model.displayName, 1.2)
            addTokens(actorWeights, displayLabels, model.slug, 1.2)
            addTokens(genreWeights, displayLabels, model.category, 0.5)
        }

        val hasPersonalSignals = genreWeights.isNotEmpty() || areaWeights.isNotEmpty() || actorWeights.isNotEmpty()
        val maxGenre = genreWeights.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val maxArea = areaWeights.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val maxActor = actorWeights.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

        val scored = catalog.distinctBy { it.id }.map { item ->
            val itemGenres = tokenize(item.categoryName) + item.tags.flatMap { tokenize(it) }
            val itemAreas = tokenize(item.area)
            val itemActors = buildList {
                addAll(item.actors.flatMap { tokenize(it) })
                addAll(tokenize(item.modelSlug))
                addAll(tokenize(item.channelName))
            }
            val watched = isItemWatched(item, watchHistory)
            val is4k = isItem4kOrHighRes(item)
            val isFhd = is4k || FHD_REGEX.containsMatchIn(item.remarks) || FHD_REGEX.containsMatchIn(item.title)
            val isSub = isItemVietsub(item)
            val yearNum = YEAR_REGEX.find(item.year)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val recencyBoost = when {
                yearNum >= 2026 -> 1.0
                yearNum >= 2025 -> 0.85
                yearNum >= 2024 -> 0.65
                yearNum >= 2021 -> 0.35
                else -> 0.15
            }
            val qualityBoost = (if (is4k) 0.7 else if (isFhd) 0.45 else 0.15) + (if (isSub) 0.3 else 0.0)

            val matchedReasons = LinkedHashSet<String>()
            val rawScore: Double
            if (hasPersonalSignals) {
                var bestGenre = 0.0
                itemGenres.forEach { tok ->
                    val w = genreWeights[tok] ?: 0.0
                    if (w > 0.0) {
                        bestGenre = maxOf(bestGenre, w / maxGenre)
                        displayLabels[tok]?.let { matchedReasons.add(it) }
                    }
                }
                var bestArea = 0.0
                itemAreas.forEach { tok ->
                    val w = areaWeights[tok] ?: 0.0
                    if (w > 0.0) {
                        bestArea = maxOf(bestArea, w / maxArea)
                        displayLabels[tok]?.let { matchedReasons.add(it) }
                    }
                }
                var bestActor = 0.0
                itemActors.forEach { tok ->
                    val w = actorWeights[tok] ?: 0.0
                    if (w > 0.0) {
                        bestActor = maxOf(bestActor, w / maxActor)
                        displayLabels[tok]?.let { matchedReasons.add(it) }
                    }
                }
                val base = (0.42 * bestGenre) + (0.22 * bestArea) + (0.18 * bestActor) +
                    (0.10 * qualityBoost.coerceAtMost(1.0)) + (0.08 * recencyBoost)
                rawScore = if (watched) (base - 0.60) else base
            } else {
                val posterBonus = if (item.posterUrl.isNotBlank()) 0.12 else 0.0
                val descBonus = if (item.description.isNotBlank()) 0.08 else 0.0
                val base = (0.40 * qualityBoost.coerceAtMost(1.0)) + (0.35 * recencyBoost) + posterBonus + descBonus
                rawScore = if (watched) (base - 0.50) else base
            }

            val scorePercent = (68.0 + (rawScore.coerceIn(0.0, 1.0) * 31.0)).roundToInt().coerceIn(68, 99)
            val reason = buildString {
                if (watched) {
                    append("Đã xem")
                } else if (hasPersonalSignals && matchedReasons.isNotEmpty()) {
                    append("Hợp gu ")
                    append(scorePercent)
                    append("% • ")
                    append(matchedReasons.take(2).joinToString(", "))
                } else {
                    append("Nổi bật ")
                    append(scorePercent)
                    append("%")
                    val tag = when {
                        is4k -> "4K"
                        isSub -> "Vietsub"
                        yearNum >= 2024 -> yearNum.toString()
                        item.area.isNotBlank() -> item.area.substringBefore(",").trim()
                        else -> ""
                    }
                    if (tag.isNotBlank()) {
                        append(" • ")
                        append(tag)
                    }
                }
            }
            Triple(rawScore, item, VodTasteMatch(item = item, scorePercent = scorePercent, reason = reason))
        }

        return scored
            .sortedWith(
                compareByDescending<Triple<Double, VodItem, VodTasteMatch>> { it.first }
                    .thenByDescending { it.third.scorePercent }
                    .thenByDescending { YEAR_REGEX.find(it.second.year)?.groupValues?.get(1)?.toIntOrNull() ?: 0 }
            )
            .take(limit)
            .map { it.third }
    }

    fun rankDecisionMatrix(
        catalog: List<VodItem>,
        watchHistory: List<VodWatchProgress>,
        timeBucket: VodDecisionTimeBucket,
        pace: VodDecisionPace,
        pref: VodDecisionPref,
        limit: Int = 3
    ): List<VodTasteMatch> {
        if (catalog.isEmpty() || limit <= 0) return emptyList()
        val scored = catalog.distinctBy { it.id }.map { item ->
            val hay = "${item.title} ${item.categoryName} ${item.remarks} ${item.description} ${item.tags.joinToString(" ")}".lowercase(Locale.US)
            val durationMin = estimateDurationMinutes(item)
            val looksSeries = item.episodes.size > 1 || SERIES_HINT_REGEX.containsMatchIn(hay)
            val timeScore = when (timeBucket) {
                VodDecisionTimeBucket.SHORT -> when {
                    durationMin in 1..32 -> 1.0
                    !looksSeries && durationMin == 0 -> 0.50
                    durationMin in 33..65 -> 0.45
                    else -> 0.10
                }
                VodDecisionTimeBucket.MOVIE -> when {
                    !looksSeries && durationMin in 70..180 -> 1.0
                    !looksSeries -> 0.80
                    else -> 0.25
                }
                VodDecisionTimeBucket.SERIES -> when {
                    looksSeries -> 1.0
                    else -> 0.20
                }
            }
            val isCalm = CALM_KEYWORDS.any { it in hay }
            val isIntense = INTENSE_KEYWORDS.any { it in hay }
            val paceScore = when (pace) {
                VodDecisionPace.CALM -> if (isCalm && !isIntense) 1.0 else if (isCalm) 0.70 else 0.30
                VodDecisionPace.INTENSE -> if (isIntense && !isCalm) 1.0 else if (isIntense) 0.70 else 0.30
                VodDecisionPace.BALANCED -> if (isCalm && isIntense) 1.0 else 0.75
            }
            val is4k = isItem4kOrHighRes(item)
            val isSub = isItemVietsub(item)
            val watched = isItemWatched(item, watchHistory)
            val prefScore = when (pref) {
                VodDecisionPref.ANY -> 0.80
                VodDecisionPref.ONLY_4K -> if (is4k) 1.0 else if (FHD_REGEX.containsMatchIn(hay)) 0.60 else 0.10
                VodDecisionPref.UNWATCHED -> if (!watched) 1.0 else 0.05
                VodDecisionPref.VIETSUB -> if (isSub) 1.0 else 0.15
            }
            val totalScore = (0.40 * timeScore) + (0.30 * paceScore) + (0.30 * prefScore)
            val scorePct = (65.0 + totalScore.coerceIn(0.0, 1.0) * 34.0).roundToInt().coerceIn(65, 99)
            val parts = buildList {
                add(timeBucket.subtitle)
                add(pace.label)
                when {
                    pref == VodDecisionPref.ONLY_4K && is4k -> add("4K")
                    pref == VodDecisionPref.VIETSUB && isSub -> add("Vietsub")
                    pref == VodDecisionPref.UNWATCHED && !watched -> add("Chưa xem")
                    is4k -> add("4K")
                    isSub -> add("Vietsub")
                }
            }
            Pair(
                totalScore,
                VodTasteMatch(
                    item = item,
                    scorePercent = scorePct,
                    reason = parts.joinToString(" • ")
                )
            )
        }
        return scored
            .sortedByDescending { it.first }
            .take(limit)
            .map { it.second }
    }

    fun buildBentoCollections(
        categories: List<VodCategory>,
        items: List<VodItem>,
        limit: Int = 5
    ): List<VodBentoTile> {
        val usableCats = categories.filter { it.id != "all" && it.name.isNotBlank() && !it.id.startsWith("scan:") }
        if (usableCats.isEmpty()) return emptyList()

        val scored = usableCats.mapIndexed { idx, cat ->
            val catToken = normalizeToken(cat.name)
            val matched = items.filter { item ->
                val hay = normalizeToken("${item.categoryName} ${item.tags.joinToString(" ")}")
                catToken.isNotBlank() && (catToken in hay || hay.contains(catToken.substringBefore(' ')))
            }
            val preview = matched.firstOrNull { it.posterUrl.isNotBlank() }
                ?: items.getOrNull(idx % items.size.coerceAtLeast(1))
            Triple(matched.size, idx, Pair(cat, preview))
        }

        val picked = scored
            .sortedWith(compareByDescending<Triple<Int, Int, Pair<VodCategory, VodItem?>>> { it.first }.thenBy { it.second })
            .take(limit)

        return picked.mapIndexed { idx, (matchCount, _, pair) ->
            val (cat, preview) = pair
            val badge = when (idx) {
                0 -> "Nổi bật"
                1 -> "Tuyển chọn"
                else -> if (matchCount > 0) "$matchCount phim" else "Khám phá"
            }
            val sub = if (matchCount > 0) "$matchCount phim trên trang hiện tại" else "Mở danh sách ${cat.name}"
            VodBentoTile(
                id = "bento_${cat.id}",
                title = cat.name,
                subtitle = sub,
                categoryId = cat.id,
                badge = badge,
                previewPosterUrl = preview?.posterUrl.orEmpty(),
                previewReferer = preview?.referer.orEmpty(),
                itemCount = matchCount
            )
        }
    }

    fun extractPortraitEntities(
        items: List<VodItem>,
        followedModels: List<VodFollowedModel>,
        limit: Int = 12
    ): List<VodPortraitEntity> {
        val result = ArrayList<VodPortraitEntity>(limit)
        val seen = HashSet<String>()

        followedModels.filter { it.isActiveFollow }.forEach { dm ->
            val key = "m:${dm.key}"
            if (result.size < limit && seen.add(key)) {
                result.add(
                    VodPortraitEntity(
                        id = key,
                        name = dm.displayName.ifBlank { dm.slug },
                        subtitle = dm.site.ifBlank { "Đang theo dõi" },
                        avatarUrl = dm.avatarUrl,
                        referer = dm.sourceBaseUrl,
                        kind = "model",
                        slug = dm.slug,
                        followedModel = dm
                    )
                )
            }
        }

        items.forEach { item ->
            if (result.size >= limit) return@forEach
            val slug = item.modelSlug.trim()
            if (slug.isNotEmpty()) {
                val key = "ms:${slug.lowercase(Locale.US)}"
                if (seen.add(key)) {
                    result.add(
                        VodPortraitEntity(
                            id = key,
                            name = slug,
                            subtitle = item.siteName.ifBlank { "Model" },
                            avatarUrl = item.posterUrl,
                            referer = item.referer,
                            kind = "model",
                            slug = slug,
                            followedModel = item.toFollowedModel(followedLocal = false)
                        )
                    )
                }
            }
            item.actors.forEach { actor ->
                if (result.size >= limit) return@forEach
                val clean = actor.trim()
                val key = "a:${clean.lowercase(Locale.US)}"
                if (clean.length in 2..36 && seen.add(key)) {
                    result.add(
                        VodPortraitEntity(
                            id = key,
                            name = clean,
                            subtitle = "Diễn viên",
                            avatarUrl = item.posterUrl,
                            referer = item.referer,
                            kind = "actor",
                            slug = clean
                        )
                    )
                }
            }
        }

        if (result.size < limit) {
            items.forEach { item ->
                if (result.size >= limit) return@forEach
                val ch = item.channelName.trim()
                if (ch.length in 2..36) {
                    val key = "ch:${ch.lowercase(Locale.US)}"
                    if (seen.add(key)) {
                        result.add(
                            VodPortraitEntity(
                                id = key,
                                name = ch,
                                subtitle = "Kênh / Studio",
                                avatarUrl = item.posterUrl,
                                referer = item.referer,
                                kind = "channel",
                                slug = ch
                            )
                        )
                    }
                }
            }
        }

        if (result.size < limit) {
            items.forEach { item ->
                item.tags.forEach { rawTag ->
                    if (result.size >= limit) return@forEach
                    val clean = rawTag.trim().removePrefix("#")
                    val key = "t:${clean.lowercase(Locale.US)}"
                    if (clean.length in 2..24 && seen.add(key)) {
                        result.add(
                            VodPortraitEntity(
                                id = key,
                                name = clean,
                                subtitle = "Chủ đề",
                                avatarUrl = item.posterUrl,
                                referer = item.referer,
                                kind = "tag",
                                slug = clean
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    fun buildDefaultShelfLabel(
        categoryLabel: String,
        countryLabel: String,
        year: String,
        capability: VodCapabilityFilter,
        extraLabels: List<String> = emptyList()
    ): String {
        val parts = buildList {
            if (categoryLabel.isNotBlank() && categoryLabel != "Tất cả") add(categoryLabel)
            if (countryLabel.isNotBlank() && countryLabel != "Tất cả") add(countryLabel)
            if (year.isNotBlank() && year != "all") add(year)
            if (capability.only4k) add("4K")
            if (capability.vietsubOnly) add("Vietsub")
            if (capability.exoOnly) add("ExoPlayer")
            if (capability.hideWatched) add("Chưa xem")
            extraLabels.filter { it.isNotBlank() }.take(2).forEach { add(it) }
        }
        return if (parts.isEmpty()) "Kệ phim của tôi" else parts.take(3).joinToString(" • ")
    }

    private fun estimateDurationMinutes(item: VodItem): Int {
        val text = "${item.remarks} ${item.title}"
        CLOCK_DURATION_REGEX.find(text)?.let { m ->
            val a = m.groupValues[1].toIntOrNull() ?: 0
            val b = m.groupValues[2].toIntOrNull() ?: 0
            val c = m.groupValues[3].toIntOrNull()
            return if (c != null) a * 60 + b else a
        }
        MINUTES_REGEX.find(text)?.let { m ->
            return m.groupValues[1].toIntOrNull() ?: 0
        }
        return 0
    }

    private fun addTokens(
        map: MutableMap<String, Double>,
        displayLabels: MutableMap<String, String>,
        raw: String,
        weight: Double
    ) {
        if (raw.isBlank()) return
        TOKEN_SPLIT_REGEX.split(raw).forEach { part ->
            val clean = part.trim()
            val key = normalizeToken(clean)
            if (key.length >= 2 && key !in GENERIC_STOP_TOKENS) {
                map[key] = (map[key] ?: 0.0) + weight
                displayLabels.putIfAbsent(key, clean.take(24))
            }
        }
    }

    private fun tokenize(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return TOKEN_SPLIT_REGEX.split(raw)
            .map { normalizeToken(it) }
            .filter { it.length >= 2 && it !in GENERIC_STOP_TOKENS }
            .distinct()
    }

    private fun normalizeToken(raw: String): String =
        raw.trim().lowercase(Locale.US).replace(Regex("""\s+"""), " ")
}
