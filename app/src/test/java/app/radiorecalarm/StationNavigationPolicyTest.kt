package app.radiorecalarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StationNavigationPolicyTest {

    private val viker = RadioStation(
        id = 1,
        name = "Vikerraadio",
        url = "https://stream/viker",
        countryCode = "EE",
        category = "ERR",
        isFavorite = true,
        favoriteOrder = 2
    )
    private val r2 = RadioStation(
        id = 2,
        name = "Raadio 2",
        url = "https://stream/r2",
        countryCode = "EE",
        category = "ERR",
        isFavorite = true,
        favoriteOrder = 1
    )
    private val elmar = RadioStation(
        id = 3,
        name = "Raadio Elmar",
        url = "https://stream/elmar",
        countryCode = "EE",
        category = "Duo",
        isFavorite = false
    )
    private val userStation = RadioStation(
        id = 4,
        name = "Minu Jazz",
        url = "https://stream/jazz",
        countryCode = "EE",
        category = "Jazz",
        isUserStation = true,
        isFavorite = true,
        favoriteOrder = 3
    )

    private val allStations = listOf(viker, r2, elmar, userStation)

    @Test
    fun `adjacent station follows favoriteOrder sorting and wraps cleanly`() {
        // Favorites order: r2 (order 1), viker (order 2), userStation (order 3)
        val nextFromR2 = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = r2.id,
            offset = 1
        )
        assertEquals(viker, nextFromR2)

        val prevFromR2 = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = r2.id,
            offset = -1
        )
        assertEquals(userStation, prevFromR2)

        val nextFromLast = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = userStation.id,
            offset = 1
        )
        assertEquals(r2, nextFromLast)
    }

    @Test
    fun `adjacent station respects category and subcategory filters`() {
        val nextInErr = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = "EE",
            selectedSubCategories = setOf("ERR"),
            currentStationId = viker.id,
            offset = 1
        )
        assertEquals(r2, nextInErr)

        val wrappedInErr = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = "EE",
            selectedSubCategories = setOf("ERR"),
            currentStationId = r2.id,
            offset = 1
        )
        assertEquals(viker, wrappedInErr)
    }

    @Test
    fun `falls back to visible stations when active station is outside current filter`() {
        // elmar is not in Favorites, so navigation falls back to visibleStations
        val nextFromElmar = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = elmar.id,
            offset = 1
        )
        assertEquals(userStation, nextFromElmar)
    }

    @Test
    fun `respects Hidden curated scope filter`() {
        val singleUserOnly = listOf(viker, elmar, userStation)
        val next = StationNavigationPolicy.resolveAdjacentStation(
            allStations = singleUserOnly,
            curatedScope = CuratedStationScope.Hidden,
            selectedCategory = StationListFilter.CATEGORY_MY,
            currentStationId = userStation.id,
            offset = 1
        )
        assertNull(next)
        assertFalse(
            StationNavigationPolicy.canSkipStation(
                allStations = singleUserOnly,
                curatedScope = CuratedStationScope.Hidden,
                selectedCategory = StationListFilter.CATEGORY_MY,
                currentStationId = userStation.id
            )
        )
    }

    @Test
    fun `respects SingleCountry scope filter including when playing station is hidden`() {
        val yle = RadioStation(
            id = 5,
            name = "Yle 1",
            url = "https://stream/yle1",
            countryCode = "FI",
            category = "News",
            isFavorite = true,
            favoriteOrder = 0
        )
        val mixedStations = allStations + yle

        // Favorites in EE scope excludes Yle (FI) so r2 wraps to userStation
        val prevFromR2 = StationNavigationPolicy.resolveAdjacentStation(
            allStations = mixedStations,
            curatedScope = CuratedStationScope.SingleCountry("EE"),
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = r2.id,
            offset = -1
        )
        assertEquals(userStation, prevFromR2)

        // Playing Yle (hidden under EE) falls back to visibleStations and skips cleanly to the first visible station
        val nextFromHidden = StationNavigationPolicy.resolveAdjacentStation(
            allStations = mixedStations,
            curatedScope = CuratedStationScope.SingleCountry("EE"),
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = yle.id,
            offset = 1
        )
        assertEquals(viker, nextFromHidden)

        // Country with no curated stations and no user stations returns null
        assertNull(
            StationNavigationPolicy.resolveAdjacentStation(
                allStations = listOf(viker, yle),
                curatedScope = CuratedStationScope.SingleCountry("LV"),
                selectedCategory = StationListFilter.CATEGORY_ALL,
                currentStationId = yle.id,
                offset = 1
            )
        )
        assertFalse(
            StationNavigationPolicy.canSkipStation(
                allStations = listOf(viker, yle),
                curatedScope = CuratedStationScope.SingleCountry("LV"),
                selectedCategory = StationListFilter.CATEGORY_ALL,
                currentStationId = yle.id
            )
        )
    }

    @Test
    fun `unknown or unselected station jumps into active navigation list`() {
        val nextFromNone = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = -1,
            offset = 1
        )
        assertEquals(r2, nextFromNone)

        val prevFromNone = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = -1,
            offset = -1
        )
        assertEquals(userStation, prevFromNone)
        assertTrue(
            StationNavigationPolicy.canSkipStation(
                allStations = allStations,
                curatedScope = CuratedStationScope.AllCountries,
                selectedCategory = StationListFilter.CATEGORY_FAVORITES,
                currentStationId = -1
            )
        )
    }

    @Test
    fun `matches current station by stream url or name when id is unavailable`() {
        val nextByUrl = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = -1,
            currentStreamUrl = viker.url,
            offset = 1
        )
        assertEquals(userStation, nextByUrl)

        val nextByName = StationNavigationPolicy.resolveAdjacentStation(
            allStations = allStations,
            curatedScope = CuratedStationScope.AllCountries,
            selectedCategory = StationListFilter.CATEGORY_FAVORITES,
            currentStationId = -1,
            currentStationName = r2.name,
            offset = 1
        )
        assertEquals(viker, nextByName)
    }

    @Test
    fun `returns null when no stations exist`() {
        assertNull(
            StationNavigationPolicy.resolveAdjacentStation(
                allStations = emptyList(),
                curatedScope = CuratedStationScope.AllCountries,
                selectedCategory = StationListFilter.CATEGORY_ALL,
                offset = 1
            )
        )
        assertFalse(
            StationNavigationPolicy.canSkipStation(
                allStations = emptyList(),
                curatedScope = CuratedStationScope.AllCountries,
                selectedCategory = StationListFilter.CATEGORY_ALL
            )
        )
    }
}
