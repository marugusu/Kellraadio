package app.radiorecalarm.ui

import app.radiorecalarm.Alarm
import app.radiorecalarm.CuratedStationScope
import app.radiorecalarm.RadioFilterItem
import app.radiorecalarm.RadioStation
import app.radiorecalarm.SongAdditionalInfo
import app.radiorecalarm.backup.PendingBackupImport
import app.radiorecalarm.update.UpdateUiState

data class MainUiState(
    // --- RAADIO MÄNGIJA OLEK ---
    val isPlaying: Boolean = false,
    val playerStatus: String = "",
    val bitrate: String = "",
    val activeStationName: String = "",
    val activeStreamUrl: String = "",
    val playbackPosition: Long = 0L,
    val playbackDuration: Long = 0L,
    val isRecording: Boolean = false,
    val isMutedRecording: Boolean = false,
    val recordingDuration: Long = 0L,
    val recordingStation: String = "",
    val recordingTrack: String = "",
    val recordingCount: Int = 0,
    val activeRecordingFilePath: String = "",

    // --- METAANDMED ---
    val parsedArtist: String = "",
    val parsedTitle: String = "",
    val parsedExtra: String = "",
    val songInfo: SongAdditionalInfo? = null,

    // --- ANDMED ---
    val stations: List<RadioStation> = emptyList(),
    val alarms: List<Alarm> = emptyList(),
    val countries: List<RadioFilterItem> = emptyList(),
    val allCategories: List<String> = emptyList(),

    // --- UI KONFIGURATSIOON ---
    val isRefreshing: Boolean = false,
    val isCountriesLoading: Boolean = false,
    val sleepTimerRemaining: Long = 0L,
    val showFlags: Boolean = true,
    val colsPortrait: Int = 2,
    val colsLandscape: Int = 2,
    val landscapePlayerOnRight: Boolean = false,
    val showClock: Boolean = false,
    val clockTimeFormat: ClockTimeFormat = ClockTimeFormat.SYSTEM,
    val widgetTransparency: Float = 0.25f,
    val curatedStationsScope: CuratedStationScope = CuratedStationScope.AllCountries,
    val continuousRecording: Boolean = false,
    val minTrackDurationSeconds: Long = app.radiorecalarm.AppConfig.Recording.MIN_DURATION_SECONDS,
    val preRollSeconds: Long = app.radiorecalarm.AppConfig.Recording.PRE_ROLL_SECONDS,
    val postRollSeconds: Long = app.radiorecalarm.AppConfig.Recording.POST_ROLL_SECONDS,

    // --- NAVIGATSIOON JA VALIKUD ---
    val currentTab: Int = 0,
    val selectedCategory: String = "Favorites",
    val selectedSubCategories: Set<String> = emptySet(),
    val selectedStationId: Int = -1,
    val categoryToSelectOnTabChange: String? = null,
    val isReorderMode: Boolean = false,

    // --- DIALOOGIDE OLEKUD ---
    val showSleepDialog: Boolean = false,
    val showAlarmDialog: Boolean = false,
    val alarmToEdit: Alarm? = null,
    val showActionSheetForStation: RadioStation? = null,
    val showSongInfoSheet: Boolean = false,
    val stationToDelete: RadioStation? = null,
    val stationToEdit: RadioStation? = null,
    val showResetOrderDialog: Boolean = false,
    val pendingBackupImport: PendingBackupImport? = null,

    // --- UUENDUSTE OLEK ---
    val updateState: UpdateUiState = UpdateUiState.Idle,
    val hasAvailableUpdate: Boolean = false
)
