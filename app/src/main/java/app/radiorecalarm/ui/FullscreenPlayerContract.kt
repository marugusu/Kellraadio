package app.radiorecalarm.ui

import app.radiorecalarm.AppConfig
import app.radiorecalarm.RadioStation
import app.radiorecalarm.SongAdditionalInfo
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
        hideCuratedStations = state.hideRemoteStations,
        selectedCategory = state.selectedCategory,
        selectedSubCategories = state.selectedSubCategories,
        currentStationId = state.selectedStationId,
        currentStationName = state.activeStationName,
        currentStreamUrl = state.activeStreamUrl
    )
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
            canOpenAlarm = state.stations.isNotEmpty() || alarmInfo != null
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
    val album: String?
)

internal data class FullscreenPortraitLayoutSpec(
    val compact: Boolean,
    val artworkSizeDp: Float,
    val topSpacerDp: Float,
    val identityGapDp: Float,
    val pillsGapDp: Float,
    val controlsGapDp: Float,
    val transportPlaySizeDp: Float,
    val transportSkipSizeDp: Float,
    val radioTileMinHeightDp: Float,
    val actionButtonCompact: Boolean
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

    if (contentKind == FullscreenContentKind.TRACK) {
        return FullscreenIdentityDisplay(
            primaryTitle = cleanTitle.ifEmpty { cleanStation },
            subtitle = cleanArtist,
            album = mediaState.info.album?.trim()?.takeIf { it.isNotEmpty() }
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
    return FullscreenIdentityDisplay(
        primaryTitle = primaryTitle,
        subtitle = subtitle,
        album = null
    )
}

/**
 * Computes responsive portrait hero artwork and control dimensions so the primary player
 * (artwork, identity, metadata pills, transport, radio controls, and external actions)
 * fits on the first screen without scrolling across compact and tall phones.
 */
internal fun resolveFullscreenPortraitLayoutSpec(
    availableWidthDp: Float,
    availableHeightDp: Float,
    hasSeekBar: Boolean,
    hasAlbum: Boolean,
    hasRadioControls: Boolean,
    hasMetadataPills: Boolean = true
): FullscreenPortraitLayoutSpec {
    val safeWidth = availableWidthDp.coerceAtLeast(240f)
    val safeHeight = availableHeightDp.coerceAtLeast(320f)
    val compact = safeHeight < 620f

    val topSpacerDp = if (compact) 4f else 8f
    val identityGapDp = if (compact) 10f else 14f
    val pillsGapDp = if (hasMetadataPills) (if (compact) 6f else 10f) else 0f
    val controlsGapDp = if (compact) 10f else 14f
    val transportPlaySizeDp = if (compact) 60f else 72f
    val transportSkipSizeDp = if (compact) 48f else 56f
    val radioTileMinHeightDp = if (compact) 48f else 56f
    val actionButtonCompact = compact

    val identityHeight = if (hasAlbum) {
        if (compact) 76f else 90f
    } else {
        if (compact) 56f else 66f
    }
    val pillsHeight = if (hasMetadataPills) (if (compact) 32f else 36f) else 0f
    val seekHeight = if (hasSeekBar) (if (compact) 54f else 62f) + controlsGapDp else 0f
    val radioHeight = if (hasRadioControls) radioTileMinHeightDp + controlsGapDp else 0f
    val actionHeight = if (actionButtonCompact) 48f else 54f
    val gapsSum = topSpacerDp + identityGapDp + pillsGapDp + (controlsGapDp * 2f) + 12f

    val remainingForArt = safeHeight - (
        identityHeight + pillsHeight + seekHeight + transportPlaySizeDp + radioHeight + actionHeight + gapsSum
    )
    val maxArtByWidth = safeWidth * (if (compact) 0.54f else 0.60f)
    val maxArtByHeight = safeHeight * (if (compact) 0.32f else 0.35f)
    val artworkSizeDp = minOf(remainingForArt, maxArtByWidth, maxArtByHeight).coerceIn(96f, 252f)

    return FullscreenPortraitLayoutSpec(
        compact = compact,
        artworkSizeDp = artworkSizeDp,
        topSpacerDp = topSpacerDp,
        identityGapDp = identityGapDp,
        pillsGapDp = pillsGapDp,
        controlsGapDp = controlsGapDp,
        transportPlaySizeDp = transportPlaySizeDp,
        transportSkipSizeDp = transportSkipSizeDp,
        radioTileMinHeightDp = radioTileMinHeightDp,
        actionButtonCompact = actionButtonCompact
    )
}
