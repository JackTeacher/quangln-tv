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

        private val QUAY_LEN_TOKENS: List<String> = buildQuayLenTokens()

        private fun buildQuayLenTokens(): List<String> = listOf(
            "quay len", "chup len", "camera an",
            "偷拍", "盗摄", "盜攝", "偷窥", "偷窺", "街拍", "抄底",
            "hidden cam", "hidden camera", "spycam", "spy cam", "voyeur", "candid", "upskirt", "peeping"
        )

        private val REVERSE_SEARCH_DICT_FOLDED: Map<String, Pair<String, String>> = buildReverseSearchDict()

        private fun buildReverseSearchDict(): Map<String, Pair<String, String>> = HashMap<String, Pair<String, String>>(24).apply {
            put("quay len", "偷拍" to "hidden cam")
            put("chup len", "偷拍" to "candid")
            put("tu quay", "自拍" to "amateur")
            put("khong che", "无码" to "uncensored")
            put("co che", "有码" to "censored")
            put("hanh dong", "动作" to "action")
            put("kinh di", "恐怖" to "horror")
            put("tinh cam", "爱情" to "romance")
            put("hai huoc", "喜剧" to "comedy")
            put("hoat hinh", "动漫" to "anime")
            put("co trang", "古装" to "costume")
            put("vien tuong", "科幻" to "sci-fi")
            put("hinh su", "犯罪" to "crime")
            put("tam ly", "剧情" to "drama")
            put("chien tranh", "战争" to "war")
            put("phieu luu", "冒险" to "adventure")
            put("bi an", "悬疑" to "mystery")
            put("vo thuat", "武侠" to "martial arts")
            put("tai lieu", "纪录" to "documentary")
            put("gia dinh", "家庭" to "family")
        }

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

        private val CATEGORY_DICT: Map<String, String> = HashMap<String, String>(220).apply {
            fillCategoryDictPart1(this)
            fillCategoryDictPart2(this)
            fillCategoryDictPart3(this)
        }

        private fun fillCategoryDictPart1(m: MutableMap<String, String>) {
            m["全部"] = "Tất cả"
            m["电影"] = "Phim lẻ"
            m["電影"] = "Phim lẻ"
            m["连续剧"] = "Phim bộ"
            m["連續劇"] = "Phim bộ"
            m["电视剧"] = "Phim bộ"
            m["電視劇"] = "Phim bộ"
            m["剧集"] = "Phim bộ"
            m["综艺"] = "TV Show"
            m["綜藝"] = "TV Show"
            m["动漫"] = "Hoạt hình"
            m["動漫"] = "Hoạt hình"
            m["动画"] = "Hoạt hình"
            m["资讯"] = "Tin tức"
            m["資訊"] = "Tin tức"
            m["短剧"] = "Phim ngắn"
            m["短劇"] = "Phim ngắn"
            m["爽文短剧"] = "Phim ngắn"
            m["微电影"] = "Phim ngắn"
            m["动作片"] = "Hành động"
            m["動作片"] = "Hành động"
            m["喜剧片"] = "Hài hước"
            m["喜劇片"] = "Hài hước"
            m["爱情片"] = "Tình cảm"
            m["愛情片"] = "Tình cảm"
            m["科幻片"] = "Viễn tưởng"
            m["恐怖片"] = "Kinh dị"
            m["惊悚片"] = "Giật gân"
            m["劇情片"] = "Chính kịch"
            m["剧情片"] = "Chính kịch"
            m["战争片"] = "Chiến tranh"
            m["戰爭片"] = "Chiến tranh"
            m["犯罪片"] = "Hình sự"
            m["悬疑片"] = "Bí ẩn"
            m["懸疑片"] = "Bí ẩn"
            m["奇幻片"] = "Kỳ ảo"
            m["冒险片"] = "Phiêu lưu"
            m["冒險片"] = "Phiêu lưu"
            m["灾难片"] = "Thảm họa"
            m["武侠片"] = "Võ thuật"
            m["古装片"] = "Cổ trang"
            m["动画片"] = "Hoạt hình"
            m["動畫片"] = "Hoạt hình"
            m["动画电影"] = "Phim Hoạt hình"
            m["纪录片"] = "Tài liệu"
            m["紀錄片"] = "Tài liệu"
            m["伦理片"] = "Tâm lý 18+"
            m["倫理片"] = "Tâm lý 18+"
            m["福利片"] = "Giải trí 18+"
            m["理论片"] = "Tâm lý 18+"
            m["国产剧"] = "Phim Trung Quốc"
            m["國產劇"] = "Phim Trung Quốc"
            m["大陆剧"] = "Phim Trung Quốc"
            m["内地剧"] = "Phim Trung Quốc"
            m["香港剧"] = "Phim Hồng Kông"
            m["港剧"] = "Phim Hồng Kông"
            m["台湾剧"] = "Phim Đài Loan"
            m["台剧"] = "Phim Đài Loan"
            m["韩国剧"] = "Phim Hàn Quốc"
            m["韓劇"] = "Phim Hàn Quốc"
            m["韩剧"] = "Phim Hàn Quốc"
            m["日本剧"] = "Phim Nhật Bản"
            m["日剧"] = "Phim Nhật Bản"
            m["日劇"] = "Phim Nhật Bản"
            m["欧美剧"] = "Phim Âu Mỹ"
            m["歐美劇"] = "Phim Âu Mỹ"
            m["泰剧"] = "Phim Thái Lan"
            m["泰国剧"] = "Phim Thái Lan"
            m["海外剧"] = "Phim Quốc tế"
        }

        private fun fillCategoryDictPart2(m: MutableMap<String, String>) {
            m["国产动漫"] = "Hoạt hình Trung Quốc"
            m["国漫"] = "Hoạt hình Trung Quốc"
            m["日韩动漫"] = "Anime Nhật - Hàn"
            m["日本动漫"] = "Anime Nhật Bản"
            m["欧美动漫"] = "Hoạt hình Âu Mỹ"
            m["港台动漫"] = "Hoạt hình Hồng Kông - Đài"
            m["海外动漫"] = "Hoạt hình Quốc tế"
            m["里番"] = "Anime 18+"
            m["大陆综艺"] = "TV Show Trung Quốc"
            m["内地综艺"] = "TV Show Trung Quốc"
            m["日韩综艺"] = "TV Show Nhật - Hàn"
            m["港台综艺"] = "TV Show Hồng Kông - Đài"
            m["欧美综艺"] = "TV Show Âu Mỹ"
            m["体育"] = "Thể thao"
            m["体育赛事"] = "Thể thao"
            m["足球"] = "Bóng đá"
            m["篮球"] = "Bóng rổ"
            m["演唱会"] = "Âm nhạc & Concert"
            m["音乐"] = "Âm nhạc"
            m["预告片"] = "Trailer"
            m["解说"] = "Thuyết minh tóm tắt"
            m["电影解说"] = "Review Phim"
            m["明星资讯"] = "Tin Sao"
            m["影视资讯"] = "Tin Điện ảnh"
            m["国产"] = "Nội địa"
            m["國產"] = "Nội địa"
            m["传媒"] = "Truyền thông"
            m["傳媒"] = "Truyền thông"
            m["精品"] = "Tinh phẩm"
            m["精选"] = "Chọn lọc"
            m["精選"] = "Chọn lọc"
            m["自拍"] = "Tự quay"
            m["偷拍"] = "Quay lén"
            m["偷拍自拍"] = "Quay lén"
            m["自拍偷拍"] = "Quay lén"
            m["国产偷拍"] = "Quay lén"
            m["偷拍流出"] = "Quay lén"
            m["酒店偷拍"] = "Quay lén"
            m["厕所偷拍"] = "Quay lén"
            m["宾馆偷拍"] = "Quay lén"
            m["盗摄"] = "Quay lén"
            m["盜攝"] = "Quay lén"
            m["偷窥"] = "Quay lén"
            m["偷窺"] = "Quay lén"
            m["街拍"] = "Quay lén"
            m["抄底"] = "Quay lén"
            m["中文字幕"] = "Phụ đề"
            m["中文"] = "Phụ đề"
            m["无码"] = "Không che"
            m["無碼"] = "Không che"
            m["有码"] = "Có che"
            m["有碼"] = "Có che"
            m["伦理"] = "Tâm lý 18+"
            m["倫理"] = "Tâm lý 18+"
            m["三级"] = "Phim 18+"
            m["三級"] = "Phim 18+"
            m["福利"] = "Giải trí 18+"
            m["港台"] = "Hồng Kông - Đài"
            m["港臺"] = "Hồng Kông - Đài"
            m["亚洲"] = "Châu Á"
            m["亞洲"] = "Châu Á"
            m["剧情"] = "Chính kịch"
            m["劇情"] = "Chính kịch"
            m["动作"] = "Hành động"
            m["喜剧"] = "Hài hước"
            m["爱情"] = "Tình cảm"
            m["科幻"] = "Viễn tưởng"
            m["恐怖"] = "Kinh dị"
            m["犯罪"] = "Hình sự"
            m["悬疑"] = "Bí ẩn"
        }

        private fun fillCategoryDictPart3(m: MutableMap<String, String>) {
            m["热门"] = "Nổi bật"
            m["熱門"] = "Nổi bật"
            m["最新"] = "Mới nhất"
            m["推荐"] = "Đề xuất"
            m["综合"] = "Tổng hợp"
            m["綜合"] = "Tổng hợp"
            m["经典"] = "Kinh điển"
            m["經典"] = "Kinh điển"
            m["主播"] = "Livestream"
            m["网红"] = "Hotgirl"
            m["素人"] = "Nghiệp dư"
            m["制服"] = "Đồng phục"
            m["丝袜"] = "Tất lưới"
            m["短视频"] = "Video ngắn"
            m["国产精品"] = "Nội địa Tinh phẩm"
            m["国产传媒"] = "Truyền thông Nội địa"
            m["国产自拍"] = "Nội địa Tự quay"
            m["国产原创"] = "Nội địa Gốc"
            m["日本无码"] = "Nhật Bản Không che"
            m["日本有码"] = "Nhật Bản Có che"
            m["欧美无码"] = "Âu Mỹ Không che"
            m["日韩无码"] = "Nhật - Hàn Không che"
            m["日韩有码"] = "Nhật - Hàn Có che"
            m["亚洲无码"] = "Châu Á Không che"
            m["亚洲有码"] = "Châu Á Có che"
            m["中文无码"] = "Phụ đề Không che"
            m["中文有码"] = "Phụ đề Có che"
            m["动漫卡通"] = "Hoạt hình"
            m["卡通动漫"] = "Hoạt hình"
            m["成人动漫"] = "Anime 18+"
            m["麻豆传媒"] = "Truyền thông Ma Đậu"
            m["果冻传媒"] = "Truyền thông Quả Đông"
            m["天美传媒"] = "Truyền thông Thiên Mỹ"
            m["星空传媒"] = "Truyền thông Tinh Không"
            m["蜜桃传媒"] = "Truyền thông Mật Đào"
            m["糖心"] = "Đường Tâm"
            m["糖心Vlog"] = "Đường Tâm Vlog"
            m["探花"] = "Khám phá"
            m["黑料"] = "Hậu trường"
            m["吃瓜"] = "Giải trí"
            m["网曝"] = "Tin nóng"
        }

        private val CATEGORY_DICT_LOWER: Map<String, String> = buildCategoryDictLower()

        private fun buildCategoryDictLower(): Map<String, String> = HashMap<String, String>(44).apply {
            put("all", "Tất cả")
            put("movie", "Phim lẻ")
            put("movies", "Phim lẻ")
            put("film", "Phim lẻ")
            put("series", "Phim bộ")
            put("tv shows", "TV Show")
            put("tv series", "Phim bộ")
            put("drama", "Chính kịch")
            put("action", "Hành động")
            put("comedy", "Hài hước")
            put("romance", "Tình cảm")
            put("horror", "Kinh dị")
            put("thriller", "Giật gân")
            put("sci-fi", "Viễn tưởng")
            put("animation", "Hoạt hình")
            put("anime", "Anime")
            put("documentary", "Tài liệu")
            put("variety", "TV Show")
            put("crime", "Hình sự")
            put("mystery", "Bí ẩn")
            put("fantasy", "Kỳ ảo")
            put("adventure", "Phiêu lưu")
            put("war", "Chiến tranh")
            put("family", "Gia đình")
            put("kids", "Thiếu nhi")
            put("sports", "Thể thao")
            put("news", "Tin tức")
            put("hidden cam", "Quay lén")
            put("hidden camera", "Quay lén")
            put("spycam", "Quay lén")
            put("spy cam", "Quay lén")
            put("voyeur", "Quay lén")
            put("candid", "Quay lén")
            put("upskirt", "Quay lén")
            put("peeping", "Quay lén")
            put("quay len", "Quay lén")
            put("quay lén", "Quay lén")
        }

        private val AREA_DICT: Map<String, String> = buildAreaDict()

        private fun buildAreaDict(): Map<String, String> = HashMap<String, String>(44).apply {
            put("中国大陆", "Trung Quốc")
            put("大陆", "Trung Quốc")
            put("中国", "Trung Quốc")
            put("内地", "Trung Quốc")
            put("中国香港", "Hồng Kông")
            put("香港", "Hồng Kông")
            put("中国台湾", "Đài Loan")
            put("台湾", "Đài Loan")
            put("臺灣", "Đài Loan")
            put("韩国", "Hàn Quốc")
            put("韓國", "Hàn Quốc")
            put("日本", "Nhật Bản")
            put("日韩", "Nhật - Hàn")
            put("美国", "Mỹ")
            put("美國", "Mỹ")
            put("欧美", "Âu Mỹ")
            put("歐美", "Âu Mỹ")
            put("亚洲", "Châu Á")
            put("亞洲", "Châu Á")
            put("英国", "Anh")
            put("法國", "Pháp")
            put("法国", "Pháp")
            put("德国", "Đức")
            put("泰国", "Thái Lan")
            put("越南", "Việt Nam")
            put("印度", "Ấn Độ")
            put("俄罗斯", "Nga")
            put("加拿大", "Canada")
            put("澳大利亚", "Úc")
            put("西班牙", "Tây Ban Nha")
            put("意大利", "Ý")
            put("新加坡", "Singapore")
            put("马来西亚", "Malaysia")
            put("菲律宾", "Philippines")
            put("其他", "Khác")
            put("未知", "Đang cập nhật")
        }

        private val AREA_DICT_LOWER: Map<String, String> = buildAreaDictLower()

        private fun buildAreaDictLower(): Map<String, String> = HashMap<String, String>(20).apply {
            put("china", "Trung Quốc")
            put("korea", "Hàn Quốc")
            put("south korea", "Hàn Quốc")
            put("japan", "Nhật Bản")
            put("usa", "Mỹ")
            put("united states", "Mỹ")
            put("uk", "Anh")
            put("france", "Pháp")
            put("thailand", "Thái Lan")
            put("hong kong", "Hồng Kông")
            put("taiwan", "Đài Loan")
            put("vietnam", "Việt Nam")
            put("india", "Ấn Độ")
            put("other", "Khác")
        }

        private val EXACT_EP_DICT: Map<String, String> = buildExactEpDict()

        private fun buildExactEpDict(): Map<String, String> = HashMap<String, String>(16).apply {
            put("正片", "Bản chính")
            put("高清", "HD")
            put("超清", "Full HD")
            put("蓝光", "Blu-ray")
            put("全集", "Trọn bộ")
            put("完结", "Hoàn tất")
            put("已完结", "Hoàn tất")
            put("大结局", "Tập cuối")
            put("预告", "Trailer")
            put("先导片", "Teaser")
            put("花絮", "Hậu trường")
            put("番外", "Ngoại truyện")
        }

        private val TOKEN_REPLACEMENTS: List<Pair<String, String>> = buildTokenReplacements()

        private fun buildTokenReplacements(): List<Pair<String, String>> = ArrayList<Pair<String, String>>(32).apply {
            add("已完结" to "Hoàn tất")
            add("连载中" to "Đang phát sóng")
            add("更新中" to "Đang cập nhật")
            add("中文字幕" to "Phụ đề")
            add("中字" to "Phụ đề")
            add("国语" to "Lồng tiếng")
            add("普通话" to "Tiếng Trung")
            add("粤语" to "Tiếng Quảng")
            add("英语" to "Tiếng Anh")
            add("韩语" to "Tiếng Hàn")
            add("日语" to "Tiếng Nhật")
            add("抢先版" to "Bản sớm")
            add("无删减" to "Bản đầy đủ")
            add("未删减" to "Bản đầy đủ")
            add("先导片" to "Teaser")
            add("大结局" to "Tập cuối")
            add("正片" to "Bản chính")
            add("预告" to "Trailer")
            add("花絮" to "Hậu trường")
            add("番外" to "Ngoại truyện")
            add("超清" to "Full HD")
            add("蓝光" to "Blu-ray")
            add("高清" to "HD")
            add("全集" to "Trọn bộ")
            add("完结" to "Hoàn tất")
            add("更新至" to "Cập nhật")
            add("期" to "Kỳ")
            add("集" to "Tập")
        }
    }
}
