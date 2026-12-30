package app.radiorecalarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SingleCountryStationSectionsTest {

    @Test
    fun build_emptyAndMissingCountryStations() {
        val emptyLayout = SingleCountryStationSections.build(
            stations = emptyList(),
            scope = CuratedStationScope.SingleCountry("EE")
        )
        assertTrue(emptyLayout.sections.isEmpty())
        assertTrue(emptyLayout.items.isEmpty())
        assertTrue(emptyLayout.sectionStartIndexById.isEmpty())
        assertNull(emptyLayout.resolveActiveSectionId(0))

        val onlyOtherCountry = listOf(
            RadioStation(id = 1, name = "Yle 1", url = "https://fi/1", countryCode = "FI", category = "YLE")
        )
        val noMatchingLayout = SingleCountryStationSections.build(
            stations = onlyOtherCountry,
            scope = CuratedStationScope.SingleCountry("EE")
        )
        assertTrue(noMatchingLayout.sections.isEmpty())
        assertTrue(noMatchingLayout.items.isEmpty())

        val onlyUserStations = listOf(
            RadioStation(id = 10, name = "My Foreign", url = "https://de/my", countryCode = "DE", isUserStation = true, category = "Jazz")
        )
        val userOnlyLayout = SingleCountryStationSections.build(
            stations = onlyUserStations,
            scope = CuratedStationScope.SingleCountry("EE")
        )
        assertEquals(listOf(StationSectionId.MyStations), userOnlyLayout.sections.map { it.id })
        assertEquals(listOf(10), userOnlyLayout.sections.single().stations.map { it.id })
    }

    @Test
    fun build_estonianSectionOrderIncludesFavoritesSubgroupsMuudUncategorizedAndMyStations() {
        val stations = listOf(
            RadioStation(id = 1, name = "Vikerraadio", url = "https://ee/1", countryCode = "EE", category = "ERR", isFavorite = true, favoriteOrder = 2),
            RadioStation(id = 2, name = "Star FM", url = "https://ee/2", countryCode = "EE", category = "TV3"),
            RadioStation(id = 3, name = "Rock FM", url = "https://ee/3", countryCode = "EE", category = "Sky", isFavorite = true, favoriteOrder = 1),
            RadioStation(id = 4, name = "Elmar", url = "https://ee/4", countryCode = "EE", category = "Duo"),
            RadioStation(id = 5, name = "Muud 1", url = "https://ee/5", countryCode = "EE", category = "Muud"),
            RadioStation(id = 6, name = "Alpha Custom", url = "https://ee/6", countryCode = "EE", category = "Alpha"),
            RadioStation(id = 7, name = "No Cat", url = "https://ee/7", countryCode = "EE", category = "   "),
            RadioStation(id = 8, name = "My EE Jazz", url = "https://ee/8", countryCode = "EE", category = "Jazz", isUserStation = true, isFavorite = true, favoriteOrder = 3),
            RadioStation(id = 9, name = "My DE News", url = "https://de/9", countryCode = "DE", category = "News", isUserStation = true),
            RadioStation(id = 10, name = "Yle 1", url = "https://fi/10", countryCode = "FI", category = "YLE", isFavorite = true, favoriteOrder = 0)
        )

        val layout = SingleCountryStationSections.build(
            stations = stations,
            scope = CuratedStationScope.SingleCountry("ee")
        )

        assertEquals(
            listOf(
                StationSectionId.Favorites,
                StationSectionId.Subgroup("ERR"),
                StationSectionId.Subgroup("Duo"),
                StationSectionId.Subgroup("Sky"),
                StationSectionId.Subgroup("TV3"),
                StationSectionId.Subgroup("Alpha"),
                StationSectionId.Subgroup("Muud"),
                StationSectionId.Uncategorized,
                StationSectionId.MyStations
            ),
            layout.sections.map { it.id }
        )

        // Favorites contains only visible favorites ordered by favoriteOrder (Yle 1 is excluded)
        assertEquals(
            listOf(3, 1, 8),
            layout.sections.first { it.id == StationSectionId.Favorites }.stations.map { it.id }
        )

        // User stations stay in MyStations (and Favorites if starred), not in curated subgroup sections
        assertTrue(layout.sections.none { it.id == StationSectionId.Subgroup("Jazz") })
        assertTrue(layout.sections.none { it.id == StationSectionId.Subgroup("News") })
        assertEquals(
            listOf(8, 9),
            layout.sections.first { it.id == StationSectionId.MyStations }.stations.map { it.id }
        )
    }

    @Test
    fun build_nonEstonianCountrySortsSubgroupsAlphabeticallyAndOmitsEmptySections() {
        val stations = listOf(
            RadioStation(id = 1, name = "Rock FI", url = "https://fi/1", countryCode = "FI", category = "Rock"),
            RadioStation(id = 2, name = "Yle 1", url = "https://fi/2", countryCode = "FI", category = "YLE"),
            RadioStation(id = 3, name = "Pop FI", url = "https://fi/3", countryCode = "FI", category = "Pop")
        )

        val layout = SingleCountryStationSections.build(
            stations = stations,
            scope = CuratedStationScope.SingleCountry("FI")
        )

        assertEquals(
            listOf(
                StationSectionId.Subgroup("Pop"),
                StationSectionId.Subgroup("Rock"),
                StationSectionId.Subgroup("YLE")
            ),
            layout.sections.map { it.id }
        )
        assertFalse(layout.sections.any { it.id == StationSectionId.Favorites })
        assertFalse(layout.sections.any { it.id == StationSectionId.Uncategorized })
        assertFalse(layout.sections.any { it.id == StationSectionId.MyStations })
    }

    @Test
    fun build_duplicateStationsAcrossSectionsHaveStrictlyUniqueItemKeys() {
        val stations = listOf(
            RadioStation(id = 1, name = "Vikerraadio", url = "https://ee/1", countryCode = "EE", category = "ERR", isFavorite = true, favoriteOrder = 1),
            RadioStation(id = 2, name = "My Fav", url = "https://ee/2", countryCode = "EE", category = "Rock", isUserStation = true, isFavorite = true, favoriteOrder = 2)
        )

        val layout = SingleCountryStationSections.build(
            stations = stations,
            scope = CuratedStationScope.SingleCountry("EE")
        )

        val allKeys = layout.items.map { it.itemKey }
        assertEquals(allKeys.size, allKeys.toSet().size)

        // Station 1 appears twice (Favorites + ERR) and station 2 appears twice (Favorites + MyStations)
        val stationItems = layout.items.filterIsInstance<SectionedGridItem.Station>()
        assertEquals(2, stationItems.count { it.station.id == 1 })
        assertEquals(2, stationItems.count { it.station.id == 2 })
    }

    @Test
    fun build_flagVisibilityRuleHidesRepeatedFlagsAndShowsFlagsForMixedCountrySections() {
        val uniformStations = listOf(
            RadioStation(id = 1, name = "Vikerraadio", url = "https://ee/1", countryCode = "EE", category = "ERR", isFavorite = true),
            RadioStation(id = 2, name = "My EE", url = "https://ee/2", countryCode = "EE", isUserStation = true, isFavorite = true),
            RadioStation(id = 3, name = "My Blank", url = "https://x/3", countryCode = "", isUserStation = true)
        )
        val uniformLayout = SingleCountryStationSections.build(
            stations = uniformStations,
            scope = CuratedStationScope.SingleCountry("EE")
        )
        uniformLayout.sections.forEach { section ->
            assertFalse("Expected uniform section ${section.id} to hide flags", section.hasMultipleCountries)
            assertFalse(section.shouldShowFlags(showFlagsSetting = true))
            assertFalse(section.shouldShowFlags(showFlagsSetting = false))
        }

        val mixedStations = listOf(
            RadioStation(id = 1, name = "Vikerraadio", url = "https://ee/1", countryCode = "EE", category = "ERR", isFavorite = true),
            RadioStation(id = 2, name = "My EE", url = "https://ee/2", countryCode = "EE", isUserStation = true),
            RadioStation(id = 3, name = "My DE", url = "https://de/3", countryCode = "DE", isUserStation = true, isFavorite = true)
        )
        val mixedLayout = SingleCountryStationSections.build(
            stations = mixedStations,
            scope = CuratedStationScope.SingleCountry("EE")
        )
        val favSection = mixedLayout.sections.first { it.id == StationSectionId.Favorites }
        val errSection = mixedLayout.sections.first { it.id == StationSectionId.Subgroup("ERR") }
        val mySection = mixedLayout.sections.first { it.id == StationSectionId.MyStations }

        assertTrue(favSection.hasMultipleCountries)
        assertTrue(favSection.shouldShowFlags(showFlagsSetting = true))
        assertFalse(favSection.shouldShowFlags(showFlagsSetting = false))

        assertFalse(errSection.hasMultipleCountries)
        assertFalse(errSection.shouldShowFlags(showFlagsSetting = true))

        assertTrue(mySection.hasMultipleCountries)
        assertTrue(mySection.shouldShowFlags(showFlagsSetting = true))
        assertFalse(mySection.shouldShowFlags(showFlagsSetting = false))
    }

    @Test
    fun sectionStartIndexAndActiveSectionResolutionMatchFlattenedItems() {
        val stations = listOf(
            RadioStation(id = 1, name = "Vikerraadio", url = "https://ee/1", countryCode = "EE", category = "ERR", isFavorite = true),
            RadioStation(id = 2, name = "Raadio 2", url = "https://ee/2", countryCode = "EE", category = "ERR"),
            RadioStation(id = 3, name = "Rock FM", url = "https://ee/3", countryCode = "EE", category = "Sky"),
            RadioStation(id = 4, name = "My Station", url = "https://ee/4", countryCode = "EE", isUserStation = true)
        )

        val layout = SingleCountryStationSections.build(
            stations = stations,
            scope = CuratedStationScope.SingleCountry("EE")
        )
        // Indices:
        // 0: Header(Favorites)
        // 1: Station(1)
        // 2: Header(ERR)
        // 3: Station(1)
        // 4: Station(2)
        // 5: Header(Sky)
        // 6: Station(3)
        // 7: Header(MyStations)
        // 8: Station(4)
        assertEquals(0, layout.headerIndexOf(StationSectionId.Favorites))
        assertEquals(2, layout.headerIndexOf(StationSectionId.Subgroup("ERR")))
        assertEquals(5, layout.headerIndexOf(StationSectionId.Subgroup("Sky")))
        assertEquals(7, layout.headerIndexOf(StationSectionId.MyStations))
        assertNull(layout.headerIndexOf(StationSectionId.Uncategorized))

        assertEquals(StationSectionId.Favorites, layout.resolveActiveSectionId(-5))
        assertEquals(StationSectionId.Favorites, layout.resolveActiveSectionId(0))
        assertEquals(StationSectionId.Favorites, layout.resolveActiveSectionId(1))
        assertEquals(StationSectionId.Subgroup("ERR"), layout.resolveActiveSectionId(2))
        assertEquals(StationSectionId.Subgroup("ERR"), layout.resolveActiveSectionId(4))
        assertEquals(StationSectionId.Subgroup("Sky"), layout.resolveActiveSectionId(5))
        assertEquals(StationSectionId.Subgroup("Sky"), layout.resolveActiveSectionId(6))
        assertEquals(StationSectionId.MyStations, layout.resolveActiveSectionId(7))
        assertEquals(StationSectionId.MyStations, layout.resolveActiveSectionId(8))
        assertEquals(StationSectionId.MyStations, layout.resolveActiveSectionId(99))
    }

    @Test
    fun navigationLists_separateFavoritesAndDeduplicateAllSectionsInVisualOrder() {
        val stations = listOf(
            RadioStation(id = 1, name = "Vikerraadio", url = "https://ee/1", countryCode = "EE", category = "ERR", isFavorite = true, favoriteOrder = 2),
            RadioStation(id = 2, name = "Raadio 2", url = "https://ee/2", countryCode = "EE", category = "ERR"),
            RadioStation(id = 3, name = "Elmar", url = "https://ee/3", countryCode = "EE", category = "Duo"),
            RadioStation(id = 4, name = "Rock FM", url = "https://ee/4", countryCode = "EE", category = "Sky", isFavorite = true, favoriteOrder = 1),
            RadioStation(id = 5, name = "My Fav", url = "https://de/5", countryCode = "DE", isUserStation = true, isFavorite = true, favoriteOrder = 3),
            RadioStation(id = 6, name = "My Local", url = "https://ee/6", countryCode = "EE", isUserStation = true)
        )

        val layout = SingleCountryStationSections.build(
            stations = stations,
            scope = CuratedStationScope.SingleCountry("EE")
        )

        assertEquals(listOf(4, 1, 5), layout.favoritesNavigationList().map { it.id })
        assertEquals(listOf(1, 2, 3, 4, 5, 6), layout.allSectionsNavigationList().map { it.id })
    }

    @Test
    fun findStationItemIndexAndAutoScrollTarget_respectPreferredSectionAndHeaders() {
        val stations = listOf(
            RadioStation(id = 1, name = "Vikerraadio", url = "https://ee/1", countryCode = "EE", category = "ERR", isFavorite = true, favoriteOrder = 1),
            RadioStation(id = 2, name = "Raadio 2", url = "https://ee/2", countryCode = "EE", category = "ERR"),
            RadioStation(id = 3, name = "Rock FM", url = "https://ee/3", countryCode = "EE", category = "Sky", isFavorite = true, favoriteOrder = 2),
            RadioStation(id = 4, name = "My Local", url = "https://ee/4", countryCode = "EE", isUserStation = true)
        )

        val layout = SingleCountryStationSections.build(
            stations = stations,
            scope = CuratedStationScope.SingleCountry("EE")
        )
        // Indices:
        // 0: Header(Favorites)
        // 1: Station(1) in Favorites
        // 2: Station(3) in Favorites
        // 3: Header(ERR)
        // 4: Station(1) in ERR
        // 5: Station(2) in ERR
        // 6: Header(Sky)
        // 7: Station(3) in Sky
        // 8: Header(MyStations)
        // 9: Station(4) in MyStations
        assertEquals(1, layout.findStationItemIndex(1, preferFavoritesSection = true))
        assertEquals(0, layout.resolveAutoScrollTargetIndex(1, preferFavoritesSection = true))

        assertEquals(4, layout.findStationItemIndex(1, preferFavoritesSection = false))
        assertEquals(3, layout.resolveAutoScrollTargetIndex(1, preferFavoritesSection = false))

        assertEquals(2, layout.findStationItemIndex(3, preferFavoritesSection = true))
        assertEquals(2, layout.resolveAutoScrollTargetIndex(3, preferFavoritesSection = true))

        assertEquals(7, layout.findStationItemIndex(3, preferFavoritesSection = false))
        assertEquals(6, layout.resolveAutoScrollTargetIndex(3, preferFavoritesSection = false))

        // Non-favorite station falls back to primary section even when preferFavoritesSection is true
        assertEquals(5, layout.findStationItemIndex(2, preferFavoritesSection = true))
        assertEquals(5, layout.resolveAutoScrollTargetIndex(2, preferFavoritesSection = true))
        assertEquals(9, layout.findStationItemIndex(4, preferFavoritesSection = true))
        assertEquals(8, layout.resolveAutoScrollTargetIndex(4, preferFavoritesSection = true))

        // Unknown / unselected station
        assertEquals(-1, layout.findStationItemIndex(-1, preferFavoritesSection = true))
        assertEquals(-1, layout.resolveAutoScrollTargetIndex(-1, preferFavoritesSection = true))
        assertEquals(-1, layout.findStationItemIndex(999, preferFavoritesSection = false))
        assertEquals(-1, layout.resolveAutoScrollTargetIndex(999, preferFavoritesSection = false))
    }
}
