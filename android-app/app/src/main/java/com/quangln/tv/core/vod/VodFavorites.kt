package com.quangln.tv.core.vod

import kotlinx.serialization.Serializable
import java.text.Normalizer
import java.util.Locale

private const val VOD_FAVORITE_DESCRIPTION_MAX_LENGTH = 400
private val VOD_IMDB_ID_REGEX = Regex("(?:^|[^a-z0-9])(tt\\d{5,})(?:$|[^a-z0-9])", RegexOption.IGNORE_CASE)
private val VOD_PARENS_REGEX = Regex("\\([^)]*\\)|\\[[^\\]]*\\]")
private val VOD_COMBINING_MARKS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
private val VOD_NON_ALNUM_REGEX = Regex("[^a-z0-9]")
private val VOD_WHITESPACE_REGEX = Regex("\\s+")

@Serializable
data class VodFavorite(
    val key: String,
    val itemId: String,
    val sourceId: String = "",
    val sourceName: String = "",
    val sourceBaseUrl: String = "",
    val referer: String = "",
    val title: String,
    val posterUrl: String = "",
    val year: String = "",
    val area: String = "",
    val categoryName: String = "",
    val remarks: String = "",
    val description: String = "",
    val addedAtMs: Long = 0L
) {
    fun toVodItem(): VodItem = VodItem(
        id = itemId,
        sourceMode = VodSourceMode.CUSTOM_MACCMS,
        title = title,
        posterUrl = posterUrl,
        year = year,
        area = area,
        categoryName = categoryName,
        remarks = remarks,
        description = description,
        episodes = emptyList(),
        referer = referer,
        sourceId = sourceId,
        sourceName = sourceName,
        sourceBaseUrl = sourceBaseUrl
    )

    fun isAdultContent(): Boolean =
        VodAdultContentFilter.isAdultText(categoryName) ||
            VodAdultContentFilter.isAdultText(title) ||
            VodAdultContentFilter.isAdultText(remarks) ||
            VodAdultContentFilter.isAdultText(description.take(260))

    fun isSourceMissing(knownSourceIds: Collection<String>): Boolean =
        sourceId.isNotBlank() && knownSourceIds.none { it == sourceId }

    fun matchesItem(item: VodItem): Boolean {
        if (key == vodFavoriteKey(item)) return true
        if (itemId.isBlank() || item.id != itemId) return false
        return sourceId == item.sourceId || sourceId.isBlank() || item.sourceId.isBlank()
    }

    fun updatedFrom(item: VodItem, otherKeys: Set<String> = emptySet()): VodFavorite {
        val cleanDesc = normalizeVodFavoriteDescription(item.description)
        val merged = copy(
            sourceId = item.sourceId.ifBlank { sourceId },
            sourceName = item.sourceName.ifBlank { sourceName },
            sourceBaseUrl = item.sourceBaseUrl.ifBlank { sourceBaseUrl },
            referer = item.referer.ifBlank { referer },
            title = item.title.trim().ifBlank { title },
            posterUrl = item.posterUrl.ifBlank { posterUrl },
            year = item.year.trim().ifBlank { year },
            area = item.area.trim().ifBlank { area },
            categoryName = item.categoryName.trim().ifBlank { categoryName },
            remarks = item.remarks.trim().ifBlank { remarks },
            description = cleanDesc.ifBlank { description }
        )
        val canonicalKey = vodFavoriteKey(item)
        return if (canonicalKey.isNotBlank() && canonicalKey != key && canonicalKey !in otherKeys) {
            merged.copy(key = canonicalKey)
        } else {
            merged
        }
    }
}

fun normalizeVodTitleKey(raw: String): String {
    val noParens = raw.replace(VOD_PARENS_REGEX, " ").trim()
    val decomposed = Normalizer.normalize(noParens, Normalizer.Form.NFD)
        .replace(VOD_COMBINING_MARKS_REGEX, "")
        .replace('đ', 'd')
        .replace('Đ', 'd')
        .lowercase(Locale.US)
    return decomposed.replace(VOD_NON_ALNUM_REGEX, "")
}

fun extractVodImdbId(item: VodItem): String =
    VOD_IMDB_ID_REGEX.find(item.id)?.groupValues?.getOrNull(1)?.lowercase(Locale.US).orEmpty()

fun vodFavoriteKey(item: VodItem): String {
    val imdbId = extractVodImdbId(item)
    if (imdbId.isNotBlank()) return "imdb:$imdbId"
    val titleKey = normalizeVodTitleKey(item.title)
    if (titleKey.isNotBlank()) {
        val yearKey = item.year.trim().lowercase(Locale.US)
        return if (yearKey.isNotBlank()) "title:$titleKey:$yearKey" else "title:$titleKey"
    }
    return "source:${item.sourceId.trim().lowercase(Locale.US)}:${item.id.trim()}"
}

fun VodItem.toVodFavorite(nowMs: Long = System.currentTimeMillis()): VodFavorite =
    VodFavorite(
        key = vodFavoriteKey(this),
        itemId = id,
        sourceId = sourceId,
        sourceName = sourceName,
        sourceBaseUrl = sourceBaseUrl,
        referer = referer,
        title = title.trim(),
        posterUrl = posterUrl,
        year = year.trim(),
        area = area.trim(),
        categoryName = categoryName.trim(),
        remarks = remarks.trim(),
        description = normalizeVodFavoriteDescription(description),
        addedAtMs = nowMs
    )

fun normalizeVodFavoriteDescription(raw: String): String =
    raw.trim().replace(VOD_WHITESPACE_REGEX, " ").take(VOD_FAVORITE_DESCRIPTION_MAX_LENGTH)

fun List<VodFavorite>.findMatchingFavorite(item: VodItem): VodFavorite? {
    val itemKey = vodFavoriteKey(item)
    return firstOrNull { it.key == itemKey } ?: firstOrNull { it.matchesItem(item) }
}

fun List<VodFavorite>.visibleVodFavorites(allowAdultContent: Boolean): List<VodFavorite> =
    filter { allowAdultContent || !it.isAdultContent() }
        .sortedByDescending { it.addedAtMs }
