package app.radiorecalarm.ui

import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.radiorecalarm.AppConfig
import app.radiorecalarm.R
import app.radiorecalarm.SongAdditionalInfo
import app.radiorecalarm.isTv
import app.radiorecalarm.ui.theme.KellraadioTheme
import coil.compose.AsyncImagePainter
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Edge-to-edge Fullscreen Player overlay sliding smoothly from bottom to top.
 * Supports dismissal via downward swipe, top collapse button, and system Back button.
 */
@Composable
fun FullscreenPlayerOverlay(
    visible: Boolean,
    mediaState: FullscreenPlayerMediaState,
    playbackState: FullscreenPlaybackState,
    playbackController: FullscreenPlaybackController,
    onSaveToSpotify: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    clockState: ClockDisplayState? = null
) {
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val dismissVelocityThresholdPx = with(density) { 800.dp.toPx() }
    val dragOffsetY = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(visible) {
        if (visible) {
            dragOffsetY.snapTo(0f)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
            initialOffsetY = { fullHeight -> fullHeight }
        ) + fadeIn(animationSpec = tween(durationMillis = 220)),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            targetOffsetY = { fullHeight -> fullHeight }
        ) + fadeOut(animationSpec = tween(durationMillis = 180)),
        modifier = modifier.fillMaxSize()
    ) {
        BackHandler(enabled = visible) {
            onDismiss()
        }

        val settleOrDismiss: (Float) -> Unit = { velocityY ->
            if (dragOffsetY.value > dismissThresholdPx || velocityY > dismissVelocityThresholdPx) {
                onDismiss()
            } else {
                coroutineScope.launch {
                    dragOffsetY.animateTo(0f, tween(durationMillis = 200))
                }
            }
        }

        val swipeNestedScrollConnection = remember(dismissThresholdPx, dismissVelocityThresholdPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source == NestedScrollSource.UserInput && available.y < 0f && dragOffsetY.value > 0f) {
                        val consumedY = available.y.coerceAtLeast(-dragOffsetY.value)
                        coroutineScope.launch {
                            dragOffsetY.snapTo((dragOffsetY.value + consumedY).coerceAtLeast(0f))
                        }
                        return Offset(0f, consumedY)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (source == NestedScrollSource.UserInput && available.y > 0f) {
                        coroutineScope.launch {
                            dragOffsetY.snapTo((dragOffsetY.value + available.y).coerceAtLeast(0f))
                        }
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    if (dragOffsetY.value > 0f) {
                        settleOrDismiss(available.y)
                        return available
                    }
                    return Velocity.Zero
                }
            }
        }

        val overlayContext = LocalContext.current
        val playFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            if (isTv(overlayContext)) {
                runCatching { playFocusRequester.requestFocus() }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = dragOffsetY.value }
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            FullscreenPlayerScreen(
                mediaState = mediaState,
                playbackState = playbackState,
                playbackController = playbackController,
                onSaveToSpotify = onSaveToSpotify,
                onDismiss = onDismiss,
                clockState = clockState,
                topBarDragModifier = Modifier.draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        coroutineScope.launch {
                            dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f))
                        }
                    },
                    onDragStopped = { velocity -> settleOrDismiss(velocity) }
                ),
                contentNestedScrollConnection = swipeNestedScrollConnection,
                playButtonFocusRequester = playFocusRequester
            )
        }
    }
}

/**
 * Stateless Fullscreen Player content shell driven by [FullscreenPlayerMediaState],
 * [FullscreenPlaybackState], and [FullscreenPlaybackController].
 */
@Composable
fun FullscreenPlayerScreen(
    mediaState: FullscreenPlayerMediaState,
    playbackState: FullscreenPlaybackState,
    playbackController: FullscreenPlaybackController,
    onSaveToSpotify: () -> Unit = {},
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier,
    topBarDragModifier: Modifier = Modifier,
    contentNestedScrollConnection: NestedScrollConnection? = null,
    playButtonFocusRequester: FocusRequester? = null,
    clockState: ClockDisplayState? = null
) {
    val config = LocalConfiguration.current
    val context = LocalContext.current
    val view = LocalView.current
    val isTvDevice = remember(context) { isTv(context) }
    val isLandscapeWide = config.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        config.screenWidthDp >= AppConfig.UI.Layout.WIDTH_THRESHOLD_WIDE_SCREEN_DP
    val useFullWidthTopBar = !isLandscapeWide || shouldUseFullWidthLandscapeTopBar(config.screenHeightDp)
    val clockPlacement = resolveFullscreenClockPlacement(
        showClock = clockState != null,
        useFullWidthTopBar = useFullWidthTopBar
    )

    val liveBroadcastLabel = stringResource(R.string.live_broadcast)
    val visibility = remember(mediaState, liveBroadcastLabel) {
        resolveFullscreenActionVisibility(mediaState, liveBroadcastLabel)
    }
    val isTrack = visibility.contentKind == FullscreenContentKind.TRACK
    val effectiveInfo = if (isTrack) mediaState.info else SongAdditionalInfo()
    val effectiveCoverArtUrl = effectiveInfo.coverArtUrl?.takeIf { it.isNotBlank() }
    val identity = remember(mediaState, visibility.contentKind, liveBroadcastLabel) {
        resolveFullscreenIdentityDisplay(mediaState, visibility.contentKind, liveBroadcastLabel)
    }
    val isSubdued = !playbackState.isPlaying

    val stationColor = StationArtworkUtils.getStationColor(mediaState.stationName)
    val isBlurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val backgroundColor = MaterialTheme.colorScheme.background
    val identityCrossfadeState = remember(
        identity,
        isTrack,
        effectiveInfo.year,
        effectiveInfo.genre,
        effectiveInfo.trackNumber,
        effectiveInfo.durationMs,
        mediaState.isFetchingInfo
    ) {
        FullscreenIdentityCrossfadeState(
            identity = identity,
            isTrack = isTrack,
            pillInfo = if (isTrack) {
                SongAdditionalInfo(
                    year = effectiveInfo.year,
                    genre = effectiveInfo.genre,
                    trackNumber = effectiveInfo.trackNumber,
                    durationMs = effectiveInfo.durationMs
                )
            } else {
                SongAdditionalInfo()
            },
            isSearchingInfo = isTrack && mediaState.isFetchingInfo
        )
    }

    val portraitScrollState = rememberScrollState()
    val landscapeRightScrollState = rememberScrollState()
    val stationResetKey = mediaState.streamUrl.ifBlank { mediaState.stationName }
    LaunchedEffect(stationResetKey) {
        portraitScrollState.scrollTo(0)
        landscapeRightScrollState.scrollTo(0)
    }

    var imageState by remember(effectiveCoverArtUrl) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }
    var showArtworkLightbox by remember { mutableStateOf(false) }
    val isCoverArtLoaded = effectiveCoverArtUrl != null && imageState is AsyncImagePainter.State.Success
    LaunchedEffect(isCoverArtLoaded) {
        if (!isCoverArtLoaded) {
            showArtworkLightbox = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
    ) {
        SongInfoAmbientBackdrop(
            coverArtUrl = effectiveCoverArtUrl,
            isImageLoaded = isCoverArtLoaded,
            isBlurSupported = isBlurSupported,
            stationColor = stationColor,
            surfaceColor = backgroundColor,
            subdued = isSubdued,
            modifier = Modifier.matchParentSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            if (useFullWidthTopBar) {
                FullscreenPlayerTopBar(
                    stationName = mediaState.stationName,
                    bitrate = mediaState.bitrate,
                    playbackStatus = playbackState.playbackStatusLabel,
                    recordingIndicator = playbackState.recordingIndicator,
                    clockState = if (clockPlacement == FullscreenClockPlacement.FULL_WIDTH_TOP_BAR) {
                        clockState
                    } else {
                        null
                    },
                    isTvDevice = isTvDevice,
                    screenWidthDp = config.screenWidthDp,
                    onDismiss = onDismiss,
                    modifier = topBarDragModifier
                )
            }

            FullscreenFetchProgressLine(visible = isTrack && mediaState.isFetchingInfo)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val containerMaxWidth = maxWidth
                val containerMaxHeight = maxHeight
                val scrollConnectionModifier = if (contentNestedScrollConnection != null) {
                    Modifier.nestedScroll(contentNestedScrollConnection)
                } else {
                    Modifier
                }

                if (isLandscapeWide) {
                    val landscapeSpec = remember(containerMaxWidth, containerMaxHeight, useFullWidthTopBar) {
                        resolveFullscreenLandscapeLayoutSpec(
                            availableWidthDp = containerMaxWidth.value,
                            availableHeightDp = containerMaxHeight.value,
                            showFullWidthTopBar = useFullWidthTopBar
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                horizontal = landscapeSpec.horizontalPaddingDp.dp,
                                vertical = landscapeSpec.verticalPaddingDp.dp
                            ),
                        horizontalArrangement = Arrangement.spacedBy(landscapeSpec.columnGapDp.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.5f)
                                .fillMaxHeight()
                        ) {
                            if (!landscapeSpec.showFullWidthTopBar) {
                                IconButton(
                                    onClick = {
                                        view.performHapticTap()
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .then(topBarDragModifier)
                                        .size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.action_close),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                HeroCenterpieceCard(
                                    coverArtUrl = effectiveCoverArtUrl,
                                    stationName = mediaState.stationName,
                                    stationIconUrl = mediaState.stationIconUrl,
                                    stationColor = stationColor,
                                    artworkSize = landscapeSpec.artworkSizeDp.dp,
                                    isCoverArtLoaded = isCoverArtLoaded,
                                    isSubdued = isSubdued,
                                    onImageState = { imageState = it },
                                    onArtworkClick = if (isCoverArtLoaded) {
                                        { showArtworkLightbox = true }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.5f)
                                .fillMaxHeight()
                                .then(scrollConnectionModifier)
                                .verticalScroll(landscapeRightScrollState),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(
                                landscapeSpec.controlsGapDp.dp,
                                Alignment.Top
                            )
                        ) {
                            if (!landscapeSpec.showFullWidthTopBar) {
                                CompactLandscapeStationHeader(
                                    stationName = mediaState.stationName,
                                    bitrate = mediaState.bitrate,
                                    playbackStatus = playbackState.playbackStatusLabel,
                                    recordingIndicator = playbackState.recordingIndicator,
                                    clockState = if (clockPlacement == FullscreenClockPlacement.COMPACT_LANDSCAPE_HEADER) {
                                        clockState
                                    } else {
                                        null
                                    },
                                    modifier = topBarDragModifier
                                )
                            }

                            FullscreenIdentityAndPillsSlot(
                                state = identityCrossfadeState,
                                minHeight = landscapeSpec.identityAndPillsMinHeightDp.dp,
                                pillsGap = landscapeSpec.pillsGapDp.dp,
                                compact = landscapeSpec.compactHeight,
                                label = "landscape_identity_crossfade"
                            )

                            playbackState.seekState?.let { seek ->
                                FullscreenSeekBar(
                                    seekState = seek,
                                    onSeekTo = playbackController::onSeekTo
                                )
                            }

                            FullscreenTransportRow(
                                playbackState = playbackState,
                                playbackController = playbackController,
                                playButtonSize = landscapeSpec.transportPlaySizeDp.dp,
                                skipButtonSize = landscapeSpec.transportSkipSizeDp.dp,
                                playButtonFocusRequester = playButtonFocusRequester
                            )

                            playbackState.radioControls?.let { radioControls ->
                                FullscreenRadioControlsRow(
                                    controls = radioControls,
                                    onToggleFavorite = playbackController::onToggleFavorite,
                                    onToggleRecording = playbackController::onToggleRecording,
                                    onOpenSleepTimer = playbackController::onOpenSleepTimer,
                                    onOpenAlarm = playbackController::onOpenAlarm,
                                    tileMinHeight = landscapeSpec.radioTileMinHeightDp.dp
                                )
                            }

                            SongActionRow(
                                artist = mediaState.artist,
                                title = identity.primaryTitle,
                                stationName = mediaState.stationName,
                                bitrate = mediaState.bitrate,
                                streamUrl = mediaState.streamUrl,
                                info = effectiveInfo,
                                showSpotifySaveButton = visibility.showSpotifySave,
                                isSpotifyTrackSaved = mediaState.isSpotifyTrackSaved,
                                isSpotifySaveInProgress = mediaState.isSpotifySaveInProgress,
                                onSaveToSpotify = onSaveToSpotify,
                                context = context,
                                compact = true,
                                showMusicServices = visibility.showSpotify
                            )

                            AnimatedVisibility(
                                visible = visibility.showLyricsSection,
                                enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                                exit = fadeOut(tween(180)) + shrinkVertically(tween(180))
                            ) {
                                FullscreenLyricsBlock(
                                    artist = mediaState.artist,
                                    title = mediaState.title,
                                    stationName = mediaState.stationName,
                                    lyrics = effectiveInfo.lyrics,
                                    isLoadingLyrics = mediaState.isLoadingLyrics,
                                    topSpacing = 2.dp,
                                    bottomSpacing = 12.dp,
                                    label = "landscape_lyrics_crossfade"
                                )
                            }
                        }
                    }
                } else {
                    val portraitSpec = remember(
                        containerMaxWidth,
                        containerMaxHeight,
                        playbackState.seekState != null,
                        playbackState.radioControls != null
                    ) {
                        resolveFullscreenPortraitLayoutSpec(
                            availableWidthDp = containerMaxWidth.value,
                            availableHeightDp = containerMaxHeight.value,
                            hasSeekBar = playbackState.seekState != null,
                            hasRadioControls = playbackState.radioControls != null
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(scrollConnectionModifier)
                            .verticalScroll(portraitScrollState)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(portraitSpec.topSpacerDp.dp))

                        HeroCenterpieceCard(
                            coverArtUrl = effectiveCoverArtUrl,
                            stationName = mediaState.stationName,
                            stationIconUrl = mediaState.stationIconUrl,
                            stationColor = stationColor,
                            artworkSize = portraitSpec.artworkSizeDp.dp,
                            isCoverArtLoaded = isCoverArtLoaded,
                            isSubdued = isSubdued,
                            onImageState = { imageState = it },
                            onArtworkClick = if (isCoverArtLoaded) {
                                { showArtworkLightbox = true }
                            } else {
                                null
                            }
                        )

                        Spacer(modifier = Modifier.height(portraitSpec.identityGapDp.dp))

                        FullscreenIdentityAndPillsSlot(
                            state = identityCrossfadeState,
                            minHeight = portraitSpec.identityAndPillsMinHeightDp.dp,
                            pillsGap = portraitSpec.pillsGapDp.dp,
                            compact = portraitSpec.compact,
                            label = "portrait_identity_crossfade"
                        )

                        Spacer(modifier = Modifier.height(portraitSpec.controlsGapDp.dp))

                        playbackState.seekState?.let { seek ->
                            FullscreenSeekBar(
                                seekState = seek,
                                onSeekTo = playbackController::onSeekTo
                            )
                            Spacer(modifier = Modifier.height(portraitSpec.controlsGapDp.dp))
                        }

                        FullscreenTransportRow(
                            playbackState = playbackState,
                            playbackController = playbackController,
                            playButtonSize = portraitSpec.transportPlaySizeDp.dp,
                            skipButtonSize = portraitSpec.transportSkipSizeDp.dp,
                            playButtonFocusRequester = playButtonFocusRequester
                        )

                        playbackState.radioControls?.let { radioControls ->
                            Spacer(modifier = Modifier.height(portraitSpec.controlsGapDp.dp))
                            FullscreenRadioControlsRow(
                                controls = radioControls,
                                onToggleFavorite = playbackController::onToggleFavorite,
                                onToggleRecording = playbackController::onToggleRecording,
                                onOpenSleepTimer = playbackController::onOpenSleepTimer,
                                onOpenAlarm = playbackController::onOpenAlarm,
                                tileMinHeight = portraitSpec.radioTileMinHeightDp.dp
                            )
                        }

                        Spacer(modifier = Modifier.height(portraitSpec.controlsGapDp.dp))

                        SongActionRow(
                            artist = mediaState.artist,
                            title = identity.primaryTitle,
                            stationName = mediaState.stationName,
                            bitrate = mediaState.bitrate,
                            streamUrl = mediaState.streamUrl,
                            info = effectiveInfo,
                            showSpotifySaveButton = visibility.showSpotifySave,
                            isSpotifyTrackSaved = mediaState.isSpotifyTrackSaved,
                            isSpotifySaveInProgress = mediaState.isSpotifySaveInProgress,
                            onSaveToSpotify = onSaveToSpotify,
                            context = context,
                            compact = portraitSpec.actionButtonCompact,
                            showMusicServices = visibility.showSpotify
                        )

                        AnimatedVisibility(
                            visible = visibility.showLyricsSection,
                            enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                            exit = fadeOut(tween(180)) + shrinkVertically(tween(180))
                        ) {
                            FullscreenLyricsBlock(
                                artist = mediaState.artist,
                                title = mediaState.title,
                                stationName = mediaState.stationName,
                                lyrics = effectiveInfo.lyrics,
                                isLoadingLyrics = mediaState.isLoadingLyrics,
                                topSpacing = 16.dp,
                                bottomSpacing = 0.dp,
                                label = "portrait_lyrics_crossfade"
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (showArtworkLightbox && isCoverArtLoaded) {
        ArtworkLightboxDialog(
            coverArtUrl = effectiveCoverArtUrl,
            title = identity.primaryTitle,
            artist = identity.subtitle,
            stationName = mediaState.stationName,
            stationIconUrl = mediaState.stationIconUrl,
            onDismiss = { showArtworkLightbox = false }
        )
    }
}

@Composable
private fun FullscreenPlayerTopBar(
    stationName: String,
    bitrate: String,
    playbackStatus: String,
    recordingIndicator: FullscreenRecordingIndicatorState?,
    clockState: ClockDisplayState?,
    isTvDevice: Boolean,
    screenWidthDp: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val subtitle = remember(bitrate, playbackStatus) {
        formatFullscreenTopBarSubtitle(bitrate = bitrate, playbackStatus = playbackStatus)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.28f))
        )

        if (clockState == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        view.performHapticTap()
                        onDismiss()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Crossfade(
                    targetState = stationName to subtitle,
                    animationSpec = tween(durationMillis = 300),
                    label = "topbar_station_crossfade",
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                ) { (displayStation, displaySubtitle) ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = displayStation,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                lineHeight = 22.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = displaySubtitle.ifBlank { " " },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (displaySubtitle.isBlank()) {
                                Color.Transparent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (recordingIndicator?.isRecording == true) {
                    RecordingLiveBadge(durationMs = recordingIndicator.durationMs)
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }
        } else {
            val isRecording = recordingIndicator?.isRecording == true
            val isWideTopBar = screenWidthDp >= AppConfig.UI.Layout.WIDTH_THRESHOLD_WIDE_SCREEN_DP
            val clockTier = resolveFullscreenTopBarClockTier(
                isTvDevice = isTvDevice,
                screenWidthDp = screenWidthDp,
                isRecording = isRecording
            )

            BalancedTopBarRow(
                gap = if (isWideTopBar) 12.dp else 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                leading = {
                    IconButton(
                        onClick = {
                            view.performHapticTap()
                            onDismiss()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                },
                center = {
                    AnimatedContent(
                        targetState = stationName to subtitle,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(durationMillis = 300)) togetherWith
                                fadeOut(animationSpec = tween(durationMillis = 300))
                        },
                        contentAlignment = Alignment.Center,
                        label = "topbar_station_crossfade"
                    ) { (displayStation, displaySubtitle) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = displayStation,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    lineHeight = 22.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = displaySubtitle.ifBlank { " " },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (displaySubtitle.isBlank()) {
                                    Color.Transparent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isWideTopBar) 10.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isRecording) {
                            RecordingLiveBadge(
                                durationMs = recordingIndicator.durationMs,
                                compact = !isWideTopBar
                            )
                        }
                        FullscreenTopBarClock(
                            clockState = clockState,
                            tier = clockTier,
                            modifier = Modifier.padding(end = if (isWideTopBar) 8.dp else 4.dp)
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun BalancedTopBarRow(
    gap: Dp,
    leading: @Composable () -> Unit,
    center: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Layout(
        modifier = modifier,
        content = {
            Box(modifier = Modifier.layoutId("leading")) { leading() }
            Box(modifier = Modifier.layoutId("center")) { center() }
            Box(modifier = Modifier.layoutId("trailing")) { trailing() }
        }
    ) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val leadingMeasurable = measurables.first { it.layoutId == "leading" }
        val centerMeasurable = measurables.first { it.layoutId == "center" }
        val trailingMeasurable = measurables.first { it.layoutId == "trailing" }

        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val leadingPlaceable = leadingMeasurable.measure(childConstraints)
        val trailingPlaceable = trailingMeasurable.measure(
            childConstraints.copy(
                maxWidth = if (constraints.hasBoundedWidth) {
                    (constraints.maxWidth - leadingPlaceable.width - gapPx).coerceAtLeast(0)
                } else {
                    Constraints.Infinity
                }
            )
        )
        val centerMaxWidth = if (constraints.hasBoundedWidth) {
            (constraints.maxWidth - leadingPlaceable.width - trailingPlaceable.width - (gapPx * 2))
                .coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
        val centerPlaceable = centerMeasurable.measure(
            childConstraints.copy(maxWidth = centerMaxWidth)
        )

        val totalWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            leadingPlaceable.width + gapPx + centerPlaceable.width + gapPx + trailingPlaceable.width
        }
        val totalHeight = maxOf(
            constraints.minHeight,
            leadingPlaceable.height,
            centerPlaceable.height,
            trailingPlaceable.height
        )

        val centerX = resolveFullscreenTopBarCenterX(
            totalWidth = totalWidth,
            leadingWidth = leadingPlaceable.width,
            trailingWidth = trailingPlaceable.width,
            centerWidth = centerPlaceable.width,
            gap = gapPx
        )

        layout(totalWidth, totalHeight) {
            leadingPlaceable.placeRelative(
                x = 0,
                y = (totalHeight - leadingPlaceable.height) / 2
            )
            centerPlaceable.placeRelative(
                x = centerX,
                y = (totalHeight - centerPlaceable.height) / 2
            )
            trailingPlaceable.placeRelative(
                x = (totalWidth - trailingPlaceable.width).coerceAtLeast(0),
                y = (totalHeight - trailingPlaceable.height) / 2
            )
        }
    }
}

@Composable
private fun FullscreenFetchProgressLine(visible: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(250))
        ) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                trackColor = Color.Transparent
            )
        }
    }
}

@Composable
private fun CompactLandscapeStationHeader(
    stationName: String,
    bitrate: String,
    playbackStatus: String,
    recordingIndicator: FullscreenRecordingIndicatorState?,
    clockState: ClockDisplayState?,
    modifier: Modifier = Modifier
) {
    val cleanStation = stationName.trim()
    val subtitle = remember(bitrate, playbackStatus) {
        formatFullscreenTopBarSubtitle(bitrate = bitrate, playbackStatus = playbackStatus)
    }
    val isRecording = recordingIndicator?.isRecording == true
    val hasClock = clockState != null
    val alignStart = isRecording || hasClock
    val stationColor = MaterialTheme.colorScheme.onSurface
    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant
    val stationStyle = MaterialTheme.typography.titleMedium.copy(
        fontSize = 15.sp,
        lineHeight = 20.sp
    )
    val subtitleStyle = MaterialTheme.typography.labelMedium
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignStart) Arrangement.Start else Arrangement.Center
    ) {
        Crossfade(
            targetState = cleanStation to subtitle,
            animationSpec = tween(durationMillis = 260),
            label = "compact_landscape_header_crossfade",
            modifier = Modifier.weight(1f, fill = alignStart)
        ) { (displayStation, displaySubtitle) ->
            val headerText = buildAnnotatedString {
                if (displayStation.isNotEmpty()) {
                    withStyle(
                        SpanStyle(
                            fontSize = stationStyle.fontSize,
                            fontWeight = FontWeight.Bold,
                            color = stationColor
                        )
                    ) {
                        append(displayStation)
                    }
                }
                if (displaySubtitle.isNotEmpty()) {
                    withStyle(
                        SpanStyle(
                            fontSize = subtitleStyle.fontSize,
                            fontWeight = subtitleStyle.fontWeight ?: FontWeight.Medium,
                            color = subtitleColor
                        )
                    ) {
                        append(if (displayStation.isNotEmpty()) " • $displaySubtitle" else displaySubtitle)
                    }
                } else if (displayStation.isEmpty()) {
                    append(" ")
                }
            }
            Text(
                text = headerText,
                style = stationStyle,
                textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
                maxLines = if (hasClock) 1 else Int.MAX_VALUE,
                overflow = if (hasClock) TextOverflow.Ellipsis else TextOverflow.Clip,
                modifier = if (alignStart) Modifier.fillMaxWidth() else Modifier
            )
        }
        if (hasClock) {
            Spacer(modifier = Modifier.width(if (isRecording) 6.dp else 8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isRecording) {
                    RecordingLiveBadge(
                        durationMs = recordingIndicator.durationMs,
                        compact = true
                    )
                }
                FullscreenCompactHeaderClock(
                    clockState = clockState,
                    dense = isRecording
                )
            }
        } else if (isRecording) {
            Spacer(modifier = Modifier.width(8.dp))
            RecordingLiveBadge(durationMs = recordingIndicator.durationMs)
        }
    }
}

private data class FullscreenIdentityCrossfadeState(
    val identity: FullscreenIdentityDisplay,
    val isTrack: Boolean,
    val pillInfo: SongAdditionalInfo,
    val isSearchingInfo: Boolean
)

@Composable
private fun FullscreenIdentityAndPillsSlot(
    state: FullscreenIdentityCrossfadeState,
    minHeight: Dp,
    pillsGap: Dp,
    compact: Boolean,
    label: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight),
        contentAlignment = Alignment.TopCenter
    ) {
        Crossfade(
            targetState = state,
            animationSpec = tween(durationMillis = 280),
            label = label,
            modifier = Modifier.fillMaxWidth()
        ) { current ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TrackIdentityBlock(
                    title = current.identity.primaryTitle,
                    artist = current.identity.subtitle,
                    album = current.identity.album,
                    centered = true,
                    isTrackStyle = current.isTrack,
                    compact = compact,
                    extra = current.identity.extra,
                    unlimitedLines = true
                )
                val showPills = hasFullscreenMetadataPills(
                    info = current.pillInfo,
                    isTrack = current.isTrack,
                    isFetchingInfo = current.isSearchingInfo
                )
                if (showPills) {
                    Spacer(modifier = Modifier.height(pillsGap))
                    MetadataAndSourcePills(
                        info = current.pillInfo,
                        stationName = "",
                        bitrate = "",
                        centered = true,
                        isSearchingInfo = current.isTrack && current.isSearchingInfo,
                        showSourcePill = false
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenLyricsBlock(
    artist: String,
    title: String,
    stationName: String,
    lyrics: String?,
    isLoadingLyrics: Boolean,
    topSpacing: Dp,
    bottomSpacing: Dp,
    label: String
) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth()) {
        if (topSpacing > 0.dp) {
            Spacer(modifier = Modifier.height(topSpacing))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(14.dp))

        Crossfade(
            targetState = Triple(artist, title, lyrics),
            animationSpec = tween(durationMillis = 280),
            label = label
        ) { (lyricsArtist, lyricsTitle, lyricsText) ->
            LyricsStatusSection(
                lyrics = lyricsText,
                isLoadingLyrics = isLoadingLyrics,
                artist = lyricsArtist,
                title = lyricsTitle.ifBlank { stationName },
                onCopyLyrics = { text -> copyLyricsWithFeedback(context, text) },
                onSearchLyricsOnline = {
                    openLyricsWebSearch(
                        context,
                        lyricsArtist,
                        lyricsTitle.ifBlank { stationName }
                    )
                }
            )
        }

        if (bottomSpacing > 0.dp) {
            Spacer(modifier = Modifier.height(bottomSpacing))
        }
    }
}

@Composable
private fun RecordingLiveBadge(
    durationMs: Long,
    compact: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "fullscreen_rec_dot")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fullscreen_rec_dot_alpha"
    )
    Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
        shape = RoundedCornerShape(if (compact) 10.dp else 12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 6.dp else 8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = alpha))
            )
            Text(
                text = "REC ${formatMmSsTimer(durationMs)}",
                style = if (compact) {
                    MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontFeatureSettings = "tnum"
                    )
                } else {
                    MaterialTheme.typography.labelMedium
                },
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun HeroCenterpieceCard(
    coverArtUrl: String?,
    stationName: String,
    stationIconUrl: String,
    stationColor: Color,
    artworkSize: Dp,
    isCoverArtLoaded: Boolean,
    isSubdued: Boolean,
    onImageState: (AsyncImagePainter.State) -> Unit,
    onArtworkClick: (() -> Unit)?
) {
    val targetGlowColor = if (isCoverArtLoaded) MaterialTheme.colorScheme.primary else stationColor
    val animatedGlowColor by animateColorAsState(
        targetValue = targetGlowColor,
        animationSpec = tween(durationMillis = 450),
        label = "hero_glow_color"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = when {
            isSubdued -> 0.07f
            isCoverArtLoaded -> 0.20f
            else -> 0.13f
        },
        animationSpec = tween(durationMillis = 360),
        label = "hero_glow_alpha"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val glowRadius = (artworkSize.toPx() / 2f) + 18.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animatedGlowColor.copy(alpha = glowAlpha),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = center
                )
            }
    ) {
        HeroArtworkCard(
            coverArtUrl = coverArtUrl,
            stationName = stationName,
            stationIconUrl = stationIconUrl,
            size = artworkSize,
            cornerRadius = 18.dp,
            isImageLoaded = isCoverArtLoaded,
            isSubdued = isSubdued,
            onState = onImageState,
            onClick = onArtworkClick
        )
    }
}

@Composable
private fun FullscreenSeekBar(
    seekState: FullscreenSeekState,
    onSeekTo: (Long) -> Unit
) {
    val safeDuration = seekState.durationMs.coerceAtLeast(1L)
    val progress = (seekState.positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = progress,
            enabled = seekState.canSeek,
            onValueChange = { fraction ->
                onSeekTo((fraction * safeDuration).toLong())
            },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatMmSsTimer(seekState.positionMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatMmSsTimer(seekState.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FullscreenTransportRow(
    playbackState: FullscreenPlaybackState,
    playbackController: FullscreenPlaybackController,
    playButtonSize: Dp = 72.dp,
    skipButtonSize: Dp = 56.dp,
    playButtonFocusRequester: FocusRequester? = null
) {
    val view = LocalView.current
    val skipIconSize = if (skipButtonSize < 52.dp) 26.dp else 30.dp
    val playIconSize = if (playButtonSize < 66.dp) 32.dp else 38.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = {
                view.performHapticTap()
                playbackController.onPrevious()
            },
            enabled = playbackState.canSkipPrevious,
            shape = CircleShape,
            color = if (playbackState.canSkipPrevious) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            },
            border = BorderStroke(
                1.dp,
                if (playbackState.canSkipPrevious) {
                    MaterialTheme.colorScheme.outline
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                }
            ),
            modifier = Modifier.size(skipButtonSize)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.cd_previous_station),
                    tint = if (playbackState.canSkipPrevious) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    },
                    modifier = Modifier.size(skipIconSize)
                )
            }
        }

        Surface(
            onClick = {
                view.performHapticTap()
                playbackController.onPlayPause()
            },
            enabled = playbackState.canPlayPause,
            shape = CircleShape,
            color = if (playbackState.isPlaying) {
                MaterialTheme.colorScheme.primary
            } else if (playbackState.canPlayPause) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            },
            border = BorderStroke(
                width = 1.5.dp,
                color = if (playbackState.canPlayPause) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                }
            ),
            modifier = Modifier
                .size(playButtonSize)
                .then(
                    if (playButtonFocusRequester != null) {
                        Modifier.focusRequester(playButtonFocusRequester)
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (playbackState.isPlaying) R.string.action_pause else R.string.action_play
                    ),
                    tint = if (playbackState.isPlaying) {
                        Color.Black
                    } else if (playbackState.canPlayPause) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    },
                    modifier = Modifier.size(playIconSize)
                )
            }
        }

        Surface(
            onClick = {
                view.performHapticTap()
                playbackController.onNext()
            },
            enabled = playbackState.canSkipNext,
            shape = CircleShape,
            color = if (playbackState.canSkipNext) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            },
            border = BorderStroke(
                1.dp,
                if (playbackState.canSkipNext) {
                    MaterialTheme.colorScheme.outline
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                }
            ),
            modifier = Modifier.size(skipButtonSize)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.cd_next_station),
                    tint = if (playbackState.canSkipNext) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    },
                    modifier = Modifier.size(skipIconSize)
                )
            }
        }
    }
}

@Composable
private fun FullscreenRadioControlsRow(
    controls: FullscreenRadioControlsState,
    onToggleFavorite: () -> Unit,
    onToggleRecording: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAlarm: () -> Unit,
    tileMinHeight: Dp = 56.dp
) {
    val view = LocalView.current
    val sleepLabel = if (controls.sleepTimerRemainingMs > 0L) {
        formatMmSsTimer(controls.sleepTimerRemainingMs)
    } else {
        stringResource(R.string.player_sleep_short)
    }
    val alarmClock = formatNextAlarmClockLabel(controls.nextAlarmTimeMillis)
    val alarmLabel = alarmClock ?: stringResource(R.string.player_alarm_short)
    val isSleepActive = controls.sleepTimerRemainingMs > 0L
    val isAlarmActive = controls.nextAlarmTimeMillis != null

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioControlPillTile(
            icon = if (controls.isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
            label = stringResource(R.string.player_favorite_short),
            enabled = controls.canToggleFavorite,
            isActive = controls.isFavorite,
            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
            activeContentColor = MaterialTheme.colorScheme.onSecondary,
            activeBorderColor = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.65f),
            minHeight = tileMinHeight,
            modifier = Modifier.weight(1f),
            onClick = { view.performHapticTap(); onToggleFavorite() }
        )

        RadioControlPillTile(
            icon = if (controls.isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
            label = stringResource(if (controls.isRecording) R.string.action_stop else R.string.action_record),
            enabled = controls.canRecord,
            isActive = controls.isRecording,
            activeContainerColor = MaterialTheme.colorScheme.error,
            activeContentColor = Color.White,
            activeBorderColor = MaterialTheme.colorScheme.error,
            inactiveContentColor = MaterialTheme.colorScheme.error,
            minHeight = tileMinHeight,
            modifier = Modifier.weight(1f),
            onClick = { view.performHapticTap(); onToggleRecording() }
        )

        RadioControlPillTile(
            icon = Icons.Default.Bedtime,
            label = sleepLabel,
            enabled = controls.canOpenSleepTimer,
            isActive = isSleepActive,
            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
            activeContentColor = MaterialTheme.colorScheme.secondary,
            activeBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
            minHeight = tileMinHeight,
            modifier = Modifier.weight(1f),
            onClick = { view.performHapticTap(); onOpenSleepTimer() }
        )

        RadioControlPillTile(
            icon = if (isAlarmActive) Icons.Default.AlarmOn else Icons.Default.AlarmAdd,
            label = alarmLabel,
            enabled = controls.canOpenAlarm,
            isActive = isAlarmActive,
            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
            activeContentColor = MaterialTheme.colorScheme.tertiary,
            activeBorderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f),
            minHeight = tileMinHeight,
            modifier = Modifier.weight(1f),
            onClick = { view.performHapticTap(); onOpenAlarm() }
        )
    }
}

@Composable
private fun RadioControlPillTile(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    isActive: Boolean,
    activeContainerColor: Color,
    activeContentColor: Color,
    activeBorderColor: Color,
    modifier: Modifier = Modifier,
    minHeight: Dp = 56.dp,
    inactiveContainerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    inactiveContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    inactiveBorderColor: Color = MaterialTheme.colorScheme.outline,
    onClick: () -> Unit
) {
    val containerColor = when {
        isActive -> activeContainerColor
        enabled -> inactiveContainerColor
        else -> inactiveContainerColor.copy(alpha = 0.48f)
    }
    val contentColor = when {
        isActive -> activeContentColor
        enabled -> inactiveContentColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    val borderColor = when {
        isActive -> activeBorderColor
        enabled -> inactiveBorderColor
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.48f)
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        modifier = modifier.heightIn(min = minHeight)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 390, heightDp = 820)
@Composable
private fun FullscreenPlayerPortraitPlayingPreview() {
    val alarmTime = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 7)
        set(Calendar.MINUTE, 30)
    }.timeInMillis

    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Raadio Elmar",
                title = "Kauges külas",
                artist = "Curly Strings",
                bitrate = "128 kbps",
                streamUrl = "https://example.com/elmar",
                info = SongAdditionalInfo(
                    album = "Üle ilma",
                    year = "2014",
                    genre = "Folk",
                    trackNumber = 2,
                    durationMs = 212_000L,
                    lyrics = "Kauges külas, vanaema juures...",
                    spotifyTrackId = "12345"
                ),
                showSpotifySaveButton = true,
                isSpotifyTrackSaved = false
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                recordingIndicator = FullscreenRecordingIndicatorState(
                    isRecording = true,
                    durationMs = 83_000L,
                    savedCount = 2
                ),
                radioControls = FullscreenRadioControlsState(
                    isFavorite = true,
                    canToggleFavorite = true,
                    isRecording = true,
                    canRecord = true,
                    sleepTimerRemainingMs = 905_000L,
                    canOpenSleepTimer = true,
                    nextAlarmTimeMillis = alarmTime,
                    nextAlarmStationName = "Vikerraadio",
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 390, heightDp = 820)
@Composable
private fun FullscreenPlayerPortraitBroadcastPausedPreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Vikerraadio",
                title = "Vikerraadio",
                artist = "",
                bitrate = "",
                streamUrl = "https://example.com/viker"
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = false,
                playbackStatusLabel = "Peatatud",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                radioControls = FullscreenRadioControlsState(
                    isFavorite = false,
                    canToggleFavorite = true,
                    isRecording = false,
                    canRecord = false,
                    sleepTimerRemainingMs = 0L,
                    canOpenSleepTimer = false,
                    nextAlarmTimeMillis = null,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 360, heightDp = 640)
@Composable
private fun FullscreenPlayerPortraitCompactTrackSearchingPreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Sky Plus",
                title = "Blinding Lights",
                artist = "The Weeknd",
                bitrate = "128 kbps",
                streamUrl = "https://example.com/sky",
                isFetchingInfo = true,
                isLoadingLyrics = true
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                radioControls = FullscreenRadioControlsState(
                    isFavorite = false,
                    canToggleFavorite = true,
                    isRecording = false,
                    canRecord = true,
                    canOpenSleepTimer = true,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 390, heightDp = 820)
@Composable
private fun FullscreenPlayerPortraitBroadcastLivePreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Vikerraadio",
                title = "Vikerraadio",
                artist = "Aktuaalne kaamera",
                bitrate = "128 kbps",
                streamUrl = "https://example.com/viker"
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                radioControls = FullscreenRadioControlsState(
                    isFavorite = true,
                    canToggleFavorite = true,
                    isRecording = false,
                    canRecord = true,
                    canOpenSleepTimer = true,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 840, heightDp = 400)
@Composable
private fun FullscreenPlayerLandscapePreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Rock FM",
                title = "Back in Black",
                artist = "AC/DC",
                bitrate = "192 kbps",
                streamUrl = "https://example.com/rock",
                info = SongAdditionalInfo(
                    album = "Back in Black",
                    year = "1980",
                    genre = "Rock",
                    durationMs = 255_000L,
                    spotifyTrackId = "abc"
                ),
                showSpotifySaveButton = true,
                isSpotifyTrackSaved = true
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                radioControls = FullscreenRadioControlsState(
                    isFavorite = true,
                    canToggleFavorite = true,
                    isRecording = false,
                    canRecord = true,
                    sleepTimerRemainingMs = 600_000L,
                    canOpenSleepTimer = true,
                    nextAlarmTimeMillis = null,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 840, heightDp = 400)
@Composable
private fun FullscreenPlayerLandscapeBroadcastPausedPreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Klassikaraadio",
                title = "Klassikaraadio",
                artist = "Otseeeter",
                bitrate = "",
                streamUrl = "https://example.com/klassika"
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = false,
                playbackStatusLabel = "Peatatud",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                radioControls = FullscreenRadioControlsState(
                    isFavorite = false,
                    canToggleFavorite = true,
                    isRecording = false,
                    canRecord = false,
                    canOpenSleepTimer = false,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 1280, heightDp = 800)
@Composable
private fun FullscreenPlayerTabletLandscapePreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "R2 Rock",
                title = "One",
                artist = "METALLICA",
                bitrate = "320 kbps",
                streamUrl = "https://example.com/r2rock",
                info = SongAdditionalInfo(
                    album = "...And Justice for All",
                    year = "1988",
                    genre = "Metal",
                    durationMs = 446_000L,
                    lyrics = "I can't remember anything..."
                )
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                recordingIndicator = FullscreenRecordingIndicatorState(
                    isRecording = true,
                    durationMs = 30_000L,
                    savedCount = 1
                ),
                radioControls = FullscreenRadioControlsState(
                    isFavorite = false,
                    canToggleFavorite = true,
                    isRecording = true,
                    canRecord = true,
                    canOpenSleepTimer = true,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController
        )
    }
}

@Preview(name = "Portrait - Clock ON", showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 390, heightDp = 820)
@Composable
private fun FullscreenPlayerPortraitClockPreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Raadio Elmar",
                title = "Kauges külas",
                artist = "Curly Strings",
                bitrate = "128 kbps",
                streamUrl = "https://example.com/elmar",
                info = SongAdditionalInfo(
                    album = "Üle ilma",
                    year = "2014",
                    genre = "Folk",
                    durationMs = 212_000L
                )
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                radioControls = FullscreenRadioControlsState(
                    isFavorite = true,
                    canToggleFavorite = true,
                    canRecord = true,
                    canOpenSleepTimer = true,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController,
            clockState = ClockDisplayState(timeText = "09:42", dateText = "K, 30. dets")
        )
    }
}

@Preview(name = "Portrait - Clock ON + Recording (12h)", showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 360, heightDp = 640)
@Composable
private fun FullscreenPlayerPortraitClockRecordingPreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Raadio Elmar",
                title = "Kauges külas",
                artist = "Curly Strings",
                bitrate = "128 kbps",
                streamUrl = "https://example.com/elmar"
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Playing",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                recordingIndicator = FullscreenRecordingIndicatorState(
                    isRecording = true,
                    durationMs = 83_000L,
                    savedCount = 2
                ),
                radioControls = FullscreenRadioControlsState(
                    isFavorite = true,
                    canToggleFavorite = true,
                    isRecording = true,
                    canRecord = true,
                    canOpenSleepTimer = true,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController,
            clockState = ClockDisplayState(timeText = "9:42 AM", dateText = "Wed, Dec 30")
        )
    }
}

@Preview(name = "Compact Landscape - Clock ON", showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 840, heightDp = 400)
@Composable
private fun FullscreenPlayerCompactLandscapeClockPreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Rock FM",
                title = "Back in Black",
                artist = "AC/DC",
                bitrate = "192 kbps",
                streamUrl = "https://example.com/rock",
                info = SongAdditionalInfo(
                    album = "Back in Black",
                    year = "1980",
                    genre = "Rock",
                    durationMs = 255_000L
                )
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                radioControls = FullscreenRadioControlsState(
                    isFavorite = true,
                    canToggleFavorite = true,
                    canRecord = true,
                    canOpenSleepTimer = true,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController,
            clockState = ClockDisplayState(timeText = "14:05", dateText = "K, 30. dets")
        )
    }
}

@Preview(name = "Compact Landscape - Clock ON + Recording", showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 840, heightDp = 400)
@Composable
private fun FullscreenPlayerCompactLandscapeClockRecordingPreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Rock FM",
                title = "Back in Black",
                artist = "AC/DC",
                bitrate = "192 kbps",
                streamUrl = "https://example.com/rock"
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                recordingIndicator = FullscreenRecordingIndicatorState(
                    isRecording = true,
                    durationMs = 125_000L,
                    savedCount = 1
                ),
                radioControls = FullscreenRadioControlsState(
                    isFavorite = true,
                    canToggleFavorite = true,
                    isRecording = true,
                    canRecord = true,
                    canOpenSleepTimer = true,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController,
            clockState = ClockDisplayState(timeText = "14:05", dateText = "K, 30. dets")
        )
    }
}

@Preview(name = "TV Landscape - Clock ON", showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 960, heightDp = 540)
@Composable
private fun FullscreenPlayerTvLandscapeClockPreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "Vikerraadio",
                title = "Vikerraadio",
                artist = "Aktuaalne kaamera",
                bitrate = "128 kbps",
                streamUrl = "https://example.com/viker"
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                radioControls = FullscreenRadioControlsState(
                    isFavorite = true,
                    canToggleFavorite = true,
                    canRecord = true,
                    canOpenSleepTimer = true,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController,
            clockState = ClockDisplayState(timeText = "21:38", dateText = "K, 30. dets")
        )
    }
}

@Preview(name = "TV Landscape - Clock ON + Recording", showBackground = true, backgroundColor = 0xFF0A0C10, widthDp = 960, heightDp = 540)
@Composable
private fun FullscreenPlayerTvLandscapeClockRecordingPreview() {
    KellraadioTheme {
        FullscreenPlayerScreen(
            mediaState = FullscreenPlayerMediaState(
                stationName = "R2 Rock",
                title = "One",
                artist = "METALLICA",
                bitrate = "320 kbps",
                streamUrl = "https://example.com/r2rock",
                info = SongAdditionalInfo(
                    album = "...And Justice for All",
                    year = "1988",
                    genre = "Metal",
                    durationMs = 446_000L
                )
            ),
            playbackState = FullscreenPlaybackState(
                isPlaying = true,
                playbackStatusLabel = "Mängib",
                canPlayPause = true,
                canSkipPrevious = true,
                canSkipNext = true,
                recordingIndicator = FullscreenRecordingIndicatorState(
                    isRecording = true,
                    durationMs = 45_000L,
                    savedCount = 1
                ),
                radioControls = FullscreenRadioControlsState(
                    isFavorite = false,
                    canToggleFavorite = true,
                    isRecording = true,
                    canRecord = true,
                    canOpenSleepTimer = true,
                    canOpenAlarm = true
                )
            ),
            playbackController = NoOpFullscreenPlaybackController,
            clockState = ClockDisplayState(timeText = "21:38", dateText = "K, 30. dets")
        )
    }
}
