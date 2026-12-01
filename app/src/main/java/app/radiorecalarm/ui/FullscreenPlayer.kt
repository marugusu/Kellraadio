package app.radiorecalarm.ui

import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import app.radiorecalarm.AppConfig
import app.radiorecalarm.R
import app.radiorecalarm.SongAdditionalInfo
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
    modifier: Modifier = Modifier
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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = dragOffsetY.value }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            FullscreenPlayerScreen(
                mediaState = mediaState,
                playbackState = playbackState,
                playbackController = playbackController,
                onSaveToSpotify = onSaveToSpotify,
                onDismiss = onDismiss,
                topBarDragModifier = Modifier.draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        coroutineScope.launch {
                            dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f))
                        }
                    },
                    onDragStopped = { velocity -> settleOrDismiss(velocity) }
                ),
                contentNestedScrollConnection = swipeNestedScrollConnection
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
    contentNestedScrollConnection: NestedScrollConnection? = null
) {
    val config = LocalConfiguration.current
    val context = LocalContext.current
    val isLandscapeWide = config.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        config.screenWidthDp >= AppConfig.UI.Layout.WIDTH_THRESHOLD_WIDE_SCREEN_DP

    val liveBroadcastLabel = stringResource(R.string.live_broadcast)
    val visibility = remember(mediaState, liveBroadcastLabel) {
        resolveFullscreenActionVisibility(mediaState, liveBroadcastLabel)
    }
    val isTrack = visibility.contentKind == FullscreenContentKind.TRACK
    val effectiveInfo = if (isTrack) mediaState.info else SongAdditionalInfo()
    val effectiveCoverArtUrl = effectiveInfo.coverArtUrl?.takeIf { it.isNotBlank() }
    val hasMetadataPills = remember(effectiveInfo, isTrack, mediaState.isFetchingInfo) {
        hasFullscreenMetadataPills(
            info = effectiveInfo,
            isTrack = isTrack,
            isFetchingInfo = mediaState.isFetchingInfo
        )
    }
    val identity = remember(mediaState, visibility.contentKind, liveBroadcastLabel) {
        resolveFullscreenIdentityDisplay(mediaState, visibility.contentKind, liveBroadcastLabel)
    }
    val isSubdued = !playbackState.isPlaying

    val stationColor = StationArtworkUtils.getStationColor(mediaState.stationName)
    val isBlurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val backgroundColor = MaterialTheme.colorScheme.background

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
            FullscreenPlayerTopBar(
                stationName = mediaState.stationName,
                bitrate = mediaState.bitrate,
                playbackStatus = playbackState.playbackStatusLabel,
                recordingIndicator = playbackState.recordingIndicator,
                onDismiss = onDismiss,
                modifier = topBarDragModifier
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isTrack && mediaState.isFetchingInfo,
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
                    val isCompactLandscapeHeight = containerMaxHeight < 420.dp
                    val controlsGap = if (isCompactLandscapeHeight) 10.dp else 14.dp
                    val hasExpandedLyrics = visibility.showLyricsSection && !effectiveInfo.lyrics.isNullOrBlank()

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                horizontal = 24.dp,
                                vertical = if (isCompactLandscapeHeight) 6.dp else 10.dp
                            ),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.43f)
                                .fillMaxHeight()
                                .then(scrollConnectionModifier)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            val artworkSize = min(
                                containerMaxWidth * 0.30f,
                                containerMaxHeight * 0.48f
                            ).coerceIn(96.dp, 228.dp)

                            HeroCenterpieceCard(
                                coverArtUrl = effectiveCoverArtUrl,
                                stationName = mediaState.stationName,
                                stationIconUrl = mediaState.stationIconUrl,
                                stationColor = stationColor,
                                artworkSize = artworkSize,
                                isCoverArtLoaded = isCoverArtLoaded,
                                isSubdued = isSubdued,
                                onImageState = { imageState = it },
                                onArtworkClick = if (isCoverArtLoaded) {
                                    { showArtworkLightbox = true }
                                } else {
                                    null
                                }
                            )

                            Spacer(modifier = Modifier.height(if (isCompactLandscapeHeight) 10.dp else 14.dp))

                            Crossfade(
                                targetState = identity,
                                animationSpec = tween(durationMillis = 320),
                                label = "landscape_identity_crossfade"
                            ) { currentIdentity ->
                                TrackIdentityBlock(
                                    title = currentIdentity.primaryTitle,
                                    artist = currentIdentity.subtitle,
                                    album = currentIdentity.album,
                                    centered = true,
                                    isTrackStyle = isTrack,
                                    compact = isCompactLandscapeHeight
                                )
                            }

                            if (hasMetadataPills) {
                                Spacer(modifier = Modifier.height(if (isCompactLandscapeHeight) 6.dp else 10.dp))

                                MetadataAndSourcePills(
                                    info = effectiveInfo,
                                    stationName = mediaState.stationName,
                                    bitrate = mediaState.bitrate,
                                    centered = true,
                                    isSearchingInfo = isTrack && mediaState.isFetchingInfo,
                                    showSourcePill = false
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.57f)
                                .fillMaxHeight()
                                .then(scrollConnectionModifier)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(
                                controlsGap,
                                if (hasExpandedLyrics) Alignment.Top else Alignment.CenterVertically
                            )
                        ) {
                            playbackState.seekState?.let { seek ->
                                FullscreenSeekBar(
                                    seekState = seek,
                                    onSeekTo = playbackController::onSeekTo
                                )
                            }

                            FullscreenTransportRow(
                                playbackState = playbackState,
                                playbackController = playbackController,
                                playButtonSize = if (isCompactLandscapeHeight) 60.dp else 72.dp,
                                skipButtonSize = if (isCompactLandscapeHeight) 48.dp else 56.dp
                            )

                            playbackState.radioControls?.let { radioControls ->
                                FullscreenRadioControlsRow(
                                    controls = radioControls,
                                    onToggleFavorite = playbackController::onToggleFavorite,
                                    onToggleRecording = playbackController::onToggleRecording,
                                    onOpenSleepTimer = playbackController::onOpenSleepTimer,
                                    onOpenAlarm = playbackController::onOpenAlarm,
                                    tileMinHeight = if (isCompactLandscapeHeight) 48.dp else 56.dp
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

                            if (visibility.showLyricsSection) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Crossfade(
                                    targetState = Triple(mediaState.artist, mediaState.title, effectiveInfo.lyrics),
                                    animationSpec = tween(durationMillis = 320),
                                    label = "landscape_lyrics_crossfade"
                                ) { (lyricsArtist, lyricsTitle, lyricsText) ->
                                    LyricsStatusSection(
                                        lyrics = lyricsText,
                                        isLoadingLyrics = mediaState.isLoadingLyrics,
                                        artist = lyricsArtist,
                                        title = lyricsTitle.ifBlank { mediaState.stationName },
                                        onCopyLyrics = { text -> copyLyricsWithFeedback(context, text) },
                                        onSearchLyricsOnline = {
                                            openLyricsWebSearch(
                                                context,
                                                lyricsArtist,
                                                lyricsTitle.ifBlank { mediaState.stationName }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val portraitSpec = remember(
                        containerMaxWidth,
                        containerMaxHeight,
                        playbackState.seekState != null,
                        !identity.album.isNullOrBlank(),
                        playbackState.radioControls != null,
                        hasMetadataPills
                    ) {
                        resolveFullscreenPortraitLayoutSpec(
                            availableWidthDp = containerMaxWidth.value,
                            availableHeightDp = containerMaxHeight.value,
                            hasSeekBar = playbackState.seekState != null,
                            hasAlbum = !identity.album.isNullOrBlank(),
                            hasRadioControls = playbackState.radioControls != null,
                            hasMetadataPills = hasMetadataPills
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(scrollConnectionModifier)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = if (visibility.showLyricsSection) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = containerMaxHeight)
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = if (visibility.showLyricsSection) {
                                Arrangement.Top
                            } else {
                                Arrangement.Center
                            }
                        ) {
                            if (visibility.showLyricsSection) {
                                Spacer(modifier = Modifier.height(portraitSpec.topSpacerDp.dp))
                            }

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

                            Crossfade(
                                targetState = identity,
                                animationSpec = tween(durationMillis = 320),
                                label = "portrait_identity_crossfade"
                            ) { currentIdentity ->
                                TrackIdentityBlock(
                                    title = currentIdentity.primaryTitle,
                                    artist = currentIdentity.subtitle,
                                    album = currentIdentity.album,
                                    centered = true,
                                    isTrackStyle = isTrack,
                                    compact = portraitSpec.compact
                                )
                            }

                            if (hasMetadataPills) {
                                Spacer(modifier = Modifier.height(portraitSpec.pillsGapDp.dp))

                                MetadataAndSourcePills(
                                    info = effectiveInfo,
                                    stationName = mediaState.stationName,
                                    bitrate = mediaState.bitrate,
                                    centered = true,
                                    isSearchingInfo = isTrack && mediaState.isFetchingInfo,
                                    showSourcePill = false
                                )
                            }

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
                                skipButtonSize = portraitSpec.transportSkipSizeDp.dp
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
                        }

                        if (visibility.showLyricsSection) {
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(14.dp))

                            Crossfade(
                                targetState = Triple(mediaState.artist, mediaState.title, effectiveInfo.lyrics),
                                animationSpec = tween(durationMillis = 320),
                                label = "portrait_lyrics_crossfade"
                            ) { (lyricsArtist, lyricsTitle, lyricsText) ->
                                LyricsStatusSection(
                                    lyrics = lyricsText,
                                    isLoadingLyrics = mediaState.isLoadingLyrics,
                                    artist = lyricsArtist,
                                    title = lyricsTitle.ifBlank { mediaState.stationName },
                                    onCopyLyrics = { text -> copyLyricsWithFeedback(context, text) },
                                    onSearchLyricsOnline = {
                                        openLyricsWebSearch(
                                            context,
                                            lyricsArtist,
                                            lyricsTitle.ifBlank { mediaState.stationName }
                                        )
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                        }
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
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (displaySubtitle.isNotBlank()) {
                        Text(
                            text = displaySubtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (recordingIndicator?.isRecording == true) {
                RecordingLiveBadge(durationMs = recordingIndicator.durationMs)
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }
    }
}

@Composable
private fun RecordingLiveBadge(durationMs: Long) {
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
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = alpha))
            )
            Text(
                text = "REC ${formatMmSsTimer(durationMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold,
                maxLines = 1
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
    skipButtonSize: Dp = 56.dp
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
            modifier = Modifier.size(playButtonSize)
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
