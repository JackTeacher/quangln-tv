package com.quangln.tv.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import com.quangln.tv.core.data.StreamSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class IspProvider(val id: String, val label: String) {
    VNPT("vnpt", "VNPT"),
    FPT("fpt", "FPT"),
    VIETTEL("viettel", "Viettel"),
    MOBIFONE("mobifone", "MobiFone"),
    OTHER("other", "Mạng khác");

    companion object {
        fun fromKeyword(raw: String): IspProvider {
            val s = raw.lowercase(Locale.ROOT)
            return when {
                "as45899" in s || "vnpt" in s || "vinaphone" in s -> VNPT
                "as18403" in s || "fpt" in s -> FPT
                "as7552" in s || "viettel" in s -> VIETTEL
                "mobifone" in s || "vms" in s -> MOBIFONE
                else -> OTHER
            }
        }
    }
}

enum class NetworkTransport(val label: String) {
    WIFI("Wi-Fi"),
    ETHERNET("LAN"),
    CELLULAR("4G/5G"),
    OFFLINE("Ngoại tuyến")
}

data class NetworkProfile(
    val transport: NetworkTransport = NetworkTransport.WIFI,
    val isp: IspProvider = IspProvider.OTHER,
    val hasVpn: Boolean = false,
    val isConnected: Boolean = true
) {
    val summaryLabel: String
        get() {
            if (!isConnected || transport == NetworkTransport.OFFLINE) return "Ngoại tuyến"
            val base = if (isp == IspProvider.OTHER) transport.label else "${transport.label} • ${isp.label}"
            return if (hasVpn) "$base + VPN" else base
        }
}

/**
 * Monitors Wi-Fi / LAN / 4G-5G / VPN transitions in real time and detects the active ISP
 * via TelephonyManager (for cellular, zero network overhead) or ASN lookup (for Wi-Fi/LAN).
 */
class NetworkContextDetector(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()

    private val _profile = MutableStateFlow(readSnapshotWithoutNetwork())
    val profile: StateFlow<NetworkProfile> = _profile.asStateFlow()

    private val _networkChangeVersion = MutableStateFlow(0L)
    val networkChangeVersion: StateFlow<Long> = _networkChangeVersion.asStateFlow()

    private var lastSignature: String = ""
    private var callbackRegistered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshInternal(bumpVersion = true)
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            refreshInternal(bumpVersion = true)
        }

        override fun onLost(network: Network) {
            refreshInternal(bumpVersion = true)
        }
    }

    init {
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(callback)
            callbackRegistered = true
        }
        refreshInternal(bumpVersion = false)
    }

    fun refreshNow() {
        lastSignature = ""
        refreshInternal(bumpVersion = true)
    }

    private fun readSnapshotWithoutNetwork(): NetworkProfile {
        val cm = connectivityManager ?: return NetworkProfile()
        val active = cm.activeNetwork ?: return NetworkProfile(
            transport = NetworkTransport.OFFLINE,
            isp = IspProvider.OTHER,
            isConnected = false
        )
        val caps = cm.getNetworkCapabilities(active) ?: return NetworkProfile(
            transport = NetworkTransport.OFFLINE,
            isp = IspProvider.OTHER,
            isConnected = false
        )
        val hasVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransport.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransport.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransport.CELLULAR
            else -> NetworkTransport.WIFI
        }
        val cellularIsp = if (transport == NetworkTransport.CELLULAR) detectCellularIsp() else IspProvider.OTHER
        return NetworkProfile(
            transport = transport,
            isp = cellularIsp,
            hasVpn = hasVpn,
            isConnected = true
        )
    }

    private fun refreshInternal(bumpVersion: Boolean) {
        val snap = readSnapshotWithoutNetwork()
        val sig = "${snap.transport.name}:${snap.hasVpn}:${snap.isConnected}:${snap.isp.id}"
        val changed = sig != lastSignature
        lastSignature = sig

        _profile.value = snap
        if (bumpVersion && changed) {
            _networkChangeVersion.value = _networkChangeVersion.value + 1L
        }

        if (snap.isConnected && snap.isp == IspProvider.OTHER) {
            scope.launch {
                val resolvedIsp = detectIspViaAsn()
                if (resolvedIsp != IspProvider.OTHER && resolvedIsp != _profile.value.isp) {
                    _profile.value = _profile.value.copy(isp = resolvedIsp)
                    if (bumpVersion) {
                        _networkChangeVersion.value = _networkChangeVersion.value + 1L
                    }
                }
            }
        }
    }

    private fun detectCellularIsp(): IspProvider {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return IspProvider.OTHER
        val op = runCatching { tm.networkOperatorName.orEmpty() }.getOrDefault("")
            .ifBlank { runCatching { tm.simOperatorName.orEmpty() }.getOrDefault("") }
        return IspProvider.fromKeyword(op)
    }

    private fun detectIspViaAsn(): IspProvider {
        val ipWho = runCatching {
            httpClient.newCall(Request.Builder().url("https://ipwho.is/").build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use IspProvider.OTHER
                val json = JSONObject(resp.body?.string() ?: return@use IspProvider.OTHER)
                val conn = json.optJSONObject("connection")
                val ispStr = listOf(
                    conn?.optString("isp").orEmpty(),
                    conn?.optString("org").orEmpty(),
                    conn?.optString("asn").orEmpty()
                ).joinToString(" ")
                IspProvider.fromKeyword(ispStr)
            }
        }.getOrDefault(IspProvider.OTHER)
        if (ipWho != IspProvider.OTHER) return ipWho

        return runCatching {
            httpClient.newCall(Request.Builder().url("https://ipinfo.io/json").build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use IspProvider.OTHER
                val json = JSONObject(resp.body?.string() ?: return@use IspProvider.OTHER)
                IspProvider.fromKeyword(json.optString("org"))
            }
        }.getOrDefault(IspProvider.OTHER)
    }

    fun release() {
        if (callbackRegistered) {
            runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
            callbackRegistered = false
        }
        scope.cancel()
    }
}

/**
 * Context-aware multi-ISP & 50fps stream scorer with EWMA health learning,
 * 5-minute circuit breaker, and Happy Eyeballs top-2 racing.
 */
class SmartStreamRouter {

    private data class HealthRecord(
        val ewmaScore: Double = 0.75,
        val consecutiveFailures: Int = 0,
        val cooldownUntilMs: Long = 0L
    )

    private data class HostHealthRecord(
        val ewmaScore: Double = 0.75,
        val consecutiveFailures: Int = 0,
        val cooldownUntilMs: Long = 0L,
        val lastUpdatedMs: Long = 0L
    )

    private val healthByKey = ConcurrentHashMap<String, HealthRecord>()
    private val hostHealthByKey = ConcurrentHashMap<String, HostHealthRecord>()

    private fun keyOf(isp: IspProvider, url: String): String = "${isp.id}|$url"

    private fun hostKeyOf(isp: IspProvider, host: String): String = "${isp.id}|$host"

    internal fun extractHost(url: String): String =
        runCatching { URI(url.trim()).host.orEmpty().lowercase(Locale.ROOT).removePrefix("www.") }
            .getOrDefault("")

    fun recordSuccess(
        isp: IspProvider,
        url: String,
        latencyMs: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val k = keyOf(isp, url)
        val cur = healthByKey[k] ?: HealthRecord()
        val latencyBonus = if (latencyMs in 1..600) 1.0 else if (latencyMs in 601..1500) 0.88 else 0.80
        val nextEwma = (cur.ewmaScore * 0.65) + (latencyBonus * 0.35)
        healthByKey[k] = HealthRecord(
            ewmaScore = nextEwma.coerceIn(0.0, 1.0),
            consecutiveFailures = 0,
            cooldownUntilMs = 0L
        )
        val host = extractHost(url)
        if (host.isNotEmpty()) {
            val hk = hostKeyOf(isp, host)
            val hCur = hostHealthByKey[hk] ?: HostHealthRecord(lastUpdatedMs = nowMs)
            val hNext = (hCur.ewmaScore * 0.70) + (latencyBonus * 0.30)
            hostHealthByKey[hk] = HostHealthRecord(
                ewmaScore = hNext.coerceIn(0.0, 1.0),
                consecutiveFailures = 0,
                cooldownUntilMs = 0L,
                lastUpdatedMs = nowMs
            )
        }
    }

    fun recordFailure(
        isp: IspProvider,
        url: String,
        httpCode: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val isHardHttpError = httpCode in HARD_HTTP_ERROR_CODES
        val k = keyOf(isp, url)
        val cur = healthByKey[k] ?: HealthRecord()
        val nextFail = cur.consecutiveFailures + 1
        val cooldown = if (nextFail >= 2) nowMs + 300_000L else cur.cooldownUntilMs
        val streamDecay = if (isHardHttpError) 0.55 else 0.65
        healthByKey[k] = HealthRecord(
            ewmaScore = (cur.ewmaScore * streamDecay).coerceIn(0.0, 1.0),
            consecutiveFailures = nextFail,
            cooldownUntilMs = cooldown
        )
        val host = extractHost(url)
        if (host.isNotEmpty()) {
            val hk = hostKeyOf(isp, host)
            val hCur = hostHealthByKey[hk] ?: HostHealthRecord(lastUpdatedMs = nowMs)
            val hNextFail = hCur.consecutiveFailures + 1
            val hDecay = if (isHardHttpError) 0.55 else 0.75
            val hCooldown = when {
                isHardHttpError && hNextFail >= 3 -> nowMs + 180_000L
                !isHardHttpError && hNextFail >= 4 -> nowMs + 120_000L
                else -> hCur.cooldownUntilMs
            }
            hostHealthByKey[hk] = HostHealthRecord(
                ewmaScore = (hCur.ewmaScore * hDecay).coerceIn(0.0, 1.0),
                consecutiveFailures = hNextFail,
                cooldownUntilMs = hCooldown,
                lastUpdatedMs = nowMs
            )
        }
    }

    fun hostReliabilityScore(
        isp: IspProvider,
        url: String,
        nowMs: Long = System.currentTimeMillis()
    ): Double {
        val host = extractHost(url)
        if (host.isEmpty()) return NEUTRAL_SCORE
        val rec = hostHealthByKey[hostKeyOf(isp, host)] ?: return NEUTRAL_SCORE
        val elapsedMs = (nowMs - rec.lastUpdatedMs).coerceAtLeast(0L)
        if (elapsedMs == 0L) return rec.ewmaScore
        // Exponential recovery toward neutral baseline (10-minute half-life scale).
        val decayWeight = kotlin.math.exp(-elapsedMs.toDouble() / HOST_RECOVERY_TAU_MS)
        return (NEUTRAL_SCORE + (rec.ewmaScore - NEUTRAL_SCORE) * decayWeight).coerceIn(0.0, 1.0)
    }

    fun isStreamHealthOk(isp: IspProvider, url: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val rec = healthByKey[keyOf(isp, url)] ?: return true
        return nowMs >= rec.cooldownUntilMs
    }

    fun rankMirrorUrls(
        urls: List<String>,
        isp: IspProvider = IspProvider.OTHER,
        nowMs: Long = System.currentTimeMillis()
    ): List<String> {
        if (urls.size <= 1) return urls
        return urls.sortedByDescending { url ->
            val streamRec = healthByKey[keyOf(isp, url)]
            val streamScore = streamRec?.ewmaScore ?: NEUTRAL_SCORE
            val streamPenalty = if (streamRec != null && nowMs < streamRec.cooldownUntilMs) -1.0 else 0.0
            val host = extractHost(url)
            val hostRec = if (host.isNotEmpty()) hostHealthByKey[hostKeyOf(isp, host)] else null
            val hostPenalty = if (hostRec != null && nowMs < hostRec.cooldownUntilMs) -0.8 else 0.0
            val hostScore = hostReliabilityScore(isp, url, nowMs)
            (streamScore * 0.55) + (hostScore * 0.45) + streamPenalty + hostPenalty
        }
    }

    fun isLanAddress(url: String): Boolean {
        val host = runCatching { URI(url).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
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

    fun isStreamCompatible(stream: StreamSource, net: NetworkProfile): Boolean {
        if (stream.type.equals("youtube", ignoreCase = true)) return true
        val lan = stream.lanOnly || isLanAddress(stream.url)
        if (lan && net.transport == NetworkTransport.CELLULAR && !net.hasVpn) return false
        if (stream.ispTags.isNotEmpty()) {
            val tags = stream.ispTags.map { it.lowercase(Locale.ROOT) }
            val hasPublic = "public" in tags || "any" in tags
            val hasLan = "home_lan" in tags && (net.transport != NetworkTransport.CELLULAR || net.hasVpn)
            val hasCurrentIsp = net.isp != IspProvider.OTHER && net.isp.id in tags
            if (!hasPublic && !hasLan && !hasCurrentIsp && net.isp != IspProvider.OTHER) {
                return false
            }
        }
        return true
    }

    fun scoreStream(
        stream: StreamSource,
        net: NetworkProfile,
        dataSaver5g: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Double {
        if (stream.type.equals("youtube", ignoreCase = true)) return -500.0

        val lan = stream.lanOnly || isLanAddress(stream.url)
        if (lan && net.transport == NetworkTransport.CELLULAR && !net.hasVpn) {
            return -2500.0
        }

        val rec = healthByKey[keyOf(net.isp, stream.url)] ?: HealthRecord()
        val host = extractHost(stream.url)
        val hostRec = if (host.isNotEmpty()) hostHealthByKey[hostKeyOf(net.isp, host)] else null
        val hostScore = hostReliabilityScore(net.isp, stream.url, nowMs)
        var score = 0.0

        // W_isp
        val tags = stream.ispTags.map { it.lowercase(Locale.ROOT) }
        score += when {
            net.isp != IspProvider.OTHER && net.isp.id in tags -> 2000.0
            ("home_lan" in tags || lan) && (net.transport != NetworkTransport.CELLULAR || net.hasVpn) -> 1800.0
            tags.isEmpty() || "public" in tags || "any" in tags -> 100.0
            else -> -1500.0
        }

        // Circuit breaker penalty (stream + host)
        if (nowMs < rec.cooldownUntilMs) {
            score -= 1400.0
        }
        if (hostRec != null && nowMs < hostRec.cooldownUntilMs) {
            score -= 600.0
        }

        // W_fps: strongly prioritize 50fps streams
        score += when {
            stream.fps >= 48f -> 1000.0
            stream.fps >= 24f -> 200.0
            else -> 0.0
        }

        // W_res + bitrate adaptive for Wi-Fi vs 5G Data Saver
        if (dataSaver5g && net.transport == NetworkTransport.CELLULAR) {
            score += when {
                stream.height in 480..720 -> 450.0
                stream.height > 720 -> 240.0
                else -> 120.0
            }
            if (stream.bitrateKbps > 7500) score -= 250.0
        } else {
            score += when {
                stream.height >= 1000 -> 500.0
                stream.height >= 700 -> 260.0
                stream.height > 0 -> 100.0
                else -> 50.0
            }
            score += (stream.bitrateKbps.coerceIn(0, 10_000) / 25.0)
        }

        // W_health (stream EWMA + host-level reliability with decay)
        score += (rec.ewmaScore - 0.5) * 600.0
        score += (hostScore - 0.5) * 400.0

        // W_latency
        score -= (stream.latencyMs.coerceIn(0, 2000) / 5.0)

        return score
    }

    fun rankStreams(streams: List<StreamSource>, net: NetworkProfile, dataSaver5g: Boolean): List<Int> {
        if (streams.isEmpty()) return emptyList()
        return streams.indices.sortedByDescending { idx ->
            scoreStream(streams[idx], net, dataSaver5g)
        }
    }

    /**
     * Happy Eyeballs Top-2 Race: probes the best two compatible non-YouTube candidates
     * in parallel and selects the fastest live winner (preserving #1 when both are healthy
     * and latency delta is <= 400ms).
     */
    suspend fun raceTopCandidates(
        streams: List<StreamSource>,
        rankedIndices: List<Int>,
        net: NetworkProfile,
        baseClient: OkHttpClient
    ): Int {
        val candidates = rankedIndices
            .filter { idx -> !streams[idx].type.equals("youtube", ignoreCase = true) }
            .filter { idx -> isStreamCompatible(streams[idx], net) }
            .take(2)

        if (candidates.size < 2) {
            return candidates.firstOrNull() ?: rankedIndices.firstOrNull() ?: 0
        }

        val raceClient = baseClient.newBuilder()
            .connectTimeout(1500, TimeUnit.MILLISECONDS)
            .readTimeout(1500, TimeUnit.MILLISECONDS)
            .build()

        val probeResults = coroutineScope {
            candidates.map { idx ->
                async(Dispatchers.IO) {
                    val st = streams[idx]
                    val startNs = System.nanoTime()
                    val ok = runCatching {
                        val req = Request.Builder().url(st.url).apply {
                            st.headers.forEach { (k, v) ->
                                if (k.isNotBlank() && v.isNotBlank()) header(k, v)
                            }
                            if ("User-Agent" !in st.headers) {
                                header(
                                    "User-Agent",
                                    "Mozilla/5.0 (Linux; Android 14; Android TV) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36"
                                )
                            }
                        }.build()
                        raceClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use false
                            val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                            if ("mp2t" in ct || "octet-stream" in ct || st.type.equals("mpegts", true)) {
                                val bytes = resp.body?.source()?.peek()?.let { src ->
                                    val arr = ByteArray(1)
                                    val n = src.read(arr, 0, 1)
                                    n > 0 && arr[0] == 0x47.toByte()
                                } ?: true
                                bytes
                            } else {
                                val text = resp.body?.source()?.peek()?.readUtf8(512).orEmpty()
                                "#EXTM3U" in text || text.isNotBlank()
                            }
                        }
                    }.getOrDefault(false)
                    val ms = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                    if (ok) {
                        recordSuccess(net.isp, st.url, ms)
                    } else {
                        recordFailure(net.isp, st.url)
                    }
                    Triple(idx, ok, ms)
                }
            }.awaitAll()
        }

        val first = probeResults[0]
        val second = probeResults[1]
        return when {
            first.second && second.second -> {
                val firstSt = streams[first.first]
                val secondSt = streams[second.first]
                val firstHigherQuality = firstSt.fps > secondSt.fps || firstSt.height > secondSt.height
                if (first.third <= second.third + 400 || firstHigherQuality) first.first else second.first
            }
            first.second -> first.first
            second.second -> second.first
            else -> rankedIndices.firstOrNull() ?: 0
        }
    }

    companion object {
        private const val NEUTRAL_SCORE = 0.75
        private const val HOST_RECOVERY_TAU_MS = 600_000.0
        private val HARD_HTTP_ERROR_CODES = setOf(403, 429, 503)
    }
}
