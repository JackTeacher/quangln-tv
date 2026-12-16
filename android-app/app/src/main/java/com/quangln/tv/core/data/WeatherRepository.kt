package com.quangln.tv.core.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Resolves the user's current area automatically (Device Coarse Location when granted,
 * falling back seamlessly to HTTPS IP geolocation for Android TV and zero-permission startup)
 * and fetches live weather from Open-Meteo with timezone=auto.
 */
object WeatherRepository {

    private data class ResolvedArea(
        val lat: Double,
        val lon: Double,
        val cityName: String,
        val sourceLabel: String
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    fun loadingPlaceholder(): WeatherInfo = WeatherInfo(
        id = "current",
        cityName = "Đang định vị khu vực...",
        tempC = null,
        feelsLikeC = null,
        description = "Đang cập nhật thời tiết khu vực hiện tại",
        humidityPercent = null,
        windKmh = null,
        aqiLabel = "Định vị tự động"
    )

    fun offlineFallback(): WeatherInfo = WeatherInfo(
        id = "current",
        cityName = "Khu vực hiện tại",
        tempC = null,
        feelsLikeC = null,
        description = "Chưa thể định vị — kiểm tra kết nối mạng",
        humidityPercent = null,
        windKmh = null,
        aqiLabel = "Ngoại tuyến"
    )

    suspend fun fetchCurrentAreaWeather(context: Context): Result<WeatherInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val area = resolveDeviceLocation(context)
                    ?: resolveIpGeolocation()
                    ?: error("Không xác định được vị trí hiện tại")

                val url =
                    "https://api.open-meteo.com/v1/forecast?latitude=${area.lat}&longitude=${area.lon}" +
                        "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
                        "&timezone=auto"
                client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body?.string() ?: error("Empty response")
                    val current = JSONObject(body).getJSONObject("current")
                    val tempC = current.optDouble("temperature_2m", Double.NaN)
                        .takeIf { !it.isNaN() }?.roundToInt()
                    val feelsLikeC = current.optDouble("apparent_temperature", Double.NaN)
                        .takeIf { !it.isNaN() }?.roundToInt() ?: tempC
                    val humidity = current.optDouble("relative_humidity_2m", Double.NaN)
                        .takeIf { !it.isNaN() }?.roundToInt()
                    val windKmh = current.optDouble("wind_speed_10m", Double.NaN)
                        .takeIf { !it.isNaN() }?.roundToInt()
                    val wmoCode = current.optInt("weather_code", 1)

                    WeatherInfo(
                        id = "current",
                        cityName = area.cityName,
                        tempC = tempC,
                        feelsLikeC = feelsLikeC,
                        description = mapWmoCodeToVietnamese(wmoCode),
                        humidityPercent = humidity,
                        windKmh = windKmh,
                        aqiLabel = area.sourceLabel
                    )
                }
            }
        }

    private suspend fun resolveDeviceLocation(context: Context): ResolvedArea? {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null

        val loc = getBestLastKnownLocation(context) ?: return null
        val geocodedName = reverseGeocodeCity(context, loc.latitude, loc.longitude)
        val cityName = geocodedName
            ?: resolveIpGeolocation()?.cityName
            ?: "Khu vực hiện tại"
        return ResolvedArea(
            lat = loc.latitude,
            lon = loc.longitude,
            cityName = cityName,
            sourceLabel = "Vị trí thiết bị • Open-Meteo"
        )
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        return providers.mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    private suspend fun reverseGeocodeCity(context: Context, lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale("vi", "VN"))
        val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(3000L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
        }
        val raw = address?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        return raw?.takeIf { it.isNotBlank() }?.let(::normalizeLocationName)
    }

    private fun resolveIpGeolocation(): ResolvedArea? {
        return fetchIpWhoIs() ?: fetchGeoJs() ?: fetchIpInfo()
    }

    private fun fetchIpWhoIs(): ResolvedArea? = runCatching {
        client.newCall(Request.Builder().url("https://ipwho.is/").build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val json = JSONObject(resp.body?.string() ?: return@use null)
            if (!json.optBoolean("success", false)) return@use null
            val lat = json.optDouble("latitude", Double.NaN)
            val lon = json.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) return@use null
            val rawName = json.optString("city").ifBlank { json.optString("region") }
            val cityName = if (rawName.isNotBlank()) normalizeLocationName(rawName) else "Khu vực hiện tại"
            ResolvedArea(lat, lon, cityName, "Khu vực hiện tại • Open-Meteo")
        }
    }.getOrNull()

    private fun fetchGeoJs(): ResolvedArea? = runCatching {
        client.newCall(Request.Builder().url("https://get.geojs.io/v1/ip/geo.json").build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val json = JSONObject(resp.body?.string() ?: return@use null)
            val lat = json.optString("latitude").toDoubleOrNull() ?: return@use null
            val lon = json.optString("longitude").toDoubleOrNull() ?: return@use null
            val rawName = json.optString("city").ifBlank { json.optString("region") }
            val cityName = if (rawName.isNotBlank()) normalizeLocationName(rawName) else "Khu vực hiện tại"
            ResolvedArea(lat, lon, cityName, "Khu vực hiện tại • Open-Meteo")
        }
    }.getOrNull()

    private fun fetchIpInfo(): ResolvedArea? = runCatching {
        client.newCall(Request.Builder().url("https://ipinfo.io/json").build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val json = JSONObject(resp.body?.string() ?: return@use null)
            val parts = json.optString("loc").split(",")
            if (parts.size != 2) return@use null
            val lat = parts[0].trim().toDoubleOrNull() ?: return@use null
            val lon = parts[1].trim().toDoubleOrNull() ?: return@use null
            val rawName = json.optString("city").ifBlank { json.optString("region") }
            val cityName = if (rawName.isNotBlank()) normalizeLocationName(rawName) else "Khu vực hiện tại"
            ResolvedArea(lat, lon, cityName, "Khu vực hiện tại • Open-Meteo")
        }
    }.getOrNull()

    private fun normalizeLocationName(raw: String): String {
        val cleaned = raw.trim()
        val lower = cleaned.lowercase(Locale.ROOT)
        return when {
            "ho chi minh" in lower -> "TP. Hồ Chí Minh"
            lower == "hanoi" || lower == "ha noi" || "hanoi" in lower -> "Hà Nội"
            "da nang" in lower -> "Đà Nẵng"
            "can tho" in lower -> "Cần Thơ"
            "hai phong" in lower -> "Hải Phòng"
            lower == "hue" || "thua thien hue" in lower -> "Huế"
            "da lat" in lower -> "Đà Lạt"
            "bien hoa" in lower -> "Biên Hòa"
            "binh duong" in lower || "thu dau mot" in lower -> "Bình Dương"
            "vung tau" in lower || "ba ria" in lower -> "Vũng Tàu"
            "nha trang" in lower -> "Nha Trang"
            "khanh hoa" in lower -> "Khánh Hòa"
            "quy nhon" in lower -> "Quy Nhơn"
            "thanh hoa" in lower -> "Thanh Hóa"
            "thai nguyen" in lower -> "Thái Nguyên"
            "bac ninh" in lower -> "Bắc Ninh"
            "ha long" in lower -> "Hạ Long"
            "quang ninh" in lower -> "Quảng Ninh"
            "nghe an" in lower || lower == "vinh" -> "Nghệ An"
            "quang nam" in lower || "tam ky" in lower || "hoi an" in lower -> "Quảng Nam"
            "dong nai" in lower -> "Đồng Nai"
            "lam dong" in lower -> "Lâm Đồng"
            "dak lak" in lower || "buon ma thuot" in lower -> "Đắk Lắk"
            "gia lai" in lower || "pleiku" in lower -> "Gia Lai"
            "kien giang" in lower || "rach gia" in lower || "phu quoc" in lower -> "Kiên Giang"
            else -> cleaned
        }
    }

    private fun mapWmoCodeToVietnamese(code: Int): String = when (code) {
        0 -> "Trời quang, nắng đẹp"
        1, 2 -> "Nắng nhẹ, ít mây"
        3 -> "Nhiều mây, dịu mát"
        45, 48 -> "Sương mù nhẹ"
        51, 53, 55, 56, 57 -> "Mưa phùn nhẹ"
        61, 63, 65, 66, 67 -> "Có mưa rào"
        71, 73, 75, 77 -> "Tuyết rơi nhẹ"
        80, 81, 82 -> "Mưa rào rải rác"
        85, 86 -> "Mưa tuyết rải rác"
        95, 96, 99 -> "Mưa dông, gió mạnh"
        else -> "Thời tiết ổn định"
    }
}
