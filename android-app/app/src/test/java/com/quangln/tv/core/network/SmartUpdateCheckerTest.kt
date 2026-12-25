package com.quangln.tv.core.network

import com.quangln.tv.core.data.AppVersionHistoryEntry
import com.quangln.tv.core.data.AppVersionInfo
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SmartUpdateCheckerTest {

    @Test
    fun singleVersionJumpIncludesFlavorSizeAndCleanedLabels() {
        val info = AppVersionInfo(
            versionCode = 35,
            versionName = "4.3.0",
            releasedAt = "2026-12-25",
            mobileSizeBytes = 46_000_000L,
            tvSizeBytes = 44_000_000L,
            releaseNotes = "Bản lớn AI 2.0",
            history = listOf(
                AppVersionHistoryEntry(
                    versionCode = 35,
                    versionName = "4.3.0",
                    date = "2026-12-25",
                    title = "AI Vietsub & Lồng tiếng 2.0",
                    category = "major",
                    highlights = listOf("Phân vai CAM++", "Dịch đa ngữ OPUS-MT"),
                    notes = "Nâng cấp lớn"
                )
            )
        )

        val mobileRes = AppUpdateChecker.buildUpdateResult(info, isTvFlavor = false, currentVersionCode = 34, currentVersionName = "4.2.26-mobile")
        assertTrue(mobileRes.hasUpdate)
        assertEquals("4.2.26", mobileRes.currentVersionName)
        assertEquals("4.3.0", mobileRes.latestVersionName)
        assertEquals(1, mobileRes.versionsBehind)
        assertEquals(1, mobileRes.pendingEntries.size)
        assertEquals(46_000_000L, mobileRes.estimatedApkBytes)
        assertTrue(mobileRes.summaryTags.contains("AI Vietsub & Lồng tiếng"))
        assertTrue(mobileRes.summaryTags.contains("Dịch Offline Đa ngữ"))

        val tvRes = AppUpdateChecker.buildUpdateResult(info, isTvFlavor = true, currentVersionCode = 34, currentVersionName = "v4.2.26-tv")
        assertEquals(44_000_000L, tvRes.estimatedApkBytes)
        assertEquals("4.2.26", tvRes.currentVersionName)
    }

    @Test
    fun multiVersionCumulativeJumpCollectsAllSkippedVersionsAndSynthesizesLegacyEntries() {
        val info = AppVersionInfo(
            versionCode = 35,
            versionName = "4.3.0",
            history = listOf(
                AppVersionHistoryEntry(versionCode = 35, versionName = "4.3.0", notes = "Bản lớn AI Vietsub 2.0: (1) CAM++ 5 giọng; (2) OPUS-MT đa ngôn ngữ."),
                AppVersionHistoryEntry(versionCode = 34, versionName = "4.2.26", notes = "Vietsub cảm xúc giảm trễ & Lồng tiếng ONNX"),
                AppVersionHistoryEntry(versionCode = 33, versionName = "4.2.25.3", notes = "Sửa lỗi logo IPTV 99,6% & chống HTTP 429"),
                AppVersionHistoryEntry(versionCode = 32, versionName = "4.2.25.2", notes = "Tối ưu dung lượng APK giảm 68%"),
                AppVersionHistoryEntry(versionCode = 31, versionName = "4.2.25.1", notes = "Hotfix: Sửa lỗi văng app khi khởi động"),
                AppVersionHistoryEntry(versionCode = 30, versionName = "4.2.24", notes = "Old already installed")
            )
        )

        val res = AppUpdateChecker.buildUpdateResult(info, isTvFlavor = false, currentVersionCode = 30, currentVersionName = "4.2.24")
        assertTrue(res.hasUpdate)
        assertEquals(5, res.versionsBehind)
        assertEquals(listOf(35, 34, 33, 32, 31), res.pendingEntries.map { it.versionCode })
        assertEquals("hotfix", res.pendingEntries.last().category)
        assertEquals("major", res.pendingEntries.first().category)
        assertTrue(res.pendingEntries.first().highlights.size >= 2)
        assertTrue(res.summaryTags.contains("Kho kênh & Logo"))
        assertTrue(res.summaryTags.contains("Sửa lỗi ổn định"))
    }

    @Test
    fun upToDateDeviceShowsNoUpdateAndFormatSizeWorks() {
        val info = AppVersionInfo(versionCode = 35, versionName = "4.3.0")
        val res = AppUpdateChecker.buildUpdateResult(info, isTvFlavor = false, currentVersionCode = 35, currentVersionName = "4.3.0-mobile")
        assertFalse(res.hasUpdate)
        assertEquals(0, res.versionsBehind)
        assertTrue(res.pendingEntries.isEmpty())

        assertEquals("", AppUpdateChecker.formatSizeMb(0L))
        assertEquals("44.5 MB", AppUpdateChecker.formatSizeMb((44.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun distVersionJsonIsValidStructuredAndClean() {
        val candidates = listOf(
            File("../pipeline/dist/version.json"),
            File("../../pipeline/dist/version.json"),
            File("pipeline/dist/version.json")
        )
        val file = candidates.firstOrNull { it.exists() } ?: error("Could not locate pipeline/dist/version.json")
        val raw = file.readText(Charsets.UTF_8)
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val info = json.decodeFromString<AppVersionInfo>(raw)
        assertTrue(info.versionCode >= 36)
        assertTrue(info.versionName.isNotBlank())
        assertTrue(info.history.isNotEmpty())
        assertEquals(info.versionCode, info.history.first().versionCode)
        assertEquals(info.versionName, info.history.first().versionName)
        assertTrue(info.history.first().highlights.isNotEmpty())

        val sensitive = listOf("livecamrips", "stripchat", "chaturbate", "bongacams", "camsoda", "cam4", "pornhub", "pornapi", "xnxx", "xvideos", "javhd")
        val lower = raw.lowercase()
        sensitive.forEach { bad ->
            assertFalse("Sensitive term found in version.json: $bad", bad in lower)
        }
    }
}
