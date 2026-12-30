package com.quangln.tv.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FestiveThemeEngineTest {

    @Test
    fun fromIdParsesKnownIdsAndFallsBackToNone() {
        assertEquals(FestiveTheme.NONE, FestiveTheme.fromId("none"))
        assertEquals(FestiveTheme.AUTO, FestiveTheme.fromId("AUTO"))
        assertEquals(FestiveTheme.NEW_YEAR_2027, FestiveTheme.fromId("new_year_2027"))
        assertEquals(FestiveTheme.TET_2027, FestiveTheme.fromId("tet_2027"))
        assertEquals(FestiveTheme.CHRISTMAS, FestiveTheme.fromId("christmas"))
        assertEquals(FestiveTheme.NONE, FestiveTheme.fromId("unknown_theme"))
    }

    @Test
    fun explicitSelectionAlwaysWinsRegardlessOfDate() {
        assertEquals(FestiveTheme.TET_2027, FestiveThemeResolver.resolve(FestiveTheme.TET_2027, 25, 12, 2026))
        assertEquals(FestiveTheme.CHRISTMAS, FestiveThemeResolver.resolve(FestiveTheme.CHRISTMAS, 6, 2, 2027))
        assertEquals(FestiveTheme.NEW_YEAR_2027, FestiveThemeResolver.resolve(FestiveTheme.NEW_YEAR_2027, 15, 7, 2027))
        assertEquals(FestiveTheme.NONE, FestiveThemeResolver.resolve(FestiveTheme.NONE, 30, 12, 2026))
    }

    @Test
    fun autoModeResolvesChristmasNewYearTet2027AndRegularDays() {
        assertEquals(FestiveTheme.CHRISTMAS, FestiveThemeResolver.resolve(FestiveTheme.AUTO, 24, 12, 2026))
        assertEquals(FestiveTheme.NEW_YEAR_2027, FestiveThemeResolver.resolve(FestiveTheme.AUTO, 30, 12, 2026))
        assertEquals(FestiveTheme.NEW_YEAR_2027, FestiveThemeResolver.resolve(FestiveTheme.AUTO, 1, 1, 2027))
        // Lunar 12/21 of Bính Ngọ -> 28/01/2027
        assertEquals(FestiveTheme.TET_2027, FestiveThemeResolver.resolve(FestiveTheme.AUTO, 28, 1, 2027))
        // Mùng 1 Tết Đinh Mùi -> 06/02/2027
        assertEquals(FestiveTheme.TET_2027, FestiveThemeResolver.resolve(FestiveTheme.AUTO, 6, 2, 2027))
        // Rằm tháng Giêng Đinh Mùi -> 20/02/2027
        assertEquals(FestiveTheme.TET_2027, FestiveThemeResolver.resolve(FestiveTheme.AUTO, 20, 2, 2027))
        // Ordinary summer day
        assertEquals(FestiveTheme.NONE, FestiveThemeResolver.resolve(FestiveTheme.AUTO, 15, 7, 2027))
    }

    @Test
    fun bannerSubtitlesShowCountdownsAndHolidayGreetings() {
        assertTrue(
            FestiveThemeResolver.bannerSubtitle(FestiveTheme.NEW_YEAR_2027, 30, 12, 2026)
                .contains("Còn 2 ngày")
        )
        assertTrue(
            FestiveThemeResolver.bannerSubtitle(FestiveTheme.NEW_YEAR_2027, 1, 1, 2027)
                .contains("Chúc Mừng Năm Mới 2027")
        )
        assertTrue(
            FestiveThemeResolver.bannerSubtitle(FestiveTheme.TET_2027, 6, 2, 2027)
                .contains("Mùng 1 Tết Đinh Mùi")
        )
        assertTrue(
            FestiveThemeResolver.bannerSubtitle(FestiveTheme.TET_2027, 27, 1, 2027)
                .contains("Còn 10 ngày")
        )
        assertTrue(
            FestiveThemeResolver.bannerSubtitle(FestiveTheme.CHRISTMAS, 20, 12, 2026)
                .contains("Còn 5 ngày")
        )
        assertTrue(
            FestiveThemeResolver.bannerSubtitle(FestiveTheme.CHRISTMAS, 25, 12, 2026)
                .contains("Đêm Giáng Sinh An Lành")
        )
    }
}
