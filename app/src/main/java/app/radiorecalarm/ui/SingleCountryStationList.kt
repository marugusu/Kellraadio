package app.radiorecalarm.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.radiorecalarm.CuratedStationScope
import app.radiorecalarm.R
import app.radiorecalarm.RadioStation
import app.radiorecalarm.SectionedGridItem
import app.radiorecalarm.SectionedStationLayout
import app.radiorecalarm.SingleCountryStationSections
import app.radiorecalarm.StationSectionId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
internal fun SingleCountryStationList(
    sectionLayout: SectionedStationLayout,
    countryCode: String,
    selectedStationId: Int,
    preferFavoritesSection: Boolean,
    playbackState: StationPlaybackState,
    columnCount: Int,
    showFlags: Boolean,
    listPadding: PaddingValues,
    isReorderMode: Boolean = false,
    onStationSelect: (RadioStation, StationSectionId) -> Unit,
    onStationLongClick: (RadioStation) -> Unit,
    onColumnCountChange: (Int) -> Unit,
    onEnterReorderMode: () -> Unit = {},
    onExitReorderMode: () -> Unit = {},
    onSaveFavoritesOrder: (List<RadioStation>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val favoritesLabel = stringResource(R.string.cat_favorites)
    val myStationsLabel = stringResource(R.string.cat_my_stations)
    val otherLabel = stringResource(R.string.cat_other)

    fun sectionDisplayName(id: StationSectionId): String = when (id) {
        StationSectionId.Favorites -> favoritesLabel
        is StationSectionId.Subgroup -> id.name
        StationSectionId.Uncategorized -> otherLabel
        StationSectionId.MyStations -> myStationsLabel
    }

    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val favoritesSection = remember(sectionLayout.sections) {
        sectionLayout.sections.firstOrNull { it.id == StationSectionId.Favorites }
    }
    val visibleFavorites = favoritesSection?.stations.orEmpty()
    val activeReorderMode = isReorderMode && visibleFavorites.isNotEmpty()

    LaunchedEffect(isReorderMode, visibleFavorites.isEmpty()) {
        if (isReorderMode && visibleFavorites.isEmpty()) {
            onExitReorderMode()
        }
    }

    key(countryCode) {
        val gridState = rememberLazyGridState()
        val reorderGridState = rememberLazyGridState()
        val chipRowListState = rememberLazyListState()
        val coroutineScope = rememberCoroutineScope()
        val latestSectionLayout by rememberUpdatedState(sectionLayout)

        var activeSectionId by remember {
            mutableStateOf(sectionLayout.sections.firstOrNull()?.id)
        }
        var activeJumpToken by remember { mutableIntStateOf(0) }
        var isProgrammaticScroll by remember { mutableStateOf(false) }
        var lockedScrollPosition by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        var jumpJob by remember { mutableStateOf<Job?>(null) }
        var hasCompletedInitialScroll by remember { mutableStateOf(false) }
        var lastAutoScrolledStationId by remember { mutableIntStateOf(Int.MIN_VALUE) }

        var workingFavorites by remember { mutableStateOf(visibleFavorites) }
        val dragDropState = rememberGridDragDropState(
            gridState = reorderGridState,
            itemsProvider = { workingFavorites.map { it.id } },
            onMove = { fromIndex, toIndex ->
                if (fromIndex in workingFavorites.indices && toIndex in workingFavorites.indices && fromIndex != toIndex) {
                    val updated = workingFavorites.toMutableList()
                    val moved = updated.removeAt(fromIndex)
                    updated.add(toIndex, moved)
                    workingFavorites = updated
                }
            },
            onSwapFeedback = { view.performHapticTap() },
            onDragEnd = { onSaveFavoritesOrder(workingFavorites) }
        )

        LaunchedEffect(visibleFavorites, activeReorderMode, dragDropState.draggedItemId) {
            if (dragDropState.draggedItemId == null) {
                workingFavorites = visibleFavorites
            }
        }

        val effectiveActiveSectionId = remember(activeSectionId, sectionLayout.sections) {
            if (activeSectionId != null && sectionLayout.sections.any { it.id == activeSectionId }) {
                activeSectionId
            } else {
                sectionLayout.sections.firstOrNull()?.id
            }
        }

        LaunchedEffect(sectionLayout.sections) {
            if (activeSectionId == null || sectionLayout.sections.none { it.id == activeSectionId }) {
                activeSectionId = sectionLayout.sections.firstOrNull()?.id
                lockedScrollPosition = null
            }
        }

        LaunchedEffect(gridState, sectionLayout, activeReorderMode) {
            if (activeReorderMode) return@LaunchedEffect
            snapshotFlow {
                Triple(
                    gridState.firstVisibleItemIndex,
                    gridState.firstVisibleItemScrollOffset,
                    gridState.isScrollInProgress
                )
            }
                .distinctUntilChanged()
                .collect { (firstIndex, firstOffset, _) ->
                    if (isProgrammaticScroll) return@collect

                    val currentPos = firstIndex to firstOffset
                    val locked = lockedScrollPosition
                    if (locked != null) {
                        if (locked == currentPos) {
                            return@collect
                        } else {
                            lockedScrollPosition = null
                        }
                    }

                    val resolved = sectionLayout.resolveActiveSectionId(firstIndex)
                    if (resolved != null && resolved != activeSectionId) {
                        activeSectionId = resolved
                    }
                }
        }

        LaunchedEffect(selectedStationId, preferFavoritesSection, activeReorderMode) {
            if (activeReorderMode) return@LaunchedEffect
            snapshotFlow { gridState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
            val currentLayout = latestSectionLayout
            if (currentLayout.items.isEmpty()) return@LaunchedEffect

            val isInitial = !hasCompletedInitialScroll
            val stationChanged = selectedStationId != lastAutoScrolledStationId
            if (!isInitial && !stationChanged) return@LaunchedEffect

            hasCompletedInitialScroll = true
            lastAutoScrolledStationId = selectedStationId

            val stationItemIndex = currentLayout.findStationItemIndex(
                stationId = selectedStationId,
                preferFavoritesSection = preferFavoritesSection
            )
            if (stationItemIndex < 0) return@LaunchedEffect

            val scrollTargetIndex = currentLayout.resolveAutoScrollTargetIndex(
                stationId = selectedStationId,
                preferFavoritesSection = preferFavoritesSection
            ).takeIf { it >= 0 } ?: stationItemIndex

            val layoutInfo = gridState.layoutInfo
            val visibleItem = layoutInfo.visibleItemsInfo.find { it.index == stationItemIndex }

            if (isInitial) {
                if (visibleItem == null) {
                    jumpJob?.cancel()
                    val token = ++activeJumpToken
                    isProgrammaticScroll = true
                    lockedScrollPosition = null
                    try {
                        gridState.scrollToItem(index = scrollTargetIndex, scrollOffset = 0)
                        currentLayout.items.getOrNull(stationItemIndex)?.sectionId?.let { sectionId ->
                            activeSectionId = sectionId
                        }
                        lockedScrollPosition = gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                    } finally {
                        if (activeJumpToken == token) {
                            isProgrammaticScroll = false
                        }
                    }
                }
            } else {
                val isFullyVisible = visibleItem != null &&
                    visibleItem.offset.y >= layoutInfo.viewportStartOffset &&
                    (visibleItem.offset.y + visibleItem.size.height) <= layoutInfo.viewportEndOffset
                if (!isFullyVisible && !gridState.isScrollInProgress) {
                    jumpJob?.cancel()
                    val token = ++activeJumpToken
                    isProgrammaticScroll = true
                    lockedScrollPosition = null
                    var completedNormally = false
                    try {
                        gridState.animateScrollToItem(index = scrollTargetIndex, scrollOffset = 0)
                        completedNormally = true
                    } catch (_: CancellationException) {
                        // Interrupted by manual user scroll or chip jump; do not fight user input
                    } finally {
                        if (activeJumpToken == token) {
                            if (completedNormally) {
                                currentLayout.items.getOrNull(stationItemIndex)?.sectionId?.let { sectionId ->
                                    activeSectionId = sectionId
                                }
                                lockedScrollPosition = gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                            }
                            isProgrammaticScroll = false
                        }
                    }
                }
            }
        }

        LaunchedEffect(effectiveActiveSectionId, sectionLayout.sections, activeReorderMode) {
            if (activeReorderMode) return@LaunchedEffect
            val targetId = effectiveActiveSectionId ?: return@LaunchedEffect
            val index = sectionLayout.sections.indexOfFirst { it.id == targetId }
            if (index >= 0) {
                val layoutInfo = chipRowListState.layoutInfo
                val visibleItem = layoutInfo.visibleItemsInfo.find { it.index == index }
                val isFullyVisible = visibleItem != null &&
                    visibleItem.offset >= layoutInfo.viewportStartOffset &&
                    (visibleItem.offset + visibleItem.size) <= layoutInfo.viewportEndOffset
                if (!isFullyVisible) {
                    val viewportWidth = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
                    val targetOffset = if (viewportWidth > 0) -(viewportWidth / 3) else 0
                    chipRowListState.animateScrollToItem(index, scrollOffset = targetOffset)
                }
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(listPadding)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            if (activeReorderMode) {
                ReorderModeBanner(onDone = onExitReorderMode)
            } else {
                // Single-row top bar: section jump chips + reorder button (if >1 favorite) + column count selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        state = chipRowListState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(
                            items = sectionLayout.sections,
                            key = { it.id.stableKey }
                        ) { section ->
                            SectionJumpChip(
                                label = sectionDisplayName(section.id),
                                sectionId = section.id,
                                isSelected = section.id == effectiveActiveSectionId,
                                onClick = {
                                    view.performHapticTap()
                                    val targetIndex = sectionLayout.headerIndexOf(section.id) ?: return@SectionJumpChip
                                    activeSectionId = section.id
                                    val token = ++activeJumpToken
                                    isProgrammaticScroll = true
                                    lockedScrollPosition = null
                                    jumpJob?.cancel()
                                    jumpJob = coroutineScope.launch {
                                        var completedNormally = false
                                        try {
                                            gridState.animateScrollToItem(index = targetIndex, scrollOffset = 0)
                                            completedNormally = true
                                        } catch (_: CancellationException) {
                                            // Interrupted by user scroll or another chip tap
                                        } finally {
                                            if (activeJumpToken == token) {
                                                if (completedNormally) {
                                                    lockedScrollPosition = gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                                                }
                                                isProgrammaticScroll = false
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(18.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    Spacer(modifier = Modifier.width(6.dp))

                    if (visibleFavorites.size > 1) {
                        ReorderModeButton(onClick = onEnterReorderMode)
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    ColumnCountSelector(
                        currentCols = columnCount,
                        onColumnCountChange = onColumnCountChange
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            )

            if (activeReorderMode) {
                val handleZoneWidthPx = with(density) { if (columnCount == 1) 56.dp.toPx() else 36.dp.toPx() }
                val showFlagsInFavorites = showFlags && (favoritesSection?.hasMultipleCountries == true)
                LazyVerticalGrid(
                    state = reorderGridState,
                    columns = GridCells.Fixed(columnCount),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .reorderGridDragContainer(
                            dragDropState = dragDropState,
                            enabled = true,
                            handleZoneWidthPx = handleZoneWidthPx,
                            onDragStartFeedback = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                        ),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 80.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(if (columnCount == 1) 6.dp else 8.dp)
                ) {
                    items(workingFavorites, key = { it.id }) { station ->
                        val isDragging = dragDropState.draggedItemId == station.id
                        val itemModifier = Modifier
                            .zIndex(if (isDragging) 1f else 0f)
                            .then(if (!isDragging) Modifier.animateItem() else Modifier)
                            .graphicsLayer {
                                if (isDragging) {
                                    val translation = dragDropState.draggedItemTranslation
                                    translationX = translation.x
                                    translationY = translation.y
                                    scaleX = 1.03f
                                    scaleY = 1.03f
                                    shadowElevation = 16f
                                }
                            }

                        StationGridItem(
                            station = station,
                            isSelected = station.id == selectedStationId,
                            playbackState = playbackState,
                            onClick = { onStationSelect(station, StationSectionId.Favorites) },
                            onLongClick = { onStationLongClick(station) },
                            showFavoriteIcon = false,
                            showFlag = showFlagsInFavorites,
                            columnCount = columnCount,
                            isReorderMode = true,
                            isDragging = isDragging,
                            modifier = itemModifier
                        )
                    }
                }
            } else {
                val firstSectionId = sectionLayout.sections.firstOrNull()?.id
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(columnCount),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 80.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(if (columnCount == 1) 6.dp else 8.dp)
                ) {
                    sectionLayout.items.forEach { gridItem ->
                        when (gridItem) {
                            is SectionedGridItem.Header -> {
                                val isFirstSection = gridItem.section.id == firstSectionId
                                item(
                                    key = gridItem.itemKey,
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "section_header"
                                ) {
                                    StationSectionHeader(
                                        label = sectionDisplayName(gridItem.section.id),
                                        sectionId = gridItem.section.id,
                                        count = gridItem.section.count,
                                        isFirstSection = isFirstSection
                                    )
                                }
                            }

                            is SectionedGridItem.Station -> {
                                item(
                                    key = gridItem.itemKey,
                                    contentType = "station_card"
                                ) {
                                    StationGridItem(
                                        station = gridItem.station,
                                        isSelected = gridItem.station.id == selectedStationId,
                                        playbackState = playbackState,
                                        onClick = { onStationSelect(gridItem.station, gridItem.sectionId) },
                                        onLongClick = { onStationLongClick(gridItem.station) },
                                        showFavoriteIcon = gridItem.sectionId != StationSectionId.Favorites,
                                        showFlag = showFlags && gridItem.showFlagsInSection,
                                        columnCount = columnCount
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionJumpChip(
    label: String,
    sectionId: StationSectionId,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val containerColor = when {
        isFocused && isSelected -> MaterialTheme.colorScheme.primaryContainer
        isFocused -> MaterialTheme.colorScheme.secondaryContainer
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val border = when {
        isFocused -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        isSelected -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
        else -> null
    }
    val textColor = when {
        isFocused && isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        isFocused -> MaterialTheme.colorScheme.onSecondaryContainer
        isSelected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val leadingIcon = when (sectionId) {
        StationSectionId.Favorites -> Icons.Default.Star
        StationSectionId.MyStations -> Icons.Default.Bookmark
        else -> null
    }

    Surface(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isSelected && sectionId == StationSectionId.Favorites) {
                        MaterialTheme.colorScheme.onSecondary
                    } else {
                        textColor.copy(alpha = 0.85f)
                    },
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.2.sp,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StationSectionHeader(
    label: String,
    sectionId: StationSectionId,
    count: Int,
    isFirstSection: Boolean
) {
    val leadingIcon = when (sectionId) {
        StationSectionId.Favorites -> Icons.Default.Star
        StationSectionId.MyStations -> Icons.Default.Bookmark
        else -> null
    }
    val iconTint = when (sectionId) {
        StationSectionId.Favorites -> MaterialTheme.colorScheme.onSecondary
        StationSectionId.MyStations -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false }
            .padding(
                top = if (isFirstSection) 2.dp else 12.dp,
                bottom = 2.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = label.uppercase(Locale.getDefault()),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
        ) {
            Text(
                text = count.toString(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        )
    }
}

private fun sampleSectionedStations(): List<RadioStation> = listOf(
    RadioStation(id = 1, name = "Vikerraadio", url = "https://icecast.err.ee/vikerraadio.mp3", countryCode = "EE", category = "ERR", isFavorite = true, favoriteOrder = 1),
    RadioStation(id = 2, name = "Raadio 2", url = "https://icecast.err.ee/raadio2.mp3", countryCode = "EE", category = "ERR"),
    RadioStation(id = 3, name = "Raadio Elmar", url = "https://stream.duo/elmar.mp3", countryCode = "EE", category = "Duo"),
    RadioStation(id = 4, name = "Rock FM", url = "https://stream.sky/rockfm.mp3", countryCode = "EE", category = "Sky", isFavorite = true, favoriteOrder = 2),
    RadioStation(id = 5, name = "Star FM", url = "https://stream.tv3/starfm.mp3", countryCode = "EE", category = "TV3"),
    RadioStation(id = 6, name = "My Foreign", url = "https://example.com/de.mp3", countryCode = "DE", isUserStation = true, isFavorite = true, favoriteOrder = 3),
    RadioStation(id = 7, name = "My Local", url = "https://example.com/ee.mp3", countryCode = "EE", isUserStation = true)
)

@Preview(showBackground = true)
@Composable
private fun SingleCountryStationListPortraitPreview() {
    val scope = CuratedStationScope.SingleCountry("EE")
    val layout = SingleCountryStationSections.build(sampleSectionedStations(), scope)
    MaterialTheme(colorScheme = darkColorScheme()) {
        SingleCountryStationList(
            sectionLayout = layout,
            countryCode = scope.countryCode,
            selectedStationId = 4,
            preferFavoritesSection = true,
            playbackState = StationPlaybackState.PLAYING,
            columnCount = 3,
            showFlags = true,
            listPadding = PaddingValues(horizontal = 16.dp),
            onStationSelect = { _, _ -> },
            onStationLongClick = {},
            onColumnCountChange = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 720, heightDp = 360)
@Composable
private fun SingleCountryStationListListModePreview() {
    val scope = CuratedStationScope.SingleCountry("EE")
    val layout = SingleCountryStationSections.build(sampleSectionedStations(), scope)
    MaterialTheme(colorScheme = darkColorScheme()) {
        SingleCountryStationList(
            sectionLayout = layout,
            countryCode = scope.countryCode,
            selectedStationId = 1,
            preferFavoritesSection = false,
            playbackState = StationPlaybackState.PLAYING,
            columnCount = 1,
            showFlags = true,
            listPadding = PaddingValues(horizontal = 12.dp),
            onStationSelect = { _, _ -> },
            onStationLongClick = {},
            onColumnCountChange = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SingleCountryStationListReorderPreview() {
    val scope = CuratedStationScope.SingleCountry("EE")
    val layout = SingleCountryStationSections.build(sampleSectionedStations(), scope)
    MaterialTheme(colorScheme = darkColorScheme()) {
        SingleCountryStationList(
            sectionLayout = layout,
            countryCode = scope.countryCode,
            selectedStationId = 1,
            preferFavoritesSection = true,
            playbackState = StationPlaybackState.PLAYING,
            columnCount = 2,
            showFlags = true,
            listPadding = PaddingValues(horizontal = 16.dp),
            isReorderMode = true,
            onStationSelect = { _, _ -> },
            onStationLongClick = {},
            onColumnCountChange = {}
        )
    }
}
