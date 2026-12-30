package com.quangln.tv.core.data

import com.quangln.tv.ui.shared.LunarCalendarUtil
import java.util.Calendar

/**
 * Pure JVM resolver for seasonal festive themes:
 * - Happy New Year 2027 (solar Dec 27 .. Jan 5)
 * - Tết Cổ Truyền Việt Nam 2027 — Xuân Đinh Mùi (lunar month 12 day 20 .. month 1 day 15)
 * - Giáng Sinh An Lành (solar Dec 15 .. Dec 26)
 */
object FestiveThemeResolver {

    const val TET_2027_SOLAR_DAY = 6
    const val TET_2027_SOLAR_MONTH = 2
    const val TET_2027_SOLAR_YEAR = 2027

    // Fixed UTC+7 holiday midnights for timezone-independent countdowns
    const val NEW_YEAR_2027_EPOCH_MS = 1_798_736_400_000L // 2027-01-01T00:00:00+07:00
    const val TET_2027_EPOCH_MS = 1_801_846_800_000L      // 2027-02-06T00:00:00+07:00
    const val CHRISTMAS_2026_EPOCH_MS = 1_798_131_600_000L // 2026-12-25T00:00:00+07:00

    data class FestiveCountdown(
        val isHolidayNow: Boolean,
        val days: Int = 0,
        val hours: Int = 0,
        val minutes: Int = 0,
        val seconds: Int = 0,
        val holidayLabel: String = ""
    )

    data class TetLuckyWish(
        val badge: String,
        val title: String,
        val message: String
    )

    val TET_LUCKY_WISHES: List<TetLuckyWish> = listOf(
        TetLuckyWish("PHÚC", "Vạn Sự Như Ý • Bình An", "Chúc gia đình năm Đinh Mùi 2027 sức khỏe dồi dào, niềm vui trọn vẹn mỗi ngày."),
        TetLuckyWish("LỘC", "Tấn Tài Tấn Lộc • Thịnh Vượng", "Mọi dự định hanh thông, công việc thăng hoa, lộc xuân gõ cửa quanh năm."),
        TetLuckyWish("THỌ", "Gia Đình Sum Vầy • Hạnh Phúc", "Tết ấm áp bên người thân, tiếng cười rộn rã, trăm năm an khang."),
        TetLuckyWish("KHANG", "Xuân Đinh Mùi Rực Rỡ", "Khởi đầu mới tràn năng lượng, vạn dặm bình an, tận hưởng giải trí nét 4K."),
        TetLuckyWish("TÀI", "Khai Xuân Đắc Lộc", "Thuận buồm xuôi gió, tài lộc dồi dào, gặp nhiều may mắn bất ngờ."),
        TetLuckyWish("AN", "Tâm An Trí Sáng", "Bốn mùa tươi đẹp, lòng nhẹ an yên, trọn vẹn từng khoảnh khắc bên QUANGLN TV.")
    )

    fun targetEpochMs(theme: FestiveTheme): Long? = when (theme) {
        FestiveTheme.NEW_YEAR_2027 -> NEW_YEAR_2027_EPOCH_MS
        FestiveTheme.TET_2027 -> TET_2027_EPOCH_MS
        FestiveTheme.CHRISTMAS -> CHRISTMAS_2026_EPOCH_MS
        else -> null
    }

    fun computeCountdown(theme: FestiveTheme, nowEpochMs: Long): FestiveCountdown {
        val target = targetEpochMs(theme) ?: return FestiveCountdown(isHolidayNow = true)
        val diff = target - nowEpochMs
        if (diff <= 0L) {
            val label = when (theme) {
                FestiveTheme.CHRISTMAS -> "Đang trong mùa Giáng Sinh An Lành"
                FestiveTheme.TET_2027 -> "Chúc Mừng Năm Mới • Tết Đinh Mùi"
                else -> "Chúc Mừng Năm Mới 2027 Rực Rỡ"
            }
            return FestiveCountdown(isHolidayNow = true, holidayLabel = label)
        }
        val totalSec = diff / 1000L
        val days = (totalSec / 86_400L).toInt()
        val hours = ((totalSec % 86_400L) / 3_600L).toInt()
        val minutes = ((totalSec % 3_600L) / 60L).toInt()
        val seconds = (totalSec % 60L).toInt()
        return FestiveCountdown(
            isHolidayNow = false,
            days = days,
            hours = hours,
            minutes = minutes,
            seconds = seconds
        )
    }

    fun stageTag(theme: FestiveTheme): String = when (theme) {
        FestiveTheme.NEW_YEAR_2027 -> "ĐÊM GALA GIAO THỪA"
        FestiveTheme.TET_2027 -> "XUÂN ĐINH MÙI • 06/02"
        FestiveTheme.CHRISTMAS -> "MERRY CHRISTMAS"
        else -> ""
    }

    fun shortBannerTitle(theme: FestiveTheme): String = when (theme) {
        FestiveTheme.NEW_YEAR_2027 -> "Happy New Year 2027"
        FestiveTheme.TET_2027 -> "Tết Cổ Truyền 2027"
        FestiveTheme.CHRISTMAS -> "Giáng Sinh An Lành"
        else -> ""
    }

    fun shortBannerSubtitle(theme: FestiveTheme): String = when (theme) {
        FestiveTheme.NEW_YEAR_2027 -> "Pháo hoa rực sáng • Khởi đầu thịnh vượng"
        FestiveTheme.TET_2027 -> "Trống đồng • Mai đào • An Khang Thịnh Vượng"
        FestiveTheme.CHRISTMAS -> "Cực quang Bắc Âu • Ấm áp bên gia đình"
        else -> ""
    }

    fun actionShortLabel(theme: FestiveTheme): String = when (theme) {
        FestiveTheme.NEW_YEAR_2027 -> "Bắn pháo hoa"
        FestiveTheme.TET_2027 -> "Rút lì xì"
        FestiveTheme.CHRISTMAS -> "Lắc cầu tuyết"
        else -> ""
    }

    private val VISUAL_EFFECT_CRASH_MARKERS = listOf(
        "RuntimeShader",
        "Festive",
        "Haze",
        "Lottie",
        "Konfetti",
        "ShaderBrush",
        "RenderNode",
        "GoogleFont"
    )

    fun isVisualEffectCrashTrace(trace: String?): Boolean {
        if (trace.isNullOrBlank()) return false
        return VISUAL_EFFECT_CRASH_MARKERS.any { marker ->
            trace.contains(marker, ignoreCase = true)
        }
    }

    fun resolve(
        selected: FestiveTheme,
        solarDay: Int,
        solarMonth: Int,
        solarYear: Int
    ): FestiveTheme {
        if (selected != FestiveTheme.AUTO) return selected
        if (solarMonth == 12 && solarDay in 15..26) return FestiveTheme.CHRISTMAS
        if ((solarMonth == 12 && solarDay >= 27) || (solarMonth == 1 && solarDay <= 5)) {
            return FestiveTheme.NEW_YEAR_2027
        }
        val lunar = LunarCalendarUtil.convertSolarToLunar(solarDay, solarMonth, solarYear)
        if ((lunar.month == 12 && lunar.day >= 20) || (lunar.month == 1 && lunar.day <= 15)) {
            return FestiveTheme.TET_2027
        }
        return FestiveTheme.NONE
    }

    fun resolveToday(selected: FestiveTheme): FestiveTheme {
        val cal = Calendar.getInstance()
        return resolve(
            selected = selected,
            solarDay = cal.get(Calendar.DAY_OF_MONTH),
            solarMonth = cal.get(Calendar.MONTH) + 1,
            solarYear = cal.get(Calendar.YEAR)
        )
    }

    fun daysUntilSolarDate(
        fromDay: Int,
        fromMonth: Int,
        fromYear: Int,
        targetDay: Int,
        targetMonth: Int,
        targetYear: Int
    ): Int = julianDay(targetDay, targetMonth, targetYear) - julianDay(fromDay, fromMonth, fromYear)

    private fun julianDay(dd: Int, mm: Int, yy: Int): Int {
        val a = (14 - mm) / 12
        val y = yy + 4800 - a
        val m = mm + 12 * a - 3
        return dd + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    fun bannerTitle(theme: FestiveTheme): String = when (theme) {
        FestiveTheme.NEW_YEAR_2027 -> "Happy New Year 2027"
        FestiveTheme.TET_2027 -> "Chúc Mừng Năm Mới • Tết Đinh Mùi 2027"
        FestiveTheme.CHRISTMAS -> "Giáng Sinh An Lành • Merry Christmas"
        else -> ""
    }

    fun bannerSubtitle(
        theme: FestiveTheme,
        solarDay: Int,
        solarMonth: Int,
        solarYear: Int
    ): String = when (theme) {
        FestiveTheme.NEW_YEAR_2027 -> {
            val days = daysUntilSolarDate(solarDay, solarMonth, solarYear, 1, 1, 2027)
            when {
                days > 0 -> "Đếm ngược Giao thừa 2027 • Còn $days ngày"
                solarYear == 2027 && solarMonth == 1 && solarDay in 1..5 ->
                    "Chúc Mừng Năm Mới 2027 • An Khang & Rực Rỡ"
                else -> "Chào Năm Mới 2027 • Khởi Đầu Thịnh Vượng"
            }
        }
        FestiveTheme.TET_2027 -> {
            val lunar = LunarCalendarUtil.convertSolarToLunar(solarDay, solarMonth, solarYear)
            val days = daysUntilSolarDate(
                solarDay,
                solarMonth,
                solarYear,
                TET_2027_SOLAR_DAY,
                TET_2027_SOLAR_MONTH,
                TET_2027_SOLAR_YEAR
            )
            when {
                lunar.month == 1 && lunar.day in 1..10 ->
                    "Mùng ${lunar.day} Tết Đinh Mùi • An Khang Thịnh Vượng"
                days in 1..45 ->
                    "Đếm ngược Tết Đinh Mùi 2027 • Còn $days ngày"
                else ->
                    "Xuân Đinh Mùi 2027 • Vạn Sự Như Ý • Gia Đình Sum Vầy"
            }
        }
        FestiveTheme.CHRISTMAS -> {
            when {
                solarMonth == 12 && solarDay in 24..25 ->
                    "Đêm Giáng Sinh An Lành • Ấm Áp Yêu Thương"
                solarMonth == 12 && solarDay in 1..23 ->
                    "Đếm ngược Giáng Sinh • Còn ${25 - solarDay} ngày"
                else ->
                    "Giáng Sinh An Lành • Bình An & Hạnh Phúc"
            }
        }
        else -> ""
    }

    fun bannerSubtitleToday(theme: FestiveTheme): String {
        val cal = Calendar.getInstance()
        return bannerSubtitle(
            theme = theme,
            solarDay = cal.get(Calendar.DAY_OF_MONTH),
            solarMonth = cal.get(Calendar.MONTH) + 1,
            solarYear = cal.get(Calendar.YEAR)
        )
    }

    fun splashTagline(theme: FestiveTheme): String = when (theme) {
        FestiveTheme.NEW_YEAR_2027 -> "Happy New Year 2027 • An Khang & Rực Rỡ"
        FestiveTheme.TET_2027 -> "Xuân Đinh Mùi 2027 • Vạn Sự Như Ý"
        FestiveTheme.CHRISTMAS -> "Giáng Sinh An Lành • Ấm Áp Yêu Thương"
        else -> "Xem mọi lúc, mọi nơi"
    }

    fun greetingPrefix(theme: FestiveTheme, defaultGreeting: String): String = when (theme) {
        FestiveTheme.NEW_YEAR_2027 -> "Chúc mừng năm mới 2027"
        FestiveTheme.TET_2027 -> "Chúc Xuân Đinh Mùi"
        FestiveTheme.CHRISTMAS -> "Giáng Sinh an lành"
        else -> defaultGreeting
    }
}
