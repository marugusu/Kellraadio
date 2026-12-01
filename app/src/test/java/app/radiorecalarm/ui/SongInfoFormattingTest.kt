package app.radiorecalarm.ui

import app.radiorecalarm.RadioStation
import app.radiorecalarm.SongAdditionalInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongInfoFormattingTest {

    @Test
    fun formatTrackDuration_handlesNullZeroMinutesAndHours() {
        assertNull(formatTrackDuration(null))
        assertNull(formatTrackDuration(0L))
        assertNull(formatTrackDuration(500L))
        assertEquals("3:42", formatTrackDuration(222_000L))
        assertEquals("1:05:09", formatTrackDuration(3_909_000L))
    }

    @Test
    fun buildTrackMetadataPills_formatsYearGenreTrackAndDuration() {
        val fullInfo = SongAdditionalInfo(
            year = "2017",
            genre = "Rock",
            trackNumber = 3,
            durationMs = 219_000L
        )
        assertEquals(listOf("2017", "Rock", "#3 • 3:39"), buildTrackMetadataPills(fullInfo))

        val durationOnly = SongAdditionalInfo(durationMs = 185_000L)
        assertEquals(listOf("3:05"), buildTrackMetadataPills(durationOnly))
    }

    @Test
    fun formatSourceLabel_combinesStationAndBitrate() {
        assertEquals("Retro FM • 128 kbps", formatSourceLabel("Retro FM", "128 kbps"))
        assertEquals("Retro FM", formatSourceLabel("Retro FM", ""))
        assertEquals("128 kbps", formatSourceLabel("", "128 kbps"))
        assertNull(formatSourceLabel("  ", ""))
    }

    @Test
    fun teaserTextBuilders_prioritizeAlbumAndMetadataSummary() {
        val infoWithMeta = SongAdditionalInfo(
            album = "Christmas Christmas",
            year = "2017",
            genre = "Rock",
            durationMs = 219_000L
        )
        assertEquals(
            "Christmas Christmas",
            buildTeaserPrimaryText(infoWithMeta, "CHEAP TRICK", "Merry Christmas Darlings")
        )
        assertEquals(
            "2017 • Rock • 3:39",
            buildTeaserSecondaryText(infoWithMeta, "CHEAP TRICK", "Merry Christmas Darlings", "Retro FM")
        )

        val infoAlbumOnly = SongAdditionalInfo(album = "Üle ilma")
        assertEquals(
            "Curly Strings – Kauges külas",
            buildTeaserSecondaryText(infoAlbumOnly, "Curly Strings", "Kauges külas", "Raadio Elmar")
        )
        assertEquals(
            "Curly Strings – Kauges külas",
            buildTeaserPrimaryText(null, "Curly Strings", "Kauges külas")
        )
        assertEquals(
            "Raadio Elmar",
            buildTeaserSecondaryText(null, "Curly Strings", "Kauges külas", "Raadio Elmar")
        )
    }

    @Test
    fun teaserFallbackTexts_handleTrackBroadcastLiveAndPausedWithoutExternalInfo() {
        // Track without external info
        assertEquals(
            "Curly Strings – Kauges külas",
            buildTeaserPrimaryText(
                info = null,
                artist = "Curly Strings",
                title = "Kauges külas",
                stationName = "Raadio Elmar"
            )
        )
        assertEquals(
            "Raadio Elmar • Mängib",
            buildTeaserSecondaryText(
                info = null,
                artist = "Curly Strings",
                title = "Kauges külas",
                stationName = "Raadio Elmar",
                playbackStatus = "Mängib"
            )
        )

        // Single-part broadcast (artist = show title, title = stationName)
        assertEquals(
            "Aktuaalne kaamera",
            buildTeaserPrimaryText(
                info = null,
                artist = "Aktuaalne kaamera",
                title = "Vikerraadio",
                stationName = "Vikerraadio"
            )
        )

        // Two-part broadcast
        assertEquals(
            "Stuudios on peaminister – Mirko Ojakivi, Arp Müller",
            buildTeaserPrimaryText(
                info = null,
                artist = "Stuudios on peaminister",
                title = "Mirko Ojakivi, Arp Müller",
                stationName = "Vikerraadio"
            )
        )

        // Generic live stream placeholder falls back to station name
        assertEquals(
            "Vikerraadio",
            buildTeaserPrimaryText(
                info = null,
                artist = "Otseeeter",
                title = "Vikerraadio",
                stationName = "Vikerraadio",
                liveBroadcastLabel = "Otseeeter"
            )
        )

        // Paused station with empty metadata and empty SongAdditionalInfo
        assertEquals(
            "Rock FM",
            buildTeaserPrimaryText(
                info = SongAdditionalInfo(),
                artist = "",
                title = "",
                stationName = "Rock FM"
            )
        )
        assertEquals(
            "Rock FM • Peatatud",
            buildTeaserSecondaryText(
                info = SongAdditionalInfo(),
                artist = "",
                title = "",
                stationName = "Rock FM",
                playbackStatus = "Peatatud"
            )
        )
    }

    @Test
    fun statusHelpers_formatAndResolvePlaybackStatusDeterministically() {
        assertEquals("Vikerraadio • Mängib", formatStationStatusLabel("Vikerraadio", "Mängib"))
        assertEquals("Vikerraadio", formatStationStatusLabel("Vikerraadio", "  "))
        assertEquals("Peatatud", formatStationStatusLabel("", "Peatatud"))
        assertNull(formatStationStatusLabel(" ", " "))

        assertEquals(
            "Laen...",
            resolveEffectivePlaybackStatus("Laen...", isPlaying = true, playingLabel = "Mängib", stoppedLabel = "Peatatud")
        )
        assertEquals(
            "Mängib",
            resolveEffectivePlaybackStatus("", isPlaying = true, playingLabel = "Mängib", stoppedLabel = "Peatatud")
        )
        assertEquals(
            "Peatatud",
            resolveEffectivePlaybackStatus("  ", isPlaying = false, playingLabel = "Mängib", stoppedLabel = "Peatatud")
        )

        val sampleStation = RadioStation(id = 1, name = "Vikerraadio", url = "https://example.com")
        assertEquals(false, hasSelectedOrActiveStation(null, ""))
        assertEquals(false, hasSelectedOrActiveStation(null, "   "))
        assertEquals(true, hasSelectedOrActiveStation(sampleStation, ""))
        assertEquals(true, hasSelectedOrActiveStation(null, "Vikerraadio"))
        assertEquals(true, hasSelectedOrActiveStation(sampleStation, "Vikerraadio"))
    }

    @Test
    fun buildLyricsWebSearchQuery_trimsBlankParts() {
        assertEquals("Anne Veski Viimne pilet lyrics", buildLyricsWebSearchQuery("Anne Veski", "Viimne pilet"))
        assertEquals("Viimne pilet lyrics", buildLyricsWebSearchQuery("", "Viimne pilet"))
    }
}
