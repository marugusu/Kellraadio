package app.radiorecalarm.ui

import app.radiorecalarm.AppConfig
import app.radiorecalarm.RadioStation
import app.radiorecalarm.SongAdditionalInfo
import app.radiorecalarm.StationListFilter
import app.radiorecalarm.StationNavigationPolicy
import java.util.Calendar
import java.util.Locale

/**
 * Display-only media metadata and external-action state rendered by the Fullscreen Player shell.
 * Independent of whether playback comes from live radio or a local recording.
 */
data class FullscreenPlayerMediaState(
    val stationName: String,
    val stationIconUrl: String = "",
    val title: String,
    val artist: String,
    val extra: String = "",
    val bitrate: String = "",
    val streamUrl: String = "",
    val info: SongAdditionalInfo = SongAdditionalInfo(),
    val isFetchingInfo: Boolean = false,
    val isLoadingLyrics: Boolean = false,
    val showSpotifySaveButton: Boolean = false,
    val isSpotifyTrackSaved: Boolean = false,
    val isSpotifySaveInProgress: Boolean = false
)

/**
 * Optional seek progress model for bounded/seekable sources such as local recordings.
 * Null for live radio streams.
 */
data class FullscreenSeekState(
    val positionMs: Long,
    val durationMs: Long,
    val canSeek: Boolean = true
)

/**
 * Live recording indicator shown in the Fullscreen Player top bar when recording is active.
 */
data class FullscreenRecordingIndicatorState(
    val isRecording: Boolean,
    val durationMs: Long = 0L,
    val savedCount: Int = 0
)

/**
 * Live radio secondary controls state (Favorite, Record, Sleep Timer, Alarm).
 * Null when the Fullscreen Player shell is driven by a non-radio playback source.
 */
data class FullscreenRadioControlsState(
    val isFavorite: Boolean = false,
    val canToggleFavorite: Boolean = false,
    val isRecording: Boolean = false,
    val canRecord: Boolean = false,
    val isMutedRecording: Boolean = false,
    val sleepTimerRemainingMs: Long = 0L,
    val canOpenSleepTimer: Boolean = false,
    val nextAlarmTimeMillis: Long? = null,
    val nextAlarmStationName: String? = null,
    val nextAlarmDays: Set<Int> = emptySet(),
    val canOpenAlarm: Boolean = true
)

/**
 * Source-agnostic playback state for the Fullscreen Player shell.
 */
data class FullscreenPlaybackState(
    val isPlaying: Boolean,
    val playbackStatusLabel: String,
    val canPlayPause: Boolean = true,
    val canSkipPrevious: Boolean = false,
    val canSkipNext: Boolean = false,
    val seekState: FullscreenSeekState? = null,
    val recordingIndicator: FullscreenRecordingIndicatorState? = null,
    val radioControls: FullscreenRadioControlsState? = null
)

/**
 * Pluggable playback control contract decoupling the Fullscreen Player shell
 * from live radio vs recorded-file implementations.
 */
interface FullscreenPlaybackController {
    fun onPlayPause()
    fun onPrevious()
    fun onNext()
    fun onSeekTo(positionMs: Long) {}
    fun onToggleFavorite() {}
    fun onToggleRecording() {}
    fun onOpenSleepTimer() {}
    fun onOpenAlarm() {}
}

internal object NoOpFullscreenPlaybackController : FullscreenPlaybackController {
    override fun onPlayPause() = Unit
    override fun onPrevious() = Unit
    override fun onNext() = Unit
}

internal fun buildRadioFullscreenPlaybackState(
    state: MainUiState,
    selectedStation: RadioStation?,
    effectivePlayerStatus: String,
    alarmInfo: Pair<Long, String>?,
    alarmDays: Set<Int>
): FullscreenPlaybackState {
    val canSkip = StationNavigationPolicy.canSkipStation(
        allStations = state.stations,
        curatedScope = state.curatedStationsScope,
        selectedCategory = state.selectedCategory,
        selectedSubCategories = state.selectedSubCategories,
        currentStationId = state.selectedStationId,
        currentStationName = state.activeStationName,
        currentStreamUrl = state.activeStreamUrl
    )
    val hasVisibleStations = StationListFilter.visibleStations(
        state.stations,
        state.curatedStationsScope
    ).isNotEmpty()
    return FullscreenPlaybackState(
        isPlaying = state.isPlaying,
        playbackStatusLabel = effectivePlayerStatus,
        canPlayPause = state.isPlaying || state.isMutedRecording || selectedStation != null,
        canSkipPrevious = canSkip,
        canSkipNext = canSkip,
        seekState = null,
        recordingIndicator = if (state.isRecording) {
            FullscreenRecordingIndicatorState(
                isRecording = true,
                durationMs = state.recordingDuration,
                savedCount = state.recordingCount
            )
        } else {
            null
        },
        radioControls = FullscreenRadioControlsState(
            isFavorite = selectedStation?.isFavorite ?: false,
            canToggleFavorite = selectedStation != null,
            isRecording = state.isRecording,
            canRecord = (state.isPlaying && selectedStation != null) || state.isRecording,
            isMutedRecording = state.isMutedRecording,
            sleepTimerRemainingMs = state.sleepTimerRemaining,
            canOpenSleepTimer = state.isPlaying || state.isMutedRecording || state.sleepTimerRemaining > 0L,
            nextAlarmTimeMillis = alarmInfo?.first,
            nextAlarmStationName = alarmInfo?.second,
            nextAlarmDays = alarmDays,
            canOpenAlarm = hasVisibleStations || alarmInfo != null
        )
    )
}

internal fun formatMmSsTimer(durationMs: Long): String {
    val safeSeconds = (durationMs.coerceAtLeast(0L)) / 1000L
    val minutes = safeSeconds / 60L
    val seconds = safeSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

internal fun formatFullscreenTopBarSubtitle(
    bitrate: String,
    playbackStatus: String
): String {
    val cleanBitrate = bitrate.trim()
    val cleanStatus = playbackStatus.trim()
    return when {
        cleanStatus.isNotEmpty() && cleanBitrate.isNotEmpty() -> "$cleanStatus • $cleanBitrate"
        cleanBitrate.isNotEmpty() -> cleanBitrate
        cleanStatus.isNotEmpty() -> cleanStatus
        else -> ""
    }
}

internal fun formatNextAlarmClockLabel(alarmTimeMillis: Long?): String? {
    if (alarmTimeMillis == null) return null
    val cal = Calendar.getInstance().apply { timeInMillis = alarmTimeMillis }
    return String.format(
        Locale.US,
        "%02d:%02d",
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE)
    )
}

internal enum class FullscreenContentKind {
    TRACK,
    BROADCAST
}

internal data class FullscreenActionVisibility(
    val contentKind: FullscreenContentKind,
    val showSpotify: Boolean,
    val showSpotifySave: Boolean,
    val showYouTube: Boolean,
    val showShare: Boolean,
    val showLyricsSection: Boolean
)

internal data class FullscreenIdentityDisplay(
    val primaryTitle: String,
    val subtitle: String,
    val extra: String? = null,
    val album: String?
)

internal data class FullscreenPortraitLayoutSpec(
    val compact: Boolean,
    val artworkSizeDp: Float,
    val topSpacerDp: Float,
    val identityGapDp: Float,
    val identityAndPillsMinHeightDp: Float,
    val pillsGapDp: Float,
    val controlsGapDp: Float,
    val transportPlaySizeDp: Float,
    val transportSkipSizeDp: Float,
    val radioTileMinHeightDp: Float,
    val actionButtonCompact: Boolean
)

internal data class FullscreenLandscapeLayoutSpec(
    val compactHeight: Boolean,
    val showFullWidthTopBar: Boolean,
    val artworkSizeDp: Float,
    val identityAndPillsMinHeightDp: Float,
    val pillsGapDp: Float,
    val controlsGapDp: Float,
    val transportPlaySizeDp: Float,
    val transportSkipSizeDp: Float,
    val radioTileMinHeightDp: Float,
    val horizontalPaddingDp: Float,
    val verticalPaddingDp: Float,
    val columnGapDp: Float
)

/**
 * Classifies live media metadata as an identified [FullscreenContentKind.TRACK] only when both
 * artist and title are distinct, non-placeholder music metadata; otherwise [FullscreenContentKind.BROADCAST].
 */
internal fun resolveFullscreenContentKind(
    artist: String,
    title: String,
    stationName: String,
    liveBroadcastLabel: String = ""
): FullscreenContentKind {
    val cleanArtist = artist.trim()
    val cleanTitle = title.trim()
    val cleanStation = stationName.trim()

    if (cleanArtist.isEmpty() || cleanTitle.isEmpty()) {
        return FullscreenContentKind.BROADCAST
    }
    if (isGenericLivePlaceholder(cleanArtist, liveBroadcastLabel) ||
        isGenericLivePlaceholder(cleanTitle, liveBroadcastLabel)
    ) {
        return FullscreenContentKind.BROADCAST
    }
    if (cleanStation.isNotEmpty() && (
            cleanArtist.equals(cleanStation, ignoreCase = true) ||
                cleanTitle.equals(cleanStation, ignoreCase = true)
            )
    ) {
        return FullscreenContentKind.BROADCAST
    }
    val hasIgnoredTerm = AppConfig.Metadata.IGNORE_TERMS.any { term ->
        cleanTitle.contains(term, ignoreCase = true) || cleanArtist.contains(term, ignoreCase = true)
    }
    if (hasIgnoredTerm) {
        return FullscreenContentKind.BROADCAST
    }
    return FullscreenContentKind.TRACK
}

internal fun resolveFullscreenActionVisibility(
    mediaState: FullscreenPlayerMediaState,
    liveBroadcastLabel: String = ""
): FullscreenActionVisibility {
    val contentKind = resolveFullscreenContentKind(
        artist = mediaState.artist,
        title = mediaState.title,
        stationName = mediaState.stationName,
        liveBroadcastLabel = liveBroadcastLabel
    )
    val isTrack = contentKind == FullscreenContentKind.TRACK
    return FullscreenActionVisibility(
        contentKind = contentKind,
        showSpotify = isTrack,
        showSpotifySave = isTrack && mediaState.showSpotifySaveButton,
        showYouTube = isTrack,
        showShare = true,
        showLyricsSection = isTrack
    )
}

internal fun hasFullscreenMetadataPills(
    info: SongAdditionalInfo,
    isTrack: Boolean,
    isFetchingInfo: Boolean
): Boolean = buildTrackMetadataPills(info).isNotEmpty() || (isTrack && isFetchingInfo)

internal fun resolveFullscreenIdentityDisplay(
    mediaState: FullscreenPlayerMediaState,
    contentKind: FullscreenContentKind,
    liveBroadcastLabel: String = ""
): FullscreenIdentityDisplay {
    val cleanStation = mediaState.stationName.trim()
    val cleanArtist = mediaState.artist.trim()
    val cleanTitle = mediaState.title.trim()
    val cleanExtra = mediaState.extra.trim()
    val resolvedExtra = cleanExtra.takeIf { candidate ->
        candidate.isNotEmpty() &&
            !isGenericLivePlaceholder(candidate, liveBroadcastLabel) &&
            !candidate.equals(cleanStation, ignoreCase = true)
    }

    if (contentKind == FullscreenContentKind.TRACK) {
        val primaryTitle = cleanTitle.ifEmpty { cleanStation }
        val resolvedAlbum = mediaState.info.album?.trim()?.takeIf { it.isNotEmpty() }
        val effectiveExtra = resolvedExtra?.takeUnless { candidate ->
            candidate.equals(primaryTitle, ignoreCase = true) ||
                candidate.equals(cleanArtist, ignoreCase = true) ||
                (resolvedAlbum != null && candidate.equals(resolvedAlbum, ignoreCase = true))
        }
        return FullscreenIdentityDisplay(
            primaryTitle = primaryTitle,
            subtitle = cleanArtist,
            extra = effectiveExtra,
            album = resolvedAlbum
        )
    }

    val artistIsMeaningful = cleanArtist.isNotEmpty() &&
        !isGenericLivePlaceholder(cleanArtist, liveBroadcastLabel) &&
        !cleanArtist.equals(cleanStation, ignoreCase = true)
    val titleIsMeaningful = cleanTitle.isNotEmpty() &&
        !isGenericLivePlaceholder(cleanTitle, liveBroadcastLabel) &&
        !cleanTitle.equals(cleanStation, ignoreCase = true)
    val cleanLiveLabel = liveBroadcastLabel.trim()

    val primaryTitle = when {
        titleIsMeaningful -> cleanTitle
        artistIsMeaningful -> cleanArtist
        cleanLiveLabel.isNotEmpty() -> cleanLiveLabel
        cleanStation.isNotEmpty() -> cleanStation
        else -> cleanTitle
    }
    val subtitle = if (titleIsMeaningful && artistIsMeaningful) cleanArtist else ""
    val effectiveExtra = resolvedExtra?.takeUnless { candidate ->
        candidate.equals(primaryTitle, ignoreCase = true) ||
            candidate.equals(subtitle, ignoreCase = true)
    }
    return FullscreenIdentityDisplay(
        primaryTitle = primaryTitle,
        subtitle = subtitle,
        extra = effectiveExtra,
        album = null
    )
}

/**
 * Computes responsive portrait hero artwork and control dimensions from screen size alone
 * so the primary player stays top-anchored with fixed artwork and button positions across
 * station switches, track/broadcast transitions, and async metadata updates.
 */
internal fun resolveFullscreenPortraitLayoutSpec(
    availableWidthDp: Float,
    availableHeightDp: Float,
    hasSeekBar: Boolean,
    hasRadioControls: Boolean
): FullscreenPortraitLayoutSpec {
    val safeWidth = availableWidthDp.coerceAtLeast(240f)
    val safeHeight = availableHeightDp.coerceAtLeast(320f)
    val compact = safeHeight < 620f

    val topSpacerDp = if (compact) 4f else 8f
    val identityGapDp = if (compact) 10f else 14f
    val pillsGapDp = if (compact) 6f else 10f
    val controlsGapDp = if (compact) 10f else 14f
    val transportPlaySizeDp = if (compact) 60f else 72f
    val transportSkipSizeDp = if (compact) 48f else 56f
    val radioTileMinHeightDp = if (compact) 48f else 56f
    val actionButtonCompact = compact

    val identityHeight = if (compact) 76f else 90f
    val pillsHeight = if (compact) 32f else 36f
    val identityAndPillsMinHeightDp = identityHeight + pillsGapDp + pillsHeight
    val seekHeight = if (hasSeekBar) (if (compact) 54f else 62f) + controlsGapDp else 0f
    val radioHeight = if (hasRadioControls) radioTileMinHeightDp + controlsGapDp else 0f
    val actionHeight = if (actionButtonCompact) 48f else 54f
    val gapsSum = topSpacerDp + identityGapDp + (controlsGapDp * 2f) + 12f

    val remainingForArt = safeHeight - (
        identityAndPillsMinHeightDp + seekHeight + transportPlaySizeDp + radioHeight + actionHeight + gapsSum
    )
    val maxArtByWidth = safeWidth * (if (compact) 0.54f else 0.60f)
    val maxArtByHeight = safeHeight * (if (compact) 0.32f else 0.35f)
    val artworkSizeDp = minOf(remainingForArt, maxArtByWidth, maxArtByHeight).coerceIn(96f, 252f)

    return FullscreenPortraitLayoutSpec(
        compact = compact,
        artworkSizeDp = artworkSizeDp,
        topSpacerDp = topSpacerDp,
        identityGapDp = identityGapDp,
        identityAndPillsMinHeightDp = identityAndPillsMinHeightDp,
        pillsGapDp = pillsGapDp,
        controlsGapDp = controlsGapDp,
        transportPlaySizeDp = transportPlaySizeDp,
        transportSkipSizeDp = transportSkipSizeDp,
        radioTileMinHeightDp = radioTileMinHeightDp,
        actionButtonCompact = actionButtonCompact
    )
}

/**
 * Determines whether wide landscape uses the full-width top bar (tablets and TVs >= 480dp)
 * or reclaims that vertical space via a compact corner dismiss + right-column station header
 * (phone landscape < 480dp).
 */
internal fun shouldUseFullWidthLandscapeTopBar(screenHeightDp: Int): Boolean =
    screenHeightDp >= AppConfig.UI.Layout.HEIGHT_THRESHOLD_LARGE_LANDSCAPE_DP

internal enum class FullscreenClockPlacement {
    NONE,
    FULL_WIDTH_TOP_BAR,
    COMPACT_LANDSCAPE_HEADER
}

internal fun resolveFullscreenClockPlacement(
    showClock: Boolean,
    useFullWidthTopBar: Boolean
): FullscreenClockPlacement {
    if (!showClock) return FullscreenClockPlacement.NONE
    return if (useFullWidthTopBar) {
        FullscreenClockPlacement.FULL_WIDTH_TOP_BAR
    } else {
        FullscreenClockPlacement.COMPACT_LANDSCAPE_HEADER
    }
}

/**
 * Computes the horizontal start coordinate for the centered station title/subtitle block
 * in the full-width top bar. Keeps the block dead-center whenever it fits between leading
 * and trailing controls, and clamps cleanly inside the available slot on narrow widths.
 */
internal fun resolveFullscreenTopBarCenterX(
    totalWidth: Int,
    leadingWidth: Int,
    trailingWidth: Int,
    centerWidth: Int,
    gap: Int
): Int {
    val safeTotal = totalWidth.coerceAtLeast(0)
    val safeLeading = leadingWidth.coerceAtLeast(0)
    val safeTrailing = trailingWidth.coerceAtLeast(0)
    val safeCenter = centerWidth.coerceAtLeast(0)
    val safeGap = gap.coerceAtLeast(0)

    val minX = safeLeading + safeGap
    val maxX = (safeTotal - safeTrailing - safeGap - safeCenter).coerceAtLeast(minX)
    val idealX = (safeTotal - safeCenter) / 2
    return idealX.coerceIn(minX, maxX)
}

internal fun formatCompactLandscapeStationHeader(
    stationName: String,
    bitrate: String,
    playbackStatus: String
): String {
    val cleanStation = stationName.trim()
    val cleanSubtitle = formatFullscreenTopBarSubtitle(bitrate = bitrate, playbackStatus = playbackStatus)
    return when {
        cleanStation.isNotEmpty() && cleanSubtitle.isNotEmpty() -> "$cleanStation • $cleanSubtitle"
        cleanStation.isNotEmpty() -> cleanStation
        else -> cleanSubtitle
    }
}

/**
 * Computes responsive 50/50 wide-landscape layout dimensions with a large dedicated hero artwork
 * half on the left and a top-anchored controls/identity/lyrics half on the right.
 */
internal fun resolveFullscreenLandscapeLayoutSpec(
    availableWidthDp: Float,
    availableHeightDp: Float,
    showFullWidthTopBar: Boolean = availableHeightDp >= AppConfig.UI.Layout.HEIGHT_THRESHOLD_LARGE_LANDSCAPE_DP
): FullscreenLandscapeLayoutSpec {
    val safeWidth = availableWidthDp.coerceAtLeast(480f)
    val safeHeight = availableHeightDp.coerceAtLeast(240f)
    val compactHeight = !showFullWidthTopBar
    val horizontalPaddingDp = 24f
    val verticalPaddingDp = if (compactHeight) 8f else 14f
    val columnGapDp = 24f

    val halfWidthDp = (safeWidth - (horizontalPaddingDp * 2f) - columnGapDp) * 0.5f
    val usableHeightDp = (safeHeight - (verticalPaddingDp * 2f)).coerceAtLeast(180f)
    val heightScale = if (compactHeight) 0.88f else 0.86f
    val artworkSizeDp = minOf(halfWidthDp * 0.88f, usableHeightDp * heightScale).coerceIn(120f, 480f)

    return FullscreenLandscapeLayoutSpec(
        compactHeight = compactHeight,
        showFullWidthTopBar = showFullWidthTopBar,
        artworkSizeDp = artworkSizeDp,
        identityAndPillsMinHeightDp = if (compactHeight) 94f else 118f,
        pillsGapDp = if (compactHeight) 4f else 8f,
        controlsGapDp = if (compactHeight) 6f else 12f,
        transportPlaySizeDp = if (compactHeight) 54f else 68f,
        transportSkipSizeDp = if (compactHeight) 44f else 54f,
        radioTileMinHeightDp = if (compactHeight) 44f else 54f,
        horizontalPaddingDp = horizontalPaddingDp,
        verticalPaddingDp = verticalPaddingDp,
        columnGapDp = columnGapDp
    )
}
