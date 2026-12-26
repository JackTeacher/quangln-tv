package com.quangln.tv.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

const val DEFAULT_CLOUD_SYNC_URL = "https://quangln-tv-sync.quangln1502.workers.dev"

@Serializable
data class CloudSyncStateConfig(
    val serverUrl: String = DEFAULT_CLOUD_SYNC_URL,
    val email: String = "",
    val token: String = "",
    val e2eeKeyB64: String = "",
    val revision: Int = 0,
    val lastSyncedAtMs: Long = 0L,
    val autoSync: Boolean = true
) {
    val isLoggedIn: Boolean
        get() = email.isNotBlank() && token.isNotBlank() && e2eeKeyB64.isNotBlank()
}

data class CloudSyncUiState(
    val syncing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val tvPairingActive: Boolean = false,
    val tvPairingCode: String = "",
    val tvPairingQrContent: String = "",
    val tvPairingExpiresAtMs: Long = 0L
)

data class DerivedCloudKeys(
    val authVerifierB64: String,
    val e2eeKeyBytes: ByteArray
)

data class EncryptedBlob(
    val ciphertextB64: String,
    val ivB64: String
)

data class WrappedKeyBundle(
    val wrappedKeyB64: String,
    val ephemeralPubB64: String,
    val ivB64: String
)

data class ParsedTvPairingInput(
    val userCode: String,
    val serverUrl: String?
)

/**
 * Pure JVM/Android cryptography primitives for zero-knowledge E2EE cloud sync.
 * The server only ever sees `authVerifier` (hashed again with PBKDF2 on the server)
 * and AES-256-GCM ciphertext blobs. TV QR pairing uses ephemeral ECDH P-256 key agreement.
 */
object CloudSyncCrypto {
    private const val PBKDF2_ITERATIONS = 100_000
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private val secureRandom = SecureRandom()
    private val b64Enc = Base64.getEncoder()
    private val b64Dec = Base64.getDecoder()

    fun generateSaltB64(bytes: Int = 16): String {
        val buf = ByteArray(bytes)
        secureRandom.nextBytes(buf)
        return b64Enc.encodeToString(buf)
    }

    fun deriveKeys(password: String, kdfSaltB64: String): DerivedCloudKeys {
        val salt = b64Dec.decode(kdfSaltB64.trim())
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 512)
        val master = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        val sha = MessageDigest.getInstance("SHA-256")
        val authVerifier = sha.digest(master + "quangln-tv-auth-v1".toByteArray(Charsets.UTF_8))
        val e2eeKey = sha.digest(master + "quangln-tv-e2ee-v1".toByteArray(Charsets.UTF_8))
        return DerivedCloudKeys(
            authVerifierB64 = b64Enc.encodeToString(authVerifier),
            e2eeKeyBytes = e2eeKey
        )
    }

    fun encodeKey(keyBytes: ByteArray): String = b64Enc.encodeToString(keyBytes)

    fun decodeKey(keyB64: String): ByteArray = b64Dec.decode(keyB64.trim())

    fun encryptAesGcm(plaintext: String, keyBytes: ByteArray): EncryptedBlob {
        require(keyBytes.size == 32) { "AES-256 key must be 32 bytes" }
        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedBlob(
            ciphertextB64 = b64Enc.encodeToString(ct),
            ivB64 = b64Enc.encodeToString(iv)
        )
    }

    fun decryptAesGcm(blob: EncryptedBlob, keyBytes: ByteArray): String {
        require(keyBytes.size == 32) { "AES-256 key must be 32 bytes" }
        val iv = b64Dec.decode(blob.ivB64.trim())
        val ct = b64Dec.decode(blob.ciphertextB64.trim())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plain = cipher.doFinal(ct)
        return String(plain, Charsets.UTF_8)
    }

    fun generateEcKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        return kpg.generateKeyPair()
    }

    fun exportPublicKeyB64(keyPair: KeyPair): String = b64Enc.encodeToString(keyPair.public.encoded)

    fun wrapE2eeKeyForTv(e2eeKeyBytes: ByteArray, tvPublicKeyB64: String): WrappedKeyBundle {
        val tvPubBytes = b64Dec.decode(tvPublicKeyB64.trim())
        val tvPublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(tvPubBytes))
        val ephemeral = generateEcKeyPair()
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(ephemeral.private)
        agreement.doPhase(tvPublicKey, true)
        val shared = agreement.generateSecret()
        val wrapKey = MessageDigest.getInstance("SHA-256")
            .digest(shared + "quangln-tv-pair-v1".toByteArray(Charsets.UTF_8))

        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(wrapKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        val wrapped = cipher.doFinal(e2eeKeyBytes)
        return WrappedKeyBundle(
            wrappedKeyB64 = b64Enc.encodeToString(wrapped),
            ephemeralPubB64 = exportPublicKeyB64(ephemeral),
            ivB64 = b64Enc.encodeToString(iv)
        )
    }

    fun unwrapE2eeKeyOnTv(tvPrivateKey: PrivateKey, bundle: WrappedKeyBundle): ByteArray {
        val ephPubBytes = b64Dec.decode(bundle.ephemeralPubB64.trim())
        val ephPublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(ephPubBytes))
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(tvPrivateKey)
        agreement.doPhase(ephPublicKey, true)
        val shared = agreement.generateSecret()
        val wrapKey = MessageDigest.getInstance("SHA-256")
            .digest(shared + "quangln-tv-pair-v1".toByteArray(Charsets.UTF_8))

        val iv = b64Dec.decode(bundle.ivB64.trim())
        val wrapped = b64Dec.decode(bundle.wrappedKeyB64.trim())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(wrapKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(wrapped)
    }

    fun buildTvPairingQrUri(serverUrl: String, userCode: String): String {
        val cleanCode = userCode.trim().uppercase(Locale.US)
        val encServer = URLEncoder.encode(serverUrl.trim().trimEnd('/'), "UTF-8")
        return "quanglntv://pair?code=$cleanCode&server=$encServer"
    }

    fun parseTvPairingInput(raw: String): ParsedTvPairingInput? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("quanglntv://", ignoreCase = true) || trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
            val query = uri.rawQuery.orEmpty()
            var code = ""
            var server: String? = null
            query.split('&').forEach { pair ->
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    val k = pair.substring(0, eq).lowercase(Locale.US)
                    val v = runCatching { URLDecoder.decode(pair.substring(eq + 1), "UTF-8") }.getOrDefault("")
                    when (k) {
                        "code" -> code = v.trim().uppercase(Locale.US).filter { it.isLetterOrDigit() }
                        "server" -> if (v.startsWith("https://", true) || v.startsWith("http://", true)) {
                            server = v.trim().trimEnd('/')
                        }
                    }
                }
            }
            return if (code.length == 6) ParsedTvPairingInput(code, server) else null
        }
        val clean = trimmed.uppercase(Locale.US).filter { it.isLetterOrDigit() }
        return if (clean.length == 6) ParsedTvPairingInput(clean, null) else null
    }
}

data class CloudAuthSession(
    val email: String,
    val token: String,
    val kdfSaltB64: String,
    val e2eeKeyB64: String
)

data class CloudSyncBlobResponse(
    val exists: Boolean,
    val revision: Int,
    val ciphertextB64: String,
    val ivB64: String,
    val updatedAtMs: Long
)

data class CloudDeviceStartResponse(
    val userCode: String,
    val pollSecret: String,
    val expiresAtMs: Long
)

data class CloudDeviceInfoResponse(
    val userCode: String,
    val tvPublicKeyB64: String,
    val expiresAtMs: Long
)

data class CloudDevicePollResponse(
    val status: String,
    val email: String = "",
    val token: String = "",
    val wrappedBundle: WrappedKeyBundle? = null
)

class CloudSyncClient(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun normBase(serverUrl: String): String =
        serverUrl.trim().ifBlank { DEFAULT_CLOUD_SYNC_URL }.trimEnd('/')

    fun register(serverUrl: String, email: String, password: String): Result<CloudAuthSession> = runCatching {
        val base = normBase(serverUrl)
        val cleanEmail = email.trim().lowercase(Locale.US)
        val salt = CloudSyncCrypto.generateSaltB64(16)
        val derived = CloudSyncCrypto.deriveKeys(password, salt)
        val body = json.encodeToString(
            mapOf(
                "email" to cleanEmail,
                "kdfSalt" to salt,
                "authVerifier" to derived.authVerifierB64
            )
        )
        val res = postJson("$base/v1/auth/register", body, token = null)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Đăng ký thất bại (HTTP ${res.first})" })
        CloudAuthSession(
            email = obj.str("email").ifBlank { cleanEmail },
            token = obj.str("token").ifBlank { error("Thiếu token đăng nhập") },
            kdfSaltB64 = salt,
            e2eeKeyB64 = CloudSyncCrypto.encodeKey(derived.e2eeKeyBytes)
        )
    }

    fun login(serverUrl: String, email: String, password: String): Result<CloudAuthSession> = runCatching {
        val base = normBase(serverUrl)
        val cleanEmail = email.trim().lowercase(Locale.US)
        val saltRes = postJson("$base/v1/auth/salt", json.encodeToString(mapOf("email" to cleanEmail)), null)
        val saltObj = parseObj(saltRes.second)
        if (saltRes.first !in 200..299) error(saltObj.str("error").ifBlank { "Không tìm thấy tài khoản" })
        val kdfSalt = saltObj.str("kdfSalt").ifBlank { error("Thiếu khóa muối KDF") }
        val derived = CloudSyncCrypto.deriveKeys(password, kdfSalt)
        val loginBody = json.encodeToString(
            mapOf(
                "email" to cleanEmail,
                "authVerifier" to derived.authVerifierB64
            )
        )
        val loginRes = postJson("$base/v1/auth/login", loginBody, token = null)
        val loginObj = parseObj(loginRes.second)
        if (loginRes.first !in 200..299) error(loginObj.str("error").ifBlank { "Sai email hoặc mật khẩu" })
        CloudAuthSession(
            email = loginObj.str("email").ifBlank { cleanEmail },
            token = loginObj.str("token").ifBlank { error("Thiếu token đăng nhập") },
            kdfSaltB64 = kdfSalt,
            e2eeKeyB64 = CloudSyncCrypto.encodeKey(derived.e2eeKeyBytes)
        )
    }

    fun logout(serverUrl: String, token: String): Result<Unit> = runCatching {
        val base = normBase(serverUrl)
        postJson("$base/v1/auth/logout", "{}", token = token)
    }

    fun pullBlob(serverUrl: String, token: String): Result<CloudSyncBlobResponse> = runCatching {
        val base = normBase(serverUrl)
        val res = getJson("$base/v1/sync/pull", token = token)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Không tải được dữ liệu đồng bộ" })
        val exists = obj.str("exists").equals("true", true) || obj.str("ciphertext").isNotBlank()
        CloudSyncBlobResponse(
            exists = exists,
            revision = obj.int("revision"),
            ciphertextB64 = obj.str("ciphertext"),
            ivB64 = obj.str("iv"),
            updatedAtMs = obj.long("updatedAtMs")
        )
    }

    fun pushBlob(
        serverUrl: String,
        token: String,
        baseRevision: Int,
        blob: EncryptedBlob
    ): Result<Int> = runCatching {
        val base = normBase(serverUrl)
        val payload = """{"baseRevision":$baseRevision,"ciphertext":${json.encodeToString(blob.ciphertextB64)},"iv":${json.encodeToString(blob.ivB64)}}"""
        val res = postJson("$base/v1/sync/push", payload, token = token)
        val obj = parseObj(res.second)
        if (res.first == 409) error("CONFLICT:${obj.int("revision")}")
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Đồng bộ lên thất bại (HTTP ${res.first})" })
        obj.int("revision")
    }

    fun startDevicePairing(serverUrl: String, tvPublicKeyB64: String): Result<CloudDeviceStartResponse> = runCatching {
        val base = normBase(serverUrl)
        val res = postJson(
            "$base/v1/device/start",
            json.encodeToString(mapOf("tvPublicKey" to tvPublicKeyB64)),
            token = null
        )
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Không tạo được mã QR đăng nhập TV" })
        CloudDeviceStartResponse(
            userCode = obj.str("userCode"),
            pollSecret = obj.str("pollSecret"),
            expiresAtMs = obj.long("expiresAtMs")
        )
    }

    fun fetchDeviceInfo(serverUrl: String, userCode: String): Result<CloudDeviceInfoResponse> = runCatching {
        val base = normBase(serverUrl)
        val enc = URLEncoder.encode(userCode.trim().uppercase(Locale.US), "UTF-8")
        val res = getJson("$base/v1/device/info?code=$enc", token = null)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Mã TV không hợp lệ hoặc đã hết hạn" })
        CloudDeviceInfoResponse(
            userCode = obj.str("userCode"),
            tvPublicKeyB64 = obj.str("tvPublicKey"),
            expiresAtMs = obj.long("expiresAtMs")
        )
    }

    fun approveDevicePairing(
        serverUrl: String,
        token: String,
        userCode: String,
        bundle: WrappedKeyBundle
    ): Result<Unit> = runCatching {
        val base = normBase(serverUrl)
        val body = json.encodeToString(
            mapOf(
                "userCode" to userCode.trim().uppercase(Locale.US),
                "wrappedKey" to bundle.wrappedKeyB64,
                "ephemeralPub" to bundle.ephemeralPubB64,
                "iv" to bundle.ivB64
            )
        )
        val res = postJson("$base/v1/device/approve", body, token = token)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Không xác nhận được TV" })
    }

    fun pollDevicePairing(
        serverUrl: String,
        userCode: String,
        pollSecret: String
    ): Result<CloudDevicePollResponse> = runCatching {
        val base = normBase(serverUrl)
        val body = json.encodeToString(
            mapOf("userCode" to userCode.trim().uppercase(Locale.US), "pollSecret" to pollSecret)
        )
        val res = postJson("$base/v1/device/poll", body, token = null)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Mã TV đã hết hạn" })
        val status = obj.str("status")
        if (status == "approved") {
            CloudDevicePollResponse(
                status = "approved",
                email = obj.str("email"),
                token = obj.str("token"),
                wrappedBundle = WrappedKeyBundle(
                    wrappedKeyB64 = obj.str("wrappedKey"),
                    ephemeralPubB64 = obj.str("ephemeralPub"),
                    ivB64 = obj.str("iv")
                )
            )
        } else {
            CloudDevicePollResponse(status = status.ifBlank { "pending" })
        }
    }

    private fun getJson(url: String, token: String?): Pair<Int, String> {
        val rb = Request.Builder().url(url).get().header("Accept", "application/json")
        if (!token.isNullOrBlank()) rb.header("Authorization", "Bearer $token")
        return client.newCall(rb.build()).execute().use { resp ->
            resp.code to resp.body?.string().orEmpty()
        }
    }

    private fun postJson(url: String, jsonBody: String, token: String?): Pair<Int, String> {
        val rb = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
        if (!token.isNullOrBlank()) rb.header("Authorization", "Bearer $token")
        return client.newCall(rb.build()).execute().use { resp ->
            resp.code to resp.body?.string().orEmpty()
        }
    }

    private fun parseObj(raw: String): JsonObject =
        runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: JsonObject(emptyMap())

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.content?.trim().orEmpty()

    private fun JsonObject.int(key: String): Int =
        (this[key] as? JsonPrimitive)?.intOrNull ?: str(key).toIntOrNull() ?: 0

    private fun JsonObject.long(key: String): Long =
        (this[key] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L
}
