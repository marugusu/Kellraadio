package app.radiorecalarm

import java.util.Locale

sealed interface StationSectionId {
    val stableKey: String

    data object Favorites : StationSectionId {
        override val stableKey: String = "favorites"
    }

    data class Subgroup(val name: String) : StationSectionId {
        override val stableKey: String = "subgroup:$name"
    }

    data object Uncategorized : StationSectionId {
        override val stableKey: String = "uncategorized"
    }

    data object MyStations : StationSectionId {
        override val stableKey: String = "my_stations"
    }
}

data class StationSection(
    val id: StationSectionId,
    val stations: List<RadioStation>,
    val hasMultipleCountries: Boolean
) {
    val count: Int
        get() = stations.size

    fun shouldShowFlags(showFlagsSetting: Boolean): Boolean =
        showFlagsSetting && hasMultipleCountries
}

sealed interface SectionedGridItem {
    val itemKey: String
    val sectionId: StationSectionId

    data class Header(val section: StationSection) : SectionedGridItem {
        override val itemKey: String = "header:${section.id.stableKey}"
        override val sectionId: StationSectionId = section.id
    }

    data class Station(
        override val sectionId: StationSectionId,
        val station: RadioStation,
        val showFlagsInSection: Boolean
    ) : SectionedGridItem {
        override val itemKey: String = "station:${sectionId.stableKey}:${station.id}"
    }
}

data class SectionedStationLayout(
    val sections: List<StationSection>,
    val items: List<SectionedGridItem>,
    val sectionStartIndexById: Map<StationSectionId, Int>
) {
    fun headerIndexOf(sectionId: StationSectionId): Int? =
        sectionStartIndexById[sectionId]

    fun resolveActiveSectionId(firstVisibleItemIndex: Int): StationSectionId? {
        if (items.isEmpty()) return null
        return items[firstVisibleItemIndex.coerceIn(0, items.lastIndex)].sectionId
    }

    fun favoritesNavigationList(): List<RadioStation> =
        sections.firstOrNull { it.id == StationSectionId.Favorites }?.stations.orEmpty()

    fun allSectionsNavigationList(): List<RadioStation> =
        sections
            .filter { it.id != StationSectionId.Favorites }
            .flatMap { it.stations }
            .distinctBy { it.id }
            .ifEmpty { sections.flatMap { it.stations }.distinctBy { it.id } }

    fun findStationItemIndex(stationId: Int, preferFavoritesSection: Boolean): Int {
        if (stationId == -1 || items.isEmpty()) return -1
        var favoriteIndex = -1
        var primaryIndex = -1
        items.forEachIndexed { index, item ->
            if (item is SectionedGridItem.Station && item.station.id == stationId) {
                if (item.sectionId == StationSectionId.Favorites) {
                    if (favoriteIndex == -1) favoriteIndex = index
                } else {
                    if (primaryIndex == -1) primaryIndex = index
                }
            }
        }
        return if (preferFavoritesSection) {
            if (favoriteIndex != -1) favoriteIndex else primaryIndex
        } else {
            if (primaryIndex != -1) primaryIndex else favoriteIndex
        }
    }

    fun resolveAutoScrollTargetIndex(stationId: Int, preferFavoritesSection: Boolean): Int {
        val stationIndex = findStationItemIndex(stationId, preferFavoritesSection)
        if (stationIndex < 0) return -1
        return if (stationIndex > 0 && items[stationIndex - 1] is SectionedGridItem.Header) {
            stationIndex - 1
        } else {
            stationIndex
        }
    }
}

/**
 * Pure layout builder for the single-country one-page sectioned station view (C1, ADR-0015).
 * Produces ordered sections (Favorites -> curated Subgroups -> optional Uncategorized -> MyStations),
 * section-scoped unique grid keys, and automatic per-section flag visibility.
 */
object SingleCountryStationSections {

    private const val ESTONIAN_OTHER_SUBGROUP = "Muud"

    fun build(
        stations: List<RadioStation>,
        scope: CuratedStationScope.SingleCountry
    ): SectionedStationLayout {
        val visible = StationListFilter.visibleStations(stations, scope)
        if (visible.isEmpty()) {
            return SectionedStationLayout(
                sections = emptyList(),
                items = emptyList(),
                sectionStartIndexById = emptyMap()
            )
        }

        val normalizedCountry = CuratedStationScope.normalizeCountryCode(scope.countryCode)
            ?: scope.countryCode.trim().uppercase(Locale.US)

        val sections = mutableListOf<StationSection>()

        val favorites = StationListFilter.filterAndSortStations(visible, StationListFilter.CATEGORY_FAVORITES)
        if (favorites.isNotEmpty()) {
            sections.add(createSection(StationSectionId.Favorites, favorites))
        }

        val curatedInCountry = visible.filter {
            !it.isUserStation && it.countryCode.equals(normalizedCountry, ignoreCase = true)
        }
        val groupedBySubgroup = linkedMapOf<String, MutableList<RadioStation>>()
        val uncategorized = mutableListOf<RadioStation>()

        curatedInCountry.forEach { station ->
            val cleanCategory = station.category.trim()
            if (cleanCategory.isEmpty()) {
                uncategorized.add(station)
            } else {
                groupedBySubgroup.getOrPut(cleanCategory) { mutableListOf() }.add(station)
            }
        }

        val sortedSubgroups = sortSubgroupNames(normalizedCountry, groupedBySubgroup.keys)
        sortedSubgroups.forEach { subgroupName ->
            val groupStations = groupedBySubgroup[subgroupName]
            if (!groupStations.isNullOrEmpty()) {
                sections.add(createSection(StationSectionId.Subgroup(subgroupName), groupStations))
            }
        }

        if (uncategorized.isNotEmpty()) {
            sections.add(createSection(StationSectionId.Uncategorized, uncategorized))
        }

        val myStations = visible.filter { it.isUserStation }
        if (myStations.isNotEmpty()) {
            sections.add(createSection(StationSectionId.MyStations, myStations))
        }

        val items = mutableListOf<SectionedGridItem>()
        val startIndexById = linkedMapOf<StationSectionId, Int>()

        sections.forEach { section ->
            startIndexById[section.id] = items.size
            items.add(SectionedGridItem.Header(section))
            section.stations.forEach { station ->
                items.add(
                    SectionedGridItem.Station(
                        sectionId = section.id,
                        station = station,
                        showFlagsInSection = section.hasMultipleCountries
                    )
                )
            }
        }

        return SectionedStationLayout(
            sections = sections,
            items = items,
            sectionStartIndexById = startIndexById
        )
    }

    private fun createSection(id: StationSectionId, stations: List<RadioStation>): StationSection {
        val distinctCountries = stations
            .mapNotNull { CuratedStationScope.normalizeCountryCode(it.countryCode) }
            .toSet()
        return StationSection(
            id = id,
            stations = stations,
            hasMultipleCountries = distinctCountries.size > 1
        )
    }

    private fun sortSubgroupNames(countryCode: String, names: Collection<String>): List<String> {
        if (countryCode != "EE") {
            return names.sortedWith(compareBy { it })
        }

        val customOrder = AppConfig.UI.ESTONIAN_SUB_CATEGORY_ORDER
        return names.sortedWith(
            compareBy<String> { name ->
                val isMuud = name.equals(ESTONIAN_OTHER_SUBGROUP, ignoreCase = true)
                if (isMuud) {
                    2
                } else if (customOrder.indexOf(name) != -1) {
                    0
                } else {
                    1
                }
            }.thenBy { name ->
                val index = customOrder.indexOf(name)
                if (index != -1) index else Int.MAX_VALUE
            }.thenBy { it }
        )
    }
}
