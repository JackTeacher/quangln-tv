package com.quangln.tv.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class SecureDnsMode(
    val id: String,
    val label: String,
    val description: String
) {
    OFF("off", "Hệ thống", "Dùng DNS mặc định của nhà mạng / Wi-Fi"),
    AUTO("auto", "Tự động", "Ưu tiên Cloudflare 1.1.1.1, dự phòng Google 8.8.8.8"),
    CLOUDFLARE("cloudflare", "Cloudflare", "DNS bảo mật 1.1.1.1 (nhanh & riêng tư)"),
    GOOGLE("google", "Google", "DNS bảo mật 8.8.8.8 (ổn định toàn cầu)");

    companion object {
        fun fromId(id: String): SecureDnsMode =
            entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) } ?: OFF
    }
}

/**
 * Lightweight, 100%-free DNS-over-HTTPS resolver backed by Cloudflare 1.1.1.1 and Google 8.8.8.8
 * JSON DNS APIs (RFC 8427). Queries use IP literals + `Dns.SYSTEM` bootstrap client to avoid
 * recursive DNS lookups and bypass ISP hostname blocking without a device-wide VPN.
 */
object AppSecureDns : Dns {
    private const val MAX_CACHE_ENTRIES = 256
    private const val MIN_TTL_SEC = 30
    private const val MAX_TTL_SEC = 600
    private const val DEFAULT_TTL_SEC = 120
    private const val CLOUDFLARE_DOH_IP_URL = "https://1.1.1.1/dns-query"
    private const val GOOGLE_DOH_IP_URL = "https://8.8.8.8/resolve"

    private val IPV4_REGEX = Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""")
    private val BYPASS_HOSTS = setOf(
        "localhost",
        "cloudflare-dns.com",
        "dns.google",
        "1.1.1.1",
        "1.0.0.1",
        "8.8.8.8",
        "8.8.4.4"
    )
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    @Volatile
    var mode: SecureDnsMode = SecureDnsMode.OFF
        set(value) {
            if (field != value) {
                field = value
                cache.clear()
            }
        }

    private val bootstrapClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(Dns.SYSTEM)
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }

    internal fun shouldBypassDoh(hostname: String): Boolean {
        val h = hostname.trim().lowercase(Locale.US).trimEnd('.')
        if (h.isEmpty()) return true
        if (h in BYPASS_HOSTS) return true
        if ('.' !in h) return true
        if (h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".home.arpa")) return true
        if (IPV4_REGEX.matches(h) || ':' in h) return true
        return false
    }

    internal fun parseDnsJsonAddresses(jsonBody: String): Pair<List<String>, Int> {
        if (jsonBody.isBlank()) return emptyList<String>() to DEFAULT_TTL_SEC
        val root = runCatching { jsonParser.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull()
            ?: return emptyList<String>() to DEFAULT_TTL_SEC
        val answers = root["Answer"] as? JsonArray ?: return emptyList<String>() to DEFAULT_TTL_SEC
        val ips = LinkedHashSet<String>()
        var minTtl = Int.MAX_VALUE
        for (el in answers) {
            val obj = el as? JsonObject ?: continue
            val type = (obj["type"] as? JsonPrimitive)?.content?.toIntOrNull() ?: continue
            if (type != 1 && type != 28) continue
            val data = (obj["data"] as? JsonPrimitive)?.content?.trim().orEmpty()
            if (data.isNotEmpty() && (IPV4_REGEX.matches(data) || ':' in data)) {
                ips.add(data)
                val ttl = (obj["TTL"] as? JsonPrimitive)?.content?.toIntOrNull() ?: DEFAULT_TTL_SEC
                if (ttl in 1 until minTtl) minTtl = ttl
            }
        }
        val clampedTtl = (if (minTtl == Int.MAX_VALUE) DEFAULT_TTL_SEC else minTtl)
            .coerceIn(MIN_TTL_SEC, MAX_TTL_SEC)
        return ips.toList() to clampedTtl
    }

    fun clearCache() {
        cache.clear()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val currentMode = mode
        if (currentMode == SecureDnsMode.OFF || shouldBypassDoh(hostname)) {
            return Dns.SYSTEM.lookup(hostname)
        }
        val key = hostname.trim().lowercase(Locale.US).trimEnd('.')
        val now = System.currentTimeMillis()
        cache[key]?.let { entry ->
            if (entry.expiresAtMs > now && entry.addresses.isNotEmpty()) {
                return entry.addresses
            }
            cache.remove(key)
        }

        val endpoints = when (currentMode) {
            SecureDnsMode.AUTO -> listOf(CLOUDFLARE_DOH_IP_URL, GOOGLE_DOH_IP_URL)
            SecureDnsMode.CLOUDFLARE -> listOf(CLOUDFLARE_DOH_IP_URL)
            SecureDnsMode.GOOGLE -> listOf(GOOGLE_DOH_IP_URL)
            SecureDnsMode.OFF -> emptyList()
        }

        for (endpoint in endpoints) {
            val resolved = queryDohJson(endpoint, key)
            if (resolved != null && resolved.first.isNotEmpty()) {
                val (addrs, ttlSec) = resolved
                if (cache.size >= MAX_CACHE_ENTRIES) {
                    val expiredKeys = cache.entries.filter { it.value.expiresAtMs <= now }.map { it.key }
                    expiredKeys.forEach { cache.remove(it) }
                    if (cache.size >= MAX_CACHE_ENTRIES) {
                        cache.keys().asSequence().take(64).forEach { cache.remove(it) }
                    }
                }
                cache[key] = CacheEntry(addrs, now + ttlSec * 1_000L)
                return addrs
            }
        }

        return runCatching { Dns.SYSTEM.lookup(hostname) }
            .getOrElse { err ->
                throw (err as? UnknownHostException) ?: UnknownHostException("Unable to resolve host $hostname")
            }
    }

    private fun queryDohJson(baseUrl: String, hostname: String): Pair<List<InetAddress>, Int>? = runCatching {
        val encoded = URLEncoder.encode(hostname, "UTF-8")
        val req = Request.Builder()
            .url("$baseUrl?name=$encoded&type=A")
            .header("Accept", "application/dns-json")
            .build()
        bootstrapClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            val (ipStrings, ttlSec) = parseDnsJsonAddresses(body)
            if (ipStrings.isEmpty()) return@use null
            val addrs = ipStrings.mapNotNull { ip ->
                runCatching { InetAddress.getByName(ip) }.getOrNull()
            }
            if (addrs.isEmpty()) null else addrs to ttlSec
        }
    }.getOrNull()
}
