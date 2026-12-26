package com.quangln.tv.core.player

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Call
import okhttp3.Request
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * Resolves and decrypts Stripchat/DoppioCDN Mouflon (PSCH v1/v2) HLS playlists on the fly
 * so ExoPlayer plays the real live stream instead of the 12-second decoy `media.mp4` clip.
 */
object StripchatMouflonDecryptor {
    private const val REMOTE_KEYS_URL =
        "https://raw.githubusercontent.com/kesamom/stripchat_mouflon/main/stripchat_mouflon_keys.json"
    private const val REFRESH_COOLDOWN_MS = 10L * 60L * 1000L
    private const val MAX_REMEMBERED_JS_URLS = 3
    private const val DEFAULT_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private const val TAG_PSCH_PREFIX = "#EXT-X-MOUFLON:PSCH:"
    private const val TAG_FILE_PREFIX = "#EXT-X-MOUFLON:FILE:"
    private const val TAG_URI_PREFIX = "#EXT-X-MOUFLON:URI:"
    private const val DECOY_FILENAME = "media.mp4"

    private val PSCH_REGEX = Regex("""#EXT-X-MOUFLON:PSCH:(v1|v2):([^\s:]+)""", RegexOption.IGNORE_CASE)
    private val JSON_KV_REGEX = Regex(""""([^"]+)"\s*:\s*"([^"]+)"""")
    private val PART_URI_REGEX = Regex("""URI="([^"]+)"""")
    private val DOPPIO_INDEX_REGEX = Regex("""([0-9]+)\s*:\s*["']Doppio["']""")
    private val MAIN_JS_URL_REGEX = Regex("""["']((?:https?://[^"']+|//[^"']+|/[^"']*)main[^"']*\.js)["']""")

    private val keyMap: ConcurrentHashMap<String, String> = ConcurrentHashMap<String, String>().apply {
        put("Zokee2OhPh9kugh4", "Quean4cai9boJa5a")
        put("Zeechoej4aleeshi", "ubahjae7goPoodi6")
        put("Ook7quaiNgiyuhai", "EQueeGh2kaewa3ch")
        put("Fq6m2TO2ZeBkRPm9", "xb6di1NF9EFXHUwb")
        put("GrRncsoByZmsiT6L", "NigHYyOD9l4rvAEb")
        put("1Dzcc6OjP73LKbtI", "Y64UVwX5RrIWnOLp")
        put("N2oLovTIXb0o28Uj", "ABE7Sj8jh3oPM2ae")
        put("NTK9aqcLmNFMWrpQ", "tOcYOap4Ty1l9Jzb")
        put("7uUnbD0jMCB9GH32", "lzCQ6QBTnLpB0zMF")
        put("Ohi7eTRBpkAuML0l", "kExe29N2sLFrHGqu")
        put("OLzu7QlySkG2fVRn", "CsovScFH9VirSJ4Z")
    }

    private val sha256Cache = ConcurrentHashMap<String, ByteArray>()
    private val rememberedDoppioJsUrls = CopyOnWriteArrayList<String>()
    private val lastRemoteRefreshMs = AtomicLong(0L)
    private val lastJsRefreshMs = AtomicLong(0L)
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    data class MouflonScheme(val version: String, val pkey: String)

    sealed class TransformResult {
        data object Unchanged : TransformResult()
        data class Rewritten(val body: String) : TransformResult()
        data class KeyMissing(val pkey: String) : TransformResult()
    }

    fun rememberDoppioJsUrl(url: String) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) return
        if (rememberedDoppioJsUrls.contains(trimmed)) return
        rememberedDoppioJsUrls.add(0, trimmed)
        while (rememberedDoppioJsUrls.size > MAX_REMEMBERED_JS_URLS) {
            rememberedDoppioJsUrls.removeAt(rememberedDoppioJsUrls.lastIndex)
        }
    }

    internal fun extractKeyFromDoppioJs(jsBody: String, pkey: String): String? {
        if (jsBody.isBlank() || pkey.isBlank()) return null
        val escaped = Regex.escape(pkey)
        val doubleQuoted = Regex("\"$escaped:([^\"]+)\"").find(jsBody)?.groupValues?.getOrNull(1)
        if (!doubleQuoted.isNullOrBlank()) return doubleQuoted.trim()
        val singleQuoted = Regex("'$escaped:([^']+)'").find(jsBody)?.groupValues?.getOrNull(1)
        return singleQuoted?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun decodeToken(encodedB64: String, pdkey: String): String? {
        if (encodedB64.isBlank() || pdkey.isBlank()) return null
        val sanitized = encodedB64
            .filterNot { it.isWhitespace() }
            .replace('-', '+')
            .replace('_', '/')
            .trimEnd('=')
        if (sanitized.isEmpty()) return null
        val padLen = (4 - (sanitized.length % 4)) % 4
        val padded = if (padLen > 0) sanitized + "=".repeat(padLen) else sanitized
        val encrypted = runCatching { Base64.getDecoder().decode(padded) }.getOrNull() ?: return null
        if (encrypted.isEmpty()) return null

        val keyHash = sha256Cache.computeIfAbsent(pdkey) { k ->
            MessageDigest.getInstance("SHA-256").digest(k.toByteArray(Charsets.UTF_8))
        }
        val out = ByteArray(encrypted.size)
        for (i in encrypted.indices) {
            out[i] = (encrypted[i].toInt() xor keyHash[i % keyHash.size].toInt()).toByte()
        }
        val decoded = String(out, Charsets.UTF_8)
        if (decoded.isEmpty() || decoded.any { it.code < 0x20 }) return null
        return decoded
    }

    fun parseSchemes(m3u8: String): List<MouflonScheme> {
        if (!m3u8.contains(TAG_PSCH_PREFIX, ignoreCase = true)) return emptyList()
        val seen = LinkedHashSet<MouflonScheme>()
        for (m in PSCH_REGEX.findAll(m3u8)) {
            val ver = m.groupValues[1].lowercase(Locale.US)
            val pkey = m.groupValues[2].trim()
            if (pkey.isNotEmpty()) seen.add(MouflonScheme(ver, pkey))
        }
        return seen.toList()
    }

    fun parseSchemeFromUrl(url: String): MouflonScheme? {
        val query = runCatching { URI(url).rawQuery }.getOrNull().orEmpty()
        if (query.isBlank()) return null
        val params = parseQueryParams(query)
        val pkey = params["pkey"]?.trim().orEmpty()
        if (pkey.isEmpty()) return null
        val ver = params["psch"]?.trim()?.lowercase(Locale.US).orEmpty()
            .takeIf { it == "v1" || it == "v2" } ?: "v2"
        return MouflonScheme(ver, pkey)
    }

    fun isCandidateMouflonUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        if (lower.isEmpty()) return false
        val host = runCatching { URI(lower).host.orEmpty() }.getOrDefault("")
        if ("doppiocdn." in host) return true
        val query = runCatching { URI(lower).rawQuery.orEmpty() }.getOrDefault("")
        return "psch=" in query || "pkey=" in query
    }

    fun isDecoyOnlyPlaylist(m3u8: String): Boolean {
        if (!m3u8.contains("#EXTINF:", ignoreCase = true)) return false
        if (m3u8.contains("#EXT-X-STREAM-INF:", ignoreCase = true)) return false
        var segmentCount = 0
        var allDecoy = true
        for (rawLine in m3u8.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            segmentCount++
            val pathOnly = line.substringBefore('?').substringBefore('#').lowercase(Locale.US)
            if (!pathOnly.endsWith("/$DECOY_FILENAME") && pathOnly != DECOY_FILENAME) {
                allDecoy = false
                break
            }
        }
        return segmentCount > 0 && allDecoy
    }

    fun appendMouflonQuery(url: String, psch: String, pkey: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || pkey.isBlank()) return trimmed
        val lower = trimmed.lowercase(Locale.US)
        val hasPsch = lower.contains("?psch=") || lower.contains("&psch=")
        val hasPkey = lower.contains("?pkey=") || lower.contains("&pkey=")
        val toAdd = buildList {
            if (!hasPsch) add("psch=${URLEncoder.encode(psch, "UTF-8")}")
            if (!hasPkey) add("pkey=${URLEncoder.encode(pkey, "UTF-8")}")
        }
        if (toAdd.isEmpty()) return trimmed
        val sep = if ('?' in trimmed) "&" else "?"
        return "$trimmed$sep${toAdd.joinToString("&")}"
    }

    fun normalizeSniffedUrl(url: String): String {
        val trimmed = url.trim()
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed
        val host = uri.host?.lowercase(Locale.US).orEmpty()
        if ("doppiocdn." !in host) return trimmed
        val rawQuery = uri.rawQuery ?: return trimmed
        val kept = mutableListOf<String>()
        var changed = false
        for (part in rawQuery.split('&')) {
            if (part.isEmpty()) continue
            val key = part.substringBefore('=')
            val keyLower = key.lowercase(Locale.US)
            when {
                keyLower == "_hls_msn" || keyLower == "_hls_part" || keyLower == "_hls_skip" -> {
                    changed = true
                }
                keyLower == "playlisttype" && part.substringAfter('=', "").equals("lowLatency", ignoreCase = true) -> {
                    kept.add("$key=standard")
                    changed = true
                }
                else -> kept.add(part)
            }
        }
        if (!changed) return trimmed
        val base = trimmed.substringBefore('?')
        val frag = uri.rawFragment?.let { "#$it" }.orEmpty()
        return if (kept.isNotEmpty()) "$base?${kept.joinToString("&")}$frag" else "$base$frag"
    }

    fun resolveSchemeWithKey(
        schemes: List<MouflonScheme>,
        callFactory: Call.Factory?,
        origin: String? = null
    ): Pair<MouflonScheme, String>? {
        if (schemes.isEmpty()) return null
        for (scheme in schemes) {
            keyMap[scheme.pkey]?.let { return scheme to it }
        }
        for (scheme in schemes) {
            val resolved = resolveDecryptionKey(scheme.pkey, callFactory, origin)
            if (resolved != null) return scheme to resolved
        }
        return null
    }

    fun resolveDecryptionKey(
        pkey: String,
        callFactory: Call.Factory?,
        origin: String? = null
    ): String? {
        if (pkey.isBlank()) return null
        keyMap[pkey]?.let { return it }
        if (callFactory == null) return null

        val now = System.currentTimeMillis()
        // Tier B: community JSON key list (rate-limited once per 10 minutes)
        val prevRemote = lastRemoteRefreshMs.get()
        if (now - prevRemote >= REFRESH_COOLDOWN_MS && lastRemoteRefreshMs.compareAndSet(prevRemote, now)) {
            val jsonBody = fetchText(callFactory, REMOTE_KEYS_URL, referer = null)
            if (jsonBody.isNotBlank()) {
                absorbKeysFromJson(jsonBody)
            }
            keyMap[pkey]?.let { return it }
        }

        // Tier C: dynamic extraction from Doppio JS bundle (rate-limited once per 10 minutes)
        val prevJs = lastJsRefreshMs.get()
        if (now - prevJs >= REFRESH_COOLDOWN_MS && lastJsRefreshMs.compareAndSet(prevJs, now)) {
            val foundFromRemembered = searchRememberedDoppioBundles(callFactory, pkey, origin)
            if (foundFromRemembered != null) {
                keyMap[pkey] = foundFromRemembered
                return foundFromRemembered
            }
            val foundFromConfig = searchDoppioFromSiteConfig(callFactory, pkey, origin)
            if (foundFromConfig != null) {
                keyMap[pkey] = foundFromConfig
                return foundFromConfig
            }
        }
        return keyMap[pkey]
    }

    fun rewriteMasterPlaylist(
        masterBody: String,
        masterUrl: String,
        callFactory: Call.Factory?,
        origin: String? = null
    ): TransformResult {
        if (!masterBody.contains("#EXT-X-STREAM-INF:", ignoreCase = true)) {
            return TransformResult.Unchanged
        }
        val schemes = parseSchemes(masterBody)
        if (schemes.isEmpty()) return TransformResult.Unchanged
        val resolvedPair = resolveSchemeWithKey(schemes, callFactory, origin)
            ?: return TransformResult.KeyMissing(schemes.first().pkey)
        val activeScheme = resolvedPair.first

        val lines = masterBody.lineSequence().toList()
        val out = StringBuilder(masterBody.length + 256)
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                var j = i + 1
                while (j < lines.size && lines[j].trim().isEmpty()) j++
                if (j < lines.size && !lines[j].trim().startsWith("#")) {
                    val rawUri = lines[j].trim()
                    val isBlurred = trimmed.contains("blurred", ignoreCase = true) ||
                        rawUri.contains("blurred", ignoreCase = true)
                    if (!isBlurred) {
                        val updatedUri = appendMouflonQuery(rawUri, activeScheme.version, activeScheme.pkey)
                        out.append(line).append('\n')
                        out.append(updatedUri).append('\n')
                    }
                    i = j + 1
                    continue
                }
            }
            out.append(line).append('\n')
            i++
        }
        return TransformResult.Rewritten(out.toString())
    }

    fun decryptMediaPlaylist(
        mediaBody: String,
        requestUrl: String,
        callFactory: Call.Factory?,
        origin: String? = null
    ): TransformResult {
        val hasV2 = mediaBody.contains(TAG_URI_PREFIX, ignoreCase = true)
        val hasV1 = mediaBody.contains(TAG_FILE_PREFIX, ignoreCase = true)
        if (!hasV2 && !hasV1) {
            return if (isDecoyOnlyPlaylist(mediaBody) && isCandidateMouflonUrl(requestUrl)) {
                TransformResult.KeyMissing("")
            } else {
                TransformResult.Unchanged
            }
        }

        val expectedVersion = if (hasV2) "v2" else "v1"
        val playlistSchemes = parseSchemes(mediaBody)
        val prioritized = buildList {
            playlistSchemes.filter { it.version == expectedVersion }.forEach(::add)
            playlistSchemes.filter { it.version != expectedVersion }.forEach(::add)
            parseSchemeFromUrl(requestUrl)?.let { fromUrl ->
                if (fromUrl !in this) add(fromUrl)
            }
        }
        if (prioritized.isEmpty()) {
            return TransformResult.KeyMissing("")
        }
        val resolvedPair = resolveSchemeWithKey(prioritized, callFactory, origin)
            ?: return TransformResult.KeyMissing(prioritized.first().pkey)
        val pdkey = resolvedPair.second

        val out = StringBuilder(mediaBody.length + 128)
        var pendingDecoded: String? = null

        for (rawLine in mediaBody.lineSequence()) {
            val trimmed = rawLine.trim()
            when {
                trimmed.startsWith(TAG_FILE_PREFIX, ignoreCase = true) -> {
                    val encoded = trimmed.substring(TAG_FILE_PREFIX.length).trim()
                    val decoded = decodeToken(encoded, pdkey)
                    if (decoded != null) pendingDecoded = decoded
                }
                trimmed.startsWith(TAG_URI_PREFIX, ignoreCase = true) -> {
                    val uri = trimmed.substring(TAG_URI_PREFIX.length).trim()
                    val decoded = decodeV2MouflonUri(uri, pdkey)
                    if (decoded != null) pendingDecoded = decoded
                }
                trimmed.startsWith("#EXT-X-PART:", ignoreCase = true) &&
                    trimmed.contains(DECOY_FILENAME, ignoreCase = true) &&
                    pendingDecoded != null -> {
                    val replacement = pendingDecoded
                    val updated = PART_URI_REGEX.replace(rawLine) { m ->
                        val oldUri = m.groupValues[1]
                        if (oldUri.contains(DECOY_FILENAME, ignoreCase = true)) {
                            val newUri = if (replacement.startsWith("http://", true) ||
                                replacement.startsWith("https://", true)
                            ) {
                                replacement
                            } else {
                                oldUri.replace(DECOY_FILENAME, replacement)
                            }
                            """URI="$newUri""""
                        } else {
                            m.value
                        }
                    }
                    out.append(updated).append('\n')
                    pendingDecoded = null
                }
                !trimmed.startsWith("#") &&
                    trimmed.isNotEmpty() &&
                    trimmed.substringBefore('?').substringBefore('#').lowercase(Locale.US)
                        .endsWith(DECOY_FILENAME) &&
                    pendingDecoded != null -> {
                    val replacement = pendingDecoded
                    val newLine = if (replacement.startsWith("http://", true) ||
                        replacement.startsWith("https://", true)
                    ) {
                        replacement
                    } else {
                        trimmed.replace(DECOY_FILENAME, replacement)
                    }
                    out.append(newLine).append('\n')
                    pendingDecoded = null
                }
                else -> {
                    out.append(rawLine).append('\n')
                }
            }
        }

        val rewritten = out.toString()
        return if (isDecoyOnlyPlaylist(rewritten)) {
            TransformResult.KeyMissing(resolvedPair.first.pkey)
        } else {
            TransformResult.Rewritten(rewritten)
        }
    }

    fun transformPlaylistIfNeeded(
        body: String,
        requestUrl: String,
        callFactory: Call.Factory?,
        origin: String? = null
    ): TransformResult {
        if (!body.contains("#EXTM3U", ignoreCase = true)) return TransformResult.Unchanged
        return if (body.contains("#EXT-X-STREAM-INF:", ignoreCase = true)) {
            rewriteMasterPlaylist(body, requestUrl, callFactory, origin)
        } else {
            decryptMediaPlaylist(body, requestUrl, callFactory, origin)
        }
    }

    private fun decodeV2MouflonUri(uri: String, pdkey: String): String? {
        val parts = uri.split('_')
        if (parts.size < 2) return null
        val encodedPart = parts[parts.size - 2]
        if (encodedPart.isBlank()) return null
        val decodedPart = decodeToken(encodedPart.reversed(), pdkey) ?: return null
        val lastIdx = uri.lastIndexOf(encodedPart)
        if (lastIdx < 0) return null
        return uri.substring(0, lastIdx) + decodedPart + uri.substring(lastIdx + encodedPart.length)
    }

    private fun absorbKeysFromJson(jsonBody: String) {
        val obj = runCatching { jsonParser.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull()
        if (obj != null) {
            for ((k, v) in obj) {
                val valStr = (v as? JsonPrimitive)?.content?.trim().orEmpty()
                if (k.isNotBlank() && valStr.isNotEmpty()) {
                    keyMap[k.trim()] = valStr
                }
            }
            return
        }
        for (m in JSON_KV_REGEX.findAll(jsonBody)) {
            val k = m.groupValues[1].trim()
            val v = m.groupValues[2].trim()
            if (k.isNotEmpty() && v.isNotEmpty()) keyMap[k] = v
        }
    }

    private fun searchRememberedDoppioBundles(
        callFactory: Call.Factory,
        pkey: String,
        origin: String?
    ): String? {
        val referer = origin?.takeIf { it.isNotBlank() }?.let { if (it.endsWith("/")) it else "$it/" }
        for (jsUrl in rememberedDoppioJsUrls) {
            val jsBody = fetchText(callFactory, jsUrl, referer)
            val key = extractKeyFromDoppioJs(jsBody, pkey)
            if (key != null) return key
        }
        return null
    }

    private fun searchDoppioFromSiteConfig(
        callFactory: Call.Factory,
        pkey: String,
        origin: String?
    ): String? {
        val safeOrigin = origin?.trim()?.trimEnd('/')?.takeIf {
            it.startsWith("http://", true) || it.startsWith("https://", true)
        } ?: return null
        val cfgText = fetchText(callFactory, "$safeOrigin/api/front/v3/config/static", "$safeOrigin/")
        if (cfgText.isBlank()) return null
        val cfgObj = runCatching { jsonParser.parseToJsonElement(cfgText) as? JsonObject }.getOrNull()
            ?: return null
        val staticObj = cfgObj["static"] as? JsonObject ?: cfgObj
        val mmpOrigin = (staticObj["mmpExternalSourceOrigin"] as? JsonPrimitive)?.content
            ?.trim()?.trimEnd('/').orEmpty()
        val mmpBase = (staticObj["mmpBase"] as? JsonPrimitive)?.content?.trim()?.trimEnd('/')
            ?: mmpOrigin.takeIf { it.isNotEmpty() }?.let { "$it/v1" }
            ?: return null
        val mainJsUrl = MAIN_JS_URL_REGEX.find(cfgText)?.groupValues?.getOrNull(1)?.let { raw ->
            resolveAgainst(safeOrigin, raw)
        } ?: "$mmpBase/main.js"
        val mainJs = fetchText(callFactory, mainJsUrl, "$safeOrigin/")
        if (mainJs.isBlank()) return null
        val directHit = extractKeyFromDoppioJs(mainJs, pkey)
        if (directHit != null) return directHit
        val idx = DOPPIO_INDEX_REGEX.find(mainJs)?.groupValues?.getOrNull(1) ?: return null
        val hashRegex = Regex("""$idx\s*:\s*["']([a-zA-Z0-9]{16,32})["']""")
        val hash = hashRegex.find(mainJs)?.groupValues?.getOrNull(1) ?: return null
        val doppioUrl = "${mainJsUrl.substringBeforeLast('/')}/chunk-Doppio-$hash.js"
        rememberDoppioJsUrl(doppioUrl)
        val doppioJs = fetchText(callFactory, doppioUrl, "$safeOrigin/")
        return extractKeyFromDoppioJs(doppioJs, pkey)
    }

    private fun resolveAgainst(origin: String, raw: String): String = when {
        raw.startsWith("http://", true) || raw.startsWith("https://", true) -> raw
        raw.startsWith("//") -> "https:$raw"
        raw.startsWith("/") -> "$origin$raw"
        else -> "$origin/$raw"
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val k = if (eq >= 0) pair.substring(0, eq) else pair
            val v = if (eq >= 0) pair.substring(eq + 1) else ""
            val dk = runCatching { URLDecoder.decode(k, "UTF-8") }.getOrDefault(k).lowercase(Locale.US)
            val dv = runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault(v)
            if (dk.isNotEmpty()) out[dk] = dv
        }
        return out
    }

    private fun fetchText(callFactory: Call.Factory, url: String, referer: String?): String = runCatching {
        val rb = Request.Builder()
            .url(url)
            .header("User-Agent", DEFAULT_UA)
            .header("Accept", "*/*")
        if (!referer.isNullOrBlank()) rb.header("Referer", referer)
        callFactory.newCall(rb.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use ""
            resp.body?.string().orEmpty()
        }
    }.getOrDefault("")
}
