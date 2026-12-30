package app.radiorecalarm.ui

import app.radiorecalarm.CuratedStationScope
import app.radiorecalarm.RadioStation
import app.radiorecalarm.SongAdditionalInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FullscreenPlayerContractTest {

    @Test
    fun `buildRadioFullscreenPlaybackState maps live radio controls and timers`() {
        val station1 = RadioStation(
            id = 1,
            name = "Vikerraadio",
            url = "https://stream/viker",
            isFavorite = true
        )
        val station2 = RadioStation(
            id = 2,
            name = "Raadio 2",
            url = "https://stream/r2",
            isFavorite = true
        )
        val state = MainUiState(
            isPlaying = true,
            playerStatus = "Mängib",
            bitrate = "128 kbps",
            activeStationName = "Vikerraadio",
            activeStreamUrl = "https://stream/viker",
            selectedStationId = 1,
            stations = listOf(station1, station2),
            isRecording = true,
            recordingDuration = 83_000L,
            recordingCount = 2,
            sleepTimerRemaining = 905_000L
        )
        val alarmCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 30)
        }

        val playback = buildRadioFullscreenPlaybackState(
            state = state,
            selectedStation = station1,
            effectivePlayerStatus = "Mängib",
            alarmInfo = alarmCal.timeInMillis to "Vikerraadio",
            alarmDays = setOf(Calendar.MONDAY)
        )

        assertTrue(playback.isPlaying)
        assertTrue(playback.canPlayPause)
        assertTrue(playback.canSkipPrevious)
        assertTrue(playback.canSkipNext)
        assertNull(playback.seekState)

        assertNotNull(playback.recordingIndicator)
        assertEquals(83_000L, playback.recordingIndicator?.durationMs)
        assertEquals(2, playback.recordingIndicator?.savedCount)

        val radio = playback.radioControls
        assertNotNull(radio)
        assertTrue(radio!!.isFavorite)
        assertTrue(radio.canToggleFavorite)
        assertTrue(radio.isRecording)
        assertTrue(radio.canRecord)
        assertEquals(905_000L, radio.sleepTimerRemainingMs)
        assertTrue(radio.canOpenSleepTimer)
        assertEquals(alarmCal.timeInMillis, radio.nextAlarmTimeMillis)
        assertEquals("Vikerraadio", radio.nextAlarmStationName)
    }

    @Test
    fun `buildRadioFullscreenPlaybackState disables skip and record when stopped with single station`() {
        val singleStation = RadioStation(
            id = 1,
            name = "Vikerraadio",
            url = "https://stream/viker",
            isFavorite = false
        )
        val state = MainUiState(
            isPlaying = false,
            selectedStationId = 1,
            activeStationName = "Vikerraadio",
            activeStreamUrl = "https://stream/viker",
            stations = listOf(singleStation),
            selectedCategory = "All"
        )

        val playback = buildRadioFullscreenPlaybackState(
            state = state,
            selectedStation = singleStation,
            effectivePlayerStatus = "Peatatud",
            alarmInfo = null,
            alarmDays = emptySet()
        )

        assertFalse(playback.isPlaying)
        assertTrue(playback.canPlayPause)
        assertFalse(playback.canSkipPrevious)
        assertFalse(playback.canSkipNext)
        assertNull(playback.recordingIndicator)
        assertFalse(playback.radioControls!!.canRecord)
        assertFalse(playback.radioControls!!.canOpenSleepTimer)
        assertTrue(playback.radioControls!!.canOpenAlarm)
    }

    @Test
    fun `buildRadioFullscreenPlaybackState respects curatedStationsScope for skip and alarm`() {
        val eeStation = RadioStation(
            id = 1,
            name = "Vikerraadio",
            url = "https://stream/viker",
            countryCode = "EE"
        )
        val fiStation = RadioStation(
            id = 2,
            name = "Yle 1",
            url = "https://stream/yle1",
            countryCode = "FI"
        )
        val stateEmptyCountry = MainUiState(
            isPlaying = true,
            selectedStationId = 1,
            activeStationName = "Vikerraadio",
            activeStreamUrl = "https://stream/viker",
            stations = listOf(eeStation, fiStation),
            selectedCategory = "All",
            curatedStationsScope = CuratedStationScope.SingleCountry("LV")
        )

        val playbackEmpty = buildRadioFullscreenPlaybackState(
            state = stateEmptyCountry,
            selectedStation = eeStation,
            effectivePlayerStatus = "Mängib",
            alarmInfo = null,
            alarmDays = emptySet()
        )
        assertFalse(playbackEmpty.canSkipPrevious)
        assertFalse(playbackEmpty.canSkipNext)
        assertFalse(playbackEmpty.radioControls!!.canOpenAlarm)

        val stateSingleEe = stateEmptyCountry.copy(
            curatedStationsScope = CuratedStationScope.SingleCountry("EE")
        )
        val playbackSingleEe = buildRadioFullscreenPlaybackState(
            state = stateSingleEe,
            selectedStation = eeStation,
            effectivePlayerStatus = "Mängib",
            alarmInfo = null,
            alarmDays = emptySet()
        )
        assertFalse(playbackSingleEe.canSkipPrevious)
        assertFalse(playbackSingleEe.canSkipNext)
        assertTrue(playbackSingleEe.radioControls!!.canOpenAlarm)
    }

    @Test
    fun `buildRadioFullscreenPlaybackState respects single country Favorites vs Sections skip eligibility`() {
        val favStation = RadioStation(
            id = 1,
            name = "Vikerraadio",
            url = "https://stream/viker",
            countryCode = "EE",
            category = "ERR",
            isFavorite = true,
            favoriteOrder = 1
        )
        val nonFavStation = RadioStation(
            id = 2,
            name = "Raadio 2",
            url = "https://stream/r2",
            countryCode = "EE",
            category = "ERR",
            isFavorite = false
        )
        val baseState = MainUiState(
            isPlaying = true,
            selectedStationId = favStation.id,
            activeStationName = favStation.name,
            activeStreamUrl = favStation.url,
            stations = listOf(favStation, nonFavStation),
            curatedStationsScope = CuratedStationScope.SingleCountry("EE")
        )

        val favoritesMode = buildRadioFullscreenPlaybackState(
            state = baseState.copy(selectedCategory = "Favorites"),
            selectedStation = favStation,
            effectivePlayerStatus = "Mängib",
            alarmInfo = null,
            alarmDays = emptySet()
        )
        assertFalse(favoritesMode.canSkipPrevious)
        assertFalse(favoritesMode.canSkipNext)

        val sectionsMode = buildRadioFullscreenPlaybackState(
            state = baseState.copy(selectedCategory = "All"),
            selectedStation = favStation,
            effectivePlayerStatus = "Mängib",
            alarmInfo = null,
            alarmDays = emptySet()
        )
        assertTrue(sectionsMode.canSkipPrevious)
        assertTrue(sectionsMode.canSkipNext)
    }

    @Test
    fun `formatMmSsTimer formats zero and multi-minute durations`() {
        assertEquals("00:00", formatMmSsTimer(-500L))
        assertEquals("00:00", formatMmSsTimer(0L))
        assertEquals("01:23", formatMmSsTimer(83_000L))
        assertEquals("65:04", formatMmSsTimer((65 * 60 + 4) * 1000L))
    }

    @Test
    fun `formatFullscreenTopBarSubtitle joins status and bitrate cleanly`() {
        assertEquals("Mängib • 128 kbps", formatFullscreenTopBarSubtitle("128 kbps", "Mängib"))
        assertEquals("128 kbps", formatFullscreenTopBarSubtitle("128 kbps", ""))
        assertEquals("Peatatud", formatFullscreenTopBarSubtitle("", "Peatatud"))
        assertEquals("", formatFullscreenTopBarSubtitle("", ""))
    }

    @Test
    fun `formatNextAlarmClockLabel formats 24h clock time`() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 6)
            set(Calendar.MINUTE, 5)
        }
        assertEquals("06:05", formatNextAlarmClockLabel(cal.timeInMillis))
        assertNull(formatNextAlarmClockLabel(null))
    }

    @Test
    fun `resolveFullscreenActionVisibility shows all track actions when artist and title are identified`() {
        val trackWithoutExternalInfo = FullscreenPlayerMediaState(
            stationName = "Raadio Elmar",
            title = "Kauges külas",
            artist = "Curly Strings",
            info = SongAdditionalInfo(),
            showSpotifySaveButton = false
        )
        val visibility = resolveFullscreenActionVisibility(trackWithoutExternalInfo, liveBroadcastLabel = "Otseeeter")
        assertEquals(FullscreenContentKind.TRACK, visibility.contentKind)
        assertTrue(visibility.showSpotify)
        assertFalse(visibility.showSpotifySave)
        assertTrue(visibility.showYouTube)
        assertTrue(visibility.showShare)
        assertTrue(visibility.showLyricsSection)

        val trackWithSpotify = trackWithoutExternalInfo.copy(showSpotifySaveButton = true)
        val visibilityWithSave = resolveFullscreenActionVisibility(trackWithSpotify, liveBroadcastLabel = "Otseeeter")
        assertTrue(visibilityWithSave.showSpotifySave)
    }

    @Test
    fun `resolveFullscreenActionVisibility hides Spotify YouTube and lyrics for broadcast and empty metadata`() {
        val cases = listOf(
            // Empty artist & station fallback title
            FullscreenPlayerMediaState(stationName = "Vikerraadio", title = "Vikerraadio", artist = ""),
            // Missing artist
            FullscreenPlayerMediaState(stationName = "Vikerraadio", title = "Hommikuprogramm", artist = "  "),
            // Missing title
            FullscreenPlayerMediaState(stationName = "Vikerraadio", title = "", artist = "Curly Strings"),
            // Generic live placeholder
            FullscreenPlayerMediaState(stationName = "Vikerraadio", title = "Vikerraadio", artist = "Otseeeter"),
            FullscreenPlayerMediaState(stationName = "BBC Radio 4", title = "BBC Radio 4", artist = "Live Stream"),
            // Single-part broadcast parsed with title == stationName
            FullscreenPlayerMediaState(stationName = "Vikerraadio", title = "Vikerraadio", artist = "Aktuaalne kaamera"),
            // Ignore terms (news / show pause / ad)
            FullscreenPlayerMediaState(stationName = "Vikerraadio", title = "Uudised", artist = "ERR"),
            FullscreenPlayerMediaState(stationName = "Klassikaraadio", title = "Saatepaus", artist = "Klassika")
        )

        for (mediaState in cases) {
            val visibility = resolveFullscreenActionVisibility(
                mediaState = mediaState.copy(showSpotifySaveButton = true),
                liveBroadcastLabel = "Otseeeter"
            )
            assertEquals(FullscreenContentKind.BROADCAST, visibility.contentKind)
            assertFalse(visibility.showSpotify)
            assertFalse(visibility.showSpotifySave)
            assertFalse(visibility.showYouTube)
            assertTrue(visibility.showShare)
            assertFalse(visibility.showLyricsSection)
        }
    }

    @Test
    fun `resolveFullscreenIdentityDisplay formats track, single-part broadcast, and empty metadata cleanly`() {
        val track = FullscreenPlayerMediaState(
            stationName = "Raadio Elmar",
            title = "Kauges külas",
            artist = "Curly Strings",
            info = SongAdditionalInfo(album = "Üle ilma")
        )
        val trackIdentity = resolveFullscreenIdentityDisplay(track, FullscreenContentKind.TRACK, "Otseeeter")
        assertEquals("Kauges külas", trackIdentity.primaryTitle)
        assertEquals("Curly Strings", trackIdentity.subtitle)
        assertEquals("Üle ilma", trackIdentity.album)

        val singlePartShow = FullscreenPlayerMediaState(
            stationName = "Vikerraadio",
            title = "Vikerraadio",
            artist = "Aktuaalne kaamera",
            info = SongAdditionalInfo(album = "Stale Album")
        )
        val showIdentity = resolveFullscreenIdentityDisplay(singlePartShow, FullscreenContentKind.BROADCAST, "Otseeeter")
        assertEquals("Aktuaalne kaamera", showIdentity.primaryTitle)
        assertEquals("", showIdentity.subtitle)
        assertNull(showIdentity.album)

        val emptyLive = FullscreenPlayerMediaState(
            stationName = "Vikerraadio",
            title = "Vikerraadio",
            artist = "Otseeeter"
        )
        val liveIdentity = resolveFullscreenIdentityDisplay(emptyLive, FullscreenContentKind.BROADCAST, "Otseeeter")
        assertEquals("Otseeeter", liveIdentity.primaryTitle)
        assertEquals("", liveIdentity.subtitle)
        assertNull(liveIdentity.album)

        val noLiveLabelFallback = resolveFullscreenIdentityDisplay(
            emptyLive,
            FullscreenContentKind.BROADCAST,
            ""
        )
        assertEquals("Vikerraadio", noLiveLabelFallback.primaryTitle)
        assertEquals("", noLiveLabelFallback.subtitle)
        assertNull(noLiveLabelFallback.album)

        val noStationFallback = FullscreenPlayerMediaState(
            stationName = "",
            title = "",
            artist = "Otseeeter"
        )
        val noStationIdentity = resolveFullscreenIdentityDisplay(
            noStationFallback,
            FullscreenContentKind.BROADCAST,
            "Otseeeter"
        )
        assertEquals("Otseeeter", noStationIdentity.primaryTitle)
        assertEquals("", noStationIdentity.subtitle)
        assertNull(noStationIdentity.album)
        assertNull(noStationIdentity.extra)
    }

    @Test
    fun `resolveFullscreenIdentityDisplay preserves non-duplicate extra line and filters duplicates`() {
        val trackWithExtra = FullscreenPlayerMediaState(
            stationName = "Klassikaraadio",
            title = "Sümfoonia nr 5",
            artist = "Ludwig van Beethoven",
            extra = "Eesti Riiklik Sümfooniaorkester • 1998",
            info = SongAdditionalInfo(album = "Beethoven Complete")
        )
        val trackIdentity = resolveFullscreenIdentityDisplay(trackWithExtra, FullscreenContentKind.TRACK, "Otseeeter")
        assertEquals("Eesti Riiklik Sümfooniaorkester • 1998", trackIdentity.extra)
        assertEquals("Beethoven Complete", trackIdentity.album)

        val duplicateAlbumExtra = trackWithExtra.copy(extra = "Beethoven Complete")
        assertNull(
            resolveFullscreenIdentityDisplay(duplicateAlbumExtra, FullscreenContentKind.TRACK, "Otseeeter").extra
        )

        val showWithExtra = FullscreenPlayerMediaState(
            stationName = "Vikerraadio",
            title = "Vikerraadio",
            artist = "Päevakaja",
            extra = "Uudistesaade"
        )
        val showIdentity = resolveFullscreenIdentityDisplay(showWithExtra, FullscreenContentKind.BROADCAST, "Otseeeter")
        assertEquals("Päevakaja", showIdentity.primaryTitle)
        assertEquals("Uudistesaade", showIdentity.extra)

        val ignoredStationExtra = showWithExtra.copy(extra = "Vikerraadio")
        assertNull(
            resolveFullscreenIdentityDisplay(ignoredStationExtra, FullscreenContentKind.BROADCAST, "Otseeeter").extra
        )
    }

    @Test
    fun `hasFullscreenMetadataPills ignores source info and checks track pills or search`() {
        assertFalse(
            hasFullscreenMetadataPills(
                info = SongAdditionalInfo(),
                isTrack = false,
                isFetchingInfo = true
            )
        )
        assertTrue(
            hasFullscreenMetadataPills(
                info = SongAdditionalInfo(),
                isTrack = true,
                isFetchingInfo = true
            )
        )
        assertTrue(
            hasFullscreenMetadataPills(
                info = SongAdditionalInfo(year = "2012"),
                isTrack = true,
                isFetchingInfo = false
            )
        )
        assertFalse(
            hasFullscreenMetadataPills(
                info = SongAdditionalInfo(),
                isTrack = true,
                isFetchingInfo = false
            )
        )
    }

    @Test
    fun `resolveFullscreenPortraitLayoutSpec keeps primary controls within compact and tall screens`() {
        val compactSpec = resolveFullscreenPortraitLayoutSpec(
            availableWidthDp = 360f,
            availableHeightDp = 500f,
            hasSeekBar = false,
            hasRadioControls = true
        )
        assertTrue(compactSpec.compact)
        assertTrue(compactSpec.actionButtonCompact)
        assertTrue(compactSpec.artworkSizeDp in 96f..220f)
        val compactControlsTotal = compactSpec.artworkSizeDp +
            compactSpec.identityAndPillsMinHeightDp + compactSpec.transportPlaySizeDp +
            compactSpec.radioTileMinHeightDp + 48f +
            compactSpec.topSpacerDp + compactSpec.identityGapDp + compactSpec.controlsGapDp * 3f
        assertTrue(
            "Expected compact primary player ($compactControlsTotal dp) to fit <= 500 dp",
            compactControlsTotal <= 500f
        )

        val tallSpec = resolveFullscreenPortraitLayoutSpec(
            availableWidthDp = 390f,
            availableHeightDp = 690f,
            hasSeekBar = false,
            hasRadioControls = true
        )
        assertFalse(tallSpec.compact)
        assertFalse(tallSpec.actionButtonCompact)
        assertTrue(tallSpec.artworkSizeDp > compactSpec.artworkSizeDp)
        assertTrue(tallSpec.identityAndPillsMinHeightDp > compactSpec.identityAndPillsMinHeightDp)
    }

    @Test
    fun `shouldUseFullWidthLandscapeTopBar switches cleanly at 480dp threshold`() {
        assertFalse(shouldUseFullWidthLandscapeTopBar(407))
        assertFalse(shouldUseFullWidthLandscapeTopBar(479))
        assertTrue(shouldUseFullWidthLandscapeTopBar(480))
        assertTrue(shouldUseFullWidthLandscapeTopBar(540))
        assertTrue(shouldUseFullWidthLandscapeTopBar(800))
    }

    @Test
    fun `formatCompactLandscapeStationHeader joins station, status, and bitrate`() {
        assertEquals(
            "Rock FM • Playing • 320 kbps",
            formatCompactLandscapeStationHeader("Rock FM", "320 kbps", "Playing")
        )
        assertEquals(
            "Vikerraadio • Peatatud",
            formatCompactLandscapeStationHeader("Vikerraadio", "", "Peatatud")
        )
        assertEquals(
            "Klassikaraadio",
            formatCompactLandscapeStationHeader("Klassikaraadio", "", "")
        )
    }

    @Test
    fun `resolveFullscreenLandscapeLayoutSpec adapts cleanly across phone, TV, and tablet`() {
        val phoneSpec = resolveFullscreenLandscapeLayoutSpec(
            availableWidthDp = 904f,
            availableHeightDp = 360f,
            showFullWidthTopBar = false
        )
        assertTrue(phoneSpec.compactHeight)
        assertFalse(phoneSpec.showFullWidthTopBar)
        assertTrue(
            "Expected large phone landscape artwork (${phoneSpec.artworkSizeDp} dp) >= 290 dp",
            phoneSpec.artworkSizeDp >= 290f
        )
        val phoneRightControlsTotal = 26f + phoneSpec.identityAndPillsMinHeightDp +
            phoneSpec.transportPlaySizeDp + phoneSpec.radioTileMinHeightDp + 44f +
            (phoneSpec.controlsGapDp * 4f) + (phoneSpec.verticalPaddingDp * 2f)
        assertTrue(
            "Expected phone right controls ($phoneRightControlsTotal dp) to fit <= 360 dp",
            phoneRightControlsTotal <= 360f
        )

        val tvSpec = resolveFullscreenLandscapeLayoutSpec(
            availableWidthDp = 960f,
            availableHeightDp = 470f,
            showFullWidthTopBar = true
        )
        assertFalse(tvSpec.compactHeight)
        assertTrue(tvSpec.showFullWidthTopBar)
        assertTrue(
            "Expected TV artwork (${tvSpec.artworkSizeDp} dp) >= 360 dp",
            tvSpec.artworkSizeDp >= 360f
        )

        val tabletSpec = resolveFullscreenLandscapeLayoutSpec(
            availableWidthDp = 1280f,
            availableHeightDp = 700f,
            showFullWidthTopBar = true
        )
        assertFalse(tabletSpec.compactHeight)
        assertTrue(tabletSpec.showFullWidthTopBar)
        assertTrue(
            "Expected tablet artwork (${tabletSpec.artworkSizeDp} dp) >= 450 dp",
            tabletSpec.artworkSizeDp in 450f..480f
        )
    }

    @Test
    fun `resolveFullscreenClockPlacement routes clock cleanly by setting and top bar mode`() {
        assertEquals(
            FullscreenClockPlacement.NONE,
            resolveFullscreenClockPlacement(showClock = false, useFullWidthTopBar = true)
        )
        assertEquals(
            FullscreenClockPlacement.NONE,
            resolveFullscreenClockPlacement(showClock = false, useFullWidthTopBar = false)
        )
        assertEquals(
            FullscreenClockPlacement.FULL_WIDTH_TOP_BAR,
            resolveFullscreenClockPlacement(showClock = true, useFullWidthTopBar = true)
        )
        assertEquals(
            FullscreenClockPlacement.COMPACT_LANDSCAPE_HEADER,
            resolveFullscreenClockPlacement(showClock = true, useFullWidthTopBar = false)
        )
    }

    @Test
    fun `resolveFullscreenTopBarCenterX centers when space permits and clamps cleanly without overlap`() {
        // Portrait clock-only: plenty of room -> dead center
        assertEquals(
            145,
            resolveFullscreenTopBarCenterX(
                totalWidth = 390,
                leadingWidth = 48,
                trailingWidth = 72,
                centerWidth = 100,
                gap = 8
            )
        )

        // TV/tablet clock + recording: dead center
        assertEquals(
            400,
            resolveFullscreenTopBarCenterX(
                totalWidth = 960,
                leadingWidth = 48,
                trailingWidth = 220,
                centerWidth = 160,
                gap = 12
            )
        )

        // Narrow portrait clock + recording: shifted left to avoid trailing cluster overlap
        val narrowX = resolveFullscreenTopBarCenterX(
            totalWidth = 360,
            leadingWidth = 48,
            trailingWidth = 160,
            centerWidth = 120,
            gap = 8
        )
        assertEquals(72, narrowX)
        assertTrue(narrowX >= 48 + 8)
        assertTrue(narrowX + 120 <= 360 - 160 - 8)

        // Extreme narrow width edge case: clamped to minX without throwing or going negative
        assertEquals(
            56,
            resolveFullscreenTopBarCenterX(
                totalWidth = 180,
                leadingWidth = 48,
                trailingWidth = 140,
                centerWidth = 80,
                gap = 8
            )
        )
    }

    @Test
    fun `layout specs depend solely on screen dimensions and stay stable per ADR-0012`() {
        val portraitA = resolveFullscreenPortraitLayoutSpec(390f, 700f, hasSeekBar = false, hasRadioControls = true)
        val portraitB = resolveFullscreenPortraitLayoutSpec(390f, 700f, hasSeekBar = false, hasRadioControls = true)
        assertEquals(portraitA, portraitB)

        val landscapeA = resolveFullscreenLandscapeLayoutSpec(960f, 470f, showFullWidthTopBar = true)
        val landscapeB = resolveFullscreenLandscapeLayoutSpec(960f, 470f, showFullWidthTopBar = true)
        assertEquals(landscapeA, landscapeB)
    }
}
