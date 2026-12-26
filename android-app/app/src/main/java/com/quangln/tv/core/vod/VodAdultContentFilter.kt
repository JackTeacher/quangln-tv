package com.quangln.tv.core.vod

import java.util.Locale

object VodAdultContentFilter {

    private val ADULT_LATIN_WORD_REGEX = Regex(
        "\\b(18\\+|r18|nc-17|jav|xxx|nsfw|porn|porno|hentai|ecchi|erotic|erotica|adult|uncensored|censored|milf|bdsm|fetish|blowjob|creampie|gangbang|onlyfans|xvideos|xnxx|pornhub)\\b",
        RegexOption.IGNORE_CASE
    )

    private val ADULT_SUBSTRINGS = listOf(
        "18+",
        "phim 18",
        "tâm lý 18",
        "giải trí 18",
        "anime 18",
        "người lớn",
        "khiêu dâm",
        "cấp 3",
        "phim cấp ba",
        "không che",
        "có che",
        "quay lén",
        "tự quay",
        "tất lưới",
        "sắc dục",
        "dâm dục",
        "loạn luân",
        "gái gọi",
        "cưỡng hiếp",
        "hiếp dâm",
        "đồi trụy",
        "khỏa thân",
        "sex không che",
        "phim sex",
        // CJK & international adult category/title keywords
        "伦理", "倫理", "福利片", "福利", "三级", "三級", "理论片", "里番",
        "无码", "無碼", "有码", "有碼", "偷拍", "自拍", "丝袜",
        "色情", "成人", "情色", "女优", "女優", "中出", "人妻",
        "熟女", "巨乳", "强奸", "乱伦", "亂倫", "潮吹", "无修正", "無修正",
        "アダルト", "エロ", "성인", "야동"
    )

    private val ADULT_URL_TOKENS = listOf(
        "18+", "jav", "porn", "xxx", "hentai", "nsfw", "adult",
        "xvideo", "xnxx", "phim18", "nguon18", "sexx", "avdb", "erotic",
        "livecamrips", "camrips", "chaturbate", "stripchat", "bongacams", "pimpbunny"
    )

    fun isAdultText(raw: String): Boolean {
        val clean = raw.trim()
        if (clean.isEmpty()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (ADULT_SUBSTRINGS.any { it in lower }) return true
        return ADULT_LATIN_WORD_REGEX.containsMatchIn(lower)
    }

    fun isAdultUrl(rawUrl: String): Boolean {
        val lower = rawUrl.trim().lowercase(Locale.US)
        if (lower.isEmpty()) return false
        return ADULT_URL_TOKENS.any { it in lower }
    }

    fun isAutoDetectedAdultSource(source: VodApiSource): Boolean =
        source.resolvedGroup.isAdult || isAdultUrl(source.baseUrl) || isAdultText(source.name)

    fun isAdultSource(source: VodApiSource): Boolean = when (source.manualAdultOverride) {
        true -> true
        false -> false
        null -> isAutoDetectedAdultSource(source)
    }

    fun isAdultRepoEntry(entry: VodRepoSourceEntry): Boolean =
        VodSourceGroup.fromId(entry.groupId, entry.baseUrl).isAdult ||
            isAdultUrl(entry.baseUrl) ||
            isAdultText(entry.name) ||
            entry.tags.any { isAdultText(it) }

    fun isAdultCategory(category: VodCategory): Boolean {
        if (category.id == "all") return false
        return isAdultText(category.name) || isAdultUrl(category.id)
    }

    fun isAdultItem(item: VodItem): Boolean =
        isAdultText(item.categoryName) ||
            isAdultText(item.title) ||
            isAdultText(item.remarks) ||
            isAdultText(item.description.take(260))

    fun isPagePredominantlyAdult(categories: List<VodCategory>, items: List<VodItem>): Boolean {
        val realCats = categories.filter { it.id != "all" }
        if (realCats.isNotEmpty()) {
            val adultCats = realCats.count { isAdultCategory(it) }
            if (adultCats * 100 >= realCats.size * 35) return true
        }
        val sampleItems = items.take(20)
        if (sampleItems.isNotEmpty()) {
            val adultItems = sampleItems.count { isAdultItem(it) }
            if (adultItems * 100 >= sampleItems.size * 35) return true
        }
        return false
    }
}
