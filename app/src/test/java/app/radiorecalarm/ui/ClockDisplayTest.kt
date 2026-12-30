package app.radiorecalarm.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class ClockDisplayTest {

    @Test
    fun `formatTime formats 24-hour clock without seconds and with zero padding`() {
        val locale = Locale("et", "EE")
        val cases = listOf(
            LocalDateTime.of(2026, 12, 30, 0, 0, 45) to "00:00",
            LocalDateTime.of(2026, 12, 30, 9, 5, 12) to "09:05",
            LocalDateTime.of(2026, 12, 30, 14, 30, 59) to "14:30",
            LocalDateTime.of(2026, 12, 30, 23, 59, 1) to "23:59"
        )

        cases.forEach { (localDateTime, expected) ->
            val zoned = localDateTime.atZone(ZoneId.of("Europe/Tallinn"))
            val actual = ClockFormatter.formatTime(zoned, is24Hour = true, locale = locale)
            assertEquals(expected, actual)
            assertEquals("Expected HH:mm without seconds", 1, actual.count { it == ':' })
        }
    }

    @Test
    fun `formatTime formats 12-hour clock without seconds`() {
        val locale = Locale.US
        val cases = listOf(
            LocalDateTime.of(2026, 12, 30, 0, 0, 45) to "12:00 AM",
            LocalDateTime.of(2026, 12, 30, 9, 5, 12) to "9:05 AM",
            LocalDateTime.of(2026, 12, 30, 12, 0, 0) to "12:00 PM",
            LocalDateTime.of(2026, 12, 30, 14, 30, 59) to "2:30 PM",
            LocalDateTime.of(2026, 12, 30, 23, 59, 1) to "11:59 PM"
        )

        cases.forEach { (localDateTime, expected) ->
            val zoned = localDateTime.atZone(ZoneId.of("America/New_York"))
            val actual = ClockFormatter.formatTime(zoned, is24Hour = false, locale = locale)
            assertEquals(expected, actual)
            assertEquals("Expected h:mm a without seconds", 1, actual.count { it == ':' })
        }
    }

    @Test
    fun `format respects timezone offsets across UTC, Tallinn, and Seoul`() {
        // 2026-12-30 22:30:00 UTC
        val epochMillis = ZonedDateTime.of(2026, 12, 30, 22, 30, 0, 0, ZoneId.of("UTC"))
            .toInstant()
            .toEpochMilli()

        val utc = ClockFormatter.format(epochMillis, ZoneId.of("UTC"), is24Hour = true, locale = Locale.UK)
        val tallinn = ClockFormatter.format(epochMillis, ZoneId.of("Europe/Tallinn"), is24Hour = true, locale = Locale("et", "EE"))
        val seoul = ClockFormatter.format(epochMillis, ZoneId.of("Asia/Seoul"), is24Hour = true, locale = Locale.KOREA)

        assertEquals("22:30", utc.timeText)
        assertEquals("00:30", tallinn.timeText) // UTC+2 in winter -> next day (Dec 31)
        assertEquals("07:30", seoul.timeText)   // UTC+9 -> next day (Dec 31)
        assertTrue("Expected Dec 30 in UTC date: ${utc.dateText}", utc.dateText.contains("30"))
        assertTrue("Expected Dec 31 in Tallinn date: ${tallinn.dateText}", tallinn.dateText.contains("31"))
        assertTrue("Expected Dec 31 in Seoul date: ${seoul.dateText}", seoul.dateText.contains("31"))
    }

    @Test
    fun `formatDate formats locale fallback patterns and recovers from invalid android pattern`() {
        val dateTime = LocalDateTime.of(2026, 12, 30, 10, 15).atZone(ZoneId.of("Europe/Tallinn"))

        val etDate = ClockFormatter.formatDate(dateTime, Locale("et", "EE"))
        val usDate = ClockFormatter.formatDate(dateTime, Locale.US)
        val koDate = ClockFormatter.formatDate(dateTime, Locale.KOREA)

        assertTrue("Expected Estonian date containing 30: $etDate", etDate.contains("30"))
        assertTrue("Expected US date containing 30: $usDate", usDate.contains("30"))
        assertTrue("Expected Korean date containing 12월 and 30일: $koDate", koDate.contains("12월") && koDate.contains("30일"))

        val customPatternDate = ClockFormatter.formatDate(
            dateTime = dateTime,
            locale = Locale.US,
            androidDatePattern = "EEE, MMM d"
        )
        assertEquals("Wed, Dec 30", customPatternDate)

        // Invalid ICU pattern must safely fall back instead of throwing
        val fallbackDate = ClockFormatter.formatDate(
            dateTime = dateTime,
            locale = Locale.US,
            androidDatePattern = "invalid%%%pattern[[["
        )
        assertEquals("Wed, Dec 30", fallbackDate)
    }

    @Test
    fun `millisUntilNextMinute aligns strictly to next minute boundary`() {
        assertEquals(60_000L, ClockFormatter.millisUntilNextMinute(0L))
        assertEquals(59_999L, ClockFormatter.millisUntilNextMinute(1L))
        assertEquals(30_000L, ClockFormatter.millisUntilNextMinute(30_000L))
        assertEquals(1L, ClockFormatter.millisUntilNextMinute(59_999L))
        assertEquals(60_000L, ClockFormatter.millisUntilNextMinute(120_000L))

        val arbitrary = 1_767_083_400_000L + 17_250L
        assertEquals(42_750L, ClockFormatter.millisUntilNextMinute(arbitrary))
    }

    @Test
    fun `formatTime normalizes narrow and non-breaking spaces`() {
        val dateTime = LocalDateTime.of(2026, 12, 30, 9, 42).atZone(ZoneId.of("UTC"))
        val formatted = ClockFormatter.formatTime(dateTime, is24Hour = false, locale = Locale.US)

        assertFalse(formatted.contains('\u202F'))
        assertFalse(formatted.contains('\u00A0'))
    }

    @Test
    fun `formatTime respects ClockTimeFormat override and system delegation`() {
        val afternoon = LocalDateTime.of(2026, 12, 30, 14, 30).atZone(ZoneId.of("UTC"))
        val locale = Locale.US

        assertEquals(
            "14:30",
            ClockFormatter.formatTime(
                afternoon,
                is24Hour = ClockTimeFormat.HOUR_24.resolveIs24Hour(systemIs24Hour = false),
                locale = locale
            )
        )
        assertEquals(
            "2:30 PM",
            ClockFormatter.formatTime(
                afternoon,
                is24Hour = ClockTimeFormat.HOUR_12.resolveIs24Hour(systemIs24Hour = true),
                locale = locale
            )
        )
        assertEquals(
            "14:30",
            ClockFormatter.formatTime(
                afternoon,
                is24Hour = ClockTimeFormat.SYSTEM.resolveIs24Hour(systemIs24Hour = true),
                locale = locale
            )
        )
        assertEquals(
            "2:30 PM",
            ClockFormatter.formatTime(
                afternoon,
                is24Hour = ClockTimeFormat.SYSTEM.resolveIs24Hour(systemIs24Hour = false),
                locale = locale
            )
        )
    }

    @Test
    fun `resolveMainClockSizeTier selects appropriate tier for TV, tablet, and phone`() {
        assertEquals(
            MainClockSizeTier.TV,
            resolveMainClockSizeTier(isTvDevice = true, isLandscape = true, screenWidthDp = 960, screenHeightDp = 540)
        )
        assertEquals(
            MainClockSizeTier.MEDIUM,
            resolveMainClockSizeTier(isTvDevice = true, isLandscape = true, screenWidthDp = 800, screenHeightDp = 440)
        )
        assertEquals(
            MainClockSizeTier.MEDIUM,
            resolveMainClockSizeTier(isTvDevice = false, isLandscape = true, screenWidthDp = 1024, screenHeightDp = 640)
        )
        assertEquals(
            MainClockSizeTier.MEDIUM,
            resolveMainClockSizeTier(isTvDevice = false, isLandscape = false, screenWidthDp = 600, screenHeightDp = 960)
        )
        assertEquals(
            MainClockSizeTier.COMPACT,
            resolveMainClockSizeTier(isTvDevice = false, isLandscape = false, screenWidthDp = 412, screenHeightDp = 915)
        )
        assertEquals(
            MainClockSizeTier.COMPACT,
            resolveMainClockSizeTier(isTvDevice = false, isLandscape = true, screenWidthDp = 915, screenHeightDp = 412)
        )
    }

    @Test
    fun `resolveFullscreenTopBarClockTier selects appropriate tier for TV, wide, portrait, and recording`() {
        assertEquals(
            FullscreenTopBarClockTier.TV,
            resolveFullscreenTopBarClockTier(isTvDevice = true, screenWidthDp = 960, isRecording = false)
        )
        assertEquals(
            FullscreenTopBarClockTier.TV,
            resolveFullscreenTopBarClockTier(isTvDevice = true, screenWidthDp = 960, isRecording = true)
        )
        assertEquals(
            FullscreenTopBarClockTier.WIDE,
            resolveFullscreenTopBarClockTier(isTvDevice = false, screenWidthDp = 1280, isRecording = false)
        )
        assertEquals(
            FullscreenTopBarClockTier.WIDE,
            resolveFullscreenTopBarClockTier(isTvDevice = false, screenWidthDp = 1280, isRecording = true)
        )
        assertEquals(
            FullscreenTopBarClockTier.COMPACT,
            resolveFullscreenTopBarClockTier(isTvDevice = false, screenWidthDp = 390, isRecording = false)
        )
        assertEquals(
            FullscreenTopBarClockTier.COMPACT_DENSE,
            resolveFullscreenTopBarClockTier(isTvDevice = false, screenWidthDp = 360, isRecording = true)
        )
        assertEquals(
            FullscreenTopBarClockTier.COMPACT_DENSE,
            resolveFullscreenTopBarClockTier(isTvDevice = true, screenWidthDp = 400, isRecording = true)
        )
    }
}
