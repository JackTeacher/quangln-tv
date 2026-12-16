package com.quangln.tv.core.data

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class EpgRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val xmltvDateFormat = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)

    suspend fun fetchXmltv(url: String): Result<Map<String, List<EpgProgram>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val xml = resp.body?.string().orEmpty()
                    parseXmltv(xml)
                }
            }
        }

    fun parseXmltv(xmlContent: String): Map<String, List<EpgProgram>> {
        val result = linkedMapOf<String, MutableList<EpgProgram>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlContent))

        var eventType = parser.eventType
        var currentChannel = ""
        var startMs = 0L
        var endMs = 0L
        var title = ""
        var desc = ""
        var inProgramme = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "programme" -> {
                            inProgramme = true
                            currentChannel = parser.getAttributeValue(null, "channel").orEmpty()
                            startMs = parseXmltvTime(parser.getAttributeValue(null, "start").orEmpty())
                            endMs = parseXmltvTime(parser.getAttributeValue(null, "stop").orEmpty())
                            title = ""
                            desc = ""
                        }
                        "title" -> if (inProgramme) title = parser.nextText().trim()
                        "desc" -> if (inProgramme) desc = parser.nextText().trim()
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "programme" && inProgramme) {
                        inProgramme = false
                        if (currentChannel.isNotBlank() && title.isNotBlank()) {
                            val list = result.getOrPut(currentChannel) { mutableListOf() }
                            list.add(
                                EpgProgram(
                                    channelId = currentChannel,
                                    title = title,
                                    description = desc,
                                    startTimeMs = startMs,
                                    endTimeMs = endMs,
                                    slotLabel = formatSlot(startMs, endMs),
                                    catchupSupported = false
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return result
    }

    fun buildDefaultTimeline(channels: List<Channel>): Map<String, List<EpgProgram>> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val currentHourStart = cal.timeInMillis

        val templates = mapOf(
            "vtv1" to listOf("Chuyển động 24h", "Thời sự Trưa", "Tài chính Kinh doanh & Thời sự", "Ký sự Việt Nam", "Thời sự Chiều"),
            "vtv2" to listOf("Sống khỏe mỗi ngày", "Khoa học & Đời sống", "Khám phá Công nghệ AI", "Bạn của nhà nông", "Thế giới Động vật"),
            "vtv3" to listOf("Vui sống mỗi ngày", "Phim truyện trưa", "Đường lên đỉnh Olympia", "Phim truyện chiều", "Gameshow Giải trí"),
            "vtvcantho" to listOf("Nhịp sống Đồng bằng", "Nông nghiệp 4.0", "Miền Tây hôm nay", "Ký sự Cửu Long", "Đờn ca tài tử"),
            "htv7" to listOf("Ăn sạch sống khỏe", "Bản tin trưa HTV", "2 Ngày 1 Đêm (Mở rộng)", "60 Giây chiều", "Phim truyền hình"),
            "htv9" to listOf("Sài Gòn buổi sáng", "Nhịp sống Sài Gòn", "Bản tin Đô thị Thông minh", "Chuyện phố phường", "Thời sự HTV9"),
            "htvsport" to listOf("Thể thao 365", "Tiền trận đấu", "LIVE: Vòng loại Bóng đá", "Bình luận sau trận", "Bản tin Thể thao"),
            "thvl1" to listOf("Ẩm thực Miền Tây", "Thời sự trưa", "Phim truyện: Duyên Kiếp", "Chuyện đời thường", "Cười xuyên Việt"),
            "antv" to listOf("An ninh 24h", "Nhận diện lừa đảo", "An ninh Toàn cảnh", "Hành trình phá án", "Camera 113"),
            "nhk" to listOf("Direct Talk", "NHK Newsline", "Japanology Plus", "Trails to Oishii Tokyo", "Science View"),
            "dw" to listOf("DW News", "Global 3000", "Shift - Tech & Digital", "Conflict Zone", "Arts Unveiled"),
            "bloomberg" to listOf("Daybreak Asia", "Bloomberg Open", "Bloomberg Markets: Asia", "Bloomberg Technology", "European Close")
        )

        val hourMs = 3_600_000L
        val output = linkedMapOf<String, List<EpgProgram>>()

        channels.forEach { ch ->
            val titles = templates[ch.id] ?: listOf(
                "${ch.name} — Bản tin sáng",
                "${ch.name} — Chương trình đặc biệt",
                "${ch.name} — Phát sóng trực tiếp",
                "${ch.name} — Chuyên đề chiều",
                "${ch.name} — Tổng hợp tối"
            )
            val programs = titles.mapIndexed { index, progTitle ->
                val offsetHours = index - 2
                val s = currentHourStart + offsetHours * hourMs
                val e = s + hourMs
                EpgProgram(
                    channelId = ch.id,
                    title = progTitle,
                    description = "Phát sóng trên ${ch.name} (${ch.group})",
                    startTimeMs = s,
                    endTimeMs = e,
                    slotLabel = formatSlot(s, e),
                    catchupSupported = ch.catchup
                )
            }
            output[ch.id] = programs
        }
        return output
    }

    private fun parseXmltvTime(raw: String): Long {
        if (raw.isBlank()) return 0L
        val normalized = if ("+" in raw || "-" in raw) raw else "$raw +0700"
        return runCatching { xmltvDateFormat.parse(normalized)?.time ?: 0L }.getOrDefault(0L)
    }

    private fun formatSlot(startMs: Long, endMs: Long): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        return "${fmt.format(startMs)} - ${fmt.format(endMs)}"
    }
}
