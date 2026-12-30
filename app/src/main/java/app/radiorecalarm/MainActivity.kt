package app.radiorecalarm

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import app.radiorecalarm.spotify.SpotifyAuthEvent
import app.radiorecalarm.spotify.SpotifyRepository
import app.radiorecalarm.ui.*
import app.radiorecalarm.ui.theme.KellraadioTheme
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        SpotifyRepository.init(applicationContext)
        SpotifyRepository.handleRedirectUri(this, intent?.data)
        setContent {
            KellraadioTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    RaadioEkraan()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        SpotifyRepository.handleRedirectUri(this, intent.data)
    }

    override fun onStop() {
        super.onStop()
        // Kui on TV ja äpp läheb taustale, peatame raadio
        if (isTv(this) && !isChangingConfigurations) {
            val intent = Intent(this, RadioService::class.java).apply {
                action = RadioService.ACTION_STOP
            }
            startService(intent)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RaadioEkraan(
    mainViewModel: MainViewModel = viewModel(),
    playerViewModel: PlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val screenWidth = config.screenWidthDp
    val playerWeight = if (screenWidth < AppConfig.UI.Layout.WIDTH_THRESHOLD_WIDE_SCREEN_DP)
        AppConfig.UI.Layout.PLAYER_WEIGHT_NORMAL
    else
        AppConfig.UI.Layout.PLAYER_WEIGHT_WIDE

    val state by mainViewModel.uiState.collectAsState()
    val songInfo by playerViewModel.songInfo.collectAsState()
    val isFetchingInfo by playerViewModel.isFetching.collectAsState()
    val spotifyState by SpotifyRepository.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        SpotifyRepository.authEvents.collect { event ->
            val msg = when (event) {
                SpotifyAuthEvent.Connected -> context.getString(R.string.spotify_auth_success)
                is SpotifyAuthEvent.Failed -> context.getString(R.string.spotify_auth_failed, event.reason)
            }
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(songInfo?.spotifyTrackId, spotifyState.isConnected, spotifyState.saveTarget, spotifyState.selectedPlaylistId) {
        val trackId = songInfo?.spotifyTrackId
        if (spotifyState.isConnected && !trackId.isNullOrBlank()) {
            SpotifyRepository.checkTrackSaved(trackId)
        }
    }

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()

    // Päri lauluinfot (kaanepilt, laulusõnad) VAID siis, kui äpp on ekraanil nähtav (RESUMED)
    // See hoiab ära telefoni aku ja modemi kurnamise taustal esitamisel.
    LaunchedEffect(state.parsedArtist, state.parsedTitle, lifecycleState) {
        if (lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            playerViewModel.fetchSongInfo(state.parsedArtist, state.parsedTitle)
        } else {
            playerViewModel.cancelFetch()
        }
    }

    LaunchedEffect(lifecycleState) {
        if (lifecycleState == androidx.lifecycle.Lifecycle.State.RESUMED) {
            LocalBroadcastManager.getInstance(context).sendBroadcast(Intent(RadioService.ACTION_GET_STATUS))
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.isPlaying) {
        val w = (context as? android.app.Activity)?.window
        if (state.isPlaying) w?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else w?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    val displayStations = remember(state.stations, state.curatedStationsScope) {
        StationListFilter.visibleStations(state.stations, state.curatedStationsScope)
    }
    val selectedStation = remember(displayStations, state.stations, state.selectedStationId) {
        displayStations.find { it.id == state.selectedStationId }
            ?: state.stations.find { it.id == state.selectedStationId }
    }
    val hasSelectedOrActiveStation = hasSelectedOrActiveStation(
        selectedStation = selectedStation,
        activeStationName = state.activeStationName
    )
    val resolvedStationName = state.activeStationName.ifBlank { selectedStation?.name.orEmpty() }
    val resolvedStreamUrl = state.activeStreamUrl.ifBlank {
        displayStations.find { it.name == resolvedStationName }?.url
            ?: state.stations.find { it.name == resolvedStationName }?.url
            ?: selectedStation?.url.orEmpty()
    }
    val effectivePlayerStatus = resolveEffectivePlaybackStatus(
        playerStatus = state.playerStatus,
        isPlaying = state.isPlaying,
        playingLabel = stringResource(R.string.status_playing),
        stoppedLabel = stringResource(R.string.status_stopped)
    )
    val activeStationIconUrl = remember(
        displayStations,
        state.stations,
        state.selectedStationId,
        state.activeStationName,
        state.activeStreamUrl
    ) {
        selectedStation?.iconUrl
            ?: displayStations.find {
                (state.activeStreamUrl.isNotEmpty() && it.url == state.activeStreamUrl) ||
                    (state.activeStationName.isNotEmpty() && it.name == state.activeStationName)
            }?.iconUrl
            ?: state.stations.find {
                (state.activeStreamUrl.isNotEmpty() && it.url == state.activeStreamUrl) ||
                    (state.activeStationName.isNotEmpty() && it.name == state.activeStationName)
            }?.iconUrl
            ?: ""
    }

    val favoriteStations = remember(displayStations) {
        StationListFilter.filterAndSortStations(displayStations, StationListFilter.CATEGORY_FAVORITES)
    }

    val mainCategories = remember(displayStations, state.curatedStationsScope) {
        StationListFilter.buildMainCategories(displayStations, state.curatedStationsScope) {
            getCachedCountryDisplayName(it)
        }
    }

    LaunchedEffect(mainCategories, state.selectedCategory) {
        if (mainCategories.isNotEmpty()) {
            val validCategory = StationListFilter.resolveValidCategory(state.selectedCategory, mainCategories)
            if (validCategory != state.selectedCategory) {
                mainViewModel.onCategorySelected(validCategory)
            }
        }
    }

    val currentSubCategories = remember(state.selectedCategory, displayStations) {
        StationListFilter.buildSubCategories(state.selectedCategory, displayStations)
    }

    LaunchedEffect(displayStations, currentSubCategories, state.selectedSubCategories) {
        if (displayStations.isNotEmpty() && state.selectedSubCategories.isNotEmpty()) {
            val validSubCategories = state.selectedSubCategories.intersect(currentSubCategories.toSet())
            if (validSubCategories != state.selectedSubCategories) {
                mainViewModel.setSubCategories(validSubCategories)
            }
        }
    }

    val filteredStations = remember(state.selectedCategory, state.selectedSubCategories, displayStations) {
        StationListFilter.filterAndSortStations(displayStations, state.selectedCategory, state.selectedSubCategories)
    }

    val nextAlarmInfo = remember(state.alarms) {
        state.alarms.filter { it.isEnabled }.map { alarm ->
            Pair(AlarmUtils.findNextAlarmTime(alarm.hour, alarm.minute, alarm.days), alarm)
        }.minByOrNull { it.first }
    }
    val alarmInfoForUI = nextAlarmInfo?.let { Pair(it.first, it.second.stationName) }
    val alarmDaysForUI = nextAlarmInfo?.second?.days ?: emptySet()

    val navRadioTitle = stringResource(R.string.nav_radio)
    val navAlarmsTitle = stringResource(R.string.nav_alarms)
    val navRecordingsTitle = stringResource(R.string.nav_recordings)
    val navAddTitle = stringResource(R.string.nav_add_channel)
    val navSettingsTitle = stringResource(R.string.nav_settings)

    val isTvDevice = remember(context) { isTv(context) }
    val clockState = rememberClockDisplayState(
        enabled = state.showClock,
        timeFormat = state.clockTimeFormat
    )
    val clockSizeTier = resolveMainClockSizeTier(
        isTvDevice = isTvDevice,
        isLandscape = isLandscape,
        screenWidthDp = config.screenWidthDp,
        screenHeightDp = config.screenHeightDp
    )
    val clockBottomSpacing = mainClockBottomSpacing(clockSizeTier)

    val isLocalStream = PlaybackStatusSync.isLocalStreamUri(state.activeStreamUrl)
    val showFullscreenRadioPlayer = state.showSongInfoSheet && hasSelectedOrActiveStation && !isLocalStream

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLandscape) {
        val isLargeScreenHeight = config.screenHeightDp >= AppConfig.UI.Layout.HEIGHT_THRESHOLD_LARGE_LANDSCAPE_DP

        LandscapeSplitLayout(
            playerOnRight = state.landscapePlayerOnRight,
            playerWeight = playerWeight,
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            navigationRail = {
                NavigationRail(containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onSurface) {
                    val railItemColors = NavigationRailItemDefaults.colors(
                        indicatorColor = Color.Transparent,
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )

                    Spacer(modifier = Modifier.weight(1f))
                    NavigationRailItem(selected = state.currentTab == 0, onClick = { mainViewModel.onTabSelected(0) }, icon = { Icon(Icons.Default.Radio, null) }, label = { NavItemLabel(navRadioTitle) }, colors = railItemColors)
                    NavigationRailItem(selected = state.currentTab == 1, onClick = { mainViewModel.onTabSelected(1) }, icon = { Icon(Icons.Default.Alarm, null) }, label = { NavItemLabel(navAlarmsTitle) }, colors = railItemColors)
                    NavigationRailItem(selected = state.currentTab == 2, onClick = { mainViewModel.onTabSelected(2) }, icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { NavItemLabel(navRecordingsTitle) }, colors = railItemColors)
                    NavigationRailItem(selected = state.currentTab == 3, onClick = { mainViewModel.onTabSelected(3) }, icon = { Icon(Icons.Default.AddCircleOutline, null) }, label = { NavItemLabel(navAddTitle) }, colors = railItemColors)
                    NavigationRailItem(
                        selected = state.currentTab == 4,
                        onClick = { mainViewModel.onTabSelected(4) },
                        icon = {
                            BadgedBox(badge = { if (state.hasAvailableUpdate) Badge() }) {
                                Icon(Icons.Default.Settings, null)
                            }
                        },
                        label = { NavItemLabel(navSettingsTitle) },
                        colors = railItemColors
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }
            },
            playerPane = {
                Column(modifier = Modifier.fillMaxSize().padding(start = 12.dp, top = 12.dp, bottom = 16.dp, end = 12.dp)) {
                    if (state.showClock) {
                        MainClockCard(
                            clockState = clockState,
                            sizeTier = clockSizeTier,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = clockBottomSpacing)
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        PlayerControls(
                            selectedStation = selectedStation,
                            activeStationName = state.activeStationName,
                            isPlaying = state.isPlaying,
                            parsedTitle = state.parsedTitle,
                            parsedArtist = state.parsedArtist,
                            parsedExtra = state.parsedExtra,
                            playerStatus = state.playerStatus,
                            bitrateInfo = state.bitrate,
                            alarmInfo = alarmInfoForUI,
                            alarmDays = alarmDaysForUI,
                            sleepTimerMillis = state.sleepTimerRemaining,
                            isFavorite = selectedStation?.isFavorite ?: false,
                            songInfo = songInfo,
                            isRecording = state.isRecording,
                            isMutedRecording = state.isMutedRecording,
                            recordingDuration = state.recordingDuration,
                            recordingCount = state.recordingCount,
                            onInfoClick = mainViewModel::openSongInfo,
                            onPlayPause = mainViewModel::onPlayPauseClicked,
                            onSleepClick = mainViewModel::openSleepTimerDialog,
                            onAlarmClick = {
                                if (state.currentTab == 3) Toast.makeText(context, context.getString(R.string.error_station_not_found), Toast.LENGTH_SHORT).show()
                                else if (state.alarms.isNotEmpty()) mainViewModel.onTabSelected(1)
                                else mainViewModel.openAlarmDialog(null)
                            },
                            onAlarmLongClick = { nextAlarmInfo?.second?.let { mainViewModel.openAlarmDialog(it) } },
                            onToggleFavorite = {
                                if (selectedStation != null) { mainViewModel.onToggleFavorite(selectedStation) }
                            },
                            onRecordClick = mainViewModel::onRecordClicked,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (hasSelectedOrActiveStation) {
                        if (isLargeScreenHeight) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(top = 12.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                    .background(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.surface,
                                                Color(0xFF0C0E14)
                                            )
                                        )
                                    )
                            ) {
                                val currentTrackId = songInfo?.spotifyTrackId
                                val landscapeTitle = state.parsedTitle.ifBlank { resolvedStationName }
                                SongInfoContentLandscape(
                                    artist = state.parsedArtist,
                                    title = landscapeTitle,
                                    stationName = resolvedStationName,
                                    stationIconUrl = activeStationIconUrl,
                                    bitrate = state.bitrate,
                                    streamUrl = resolvedStreamUrl,
                                    info = songInfo ?: SongAdditionalInfo(),
                                    isLoadingLyrics = isFetchingInfo && songInfo?.lyrics.isNullOrBlank(),
                                    showSpotifySaveButton = spotifyState.isConnected && !currentTrackId.isNullOrBlank(),
                                    isSpotifyTrackSaved = currentTrackId != null && spotifyState.savedTrackIds.contains(currentTrackId),
                                    isSpotifySaveInProgress = currentTrackId != null && spotifyState.savingTrackIds.contains(currentTrackId),
                                    onSaveToSpotify = {
                                        coroutineScope.launch {
                                            saveTrackToSpotifyWithFeedback(context, currentTrackId)
                                        }
                                    },
                                    onOpenFullSheet = mainViewModel::openSongInfo
                                )
                            }
                        } else {
                            AnimatedVisibility(visible = !state.showSongInfoSheet, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                                SongInfoTeaser(
                                    info = songInfo,
                                    isLoading = isFetchingInfo,
                                    artist = state.parsedArtist,
                                    title = state.parsedTitle,
                                    stationName = resolvedStationName,
                                    playbackStatus = effectivePlayerStatus,
                                    stationIconUrl = activeStationIconUrl,
                                    enabled = hasSelectedOrActiveStation,
                                    onClick = mainViewModel::openSongInfo,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = if (state.showClock) 8.dp else 12.dp),
                                    backgroundBrush = Brush.verticalGradient(colors = listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.background))
                                )
                            }
                        }
                    }
                }
            },
            contentPane = {
                ContentScreens(
                    state = state,
                    spotifyState = spotifyState,
                    allStations = displayStations,
                    filteredStations = filteredStations,
                    mainCategories = mainCategories,
                    subCategories = currentSubCategories,
                    viewModel = mainViewModel,
                    context = context
                )
            }
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            bottomBar = {
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                    val showPortraitInfoBar = state.currentTab == 0 && hasSelectedOrActiveStation && !state.showSongInfoSheet
                    AnimatedVisibility(visible = showPortraitInfoBar, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        SongInfoTeaser(
                            info = songInfo,
                            isLoading = isFetchingInfo,
                            artist = state.parsedArtist,
                            title = state.parsedTitle,
                            stationName = resolvedStationName,
                            playbackStatus = effectivePlayerStatus,
                            stationIconUrl = activeStationIconUrl,
                            enabled = hasSelectedOrActiveStation,
                            onClick = mainViewModel::openSongInfo
                        )
                    }
                    if (showPortraitInfoBar) {
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(brush = Brush.horizontalGradient(colors = listOf(Color.Transparent, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), Color.Transparent))))
                    } else {
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    NavigationBar(containerColor = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onSurface, tonalElevation = 0.dp) {
                        val navItemColors = NavigationBarItemDefaults.colors(
                            indicatorColor = Color.Transparent,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                        NavigationBarItem(selected = state.currentTab == 0, onClick = { mainViewModel.onTabSelected(0) }, icon = { Icon(Icons.Default.Radio, null) }, label = { NavItemLabel(navRadioTitle) }, colors = navItemColors)
                        NavigationBarItem(selected = state.currentTab == 1, onClick = { mainViewModel.onTabSelected(1) }, icon = { Icon(Icons.Default.Alarm, null) }, label = { NavItemLabel(navAlarmsTitle) }, colors = navItemColors)
                        NavigationBarItem(selected = state.currentTab == 2, onClick = { mainViewModel.onTabSelected(2) }, icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { NavItemLabel(navRecordingsTitle) }, colors = navItemColors)
                        NavigationBarItem(selected = state.currentTab == 3, onClick = { mainViewModel.onTabSelected(3) }, icon = { Icon(Icons.Default.AddCircleOutline, null) }, label = { NavItemLabel(navAddTitle) }, colors = navItemColors)
                        NavigationBarItem(
                            selected = state.currentTab == 4,
                            onClick = { mainViewModel.onTabSelected(4) },
                            icon = {
                                BadgedBox(badge = { if (state.hasAvailableUpdate) Badge() }) {
                                    Icon(Icons.Default.Settings, null)
                                }
                            },
                            label = { NavItemLabel(navSettingsTitle) },
                            colors = navItemColors
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding())) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (state.showClock) {
                        MainClockCard(
                            clockState = clockState,
                            sizeTier = clockSizeTier,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                        )
                    }
                    PlayerControls(
                        selectedStation = selectedStation,
                        activeStationName = state.activeStationName,
                        isPlaying = state.isPlaying,
                        parsedTitle = state.parsedTitle,
                        parsedArtist = state.parsedArtist,
                        parsedExtra = state.parsedExtra,
                        playerStatus = state.playerStatus,
                        bitrateInfo = state.bitrate,
                        alarmInfo = alarmInfoForUI,
                        alarmDays = alarmDaysForUI,
                        sleepTimerMillis = state.sleepTimerRemaining,
                        isFavorite = selectedStation?.isFavorite ?: false,
                        songInfo = songInfo,
                        isRecording = state.isRecording,
                        isMutedRecording = state.isMutedRecording,
                        recordingDuration = state.recordingDuration,
                        recordingCount = state.recordingCount,
                        onInfoClick = mainViewModel::openSongInfo,
                        onPlayPause = mainViewModel::onPlayPauseClicked,
                        onSleepClick = mainViewModel::openSleepTimerDialog,
                        onAlarmClick = {
                            if (state.currentTab == 3) Toast.makeText(context, context.getString(R.string.error_station_not_found), Toast.LENGTH_SHORT).show()
                            else if (state.alarms.isNotEmpty()) mainViewModel.onTabSelected(1)
                            else mainViewModel.openAlarmDialog(null)
                        },
                        onAlarmLongClick = { nextAlarmInfo?.second?.let { mainViewModel.openAlarmDialog(it) } },
                        onToggleFavorite = {
                            if (selectedStation != null) { mainViewModel.onToggleFavorite(selectedStation) }
                        },
                        onRecordClick = mainViewModel::onRecordClicked,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (state.showClock) clockBottomSpacing else 12.dp, bottom = 0.dp)
                    )
                    ContentScreens(
                        state = state,
                        spotifyState = spotifyState,
                        allStations = displayStations,
                        filteredStations = filteredStations,
                        mainCategories = mainCategories,
                        subCategories = currentSubCategories,
                        viewModel = mainViewModel,
                        context = context
                    )
                }
            }
        }
    }

        val currentTrackId = songInfo?.spotifyTrackId
        val fullscreenTitle = state.parsedTitle.ifBlank { resolvedStationName }
        val fullscreenMediaState = FullscreenPlayerMediaState(
            stationName = resolvedStationName,
            stationIconUrl = activeStationIconUrl,
            title = fullscreenTitle,
            artist = state.parsedArtist,
            extra = state.parsedExtra,
            bitrate = state.bitrate,
            streamUrl = resolvedStreamUrl,
            info = songInfo ?: SongAdditionalInfo(),
            isFetchingInfo = isFetchingInfo,
            isLoadingLyrics = isFetchingInfo && songInfo?.lyrics.isNullOrBlank(),
            showSpotifySaveButton = spotifyState.isConnected && !currentTrackId.isNullOrBlank(),
            isSpotifyTrackSaved = currentTrackId != null && spotifyState.savedTrackIds.contains(currentTrackId),
            isSpotifySaveInProgress = currentTrackId != null && spotifyState.savingTrackIds.contains(currentTrackId)
        )
        val fullscreenPlaybackState = remember(
            state,
            selectedStation,
            effectivePlayerStatus,
            alarmInfoForUI,
            alarmDaysForUI
        ) {
            buildRadioFullscreenPlaybackState(
                state = state,
                selectedStation = selectedStation,
                effectivePlayerStatus = effectivePlayerStatus,
                alarmInfo = alarmInfoForUI,
                alarmDays = alarmDaysForUI
            )
        }
        val fullscreenPlaybackController = remember(mainViewModel, selectedStation, nextAlarmInfo) {
            object : FullscreenPlaybackController {
                override fun onPlayPause() = mainViewModel.onPlayPauseClicked()
                override fun onPrevious() = mainViewModel.skipToPreviousStation()
                override fun onNext() = mainViewModel.skipToNextStation()
                override fun onToggleFavorite() {
                    if (selectedStation != null) {
                        mainViewModel.onToggleFavorite(selectedStation)
                    }
                }
                override fun onToggleRecording() = mainViewModel.onRecordClicked()
                override fun onOpenSleepTimer() = mainViewModel.openSleepTimerDialog()
                override fun onOpenAlarm() = mainViewModel.openAlarmDialog(nextAlarmInfo?.second)
            }
        }

        FullscreenPlayerOverlay(
            visible = showFullscreenRadioPlayer,
            mediaState = fullscreenMediaState,
            playbackState = fullscreenPlaybackState,
            playbackController = fullscreenPlaybackController,
            clockState = if (state.showClock) clockState else null,
            onSaveToSpotify = {
                coroutineScope.launch {
                    saveTrackToSpotifyWithFeedback(context, currentTrackId)
                }
            },
            onDismiss = mainViewModel::closeSongInfo
        )
    }

    if (state.showSleepDialog) { SleepTimerSheet(initialMillis = state.sleepTimerRemaining, onDismiss = mainViewModel::closeSleepTimerDialog) }
    if (state.showAlarmDialog) {
        val currentAlarmToEdit = state.alarmToEdit
        val stationForDialog = if (currentAlarmToEdit != null) {
            displayStations.find { it.url == currentAlarmToEdit.stationUrl && it.name == currentAlarmToEdit.stationName }
                ?: displayStations.find { it.url == currentAlarmToEdit.stationUrl }
                ?: displayStations.find { it.name == currentAlarmToEdit.stationName }
                ?: state.stations.find { it.url == currentAlarmToEdit.stationUrl && it.name == currentAlarmToEdit.stationName }
                ?: state.stations.find { it.url == currentAlarmToEdit.stationUrl }
                ?: state.stations.find { it.name == currentAlarmToEdit.stationName }
                ?: RadioStation(0, currentAlarmToEdit.stationName, currentAlarmToEdit.stationUrl)
        } else {
            displayStations.find { it.id == state.selectedStationId }
                ?: displayStations.firstOrNull { it.url == state.activeStreamUrl }
                ?: favoriteStations.firstOrNull()
                ?: displayStations.firstOrNull()
        }
        AlarmDialog(
            selectedStation = stationForDialog,
            stations = displayStations,
            initialHour = currentAlarmToEdit?.hour,
            initialMinute = currentAlarmToEdit?.minute,
            initialDays = currentAlarmToEdit?.days ?: emptySet(),
            initialRecordAudio = currentAlarmToEdit?.recordAudio ?: false,
            onDismiss = mainViewModel::closeAlarmDialog,
            onDelete = if (currentAlarmToEdit != null && currentAlarmToEdit.id != 0) { { mainViewModel.deleteAlarm(currentAlarmToEdit) } } else null,
            onAlarmSaved = { hour, minute, days, recordAudio, station ->
                mainViewModel.saveAlarm(hour, minute, days, recordAudio, station)
            }
        )
    }
    if (state.showActionSheetForStation != null) {
        val liveStation = displayStations.find { it.id == state.showActionSheetForStation!!.id } ?: state.showActionSheetForStation!!
        val index = favoriteStations.indexOfFirst { it.id == liveStation.id }
        val displayOrder = if (index != -1) index + 1 else 0
        StationActionSheet(
            station = liveStation,
            favoritePosition = displayOrder,
            totalFavorites = favoriteStations.size,
            onDismiss = mainViewModel::closeStationActionSheet,
            onToggleFavorite = { mainViewModel.onToggleFavorite(liveStation); mainViewModel.closeStationActionSheet() },
            onSetAlarm = { mainViewModel.openAlarmDialog(Alarm(hour = 7, minute = 0, days = emptySet(), stationName = liveStation.name, stationUrl = liveStation.url)) },
            onEdit = { mainViewModel.openEditStationDialog(liveStation) },
            onDelete = { mainViewModel.confirmDeleteStation(liveStation) },
            onMoveUp = { mainViewModel.moveStationUp(liveStation) },
            onMoveDown = { mainViewModel.moveStationDown(liveStation) },
            onMoveToTop = { mainViewModel.moveStationToTop(liveStation) },
            onMoveToBottom = { mainViewModel.moveStationToBottom(liveStation) },
            onEnterReorderMode = mainViewModel::enterReorderMode
        )
    }
    val stationToDelete = state.stationToDelete
    if (stationToDelete != null) { AlertDialog(onDismissRequest = mainViewModel::cancelDeleteStation, title = { Text(stringResource(R.string.delete_station_confirm_title)) }, text = { Text(stringResource(R.string.delete_station_confirm_text, stationToDelete.name)) }, confirmButton = { TextButton(onClick = mainViewModel::deleteUserStation, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.action_delete)) } }, dismissButton = { TextButton(onClick = mainViewModel::cancelDeleteStation) { Text(stringResource(R.string.action_cancel)) } }) }
    if (state.showResetOrderDialog) { AlertDialog(onDismissRequest = mainViewModel::closeResetOrderDialog, title = { Text(stringResource(R.string.reset_order_confirm_title)) }, text = { Text(stringResource(R.string.reset_order_confirm_text)) }, confirmButton = { TextButton(onClick = mainViewModel::resetFavoriteOrder) { Text(stringResource(R.string.action_reset)) } }, dismissButton = { TextButton(onClick = mainViewModel::closeResetOrderDialog) { Text(stringResource(R.string.action_cancel)) } }) }
    val stationToEdit = state.stationToEdit
    if (stationToEdit != null) {
        val initialSubgroup = if (stationToEdit.isUserStation && stationToEdit.category.equals(StationListFilter.CATEGORY_MY, ignoreCase = true)) {
            ""
        } else {
            stationToEdit.category
        }
        val editorPlaybackState = resolveStationPlaybackState(
            playerStatus = state.playerStatus,
            isPlaying = state.isPlaying,
            bufferingStatusText = stringResource(R.string.status_buffering),
            errorStatusText = stringResource(R.string.status_error)
        )
        StationEditorSheet(
            title = stringResource(R.string.action_edit_station),
            initialName = stationToEdit.name,
            initialUrl = stationToEdit.url,
            initialCountryCode = stationToEdit.countryCode,
            initialSubgroup = initialSubgroup,
            initialIconUrl = stationToEdit.iconUrl,
            allCountries = state.countries,
            allSubgroups = state.allCategories,
            existingStations = state.stations,
            editingStationId = stationToEdit.id,
            activeStreamUrl = state.activeStreamUrl,
            playbackState = editorPlaybackState,
            onDismiss = mainViewModel::closeEditStationDialog,
            onTest = { name, url -> mainViewModel.playTestStation("$name (${context.getString(R.string.action_test)})", url) },
            onStopTest = mainViewModel::stopPlayback,
            onSave = { newName, newUrl, newCountry, newCategory, newIconUrl -> mainViewModel.updateUserStation(newName, newUrl, newCountry, newCategory, newIconUrl) }
        )
    }
    if (state.showSongInfoSheet && hasSelectedOrActiveStation && isLocalStream) {
        val currentTrackId = songInfo?.spotifyTrackId
        val sheetTitle = state.parsedTitle.ifBlank { resolvedStationName }
        SongInfoModalSheet(
            artist = state.parsedArtist,
            title = sheetTitle,
            stationName = resolvedStationName,
            stationIconUrl = activeStationIconUrl,
            bitrate = state.bitrate,
            streamUrl = resolvedStreamUrl,
            info = songInfo ?: SongAdditionalInfo(),
            isLoadingLyrics = isFetchingInfo && songInfo?.lyrics.isNullOrBlank(),
            showSpotifySaveButton = spotifyState.isConnected && !currentTrackId.isNullOrBlank(),
            isSpotifyTrackSaved = currentTrackId != null && spotifyState.savedTrackIds.contains(currentTrackId),
            isSpotifySaveInProgress = currentTrackId != null && spotifyState.savingTrackIds.contains(currentTrackId),
            onSaveToSpotify = {
                coroutineScope.launch {
                    saveTrackToSpotifyWithFeedback(context, currentTrackId)
                }
            },
            onDismiss = mainViewModel::closeSongInfo
        )
    }
}

private fun resolveStationPlaybackState(
    playerStatus: String,
    isPlaying: Boolean,
    bufferingStatusText: String,
    errorStatusText: String
): StationPlaybackState {
    return when {
        playerStatus == errorStatusText -> StationPlaybackState.ERROR
        playerStatus == bufferingStatusText -> StationPlaybackState.BUFFERING
        isPlaying -> StationPlaybackState.PLAYING
        else -> StationPlaybackState.IDLE
    }
}

@Composable
fun ContentScreens(
    state: MainUiState,
    spotifyState: app.radiorecalarm.spotify.SpotifyUiState,
    allStations: List<RadioStation>,
    filteredStations: List<RadioStation>,
    mainCategories: List<String>,
    subCategories: List<String>,
    viewModel: MainViewModel,
    context: android.content.Context
) {
    val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModelFactory(viewModel.stationRepository))
    val playbackState = resolveStationPlaybackState(
        playerStatus = state.playerStatus,
        isPlaying = state.isPlaying,
        bufferingStatusText = stringResource(R.string.status_buffering),
        errorStatusText = stringResource(R.string.status_error)
    )
    when (state.currentTab) {
        0 -> {
            val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            StationList(
                stations = allStations,
                filteredStations = filteredStations,
                categories = mainCategories,
                subCategories = subCategories,
                selectedCategory = state.selectedCategory,
                selectedSubCategories = state.selectedSubCategories,
                selectedStationId = state.selectedStationId,
                playbackState = playbackState,
                isInitiallyLoading = state.isRefreshing,
                curatedScope = state.curatedStationsScope,
                columnCountPortrait = state.colsPortrait,
                columnCountLandscape = state.colsLandscape,
                showFlags = state.showFlags,
                onCategorySelect = viewModel::onCategorySelected,
                onSubCategoryToggle = viewModel::toggleSubCategory,
                onStationSelect = viewModel::onStationClicked,
                onSectionedStationSelect = viewModel::onSectionedStationClicked,
                onStationLongClick = viewModel::openStationActionSheet,
                onAddStationClick = { viewModel.onTabSelected(3) },
                onShowAllCountriesClick = { viewModel.setCuratedStationsScope(CuratedStationScope.AllCountries) },
                onColumnCountChange = { cols ->
                    if (isLandscape) viewModel.setColsLandscape(cols) else viewModel.setColsPortrait(cols)
                },
                isReorderMode = state.isReorderMode,
                onEnterReorderMode = viewModel::enterReorderMode,
                onExitReorderMode = viewModel::exitReorderMode,
                onSaveFavoritesOrder = viewModel::saveFavoritesOrder,
                landscapePlayerOnRight = state.landscapePlayerOnRight
            )
        }
        1 -> AlarmsScreen(
            alarms = state.alarms,
            stations = state.stations,
            onAddAlarm = { viewModel.openAlarmDialog(null) },
            onToggleAlarm = viewModel::toggleAlarm,
            onEditAlarm = { alarm -> viewModel.openAlarmDialog(alarm) },
            landscapePlayerOnRight = state.landscapePlayerOnRight
        )
        2 -> RecordingsScreen(
            repository = viewModel.stationRepository,
            onPlayStationByName = viewModel::onHistoryStationClicked,
            onPlayRecording = { entry ->
                val fileUri = android.net.Uri.fromFile(entry.audioFile).toString()
                if (state.activeStreamUrl == fileUri) {
                    viewModel.onPlayPauseClicked()
                } else {
                    viewModel.onPlayRecordingClicked(entry)
                }
            },
            onDeleteRecording = viewModel::onDeleteRecording,
            activeStreamUrl = state.activeStreamUrl,
            isPlaying = state.isPlaying,
            playbackPosition = state.playbackPosition,
            playbackDuration = state.playbackDuration,
            onSeek = viewModel::seekTo,
            isRecording = state.isRecording,
            recordingDuration = state.recordingDuration,
            recordingStation = state.recordingStation,
            recordingTrack = state.recordingTrack,
            recordingCount = state.recordingCount,
            activeRecordingFilePath = state.activeRecordingFilePath,
            onStopRecording = viewModel::onRecordClicked,
            onClearHistory = viewModel::clearHistory,
            landscapePlayerOnRight = state.landscapePlayerOnRight
        )
        3 -> SearchScreen(
            repository = viewModel.stationRepository,
            allStations = allStations,
            allCategories = state.allCategories,
            activeUrl = state.activeStreamUrl,
            isPlayerPlaying = state.isPlaying,
            playbackState = playbackState,
            countries = state.countries,
            onPlayTest = { name, url, isSaved ->
                if (url == state.activeStreamUrl && state.isPlaying) {
                    viewModel.stopPlayback()
                } else {
                    val displayName = if (isSaved) name else "$name (${context.getString(R.string.action_test)})"
                    viewModel.playTestStation(displayName, url)
                }
            },
            onStopPlayback = viewModel::stopPlayback,
            onSaveStation = { name, url, country, category, iconUrl -> viewModel.saveUserStation(name, url, country, category, iconUrl) },
            landscapePlayerOnRight = state.landscapePlayerOnRight,
            viewModel = searchViewModel
        )
        4 -> {
            val exportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    viewModel.exportDataToUri(uri)
                }
            }
            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    viewModel.prepareImportFromUri(uri)
                }
            }

            val curatedCountryOptions = remember(state.stations, state.curatedStationsScope) {
                StationListFilter.buildCuratedCountryOptions(
                    allStations = state.stations,
                    selectedScope = state.curatedStationsScope,
                    countrySortKey = { getCachedCountryDisplayName(it) }
                )
            }
            val totalCuratedStationCount = remember(state.stations) {
                state.stations.count { !it.isUserStation }
            }

            SettingsScreen(
                isRefreshing = state.isRefreshing,
                colsPortrait = state.colsPortrait,
                colsLandscape = state.colsLandscape,
                landscapePlayerOnRight = state.landscapePlayerOnRight,
                showClock = state.showClock,
                clockTimeFormat = state.clockTimeFormat,
                showFlags = state.showFlags,
                curatedStationsScope = state.curatedStationsScope,
                curatedCountryOptions = curatedCountryOptions,
                totalCuratedStationCount = totalCuratedStationCount,
                widgetTransparency = state.widgetTransparency,
                continuousRecording = state.continuousRecording,
                onToggleContinuousRecording = viewModel::setContinuousRecording,
                minTrackDurationSeconds = state.minTrackDurationSeconds,
                onMinTrackDurationChange = viewModel::setMinTrackDurationSeconds,
                preRollSeconds = state.preRollSeconds,
                onPreRollChange = viewModel::setPreRollSeconds,
                postRollSeconds = state.postRollSeconds,
                onPostRollChange = viewModel::setPostRollSeconds,
                onToggleShowFlags = viewModel::toggleFlags,
                onCuratedStationsScopeChange = viewModel::setCuratedStationsScope,
                onColsPortraitChange = viewModel::setColsPortrait,
                onColsLandscapeChange = viewModel::setColsLandscape,
                onToggleLandscapePlayerOnRight = viewModel::setLandscapePlayerOnRight,
                onToggleShowClock = viewModel::setShowClock,
                onClockTimeFormatChange = viewModel::setClockTimeFormat,
                onRefresh = viewModel::refreshStations,
                onResetOrder = viewModel::openResetOrderDialog,
                onWidgetTransparencyChange = viewModel::setWidgetTransparency,
                onExportData = {
                    val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
                    exportLauncher.launch("Kellraadio_Backup_$timestamp.json")
                },
                onImportData = {
                    importLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                },
                pendingBackupImport = state.pendingBackupImport,
                onConfirmImportData = viewModel::confirmPendingImport,
                onDismissImportData = viewModel::cancelPendingImport,
                updateState = state.updateState,
                onCheckForUpdates = viewModel::checkForUpdates,
                onDownloadUpdate = viewModel::downloadUpdate,
                onInstallUpdate = viewModel::installUpdate,
                onDismissUpdateDialog = viewModel::dismissUpdateDialog,
                canInstallPackages = viewModel.canInstallPackages(),
                onRequestInstallPermission = viewModel::openInstallPermissionSettings,
                spotifyState = spotifyState,
                onConnectSpotify = {
                    if (!SpotifyRepository.startAuth(context)) {
                        Toast.makeText(context, context.getString(R.string.spotify_missing_client_id_error), Toast.LENGTH_SHORT).show()
                    }
                },
                onDisconnectSpotify = { SpotifyRepository.disconnect(context) },
                onSpotifySaveTargetChange = { target -> SpotifyRepository.setSaveTarget(context, target) },
                onSpotifyPlaylistSelect = { playlist -> SpotifyRepository.selectPlaylist(context, playlist) },
                onRefreshSpotifyPlaylists = { SpotifyRepository.refreshPlaylists() },
                onSaveSpotifyClientId = { enteredId -> SpotifyRepository.setCustomClientId(context, enteredId) }
            )
        }
    }
}

/**
 * Single-line navigation destination label tuned so 5-tab labels fit without mid-word wrapping.
 */
@Composable
private fun NavItemLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        letterSpacing = 0.sp,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

