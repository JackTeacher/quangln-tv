package com.quangln.tv.core.network

import android.os.Build
import com.quangln.tv.core.data.CastChannelPayload
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.CompanionSyncPayload
import com.quangln.tv.core.data.M3uParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DiscoveredTv(
    val name: String,
    val ip: String,
    val port: Int,
    val baseUrl: String,
    val pairingPin: String = ""
)

/**
 * Lightweight local Wi-Fi server run on Android TV so users can scan a QR code or use their Mobile
 * QUANGLN TV app to push Favorites / PIN / M3U links and control the TV as a Companion Remote.
 */
class TvCompanionServer(
    private val port: Int = DEFAULT_HTTP_PORT,
    private val discoveryPort: Int = DEFAULT_UDP_PORT,
    private val requirePin: Boolean = true,
    val pairingPin: String = generatePairingPin(),
    private val getStatusText: () -> String,
    private val onRemoteCommand: (action: String, value: String) -> String,
    private val onSyncPayload: (CompanionSyncPayload) -> String,
    private val onM3uImport: (rawOrUrl: String, ispTag: String) -> String,
    private val onCastChannel: (channel: Channel, streamIndex: Int) -> String = { ch, _ -> "Đã phát ${ch.name} lên TV" },
    private val onVodSourcePush: (name: String, url: String) -> String = { _, _ -> "Đã nhận nguồn API phim" }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var httpJob: Job? = null
    private var udpJob: Job? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start(): String {
        if (!isRunning) {
            isRunning = true
            startHttpLoop()
            startUdpDiscoveryLoop()
        }
        return getCompanionBaseUrl()
    }

    fun stop() {
        isRunning = false
        runCatching { serverSocket?.close() }
        runCatching { udpSocket?.close() }
        httpJob?.cancel()
        udpJob?.cancel()
        scope.cancel()
    }

    fun getCompanionBaseUrl(): String {
        val ip = findLocalIpv4Address() ?: "127.0.0.1"
        return "http://$ip:$port"
    }

    fun getQrCompanionUrl(): String {
        val base = getCompanionBaseUrl()
        return if (requirePin && pairingPin.isNotBlank()) "$base/?pin=$pairingPin" else base
    }

    private fun startHttpLoop() {
        httpJob = scope.launch {
            val ss = runCatching { ServerSocket(port) }.getOrNull() ?: return@launch
            serverSocket = ss
            while (isActive && isRunning) {
                val client = runCatching { ss.accept() }.getOrNull() ?: break
                launch { handleHttpClient(client) }
            }
        }
    }

    private fun startUdpDiscoveryLoop() {
        udpJob = scope.launch {
            val sock = runCatching {
                DatagramSocket(discoveryPort).apply { broadcast = true }
            }.getOrNull() ?: return@launch
            udpSocket = sock
            val buf = ByteArray(256)
            while (isActive && isRunning) {
                val packet = DatagramPacket(buf, buf.size)
                if (runCatching { sock.receive(packet) }.isFailure) break
                val msg = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                if (msg == DISCOVERY_PROBE) {
                    val replyText = "$DISCOVERY_REPLY|${Build.MODEL}|$port|$pairingPin"
                    val replyBytes = replyText.toByteArray(Charsets.UTF_8)
                    val resp = DatagramPacket(replyBytes, replyBytes.size, packet.address, packet.port)
                    runCatching { sock.send(resp) }
                }
            }
        }
    }

    private fun handleHttpClient(socket: Socket) {
        socket.use { s ->
            s.soTimeout = 5000
            val input = BufferedInputStream(s.getInputStream())
            val req = readHttpRequest(input) ?: return
            val (status, contentType, body) = routeRequest(req)
            val bodyBytes = body.toByteArray(Charsets.UTF_8)
            val header = buildString {
                append("HTTP/1.1 $status\r\n")
                append("Content-Type: $contentType; charset=utf-8\r\n")
                append("Access-Control-Allow-Origin: *\r\n")
                append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
                append("Access-Control-Allow-Headers: Content-Type, Authorization, X-Quangln-Pin\r\n")
                append("Content-Length: ${bodyBytes.size}\r\n")
                append("Connection: close\r\n\r\n")
            }
            val out = s.getOutputStream()
            out.write(header.toByteArray(Charsets.UTF_8))
            out.write(bodyBytes)
            out.flush()
        }
    }

    private fun routeRequest(req: ParsedHttpRequest): Triple<String, String, String> {
        if (req.method == "OPTIONS") return Triple("204 No Content", "text/plain", "")
        if (req.method == "POST" && req.path.startsWith("/api/")) {
            if (requirePin && !isAuthorizedPin(req.headers, req.queryPin, pairingPin)) {
                return Triple(
                    "401 Unauthorized",
                    "application/json",
                    """{"ok":false,"message":"Sai hoặc thiếu mã PIN ghép nối TV (6 số)"}"""
                )
            }
        }
        return when {
            req.method == "GET" && req.path == "/" ->
                Triple("200 OK", "text/html", WEB_REMOTE_HTML)
            req.method == "GET" && req.path == "/api/info" ->
                Triple("200 OK", "application/json", """{"device":"${Build.MODEL}","pinRequired":$requirePin,"status":"${getStatusText().replace("\"", "'")}"}""")
            req.method == "POST" && req.path == "/api/remote" -> {
                val parsed = runCatching { json.parseToJsonElement(req.body).jsonObject }.getOrNull()
                val action = parsed?.get("action")?.jsonPrimitive?.content.orEmpty()
                val value = parsed?.get("value")?.jsonPrimitive?.content.orEmpty()
                val msg = onRemoteCommand(action, value)
                Triple("200 OK", "application/json", """{"ok":true,"message":"${msg.replace("\"", "'")}"}""")
            }
            req.method == "POST" && req.path == "/api/cast" -> {
                val payload = runCatching { json.decodeFromString<CastChannelPayload>(req.body) }.getOrNull()
                val msg = if (payload != null) {
                    onCastChannel(payload.channel, payload.streamIndex)
                } else {
                    "Dữ liệu kênh phát lên TV không hợp lệ"
                }
                Triple("200 OK", "application/json", """{"ok":${payload != null},"message":"${msg.replace("\"", "'")}"}""")
            }
            req.method == "POST" && req.path == "/api/sync" -> {
                val payload = runCatching { json.decodeFromString<CompanionSyncPayload>(req.body) }.getOrNull()
                val msg = if (payload != null) onSyncPayload(payload) else "Dữ liệu đồng bộ không hợp lệ"
                Triple("200 OK", "application/json", """{"ok":${payload != null},"message":"${msg.replace("\"", "'")}"}""")
            }
            req.method == "POST" && req.path == "/api/m3u" -> {
                val parsed = runCatching { json.parseToJsonElement(req.body).jsonObject }.getOrNull()
                val raw = parsed?.get("m3u")?.jsonPrimitive?.content.orEmpty()
                val isp = parsed?.get("isp")?.jsonPrimitive?.content.orEmpty()
                val msg = if (raw.isNotBlank()) onM3uImport(raw, isp) else "Chưa nhập link hoặc nội dung M3U"
                Triple("200 OK", "application/json", """{"ok":true,"message":"${msg.replace("\"", "'")}"}""")
            }
            req.method == "POST" && req.path == "/api/vod-source" -> {
                val parsed = runCatching { json.parseToJsonElement(req.body).jsonObject }.getOrNull()
                val name = parsed?.get("name")?.jsonPrimitive?.content.orEmpty()
                val url = parsed?.get("url")?.jsonPrimitive?.content.orEmpty()
                val ok = url.startsWith("http://") || url.startsWith("https://")
                val msg = if (ok) onVodSourcePush(name, url) else "URL API phim phải bắt đầu bằng http:// hoặc https://"
                Triple("200 OK", "application/json", """{"ok":$ok,"message":"${msg.replace("\"", "'")}"}""")
            }
            else -> Triple("404 Not Found", "text/plain", "Not Found")
        }
    }

    private data class ParsedHttpRequest(
        val method: String,
        val path: String,
        val queryPin: String,
        val headers: Map<String, String>,
        val body: String
    )

    private fun readHttpRequest(input: BufferedInputStream): ParsedHttpRequest? {
        val headerBuf = ByteArrayOutputStream()
        var state = 0
        while (headerBuf.size() < 16384) {
            val b = input.read()
            if (b == -1) break
            headerBuf.write(b)
            state = when {
                state == 0 && b == '\r'.code -> 1
                state == 1 && b == '\n'.code -> 2
                state == 2 && b == '\r'.code -> 3
                state == 3 && b == '\n'.code -> 4
                else -> 0
            }
            if (state == 4) break
        }
        val rawHeader = headerBuf.toString(Charsets.UTF_8.name())
        val lines = rawHeader.split("\r\n")
        val firstParts = lines.firstOrNull()?.split(" ") ?: return null
        if (firstParts.size < 2) return null
        val method = firstParts[0].uppercase(Locale.US)
        val rawTarget = firstParts[1]
        val path = rawTarget.substringBefore("?")
        val queryPin = MobileCompanionClient.extractPairingPin(rawTarget)
        val headers = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            val colon = line.indexOf(':')
            if (colon > 0) {
                headers[line.substring(0, colon).trim().lowercase(Locale.US)] =
                    line.substring(colon + 1).trim()
            }
        }
        val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 512_000) ?: 0

        val bodyBytes = if (contentLength > 0) {
            val buf = ByteArray(contentLength)
            var total = 0
            while (total < contentLength) {
                val read = input.read(buf, total, contentLength - total)
                if (read <= 0) break
                total += read
            }
            String(buf, 0, total, Charsets.UTF_8)
        } else {
            ""
        }
        return ParsedHttpRequest(method, path, queryPin, headers, bodyBytes)
    }

    companion object {
        const val DEFAULT_HTTP_PORT = 8788
        const val DEFAULT_UDP_PORT = 8789
        const val DISCOVERY_PROBE = "QUANGLN_TV_DISCOVER"
        const val DISCOVERY_REPLY = "QUANGLN_TV_HERE"
        const val PIN_HEADER_NAME = "X-Quangln-Pin"

        private val secureRandom = SecureRandom()

        fun generatePairingPin(): String = "%06d".format(Locale.US, secureRandom.nextInt(1_000_000))

        internal fun isAuthorizedPin(
            headers: Map<String, String>,
            queryPin: String,
            expectedPin: String
        ): Boolean {
            if (expectedPin.isBlank()) return true
            val headerPin = headers[PIN_HEADER_NAME.lowercase(Locale.US)].orEmpty().trim()
            val bearerPin = headers["authorization"]
                ?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
                ?.substringAfter(" ")
                ?.trim()
                .orEmpty()
            val candidate = headerPin.ifBlank { bearerPin }.ifBlank { queryPin.trim() }
            if (candidate.isEmpty()) return false
            return MessageDigest.isEqual(
                candidate.toByteArray(Charsets.UTF_8),
                expectedPin.toByteArray(Charsets.UTF_8)
            )
        }

        fun findLocalIpv4Address(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                for (ni in interfaces) {
                    if (!ni.isUp || ni.isLoopback) continue
                    for (addr in ni.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            return addr.hostAddress
                        }
                    }
                }
                null
            }.getOrNull()
        }

        private val WEB_REMOTE_HTML = """
            <!doctype html>
            <html lang="vi">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>QUANGLN TV — Điều khiển & Đồng bộ</title>
              <style>
                body{font-family:system-ui,sans-serif;background:#0f172a;color:#f8fafc;margin:0;padding:18px}
                .card{background:#1e293b;border:1px solid #334155;border-radius:14px;padding:16px;margin-bottom:14px;max-width:480px;margin-inline:auto}
                h2{margin:0 0 10px;color:#22d3ee;font-size:18px}
                .grid{display:grid;grid-template-columns:1fr 1fr;gap:8px}
                button{background:#0891b2;color:#fff;border:0;border-radius:10px;padding:12px;font-weight:700;font-size:14px;cursor:pointer}
                button.sec{background:#334155}
                input,select,textarea{width:100%;box-sizing:border-box;background:#0f172a;color:#f8fafc;border:1px solid #475569;border-radius:9px;padding:10px;margin:6px 0 10px;font-size:14px}
                #status{font-size:13px;color:#34d399;margin-top:6px}
              </style>
            </head>
            <body>
              <div class="card">
                <h2>Remote QUANGLN TV</h2>
                <input id="pin" placeholder="Mã PIN ghép nối 6 số trên TV" maxlength="6" inputmode="numeric" />
                <input id="q" placeholder="Tên kênh (VTV1, VTV5, Vĩnh Long...)" />
                <button style="width:100%;margin-bottom:8px" onclick="cmd('select_channel',document.getElementById('q').value)">Mở kênh trên TV</button>
                <div class="grid">
                  <button onclick="cmd('zap_up','')">Kênh trước</button>
                  <button onclick="cmd('zap_down','')">Kênh sau</button>
                  <button class="sec" onclick="cmd('play_pause','')">Phát / Tạm dừng</button>
                  <button class="sec" onclick="cmd('mute','')">Tắt / Bật tiếng</button>
                  <button class="sec" onclick="cmd('open_home','')">Trang chủ TV</button>
                  <button class="sec" onclick="cmd('open_guide','')">Kho kênh TV</button>
                </div>
                <div id="status">Sẵn sàng điều khiển TV</div>
              </div>
              <div class="card">
                <h2>Gửi link M3U sang TV</h2>
                <input id="m3u" placeholder="Dán link http://.../playlist.m3u hoặc #EXTINF..." />
                <select id="isp">
                  <option value="">Mọi mạng</option>
                  <option value="vnpt">VNPT</option>
                  <option value="fpt">FPT</option>
                  <option value="viettel">Viettel</option>
                  <option value="home_lan">LAN nhà</option>
                </select>
                <button style="width:100%" onclick="pushM3u()">Gửi danh sách sang TV</button>
              </div>
              <div class="card" id="vod">
                <h2>Gửi nguồn API / Repo phim sang TV</h2>
                <input id="vodName" placeholder="Tên nguồn (VD: Nguồn C, KKPhim, Stremio)" />
                <input id="vodUrl" placeholder="URL API / manifest.json / vod_repo.json" />
                <button style="width:100%;background:#0891b2" onclick="pushVod()">Thêm nguồn phim lên TV</button>
                <div id="vodStatus" style="font-size:13px;color:#34d399;margin-top:6px"></div>
              </div>
              <script>
                const pinInput = document.getElementById('pin');
                const initialPin = new URLSearchParams(window.location.search).get('pin') || '';
                if (initialPin && pinInput) pinInput.value = initialPin;
                function authHeaders(){
                  const h = {'Content-Type':'application/json'};
                  const p = (pinInput && pinInput.value ? pinInput.value : initialPin).trim();
                  if (p) h['X-Quangln-Pin'] = p;
                  return h;
                }
                async function cmd(action,value){
                  const r = await fetch('/api/remote',{method:'POST',headers:authHeaders(),body:JSON.stringify({action,value})});
                  const j = await r.json();
                  document.getElementById('status').textContent = j.message || 'Đã gửi lệnh';
                }
                async function pushM3u(){
                  const m3u = document.getElementById('m3u').value;
                  const isp = document.getElementById('isp').value;
                  const r = await fetch('/api/m3u',{method:'POST',headers:authHeaders(),body:JSON.stringify({m3u,isp})});
                  const j = await r.json();
                  document.getElementById('status').textContent = j.message || 'Đã gửi M3U';
                }
                async function pushVod(){
                  const name = document.getElementById('vodName').value;
                  const url = document.getElementById('vodUrl').value;
                  const r = await fetch('/api/vod-source',{method:'POST',headers:authHeaders(),body:JSON.stringify({name,url})});
                  const j = await r.json();
                  const msg = j.message || 'Đã gửi nguồn phim';
                  document.getElementById('vodStatus').textContent = msg;
                  document.getElementById('status').textContent = msg;
                  if (j.ok) {
                    document.getElementById('vodName').value = '';
                    document.getElementById('vodUrl').value = '';
                  }
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    }
}

object MobileCompanionClient {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    suspend fun discoverTvs(timeoutMs: Int = 1200): List<DiscoveredTv> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, DiscoveredTv>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = timeoutMs
                val probe = TvCompanionServer.DISCOVERY_PROBE.toByteArray(Charsets.UTF_8)
                val broadcastTargets = LinkedHashSet<InetAddress>().apply {
                    runCatching { add(InetAddress.getByName("255.255.255.255")) }
                    runCatching {
                        val nis = NetworkInterface.getNetworkInterfaces()
                        if (nis != null) {
                            for (ni in nis) {
                                if (!ni.isUp || ni.isLoopback) continue
                                for (ia in ni.interfaceAddresses) {
                                    ia.broadcast?.let { add(it) }
                                }
                            }
                        }
                    }
                }
                for (targetAddr in broadcastTargets) {
                    val packet = DatagramPacket(
                        probe,
                        probe.size,
                        targetAddr,
                        TvCompanionServer.DEFAULT_UDP_PORT
                    )
                    runCatching { socket.send(packet) }
                }

                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(256)
                while (System.currentTimeMillis() < deadline) {
                    val recv = DatagramPacket(buf, buf.size)
                    if (runCatching { socket.receive(recv) }.isFailure) break
                    val text = String(recv.data, 0, recv.length, Charsets.UTF_8).trim()
                    if (text.startsWith(TvCompanionServer.DISCOVERY_REPLY + "|")) {
                        val parts = text.split("|")
                        val name = parts.getOrNull(1).orEmpty().ifBlank { "Android TV" }
                        val port = parts.getOrNull(2)?.toIntOrNull() ?: TvCompanionServer.DEFAULT_HTTP_PORT
                        val pin = parts.getOrNull(3).orEmpty().trim()
                        val ip = recv.address.hostAddress ?: continue
                        found[ip] = DiscoveredTv(
                            name = name,
                            ip = ip,
                            port = port,
                            baseUrl = "http://$ip:$port",
                            pairingPin = pin
                        )
                    }
                }
            }
        }
        found.values.toList()
    }

    fun extractPairingPin(input: String): String {
        val noFragment = input.trim().substringBefore('#')
        val query = noFragment.substringAfter('?', missingDelimiterValue = "")
        if (query.isEmpty()) return ""
        return query.split('&')
            .firstOrNull { it.startsWith("pin=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            .orEmpty()
    }

    suspend fun sendRemoteCommand(
        baseUrl: String,
        action: String,
        value: String = "",
        pin: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val effectivePin = pin.trim().ifBlank { extractPairingPin(baseUrl) }
            val safeUrl = normalizeTvBaseUrl(baseUrl)
            if (safeUrl.isBlank()) error("Chưa nhập địa chỉ TV")
            val payload = """{"action":"${action.replace("\"", "")}","value":"${value.replace("\"", "\\\"")}"}"""
            val req = Request.Builder()
                .url("$safeUrl/api/remote")
                .apply {
                    if (effectivePin.isNotEmpty()) header(TvCompanionServer.PIN_HEADER_NAME, effectivePin)
                }
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                runCatching { json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.content }.getOrNull()
                    ?: "Đã gửi lệnh tới TV"
            }
        }
    }

    fun normalizeTvBaseUrl(input: String): String {
        val clean = input.trim()
            .substringBefore('#')
            .substringBefore('?')
            .trimEnd('/')
        if (clean.isEmpty()) return ""
        val withScheme = if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
            clean
        } else {
            "http://$clean"
        }
        val schemeEnd = withScheme.indexOf("://")
        val scheme = if (schemeEnd >= 0) withScheme.substring(0, schemeEnd + 3) else "http://"
        val afterScheme = if (schemeEnd >= 0) withScheme.substring(schemeEnd + 3) else withScheme
        val authority = afterScheme.substringBefore('/').trimEnd('/')
        if (authority.isEmpty()) return ""
        val base = "$scheme$authority"
        return if (':' in authority) {
            base
        } else {
            "$base:${TvCompanionServer.DEFAULT_HTTP_PORT}"
        }
    }

    suspend fun castChannelToTv(
        baseUrl: String,
        channel: Channel,
        streamIndex: Int = 0,
        pin: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val effectivePin = pin.trim().ifBlank { extractPairingPin(baseUrl) }
            val safeUrl = normalizeTvBaseUrl(baseUrl)
            if (safeUrl.isBlank()) error("Chưa nhập địa chỉ TV")
            val bodyJson = json.encodeToString(CastChannelPayload(channel = channel, streamIndex = streamIndex))
            val req = Request.Builder()
                .url("$safeUrl/api/cast")
                .apply {
                    if (effectivePin.isNotEmpty()) header(TvCompanionServer.PIN_HEADER_NAME, effectivePin)
                }
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                runCatching { json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.content }.getOrNull()
                    ?: "Đã phát ${channel.name} lên TV!"
            }
        }
    }

    suspend fun pushSyncPayload(
        baseUrl: String,
        payload: CompanionSyncPayload,
        pin: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val effectivePin = pin.trim().ifBlank { extractPairingPin(baseUrl) }
            val safeUrl = normalizeTvBaseUrl(baseUrl)
            if (safeUrl.isBlank()) error("Chưa nhập địa chỉ TV")
            val bodyJson = json.encodeToString(payload)
            val req = Request.Builder()
                .url("$safeUrl/api/sync")
                .apply {
                    if (effectivePin.isNotEmpty()) header(TvCompanionServer.PIN_HEADER_NAME, effectivePin)
                }
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                runCatching { json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.content }.getOrNull()
                    ?: "Đã đồng bộ sang TV"
            }
        }
    }

    fun buildInlineOrUrlChannels(rawOrUrl: String, ispTag: String): List<Channel> {
        return if ("#EXTINF" in rawOrUrl) {
            M3uParser.parsePlaylist(rawOrUrl, defaultGroup = "Cá nhân", ispTag = ispTag)
        } else {
            emptyList()
        }
    }
}
