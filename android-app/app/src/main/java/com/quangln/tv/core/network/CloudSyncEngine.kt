package com.quangln.tv.core.network

import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.CustomChannelSource
import com.quangln.tv.core.data.M3uParser
import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.core.vod.VodWatchProgressRules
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

enum class CloudIdentifierKind {
    EMAIL,
    PHONE,
    UNKNOWN
}

object CloudIdentifierUtils {
    private val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    private val vnLocalPhoneRegex = Regex("^0\\d{8,10}$")
    private val vnIntlDigitsRegex = Regex("^84\\d{8,10}$")
    private val e164PhoneRegex = Regex("^\\+\\d{8,15}$")

    fun normalizeIdentifier(raw: String): Pair<CloudIdentifierKind, String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 160) return CloudIdentifierKind.UNKNOWN to ""
        if (emailRegex.matches(trimmed)) {
            return CloudIdentifierKind.EMAIL to trimmed.lowercase(Locale.US)
        }
        val compact = trimmed.replace(Regex("[\\s.\\-()]"), "")
        return when {
            vnLocalPhoneRegex.matches(compact) -> CloudIdentifierKind.PHONE to ("+84" + compact.substring(1))
            vnIntlDigitsRegex.matches(compact) -> CloudIdentifierKind.PHONE to ("+" + compact)
            e164PhoneRegex.matches(compact) -> CloudIdentifierKind.PHONE to compact
            else -> CloudIdentifierKind.UNKNOWN to ""
        }
    }

    fun formatDisplayIdentifier(identifier: String): String {
        val clean = identifier.trim()
        if (clean.startsWith("+84") && clean.length in 11..13) {
            val rest = clean.substring(3)
            return buildString {
                append("+84 ")
                if (rest.length == 9) {
                    append(rest.substring(0, 3)).append(' ')
                    append(rest.substring(3, 6)).append(' ')
                    append(rest.substring(6))
                } else if (rest.length == 10) {
                    append(rest.substring(0, 3)).append(' ')
                    append(rest.substring(3, 6)).append(' ')
                    append(rest.substring(6))
                } else {
                    append(rest)
                }
            }
        }
        return clean
    }

    fun providerBadgeLabel(authProvider: String, identifier: String): String = when {
        authProvider.equals("google", ignoreCase = true) -> "Google"
        authProvider.equals("phone", ignoreCase = true) || identifier.trim().startsWith("+") -> "SĐT"
        else -> "Email"
    }

    fun e2eeModeLabel(e2eeMode: String): String = when (e2eeMode.lowercase(Locale.US)) {
        "pin" -> "PIN 6 số E2EE"
        "quick" -> "1 chạm Google"
        else -> "Mật khẩu E2EE"
    }
}

object CloudSyncMergeUtils {
    fun mergeProfiles(
        localProfiles: List<UserProfile>,
        localDeletedIds: Set<String>,
        remoteProfiles: List<UserProfile>,
        remoteDeletedIds: Set<String>
    ): Pair<List<UserProfile>, Set<String>> {
        val allDeleted = (localDeletedIds + remoteDeletedIds)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        val localById = localProfiles.associateBy { it.id }
        val remoteById = remoteProfiles.associateBy { it.id }
        val orderedIds = (localProfiles.map { it.id } + remoteProfiles.map { it.id }).distinct()

        val merged = mutableListOf<UserProfile>()
        for (pid in orderedIds) {
            if (pid in allDeleted) continue
            val lp = localById[pid]
            val rp = remoteById[pid]
            val item = when {
                lp != null && rp != null -> {
                    val base = if (rp.updatedAtMs > lp.updatedAtMs) rp else lp
                    base.copy(
                        favoriteIds = (lp.favoriteIds + rp.favoriteIds).distinct(),
                        vodFavorites = (lp.vodFavorites + rp.vodFavorites)
                            .sortedByDescending { it.addedAtMs }
                            .distinctBy { it.key }
                            .take(500),
                        vodFollowedModels = (lp.vodFollowedModels + rp.vodFollowedModels)
                            .sortedByDescending { it.followedAtMs }
                            .distinctBy { it.key }
                            .take(500),
                        vodWatchHistory = (lp.vodWatchHistory + rp.vodWatchHistory)
                            .sortedByDescending { it.updatedAtMs }
                            .distinctBy { it.key }
                            .take(VodWatchProgressRules.MAX_HISTORY_ITEMS),
                        vodPinnedShelves = (lp.vodPinnedShelves + rp.vodPinnedShelves)
                            .sortedByDescending { it.createdAtMs }
                            .distinctBy { it.id }
                            .take(12),
                        vodWebFollowingUrl = base.vodWebFollowingUrl.ifBlank {
                            if (base === lp) rp.vodWebFollowingUrl else lp.vodWebFollowingUrl
                        },
                        updatedAtMs = maxOf(lp.updatedAtMs, rp.updatedAtMs)
                    )
                }
                lp != null -> lp
                else -> rp!!
            }
            merged.add(item)
        }
        if (merged.isEmpty()) {
            val fallback = localProfiles.firstOrNull() ?: remoteProfiles.firstOrNull()
            if (fallback != null) {
                merged.add(fallback)
                allDeleted.remove(fallback.id)
            }
        }
        return merged to allDeleted
    }

    fun mergeCustomChannelSources(
        localSources: List<CustomChannelSource>,
        localDeletedSourceIds: Set<String>,
        remoteSources: List<CustomChannelSource>,
        remoteDeletedSourceIds: Set<String>
    ): Pair<List<CustomChannelSource>, Set<String>> {
        val cleaned = (localDeletedSourceIds + remoteDeletedSourceIds)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val allDeleted = if (cleaned.size > 200) cleaned.takeLast(200).toSet() else cleaned.toSet()
        val merged = (localSources + remoteSources)
            .sortedByDescending { it.updatedAtMs }
            .distinctBy { it.id }
            .filterNot { it.id.trim() in allDeleted }
        return merged to allDeleted
    }

    fun mergeCustomChannels(
        localChannels: List<Channel>,
        localDeletedChannelIds: Set<String>,
        remoteChannels: List<Channel>,
        remoteDeletedChannelIds: Set<String>,
        deletedSourceIds: Set<String>
    ): Pair<List<Channel>, Set<String>> {
        val cleaned = (localDeletedChannelIds + remoteDeletedChannelIds)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val allDeletedChannels = if (cleaned.size > 1000) cleaned.takeLast(1000).toSet() else cleaned.toSet()
        val cleanDeletedSources = deletedSourceIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        val merged = (localChannels + remoteChannels)
            .distinctBy { it.id }
            .filterNot { ch ->
                ch.id.trim() in allDeletedChannels ||
                    cleanDeletedSources.any { srcId -> M3uParser.belongsToChannelSource(ch, srcId) }
            }
        return merged to allDeletedChannels
    }
}

@Serializable
data class CloudSyncStateConfig(
    val serverUrl: String = DEFAULT_CLOUD_SYNC_URL,
    val email: String = "",
    val token: String = "",
    val e2eeKeyB64: String = "",
    val revision: Int = 0,
    val lastSyncedAtMs: Long = 0L,
    val autoSync: Boolean = true,
    val authProvider: String = "password",
    val displayName: String = "",
    val e2eeMode: String = "password"
) {
    val isLoggedIn: Boolean
        get() = email.isNotBlank() && token.isNotBlank() && e2eeKeyB64.isNotBlank()
}

data class PendingGoogleAuthState(
    val email: String,
    val displayName: String,
    val token: String,
    val serverUrl: String,
    val requiresExistingPin: Boolean,
    val kdfSaltB64: String = ""
)

data class CloudProvidersStatus(
    val google: Boolean = false,
    val phone: Boolean = true,
    val email: Boolean = true
)

data class CloudGoogleCompleteResponse(
    val email: String,
    val displayName: String,
    val authProvider: String,
    val token: String,
    val isNewUser: Boolean,
    val e2eeMode: String,
    val kdfSaltB64: String,
    val quickE2eeKeyB64: String
)

data class CloudSyncUiState(
    val syncing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val tvPairingActive: Boolean = false,
    val tvPairingCode: String = "",
    val tvPairingQrContent: String = "",
    val tvPairingExpiresAtMs: Long = 0L,
    val googleAvailable: Boolean = true,
    val pendingGoogleAuth: PendingGoogleAuthState? = null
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

    fun generateRandomKeyB64(bytes: Int = 32): String = generateSaltB64(bytes)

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
    val e2eeKeyB64: String,
    val authProvider: String = "password",
    val displayName: String = "",
    val e2eeMode: String = "password"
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
    val wrappedBundle: WrappedKeyBundle? = null,
    val authProvider: String = "password",
    val displayName: String = "",
    val e2eeMode: String = "password"
)

class CloudSyncClient(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun normBase(serverUrl: String): String =
        serverUrl.trim().ifBlank { DEFAULT_CLOUD_SYNC_URL }.trimEnd('/')

    fun fetchProviders(serverUrl: String): Result<CloudProvidersStatus> = runCatching {
        val base = normBase(serverUrl)
        val res = getJson("$base/v1/auth/providers", token = null)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Không kiểm tra được phương thức đăng nhập" })
        CloudProvidersStatus(
            google = obj.str("google").equals("true", true),
            phone = !obj.str("phone").equals("false", true),
            email = !obj.str("email").equals("false", true)
        )
    }

    fun buildGoogleStartUrl(serverUrl: String, state: String): String {
        val base = normBase(serverUrl)
        val enc = URLEncoder.encode(state, "UTF-8")
        return "$base/v1/auth/google/start?state=$enc"
    }

    fun completeGoogleLogin(serverUrl: String, exchangeCode: String): Result<CloudGoogleCompleteResponse> = runCatching {
        val base = normBase(serverUrl)
        val body = json.encodeToString(mapOf("exchangeCode" to exchangeCode.trim()))
        val res = postJson("$base/v1/auth/google/complete", body, token = null)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Đăng nhập Google thất bại (HTTP ${res.first})" })
        CloudGoogleCompleteResponse(
            email = obj.str("email"),
            displayName = obj.str("displayName"),
            authProvider = obj.str("authProvider").ifBlank { "google" },
            token = obj.str("token").ifBlank { error("Thiếu token đăng nhập Google") },
            isNewUser = obj.str("isNewUser").equals("true", true),
            e2eeMode = obj.str("e2eeMode"),
            kdfSaltB64 = obj.str("kdfSalt"),
            quickE2eeKeyB64 = obj.str("quickE2eeKey")
        )
    }

    fun setupGoogleE2ee(
        serverUrl: String,
        token: String,
        mode: String,
        kdfSaltB64: String = "",
        pinVerifierB64: String = "",
        quickE2eeKeyB64: String = ""
    ): Result<String> = runCatching {
        val base = normBase(serverUrl)
        val payload = if (mode == "pin") {
            mapOf("mode" to "pin", "kdfSalt" to kdfSaltB64, "pinVerifier" to pinVerifierB64)
        } else {
            mapOf("mode" to "quick", "quickE2eeKey" to quickE2eeKeyB64)
        }
        val res = postJson("$base/v1/auth/e2ee-setup", json.encodeToString(payload), token = token)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Không lưu được chế độ bảo mật E2EE" })
        obj.str("e2eeMode").ifBlank { mode }
    }

    fun verifyCloudPin(serverUrl: String, token: String, pinVerifierB64: String): Result<Unit> = runCatching {
        val base = normBase(serverUrl)
        val body = json.encodeToString(mapOf("pinVerifier" to pinVerifierB64))
        val res = postJson("$base/v1/auth/pin/verify", body, token = token)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Mã PIN đồng bộ 6 số không đúng" })
    }

    fun register(serverUrl: String, email: String, password: String): Result<CloudAuthSession> = runCatching {
        val base = normBase(serverUrl)
        val (kind, normalized) = CloudIdentifierUtils.normalizeIdentifier(email)
        if (kind == CloudIdentifierKind.UNKNOWN || normalized.isBlank()) {
            error("Vui lòng nhập Email hợp lệ hoặc Số điện thoại (VD: 0912345678)")
        }
        val salt = CloudSyncCrypto.generateSaltB64(16)
        val derived = CloudSyncCrypto.deriveKeys(password, salt)
        val body = json.encodeToString(
            mapOf(
                "identifier" to normalized,
                "email" to normalized,
                "kdfSalt" to salt,
                "authVerifier" to derived.authVerifierB64
            )
        )
        val res = postJson("$base/v1/auth/register", body, token = null)
        val obj = parseObj(res.second)
        if (res.first !in 200..299) error(obj.str("error").ifBlank { "Đăng ký thất bại (HTTP ${res.first})" })
        CloudAuthSession(
            email = obj.str("email").ifBlank { normalized },
            token = obj.str("token").ifBlank { error("Thiếu token đăng nhập") },
            kdfSaltB64 = salt,
            e2eeKeyB64 = CloudSyncCrypto.encodeKey(derived.e2eeKeyBytes),
            authProvider = obj.str("authProvider").ifBlank { if (kind == CloudIdentifierKind.PHONE) "phone" else "password" },
            displayName = obj.str("displayName"),
            e2eeMode = obj.str("e2eeMode").ifBlank { "password" }
        )
    }

    fun login(serverUrl: String, email: String, password: String): Result<CloudAuthSession> = runCatching {
        val base = normBase(serverUrl)
        val (kind, normalized) = CloudIdentifierUtils.normalizeIdentifier(email)
        if (kind == CloudIdentifierKind.UNKNOWN || normalized.isBlank()) {
            error("Vui lòng nhập Email hợp lệ hoặc Số điện thoại (VD: 0912345678)")
        }
        val saltPayload = json.encodeToString(mapOf("identifier" to normalized, "email" to normalized))
        val saltRes = postJson("$base/v1/auth/salt", saltPayload, null)
        val saltObj = parseObj(saltRes.second)
        if (saltRes.first !in 200..299) error(saltObj.str("error").ifBlank { "Không tìm thấy tài khoản" })
        val kdfSalt = saltObj.str("kdfSalt").ifBlank { error("Thiếu khóa muối KDF") }
        val derived = CloudSyncCrypto.deriveKeys(password, kdfSalt)
        val loginBody = json.encodeToString(
            mapOf(
                "identifier" to normalized,
                "email" to normalized,
                "authVerifier" to derived.authVerifierB64
            )
        )
        val loginRes = postJson("$base/v1/auth/login", loginBody, token = null)
        val loginObj = parseObj(loginRes.second)
        if (loginRes.first !in 200..299) error(loginObj.str("error").ifBlank { "Sai tài khoản hoặc mật khẩu" })
        CloudAuthSession(
            email = loginObj.str("email").ifBlank { normalized },
            token = loginObj.str("token").ifBlank { error("Thiếu token đăng nhập") },
            kdfSaltB64 = kdfSalt,
            e2eeKeyB64 = CloudSyncCrypto.encodeKey(derived.e2eeKeyBytes),
            authProvider = loginObj.str("authProvider").ifBlank { if (kind == CloudIdentifierKind.PHONE) "phone" else "password" },
            displayName = loginObj.str("displayName"),
            e2eeMode = loginObj.str("e2eeMode").ifBlank { "password" }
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
                ),
                authProvider = obj.str("authProvider").ifBlank { "password" },
                displayName = obj.str("displayName"),
                e2eeMode = obj.str("e2eeMode").ifBlank { "password" }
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
