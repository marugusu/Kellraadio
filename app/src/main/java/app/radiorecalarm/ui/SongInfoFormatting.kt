package app.radiorecalarm.ui

import app.radiorecalarm.RadioStation
import app.radiorecalarm.SongAdditionalInfo
import java.util.Locale

internal fun formatTrackDuration(durationMs: Long?): String? {
    if (durationMs == null || durationMs <= 0L) return null
    val totalSeconds = durationMs / 1000L
    if (totalSeconds <= 0L) return null
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

internal fun buildTrackMetadataPills(info: SongAdditionalInfo): List<String> {
    val pills = mutableListOf<String>()
    info.year?.trim()?.takeIf { it.isNotEmpty() }?.let { pills.add(it) }
    info.genre?.trim()?.takeIf { it.isNotEmpty() }?.let { pills.add(it) }
    val trackPart = info.trackNumber?.takeIf { it > 0 }?.let { "#$it" }
    val durationPart = formatTrackDuration(info.durationMs)
    when {
        trackPart != null && durationPart != null -> pills.add("$trackPart • $durationPart")
        durationPart != null -> pills.add(durationPart)
        trackPart != null -> pills.add(trackPart)
    }
    return pills
}

internal fun formatSourceLabel(stationName: String, bitrate: String): String? {
    val cleanStation = stationName.trim()
    val cleanBitrate = bitrate.trim()
    return when {
        cleanStation.isNotEmpty() && cleanBitrate.isNotEmpty() -> "$cleanStation • $cleanBitrate"
        cleanStation.isNotEmpty() -> cleanStation
        cleanBitrate.isNotEmpty() -> cleanBitrate
        else -> null
    }
}

private val DEFAULT_LIVE_PLACEHOLDERS = setOf(
    "otseeeter",
    "live stream",
    "live broadcast",
    "otse",
    "otšõ",
    "생방송"
)

internal fun isGenericLivePlaceholder(value: String, liveBroadcastLabel: String): Boolean {
    val normalized = value.trim().lowercase(Locale.ROOT)
    if (normalized.isEmpty()) return true
    if (normalized in DEFAULT_LIVE_PLACEHOLDERS) return true
    val normalizedLabel = liveBroadcastLabel.trim().lowercase(Locale.ROOT)
    return normalizedLabel.isNotEmpty() && normalized == normalizedLabel
}

internal fun hasSelectedOrActiveStation(
    selectedStation: RadioStation?,
    activeStationName: String
): Boolean = selectedStation != null || activeStationName.isNotBlank()

internal fun formatStationStatusLabel(
    stationName: String,
    playbackStatus: String
): String? {
    val cleanStation = stationName.trim()
    val cleanStatus = playbackStatus.trim()
    return when {
        cleanStation.isNotEmpty() && cleanStatus.isNotEmpty() -> "$cleanStation • $cleanStatus"
        cleanStation.isNotEmpty() -> cleanStation
        cleanStatus.isNotEmpty() -> cleanStatus
        else -> null
    }
}

internal fun resolveEffectivePlaybackStatus(
    playerStatus: String,
    isPlaying: Boolean,
    playingLabel: String,
    stoppedLabel: String
): String {
    val cleanStatus = playerStatus.trim()
    if (cleanStatus.isNotEmpty()) return cleanStatus
    return if (isPlaying) playingLabel.trim() else stoppedLabel.trim()
}

internal fun buildTeaserPrimaryText(
    info: SongAdditionalInfo?,
    artist: String,
    title: String,
    stationName: String = "",
    liveBroadcastLabel: String = ""
): String {
    val album = info?.album?.trim().orEmpty()
    if (album.isNotEmpty()) return album

    val cleanArtist = artist.trim()
    val cleanTitle = title.trim()
    val cleanStation = stationName.trim()

    val artistIsStation = cleanStation.isNotEmpty() && cleanArtist.equals(cleanStation, ignoreCase = true)
    val titleIsStation = cleanStation.isNotEmpty() && cleanTitle.equals(cleanStation, ignoreCase = true)

    val effectiveArtist = cleanArtist.takeUnless {
        artistIsStation || isGenericLivePlaceholder(it, liveBroadcastLabel)
    }
    val effectiveTitle = cleanTitle.takeUnless {
        titleIsStation || isGenericLivePlaceholder(it, liveBroadcastLabel)
    }

    return when {
        effectiveArtist != null && effectiveTitle != null -> "$effectiveArtist – $effectiveTitle"
        effectiveArtist != null -> effectiveArtist
        effectiveTitle != null -> effectiveTitle
        cleanStation.isNotEmpty() -> cleanStation
        else -> ""
    }
}

internal fun buildTeaserSecondaryText(
    info: SongAdditionalInfo?,
    artist: String,
    title: String,
    stationName: String,
    playbackStatus: String = ""
): String? {
    if (info != null) {
        val parts = buildList {
            info.year?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            info.genre?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            formatTrackDuration(info.durationMs)?.let { add(it) }
        }
        if (parts.isNotEmpty()) return parts.joinToString(" • ")

        if (!info.album.isNullOrBlank()) {
            val fallbackTrack = listOf(artist.trim(), title.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" – ")
            if (fallbackTrack.isNotEmpty()) return fallbackTrack
        }
    }
    return formatStationStatusLabel(stationName = stationName, playbackStatus = playbackStatus)
}

internal fun buildLyricsWebSearchQuery(artist: String, title: String): String {
    return listOf(artist.trim(), title.trim(), "lyrics")
        .filter { it.isNotEmpty() }
        .joinToString(" ")
}
