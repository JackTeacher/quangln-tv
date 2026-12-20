package com.quangln.tv.core.vod

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class VodVietnameseTranslator {

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val translationCache = ConcurrentHashMap<String, String>()
    private val queryTranslateCache = ConcurrentHashMap<String, String>()
    private val reverseTitleIndex = ConcurrentHashMap<String, String>()
    private val failedTimestamps = ConcurrentHashMap<String, Long>()

    private fun isRecentlyFailed(key: String): Boolean {
        val ts = failedTimestamps[key] ?: return false
        if (System.currentTimeMillis() - ts > FAILED_TTL_MS) {
            failedTimestamps.remove(key)
            return false
        }
        return true
    }

    private fun markFailed(key: String) {
        if (failedTimestamps.size > 1500) {
            failedTimestamps.clear()
        }
        failedTimestamps[key] = System.currentTimeMillis()
    }

    fun hasVietnameseDiacritics(text: String): Boolean {
        for (ch in text) {
            if (ch in VIETNAMESE_DIACRITIC_CHARS) return true
        }
        return false
    }

    fun detectForeignScriptLang(text: String): String? {
        var hasCjk = false
        for (ch in text) {
            val code = ch.code
            when {
                code in 0x3040..0x30FF -> return "ja"
                code in 0xAC00..0xD7AF || code in 0x1100..0x11FF -> return "ko"
                code in 0x0E00..0x0E7F -> return "th"
                code in 0x0400..0x04FF -> return "ru"
                code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF -> hasCjk = true
            }
        }
        return if (hasCjk) "zh-CN" else null
    }

    fun needsTranslation(text: String, translateLatin: Boolean): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.all { !it.isLetter() }) return false
        if (detectForeignScriptLang(trimmed) != null) return true
        if (!translateLatin) return false
        if (hasVietnameseDiacritics(trimmed)) return false
        return trimmed.any { it in 'a'..'z' || it in 'A'..'Z' }
    }

    fun isPagePredominantlyVietnamese(items: List<VodItem>): Boolean {
        if (items.isEmpty()) return false
        val sample = items.take(24)
        var viCount = 0
        for (item in sample) {
            // Check raw/title Vietnamese diacritics only so instant category/remarks localization never suppresses title translation.
            if (hasVietnameseDiacritics(item.title)) {
                viCount++
            }
        }
        return viCount * 10 >= sample.size * 3
    }

    fun localizeCategoryInstant(rawName: String): String {
        val clean = rawName.trim()
        if (clean.isEmpty()) return rawName
        CATEGORY_DICT[clean]?.let { return it }
        CATEGORY_DICT_LOWER[clean.lowercase()]?.let { return it }
        AREA_DICT[clean]?.let { return it }
        AREA_DICT_LOWER[clean.lowercase()]?.let { return it }
        cachedValue(clean)?.let { return formatCategoryLabel(it) }
        if (clean.contains('/') || clean.contains(',') || clean.contains('·') || clean.contains('，')) {
            val parts = clean.split(MULTI_SEP_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size > 1) {
                val mapped = parts.map { p ->
                    CATEGORY_DICT[p]
                        ?: CATEGORY_DICT_LOWER[p.lowercase()]
                        ?: AREA_DICT[p]
                        ?: AREA_DICT_LOWER[p.lowercase()]
                        ?: p
                }
                val joined = mapped.joinToString(" / ")
                if (joined != clean && detectForeignScriptLang(joined) == null) return joined
            }
        }
        return clean
    }

    fun localizeCategoriesInstant(categories: List<VodCategory>): List<VodCategory> =
        categories.map { cat ->
            val viName = localizeCategoryInstant(cat.name)
            if (viName != cat.name) cat.copy(name = viName) else cat
        }

    fun localizeAreaInstant(rawArea: String): String {
        val clean = rawArea.trim()
        if (clean.isEmpty()) return rawArea
        AREA_DICT[clean]?.let { return it }
        AREA_DICT_LOWER[clean.lowercase()]?.let { return it }
        cachedValue(clean)?.let { return it }
        val parts = clean.split(AREA_SEP_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size > 1) {
            val mapped = parts.map { p ->
                AREA_DICT[p] ?: AREA_DICT_LOWER[p.lowercase()] ?: cachedValue(p) ?: p
            }
            return mapped.joinToString(", ")
        }
        return clean
    }

    fun localizeRemarksOrEpisodeInstant(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return raw
        val serverMatch = SERVER_PREFIX_REGEX.matchEntire(trimmed)
        if (serverMatch != null) {
            val rawServer = serverMatch.groupValues[1].trim()
            val rawEp = serverMatch.groupValues[2].trim()
            val viServer = localizeSimpleTokens(rawServer)
            val viEp = localizeEpisodeBody(rawEp)
            return "[$viServer] $viEp"
        }
        return localizeEpisodeBody(trimmed)
    }

    fun localizeItemInstant(item: VodItem): VodItem {
        val orig = item.originalTitle.ifBlank { item.title }
        val viTitle = cachedValue(item.title) ?: item.title
        val viArea = localizeAreaInstant(item.area)
        val viCat = localizeCategoryInstant(item.categoryName)
        val viRemarks = localizeRemarksOrEpisodeInstant(item.remarks)
        val viDesc = cachedValue(item.description.trim()) ?: item.description
        val viEpisodes = if (item.episodes.isEmpty()) {
            item.episodes
        } else {
            item.episodes.map { ep ->
                val viLbl = localizeRemarksOrEpisodeInstant(ep.label)
                if (viLbl != ep.label) ep.copy(label = viLbl) else ep
            }
        }
        return item.copy(
            title = viTitle,
            area = viArea,
            categoryName = viCat,
            remarks = viRemarks,
            description = viDesc,
            episodes = viEpisodes,
            originalTitle = orig
        )
    }

    suspend fun translateCategories(categories: List<VodCategory>): List<VodCategory> {
        val instant = localizeCategoriesInstant(categories)
        val pending = categories.zip(instant)
            .filter { (raw, mapped) ->
                val wasDictMatched = mapped.name != raw.name && detectForeignScriptLang(mapped.name) == null
                !wasDictMatched && needsTranslation(mapped.name, translateLatin = true)
            }
            .map { (_, mapped) -> mapped.name }
        if (pending.isNotEmpty()) {
            translateTextsByDetectedLang(pending, allowLatinFallback = true)
        }
        return instant.map { cat ->
            val translated = cachedValue(cat.name)
            if (!translated.isNullOrBlank()) cat.copy(name = formatCategoryLabel(translated)) else cat
        }
    }

    suspend fun translateItems(items: List<VodItem>, translateLatin: Boolean): List<VodItem> {
        if (items.isEmpty()) return items
        val instant = items.map { localizeItemInstant(it) }
        val pool = LinkedHashSet<String>()
        instant.forEach { item ->
            if (needsTranslation(item.title, translateLatin)) pool.add(item.title.trim())
            if (needsTranslation(item.categoryName, translateLatin)) pool.add(item.categoryName.trim())
            if (needsTranslation(item.area, translateLatin)) pool.add(item.area.trim())
            if (needsTranslation(item.remarks, translateLatin)) pool.add(item.remarks.trim())
        }
        if (pool.isNotEmpty()) {
            translateTextsByDetectedLang(pool.toList(), allowLatinFallback = translateLatin)
        }
        return instant.map { item -> applyCachedToItem(item) }
    }

    suspend fun translateLinesToVietnamese(
        lines: List<String>,
        forceLatin: Boolean = true
    ): Map<String, String> {
        if (lines.isEmpty()) return emptyMap()
        val cleanLines = lines.map { it.trim().replace("\r", " ").replace("\n", " ") }.filter { it.isNotEmpty() }
        val pending = cleanLines.filter { needsTranslation(it, translateLatin = forceLatin) }.distinct()
        if (pending.isNotEmpty()) {
            translateTextsByDetectedLang(pending, allowLatinFallback = forceLatin)
        }
        val out = LinkedHashMap<String, String>()
        cleanLines.forEach { src ->
            cachedValue(src)?.takeIf { it.isNotBlank() }?.let { dst ->
                out[src] = dst
            }
        }
        return out
    }

    suspend fun translateDetail(item: VodItem, translateLatin: Boolean): VodItem {
        val instant = localizeItemInstant(item)
        val pool = LinkedHashSet<String>()
        if (needsTranslation(instant.title, translateLatin)) pool.add(instant.title.trim())
        if (needsTranslation(instant.categoryName, translateLatin)) pool.add(instant.categoryName.trim())
        if (needsTranslation(instant.area, translateLatin)) pool.add(instant.area.trim())
        if (needsTranslation(instant.remarks, translateLatin)) pool.add(instant.remarks.trim())

        val descKey = clipForApi(instant.description.trim(), 1200)
        if (descKey.isNotBlank() && needsTranslation(descKey, translateLatin)) {
            pool.add(descKey)
        }

        instant.episodes.take(40).forEach { ep ->
            if (needsTranslation(ep.label, translateLatin = false)) {
                pool.add(ep.label.trim())
            }
        }

        if (pool.isNotEmpty()) {
            translateTextsByDetectedLang(pool.toList(), allowLatinFallback = translateLatin)
        }

        val localized = applyCachedToItem(instant)
        val translatedDesc = if (descKey.isNotBlank()) cachedValue(descKey) else null
        return if (!translatedDesc.isNullOrBlank()) {
            localized.copy(description = translatedDesc)
        } else {
            localized
        }
    }

    private fun applyCachedToItem(item: VodItem): VodItem {
        val orig = item.originalTitle.ifBlank { item.title }
        val tTitle = cachedValue(item.title.trim()) ?: item.title
        val tCat = cachedValue(item.categoryName.trim()) ?: item.categoryName
        val tArea = cachedValue(item.area.trim()) ?: item.area
        val tRemarks = cachedValue(item.remarks.trim()) ?: item.remarks
        val tEps = if (item.episodes.isEmpty()) {
            item.episodes
        } else {
            item.episodes.map { ep ->
                val tLbl = cachedValue(ep.label.trim())
                if (!tLbl.isNullOrBlank()) ep.copy(label = tLbl) else ep
            }
        }
        return item.copy(
            title = tTitle,
            categoryName = tCat,
            area = tArea,
            remarks = tRemarks,
            episodes = tEps,
            originalTitle = orig
        )
    }

    suspend fun translateSearchQuery(query: String, targetLang: String): String? = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext null
        val scriptLang = detectForeignScriptLang(clean)
        if (targetLang == "zh-CN" && scriptLang == "zh-CN") return@withContext null
        if (targetLang == "en" && scriptLang == null && !hasVietnameseDiacritics(clean)) return@withContext null

        val cacheKey = "$targetLang|$clean"
        queryTranslateCache[cacheKey]?.let { cached ->
            return@withContext cached.takeIf { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
        }

        val folded = foldForSearch(clean)
        REVERSE_SEARCH_DICT_FOLDED[folded]?.let { (zhVal, enVal) ->
            val mapped = if (targetLang == "zh-CN") zhVal else enVal
            if (mapped.isNotBlank() && !mapped.equals(clean, ignoreCase = true)) {
                queryTranslateCache[cacheKey] = mapped
                return@withContext mapped
            }
        }

        val res = runCatching {
            val q = URLEncoder.encode(clipForApi(clean, 120), "UTF-8")
            val tl = URLEncoder.encode(targetLang, "UTF-8")
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$tl&dt=t&q=$q"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val root = JSONArray(body)
                val segs = root.optJSONArray(0) ?: return@use null
                val sb = StringBuilder()
                for (i in 0 until segs.length()) {
                    val seg = segs.optJSONArray(i) ?: continue
                    val piece = seg.optString(0, "")
                    if (piece.isNotEmpty() && piece != "null") sb.append(piece)
                }
                decodeHtmlEntities(sb.toString()).trim().ifBlank { null }
            }
        }.getOrNull()

        if (!res.isNullOrBlank() && !res.equals(clean, ignoreCase = true)) {
            if (queryTranslateCache.size > 500) queryTranslateCache.clear()
            queryTranslateCache[cacheKey] = res
            res
        } else {
            null
        }
    }

    fun findOriginalKeywordsForTranslatedQuery(query: String, maxCount: Int = 3): List<String> {
        val foldedQ = foldForSearch(query)
        if (foldedQ.length < 2) return emptyList()
        val out = LinkedHashSet<String>()
        for ((viFolded, rawSrc) in reverseTitleIndex) {
            if (viFolded.contains(foldedQ) && !rawSrc.equals(query.trim(), ignoreCase = true)) {
                out.add(rawSrc)
                if (out.size >= maxCount) break
            }
        }
        return out.toList()
    }

    private suspend fun translateTextsByDetectedLang(
        texts: List<String>,
        allowLatinFallback: Boolean
    ) {
        val grouped = LinkedHashMap<String, MutableList<String>>()
        texts.forEach { raw ->
            val clean = raw.trim().replace("\r", " ").replace("\n", " ")
            if (clean.isEmpty()) return@forEach
            val srcLang = detectForeignScriptLang(clean) ?: if (allowLatinFallback) "en" else null
            if (srcLang != null) {
                val cacheKey = makeKey(srcLang, clean)
                if (!translationCache.containsKey(cacheKey) && !isRecentlyFailed(cacheKey)) {
                    grouped.getOrPut(srcLang) { mutableListOf() }.add(clean)
                }
            }
        }
        if (grouped.isEmpty()) return

        coroutineScope {
            val semaphore = Semaphore(3)
            val tasks = grouped.flatMap { (lang, list) ->
                packBatches(list.distinct()).map { batch ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            translateBatch(batch, lang)
                        }
                    }
                }
            }
            tasks.awaitAll()
        }
    }

    private fun packBatches(items: List<String>): List<List<String>> {
        val batches = mutableListOf<List<String>>()
        var cur = mutableListOf<String>()
        var curChars = 0
        for (txt in items) {
            val itemLen = txt.length + 1
            if (cur.isNotEmpty() && (cur.size >= 12 || curChars + itemLen > 950)) {
                batches.add(cur)
                cur = mutableListOf()
                curChars = 0
            }
            cur.add(txt)
            curChars += itemLen
        }
        if (cur.isNotEmpty()) batches.add(cur)
        return batches
    }

    private suspend fun translateBatch(batch: List<String>, srcLang: String) {
        withContext(Dispatchers.IO) {
            if (batch.isEmpty()) return@withContext
            val joined = batch.joinToString("\n")
            val translated = requestTranslate(joined, srcLang)
            if (translated != null) {
                val lines = translated.split("\n").map { it.trim() }
                if (lines.size == batch.size) {
                    batch.forEachIndexed { idx, src ->
                        val dst = lines[idx]
                        if (isAcceptableTranslation(src, dst)) {
                            putCache(srcLang, src, dst)
                        } else {
                            markFailed(makeKey(srcLang, src))
                        }
                    }
                    return@withContext
                }
            }
            when {
                batch.size > 2 -> {
                    val mid = batch.size / 2
                    translateBatch(batch.subList(0, mid), srcLang)
                    translateBatch(batch.subList(mid, batch.size), srcLang)
                }
                batch.size == 2 -> {
                    batch.forEach { single ->
                        val singleRes = requestTranslate(single, srcLang)?.trim()
                        if (singleRes != null && isAcceptableTranslation(single, singleRes)) {
                            putCache(srcLang, single, singleRes)
                        } else {
                            markFailed(makeKey(srcLang, single))
                        }
                    }
                }
                else -> markFailed(makeKey(srcLang, batch[0]))
            }
        }
    }

    private fun requestTranslate(text: String, srcLang: String): String? =
        requestGoogleTranslateGtx(text, srcLang) ?: requestMyMemory(text, srcLang)

    private fun requestGoogleTranslateGtx(text: String, srcLang: String): String? {
        val clipped = clipForApi(text, 950)
        if (clipped.isBlank()) return null
        val sl = when (srcLang) {
            "zh-CN", "ja", "ko", "th", "ru", "en" -> srcLang
            else -> "auto"
        }
        return runCatching {
            val q = URLEncoder.encode(clipped, "UTF-8")
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sl&tl=vi&dt=t&q=$q"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val root = JSONArray(body)
                val segs = root.optJSONArray(0) ?: return@use null
                val sb = StringBuilder()
                for (i in 0 until segs.length()) {
                    val seg = segs.optJSONArray(i) ?: continue
                    val piece = seg.optString(0, "")
                    if (piece.isNotEmpty() && piece != "null") {
                        sb.append(piece)
                    }
                }
                decodeHtmlEntities(sb.toString()).trim().ifBlank { null }
            }
        }.getOrNull()
    }

    private fun formatCategoryLabel(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return t
        val first = t[0]
        return if (first.isLowerCase()) first.titlecaseChar() + t.substring(1) else t
    }

    private fun requestMyMemory(text: String, srcLang: String): String? {
        val clipped = clipForApi(text, 470)
        if (clipped.isBlank()) return null
        return runCatching {
            val q = URLEncoder.encode(clipped, "UTF-8")
            val pair = URLEncoder.encode("$srcLang|vi", "UTF-8")
            val url = "https://api.mymemory.translated.net/get?q=$q&langpair=$pair"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "QUANGLN-TV/4.2 Android")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val json = JSONObject(body)
                if (json.optInt("responseStatus", 0) != 200) return@use null
                val rawOut = json.optJSONObject("responseData")?.optString("translatedText", "").orEmpty()
                val decoded = decodeHtmlEntities(rawOut).trim()
                if (decoded.isBlank() || decoded.contains("MYMEMORY WARNING", ignoreCase = true)) {
                    null
                } else {
                    decoded
                }
            }
        }.getOrNull()
    }

    private fun isAcceptableTranslation(src: String, dst: String): Boolean {
        if (dst.isBlank()) return false
        if (dst.contains("MYMEMORY WARNING", ignoreCase = true)) return false
        if (dst.equals(src, ignoreCase = true) && detectForeignScriptLang(src) != null) return false
        return true
    }

    private fun putCache(srcLang: String, src: String, dst: String) {
        if (translationCache.size > 3000) {
            translationCache.clear()
        }
        translationCache[makeKey(srcLang, src)] = dst
        translationCache["any|$src"] = dst
        val viFolded = foldForSearch(dst)
        if (viFolded.length >= 2) {
            if (reverseTitleIndex.size > 3000) {
                reverseTitleIndex.clear()
            }
            reverseTitleIndex[viFolded] = src
        }
    }

    private fun cachedValue(raw: String): String? {
        val clean = raw.trim().replace("\r", " ").replace("\n", " ")
        if (clean.isEmpty()) return null
        return translationCache["any|$clean"]
    }

    private fun makeKey(srcLang: String, src: String): String = "$srcLang|$src"

    private fun clipForApi(text: String, maxChars: Int): String {
        val clean = text.trim()
        if (clean.length <= maxChars) return clean
        val slice = clean.take(maxChars)
        val lastPunct = slice.lastIndexOfAny(charArrayOf('。', '.', '!', '?', '；', ';', ' '))
        return if (lastPunct >= maxChars / 2) slice.take(lastPunct + 1).trim() else slice.trim()
    }

    private fun localizeEpisodeBody(raw: String): String {
        var out = raw.trim()
        if (out.isEmpty()) return raw
        EXACT_EP_DICT[out]?.let { return it }

        out = UPDATE_EP_REGEX.replace(out) { m -> "Cập nhật Tập ${m.groupValues[1]}" }
        out = UPDATE_QI_REGEX.replace(out) { m -> "Cập nhật Kỳ ${m.groupValues[1]}" }
        out = FULL_EP_REGEX_1.replace(out) { m -> "Trọn bộ ${m.groupValues[1]} tập" }
        out = FULL_EP_REGEX_2.replace(out) { m -> "Trọn bộ ${m.groupValues[1]} tập" }
        out = DI_JI_REGEX.replace(out) { m -> "Tập ${m.groupValues[1]}" }
        out = DI_QI_REGEX.replace(out) { m -> "Kỳ ${m.groupValues[1]}" }
        out = EN_EP_REGEX.replace(out) { m -> "Tập ${m.groupValues[1]}" }

        out = localizeSimpleTokens(out)
        return out.replace(Regex("\\s{2,}"), " ").trim()
    }

    private fun localizeSimpleTokens(input: String): String {
        var out = input
        TOKEN_REPLACEMENTS.forEach { (src, dst) ->
            if (out.contains(src)) {
                out = out.replace(src, dst)
            }
        }
        return out
    }

    private fun decodeHtmlEntities(input: String): String {
        var out = input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&#x27;", "'")
            .replace("&nbsp;", " ")
        out = NUMERIC_ENTITY_REGEX.replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null && code in 32..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        return out
    }

    companion object {
        private const val FAILED_TTL_MS = 60_000L

        private val QUAY_LEN_TOKENS: List<String> = listOf(
            "quay len", "chup len", "camera an",
            "偷拍", "盗摄", "盜攝", "偷窥", "偷窺", "街拍", "抄底",
            "hidden cam", "hidden camera", "spycam", "spy cam", "voyeur", "candid", "upskirt", "peeping"
        )

        private val REVERSE_SEARCH_DICT_FOLDED: Map<String, Pair<String, String>> = mapOf(
            "quay len" to ("偷拍" to "hidden cam"),
            "chup len" to ("偷拍" to "candid"),
            "tu quay" to ("自拍" to "amateur"),
            "khong che" to ("无码" to "uncensored"),
            "co che" to ("有码" to "censored"),
            "hanh dong" to ("动作" to "action"),
            "kinh di" to ("恐怖" to "horror"),
            "tinh cam" to ("爱情" to "romance"),
            "hai huoc" to ("喜剧" to "comedy"),
            "hoat hinh" to ("动漫" to "anime"),
            "co trang" to ("古装" to "costume"),
            "vien tuong" to ("科幻" to "sci-fi"),
            "hinh su" to ("犯罪" to "crime"),
            "tam ly" to ("剧情" to "drama"),
            "chien tranh" to ("战争" to "war"),
            "phieu luu" to ("冒险" to "adventure"),
            "bi an" to ("悬疑" to "mystery"),
            "vo thuat" to ("武侠" to "martial arts"),
            "tai lieu" to ("纪录" to "documentary"),
            "gia dinh" to ("家庭" to "family")
        )

        fun foldForSearch(raw: String): String {
            val clean = raw.trim()
            if (clean.isEmpty()) return ""
            val nfd = Normalizer.normalize(clean, Normalizer.Form.NFD)
            val sb = StringBuilder(nfd.length)
            var lastSpace = true
            for (ch in nfd) {
                if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) continue
                val mapped = when (ch) {
                    'đ', 'Đ' -> 'd'
                    else -> ch.lowercaseChar()
                }
                if (mapped.isWhitespace()) {
                    if (!lastSpace) {
                        sb.append(' ')
                        lastSpace = true
                    }
                } else {
                    sb.append(mapped)
                    lastSpace = false
                }
            }
            return sb.toString().trim()
        }

        fun isQuayLenText(raw: String): Boolean {
            if (raw.isBlank()) return false
            val folded = foldForSearch(raw)
            if (folded.isEmpty()) return false
            return QUAY_LEN_TOKENS.any { it in folded }
        }

        private val SERVER_PREFIX_REGEX = Regex("^\\[([^\\]]+)\\]\\s*(.+)$")
        private val MULTI_SEP_REGEX = Regex("[/,，·|]+")
        private val AREA_SEP_REGEX = Regex("[,，/|、]+")
        private val UPDATE_EP_REGEX = Regex("更新至\\s*第?(\\d+)\\s*集|更至\\s*第?(\\d+)\\s*集|连载至\\s*第?(\\d+)\\s*集")
        private val UPDATE_QI_REGEX = Regex("更新至\\s*第?(\\d+)\\s*期|更至\\s*第?(\\d+)\\s*期")
        private val FULL_EP_REGEX_1 = Regex("全\\s*(\\d+)\\s*集")
        private val FULL_EP_REGEX_2 = Regex("(\\d+)\\s*集全")
        private val DI_JI_REGEX = Regex("第\\s*(\\d+)\\s*集")
        private val DI_QI_REGEX = Regex("第\\s*(\\d+)\\s*期")
        private val EN_EP_REGEX = Regex("(?i)\\b(?:Episode|Ep)\\.?\\s*(\\d+)\\b")
        private val NUMERIC_ENTITY_REGEX = Regex("&#(\\d+);")

        private val VIETNAMESE_DIACRITIC_CHARS: Set<Char> = (
            "àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ" +
                "ÀÁẢÃẠĂẰẮẲẴẶÂẦẤẨẪẬÈÉẺẼẸÊỀẾỂỄỆÌÍỈĨỊÒÓỎÕỌÔỒỐỔỖỘƠỜỚỞỠỢÙÚỦŨỤƯỪỨỬỮỰỲÝỶỸỴĐ"
            ).toHashSet()

        private val CATEGORY_DICT: Map<String, String> = mapOf(
            "全部" to "Tất cả",
            "电影" to "Phim lẻ",
            "電影" to "Phim lẻ",
            "连续剧" to "Phim bộ",
            "連續劇" to "Phim bộ",
            "电视剧" to "Phim bộ",
            "電視劇" to "Phim bộ",
            "剧集" to "Phim bộ",
            "综艺" to "TV Show",
            "綜藝" to "TV Show",
            "动漫" to "Hoạt hình",
            "動漫" to "Hoạt hình",
            "动画" to "Hoạt hình",
            "资讯" to "Tin tức",
            "資訊" to "Tin tức",
            "短剧" to "Phim ngắn",
            "短劇" to "Phim ngắn",
            "爽文短剧" to "Phim ngắn",
            "微电影" to "Phim ngắn",
            "动作片" to "Hành động",
            "動作片" to "Hành động",
            "喜剧片" to "Hài hước",
            "喜劇片" to "Hài hước",
            "爱情片" to "Tình cảm",
            "愛情片" to "Tình cảm",
            "科幻片" to "Viễn tưởng",
            "恐怖片" to "Kinh dị",
            "惊悚片" to "Giật gân",
            "劇情片" to "Chính kịch",
            "剧情片" to "Chính kịch",
            "战争片" to "Chiến tranh",
            "戰爭片" to "Chiến tranh",
            "犯罪片" to "Hình sự",
            "悬疑片" to "Bí ẩn",
            "懸疑片" to "Bí ẩn",
            "奇幻片" to "Kỳ ảo",
            "冒险片" to "Phiêu lưu",
            "冒險片" to "Phiêu lưu",
            "灾难片" to "Thảm họa",
            "武侠片" to "Võ thuật",
            "古装片" to "Cổ trang",
            "动画片" to "Hoạt hình",
            "動畫片" to "Hoạt hình",
            "动画电影" to "Phim Hoạt hình",
            "纪录片" to "Tài liệu",
            "紀錄片" to "Tài liệu",
            "伦理片" to "Tâm lý 18+",
            "倫理片" to "Tâm lý 18+",
            "福利片" to "Giải trí 18+",
            "理论片" to "Tâm lý 18+",
            "国产剧" to "Phim Trung Quốc",
            "國產劇" to "Phim Trung Quốc",
            "大陆剧" to "Phim Trung Quốc",
            "内地剧" to "Phim Trung Quốc",
            "香港剧" to "Phim Hồng Kông",
            "港剧" to "Phim Hồng Kông",
            "台湾剧" to "Phim Đài Loan",
            "台剧" to "Phim Đài Loan",
            "韩国剧" to "Phim Hàn Quốc",
            "韓劇" to "Phim Hàn Quốc",
            "韩剧" to "Phim Hàn Quốc",
            "日本剧" to "Phim Nhật Bản",
            "日剧" to "Phim Nhật Bản",
            "日劇" to "Phim Nhật Bản",
            "欧美剧" to "Phim Âu Mỹ",
            "歐美劇" to "Phim Âu Mỹ",
            "泰剧" to "Phim Thái Lan",
            "泰国剧" to "Phim Thái Lan",
            "海外剧" to "Phim Quốc tế",
            "国产动漫" to "Hoạt hình Trung Quốc",
            "国漫" to "Hoạt hình Trung Quốc",
            "日韩动漫" to "Anime Nhật - Hàn",
            "日本动漫" to "Anime Nhật Bản",
            "欧美动漫" to "Hoạt hình Âu Mỹ",
            "港台动漫" to "Hoạt hình Hồng Kông - Đài",
            "海外动漫" to "Hoạt hình Quốc tế",
            "里番" to "Anime 18+",
            "大陆综艺" to "TV Show Trung Quốc",
            "内地综艺" to "TV Show Trung Quốc",
            "日韩综艺" to "TV Show Nhật - Hàn",
            "港台综艺" to "TV Show Hồng Kông - Đài",
            "欧美综艺" to "TV Show Âu Mỹ",
            "体育" to "Thể thao",
            "体育赛事" to "Thể thao",
            "足球" to "Bóng đá",
            "篮球" to "Bóng rổ",
            "演唱会" to "Âm nhạc & Concert",
            "音乐" to "Âm nhạc",
            "预告片" to "Trailer",
            "解说" to "Thuyết minh tóm tắt",
            "电影解说" to "Review Phim",
            "明星资讯" to "Tin Sao",
            "影视资讯" to "Tin Điện ảnh",
            "国产" to "Nội địa",
            "國產" to "Nội địa",
            "传媒" to "Truyền thông",
            "傳媒" to "Truyền thông",
            "精品" to "Tinh phẩm",
            "精选" to "Chọn lọc",
            "精選" to "Chọn lọc",
            "自拍" to "Tự quay",
            "偷拍" to "Quay lén",
            "偷拍自拍" to "Quay lén",
            "自拍偷拍" to "Quay lén",
            "国产偷拍" to "Quay lén",
            "偷拍流出" to "Quay lén",
            "酒店偷拍" to "Quay lén",
            "厕所偷拍" to "Quay lén",
            "宾馆偷拍" to "Quay lén",
            "盗摄" to "Quay lén",
            "盜攝" to "Quay lén",
            "偷窥" to "Quay lén",
            "偷窺" to "Quay lén",
            "街拍" to "Quay lén",
            "抄底" to "Quay lén",
            "中文字幕" to "Phụ đề",
            "中文" to "Phụ đề",
            "无码" to "Không che",
            "無碼" to "Không che",
            "有码" to "Có che",
            "有碼" to "Có che",
            "伦理" to "Tâm lý 18+",
            "倫理" to "Tâm lý 18+",
            "三级" to "Phim 18+",
            "三級" to "Phim 18+",
            "福利" to "Giải trí 18+",
            "港台" to "Hồng Kông - Đài",
            "港臺" to "Hồng Kông - Đài",
            "亚洲" to "Châu Á",
            "亞洲" to "Châu Á",
            "剧情" to "Chính kịch",
            "劇情" to "Chính kịch",
            "动作" to "Hành động",
            "喜剧" to "Hài hước",
            "爱情" to "Tình cảm",
            "科幻" to "Viễn tưởng",
            "恐怖" to "Kinh dị",
            "犯罪" to "Hình sự",
            "悬疑" to "Bí ẩn",
            "热门" to "Nổi bật",
            "熱門" to "Nổi bật",
            "最新" to "Mới nhất",
            "推荐" to "Đề xuất",
            "综合" to "Tổng hợp",
            "綜合" to "Tổng hợp",
            "经典" to "Kinh điển",
            "經典" to "Kinh điển",
            "主播" to "Livestream",
            "网红" to "Hotgirl",
            "素人" to "Nghiệp dư",
            "制服" to "Đồng phục",
            "丝袜" to "Tất lưới",
            "短视频" to "Video ngắn",
            "国产精品" to "Nội địa Tinh phẩm",
            "国产传媒" to "Truyền thông Nội địa",
            "国产自拍" to "Nội địa Tự quay",
            "国产原创" to "Nội địa Gốc",
            "日本无码" to "Nhật Bản Không che",
            "日本有码" to "Nhật Bản Có che",
            "欧美无码" to "Âu Mỹ Không che",
            "日韩无码" to "Nhật - Hàn Không che",
            "日韩有码" to "Nhật - Hàn Có che",
            "亚洲无码" to "Châu Á Không che",
            "亚洲有码" to "Châu Á Có che",
            "中文无码" to "Phụ đề Không che",
            "中文有码" to "Phụ đề Có che",
            "动漫卡通" to "Hoạt hình",
            "卡通动漫" to "Hoạt hình",
            "成人动漫" to "Anime 18+",
            "麻豆传媒" to "Truyền thông Ma Đậu",
            "果冻传媒" to "Truyền thông Quả Đông",
            "天美传媒" to "Truyền thông Thiên Mỹ",
            "星空传媒" to "Truyền thông Tinh Không",
            "蜜桃传媒" to "Truyền thông Mật Đào",
            "糖心" to "Đường Tâm",
            "糖心Vlog" to "Đường Tâm Vlog",
            "探花" to "Khám phá",
            "黑料" to "Hậu trường",
            "吃瓜" to "Giải trí",
            "网曝" to "Tin nóng"
        )

        private val CATEGORY_DICT_LOWER: Map<String, String> = mapOf(
            "all" to "Tất cả",
            "movie" to "Phim lẻ",
            "movies" to "Phim lẻ",
            "film" to "Phim lẻ",
            "series" to "Phim bộ",
            "tv shows" to "TV Show",
            "tv series" to "Phim bộ",
            "drama" to "Chính kịch",
            "action" to "Hành động",
            "comedy" to "Hài hước",
            "romance" to "Tình cảm",
            "horror" to "Kinh dị",
            "thriller" to "Giật gân",
            "sci-fi" to "Viễn tưởng",
            "animation" to "Hoạt hình",
            "anime" to "Anime",
            "documentary" to "Tài liệu",
            "variety" to "TV Show",
            "crime" to "Hình sự",
            "mystery" to "Bí ẩn",
            "fantasy" to "Kỳ ảo",
            "adventure" to "Phiêu lưu",
            "war" to "Chiến tranh",
            "family" to "Gia đình",
            "kids" to "Thiếu nhi",
            "sports" to "Thể thao",
            "news" to "Tin tức",
            "hidden cam" to "Quay lén",
            "hidden camera" to "Quay lén",
            "spycam" to "Quay lén",
            "spy cam" to "Quay lén",
            "voyeur" to "Quay lén",
            "candid" to "Quay lén",
            "upskirt" to "Quay lén",
            "peeping" to "Quay lén",
            "quay len" to "Quay lén",
            "quay lén" to "Quay lén"
        )

        private val AREA_DICT: Map<String, String> = mapOf(
            "中国大陆" to "Trung Quốc",
            "大陆" to "Trung Quốc",
            "中国" to "Trung Quốc",
            "内地" to "Trung Quốc",
            "中国香港" to "Hồng Kông",
            "香港" to "Hồng Kông",
            "中国台湾" to "Đài Loan",
            "台湾" to "Đài Loan",
            "臺灣" to "Đài Loan",
            "韩国" to "Hàn Quốc",
            "韓國" to "Hàn Quốc",
            "日本" to "Nhật Bản",
            "日韩" to "Nhật - Hàn",
            "美国" to "Mỹ",
            "美國" to "Mỹ",
            "欧美" to "Âu Mỹ",
            "歐美" to "Âu Mỹ",
            "亚洲" to "Châu Á",
            "亞洲" to "Châu Á",
            "英国" to "Anh",
            "法國" to "Pháp",
            "法国" to "Pháp",
            "德国" to "Đức",
            "泰国" to "Thái Lan",
            "越南" to "Việt Nam",
            "印度" to "Ấn Độ",
            "俄罗斯" to "Nga",
            "加拿大" to "Canada",
            "澳大利亚" to "Úc",
            "西班牙" to "Tây Ban Nha",
            "意大利" to "Ý",
            "新加坡" to "Singapore",
            "马来西亚" to "Malaysia",
            "菲律宾" to "Philippines",
            "其他" to "Khác",
            "未知" to "Đang cập nhật"
        )

        private val AREA_DICT_LOWER: Map<String, String> = mapOf(
            "china" to "Trung Quốc",
            "korea" to "Hàn Quốc",
            "south korea" to "Hàn Quốc",
            "japan" to "Nhật Bản",
            "usa" to "Mỹ",
            "united states" to "Mỹ",
            "uk" to "Anh",
            "france" to "Pháp",
            "thailand" to "Thái Lan",
            "hong kong" to "Hồng Kông",
            "taiwan" to "Đài Loan",
            "vietnam" to "Việt Nam",
            "india" to "Ấn Độ",
            "other" to "Khác"
        )

        private val EXACT_EP_DICT: Map<String, String> = mapOf(
            "正片" to "Bản chính",
            "高清" to "HD",
            "超清" to "Full HD",
            "蓝光" to "Blu-ray",
            "全集" to "Trọn bộ",
            "完结" to "Hoàn tất",
            "已完结" to "Hoàn tất",
            "大结局" to "Tập cuối",
            "预告" to "Trailer",
            "先导片" to "Teaser",
            "花絮" to "Hậu trường",
            "番外" to "Ngoại truyện"
        )

        private val TOKEN_REPLACEMENTS: List<Pair<String, String>> = listOf(
            "已完结" to "Hoàn tất",
            "连载中" to "Đang phát sóng",
            "更新中" to "Đang cập nhật",
            "中文字幕" to "Phụ đề",
            "中字" to "Phụ đề",
            "国语" to "Lồng tiếng",
            "普通话" to "Tiếng Trung",
            "粤语" to "Tiếng Quảng",
            "英语" to "Tiếng Anh",
            "韩语" to "Tiếng Hàn",
            "日语" to "Tiếng Nhật",
            "抢先版" to "Bản sớm",
            "无删减" to "Bản đầy đủ",
            "未删减" to "Bản đầy đủ",
            "先导片" to "Teaser",
            "大结局" to "Tập cuối",
            "正片" to "Bản chính",
            "预告" to "Trailer",
            "花絮" to "Hậu trường",
            "番外" to "Ngoại truyện",
            "超清" to "Full HD",
            "蓝光" to "Blu-ray",
            "高清" to "HD",
            "全集" to "Trọn bộ",
            "完结" to "Hoàn tất",
            "更新至" to "Cập nhật",
            "期" to "Kỳ",
            "集" to "Tập"
        )
    }
}
