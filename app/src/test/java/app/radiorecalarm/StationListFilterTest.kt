package app.radiorecalarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StationListFilterTest {

    private val sampleStations = listOf(
        RadioStation(
            id = 1,
            name = "Vikerraadio",
            url = "https://icecast.err.ee/vikerraadio.mp3",
            priority = 2,
            category = "ERR",
            isFavorite = true,
            isUserStation = false,
            countryCode = "EE",
            favoriteOrder = 2
        ),
        RadioStation(
            id = 2,
            name = "Rock FM",
            url = "https://stream.skymedia.ee/live/RockFM",
            priority = 1,
            category = "Sky",
            isFavorite = true,
            isUserStation = false,
            countryCode = "EE",
            favoriteOrder = 1
        ),
        RadioStation(
            id = 3,
            name = "Yle Radio Suomi",
            url = "https://yle.example/suomi.mp3",
            priority = 1,
            category = "Uudised",
            isFavorite = false,
            isUserStation = false,
            countryCode = "FI"
        ),
        RadioStation(
            id = 4,
            name = "Minu Legacy Jaam",
            url = "https://example.com/legacy.mp3",
            category = "My",
            isFavorite = false,
            isUserStation = true,
            countryCode = "EE"
        ),
        RadioStation(
            id = 5,
            name = "Minu Jazz",
            url = "https://example.com/jazz.mp3",
            category = "Jazz",
            isFavorite = true,
            isUserStation = true,
            countryCode = "EE",
            favoriteOrder = 1
        )
    )

    @Test
    fun visibleStations_respectsCuratedScope() {
        val allVisible = StationListFilter.visibleStations(sampleStations, CuratedStationScope.AllCountries)
        assertEquals(5, allVisible.size)

        val userOnly = StationListFilter.visibleStations(sampleStations, CuratedStationScope.Hidden)
        assertEquals(listOf(4, 5), userOnly.map { it.id })

        val eeCuratedPlusAllUsers = StationListFilter.visibleStations(
            sampleStations,
            CuratedStationScope.SingleCountry("EE")
        )
        assertEquals(listOf(1, 2, 4, 5), eeCuratedPlusAllUsers.map { it.id })
    }

    @Test
    fun visibleStations_singleCountryKeepsAllUserStationsAndHidesOtherCuratedFavoritesNonDestructively() {
        val stations = listOf(
            RadioStation(id = 1, name = "Vikerraadio", url = "https://ee/v", countryCode = "EE", isFavorite = true, favoriteOrder = 2),
            RadioStation(id = 2, name = "Yle 1", url = "https://fi/1", countryCode = "FI", isFavorite = true, favoriteOrder = 1),
            RadioStation(id = 3, name = "My German", url = "https://de/my", countryCode = "DE", isUserStation = true, isFavorite = true, favoriteOrder = 3),
            RadioStation(id = 4, name = "My No Country", url = "https://x/my", countryCode = "", isUserStation = true, isFavorite = false)
        )

        val eeVisible = StationListFilter.visibleStations(stations, CuratedStationScope.SingleCountry("EE"))
        assertEquals(listOf(1, 3, 4), eeVisible.map { it.id })

        val eeFavs = StationListFilter.filterAndSortStations(eeVisible, StationListFilter.CATEGORY_FAVORITES)
        assertEquals(listOf(1, 3), eeFavs.map { it.id })

        // Switching back to AllCountries restores FI favorite with star and original favoriteOrder intact
        val restoredVisible = StationListFilter.visibleStations(stations, CuratedStationScope.AllCountries)
        val restoredFavs = StationListFilter.filterAndSortStations(restoredVisible, StationListFilter.CATEGORY_FAVORITES)
        assertEquals(listOf(2, 1, 3), restoredFavs.map { it.id })
        assertTrue(restoredFavs.first().isFavorite)
        assertEquals(1, restoredFavs.first().favoriteOrder)
    }

    @Test
    fun buildMainCategories_handlesEmptyFavoritesMyCountriesAndHideCurated() {
        assertEquals(emptyList<String>(), StationListFilter.buildMainCategories(emptyList(), CuratedStationScope.AllCountries))

        val categoriesAll = StationListFilter.buildMainCategories(sampleStations, CuratedStationScope.AllCountries)
        assertEquals(listOf("Favorites", "My", "EE", "FI", "All"), categoriesAll)

        val userOnlyStations = StationListFilter.visibleStations(sampleStations, CuratedStationScope.Hidden)
        val categoriesHidden = StationListFilter.buildMainCategories(userOnlyStations, CuratedStationScope.Hidden)
        assertEquals(listOf("Favorites", "My", "EE"), categoriesHidden)
        assertFalse(categoriesHidden.contains("All"))

        val curatedNoFavs = sampleStations.filter { !it.isUserStation }.map { it.copy(isFavorite = false) }
        val categoriesCurated = StationListFilter.buildMainCategories(curatedNoFavs, CuratedStationScope.AllCountries)
        assertEquals(listOf("EE", "FI", "All"), categoriesCurated)
    }

    @Test
    fun resolveValidCategory_switchesWhenSelectedTabDisappears() {
        val available = listOf("EE", "FI", "All")
        assertEquals("EE", StationListFilter.resolveValidCategory("Favorites", available))
        assertEquals("EE", StationListFilter.resolveValidCategory("My", available))
        assertEquals("FI", StationListFilter.resolveValidCategory("FI", available))
        assertEquals("Favorites", StationListFilter.resolveValidCategory("Favorites", emptyList()))
    }

    @Test
    fun buildSubCategories_ignoresLegacyMyOnUserStationsAndRespectsCustomOrder() {
        assertTrue(StationListFilter.buildSubCategories("Favorites", sampleStations).isEmpty())
        assertEquals(listOf("Jazz"), StationListFilter.buildSubCategories("My", sampleStations))
        assertFalse(StationListFilter.isCountryCategory("My"))
        assertTrue(StationListFilter.isCountryCategory("EE"))

        val eeSubs = StationListFilter.buildSubCategories("EE", sampleStations)
        assertFalse(eeSubs.contains("My"))
        assertEquals(listOf("ERR", "Sky", "Jazz"), eeSubs)

        val allSubs = StationListFilter.buildSubCategories("All", sampleStations)
        assertFalse(allSubs.contains("My"))
        assertEquals(listOf("ERR", "Jazz", "Sky", "Uudised"), allSubs)

        val userWithoutCustomSubs = sampleStations.map {
            if (it.isUserStation) it.copy(category = "My") else it
        }
        assertTrue(StationListFilter.buildSubCategories("My", userWithoutCustomSubs).isEmpty())
    }

    @Test
    fun filterAndSortStations_ordersFavoritesAndAppliesSubCategoryFilters() {
        val favs = StationListFilter.filterAndSortStations(
            stations = sampleStations,
            category = StationListFilter.CATEGORY_FAVORITES,
            subCategories = setOf("Sky")
        )
        // Favorites ignores subgroup filter and sorts by favoriteOrder -> priority -> name
        assertEquals(listOf(2, 5, 1), favs.map { it.id })

        val eeFiltered = StationListFilter.filterAndSortStations(
            stations = sampleStations,
            category = "EE",
            subCategories = setOf("Jazz", "Sky")
        )
        assertEquals(listOf(2, 5), eeFiltered.map { it.id })

        val myAllStations = StationListFilter.filterAndSortStations(
            stations = sampleStations,
            category = StationListFilter.CATEGORY_MY,
            subCategories = emptySet()
        )
        assertEquals(listOf(4, 5), myAllStations.map { it.id })

        val myFilteredStations = StationListFilter.filterAndSortStations(
            stations = sampleStations,
            category = StationListFilter.CATEGORY_MY,
            subCategories = setOf("Jazz", "Sky")
        )
        // Only user stations matching selected subgroup are included (curated "Sky" stays excluded)
        assertEquals(listOf(5), myFilteredStations.map { it.id })
    }
}
