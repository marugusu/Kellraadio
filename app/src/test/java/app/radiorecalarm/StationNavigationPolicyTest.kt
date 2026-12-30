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

    @Test
    fun `single country Favorites mode cycles only visible favorites in favoriteOrder`() {
        val sky = RadioStation(
            id = 5,
            name = "Rock FM",
            url = "https://stream/rock",
            countryCode = "EE",
            category = "Sky",
            isFavorite = true,
            favoriteOrder = 0
        )
        val yle = RadioStation(
            id = 6,
            name = "Yle 1",
            url = "https://stream/yle1",
            countryCode = "FI",
            category = "YLE",
            isFavorite = true,
            favoriteOrder = 0
        )
        val stations = allStations + listOf(sky, yle)
        val scope = CuratedStationScope.SingleCountry("EE")
        // Visible Favorites order: sky (0), r2 (1), viker (2), userStation (3)
        assertEquals(
            r2,
            StationNavigationPolicy.resolveAdjacentStation(
                allStations = stations,
                curatedScope = scope,
                selectedCategory = StationListFilter.CATEGORY_FAVORITES,
                currentStationId = sky.id,
                offset = 1
            )
        )
        assertEquals(
            userStation,
            StationNavigationPolicy.resolveAdjacentStation(
                allStations = stations,
                curatedScope = scope,
                selectedCategory = StationListFilter.CATEGORY_FAVORITES,
                currentStationId = sky.id,
                offset = -1
            )
        )
        assertEquals(
            sky,
            StationNavigationPolicy.resolveAdjacentStation(
                allStations = stations,
                curatedScope = scope,
                selectedCategory = StationListFilter.CATEGORY_FAVORITES,
                currentStationId = userStation.id,
                offset = 1
            )
        )
    }

    @Test
    fun `single country sections mode traverses deduplicated visual order and ignores stale subcategories`() {
        val sky = RadioStation(
            id = 5,
            name = "Rock FM",
            url = "https://stream/rock",
            countryCode = "EE",
            category = "Sky",
            isFavorite = true,
            favoriteOrder = 0
        )
        val tv3 = RadioStation(
            id = 6,
            name = "Star FM",
            url = "https://stream/star",
            countryCode = "EE",
            category = "TV3"
        )
        val yle = RadioStation(
            id = 7,
            name = "Yle 1",
            url = "https://stream/yle1",
            countryCode = "FI",
            category = "YLE"
        )
        val stations = listOf(yle, tv3, sky, userStation, elmar, r2, viker)
        val scope = CuratedStationScope.SingleCountry("EE")

        // Visual order (deduplicated, without Favorites): ERR [r2, viker] (preserving input order within ERR) -> Duo [elmar] -> Sky [sky] -> TV3 [tv3] -> MyStations [userStation]
        val expectedOrder = listOf(r2, viker, elmar, sky, tv3, userStation)
        val navList = StationNavigationPolicy.resolveNavigationList(
            allStations = stations,
            curatedScope = scope,
            selectedCategory = StationListFilter.CATEGORY_ALL,
            selectedSubCategories = setOf("ERR"),
            currentStationId = elmar.id
        )
        assertEquals(expectedOrder, navList)

        // Wrap around from userStation -> r2 and backwards r2 -> userStation
        assertEquals(
            r2,
            StationNavigationPolicy.resolveAdjacentStation(
                allStations = stations,
                curatedScope = scope,
                selectedCategory = "EE",
                selectedSubCategories = setOf("ERR"),
                currentStationId = userStation.id,
                offset = 1
            )
        )
        assertEquals(
            userStation,
            StationNavigationPolicy.resolveAdjacentStation(
                allStations = stations,
                curatedScope = scope,
                selectedCategory = StationListFilter.CATEGORY_ALL,
                selectedSubCategories = setOf("Duo"),
                currentStationId = r2.id,
                offset = -1
            )
        )
    }

    @Test
    fun `single country single favorite cannot skip in Favorites mode but skips in sections mode`() {
        val singleFavStations = listOf(
            viker.copy(isFavorite = true, favoriteOrder = 1),
            r2.copy(isFavorite = false),
            elmar.copy(isFavorite = false)
        )
        val scope = CuratedStationScope.SingleCountry("EE")

        assertNull(
            StationNavigationPolicy.resolveAdjacentStation(
                allStations = singleFavStations,
                curatedScope = scope,
                selectedCategory = StationListFilter.CATEGORY_FAVORITES,
                currentStationId = viker.id,
                offset = 1
            )
        )
        assertFalse(
            StationNavigationPolicy.canSkipStation(
                allStations = singleFavStations,
                curatedScope = scope,
                selectedCategory = StationListFilter.CATEGORY_FAVORITES,
                currentStationId = viker.id
            )
        )

        assertTrue(
            StationNavigationPolicy.canSkipStation(
                allStations = singleFavStations,
                curatedScope = scope,
                selectedCategory = StationListFilter.CATEGORY_ALL,
                currentStationId = viker.id
            )
        )
        assertEquals(
            r2.copy(isFavorite = false),
            StationNavigationPolicy.resolveAdjacentStation(
                allStations = singleFavStations,
                curatedScope = scope,
                selectedCategory = StationListFilter.CATEGORY_ALL,
                currentStationId = viker.id,
                offset = 1
            )
        )
    }

    @Test
    fun `resolveEffectiveCategoryForSingleCountry falls back to All when station is not in visible favorites`() {
        val yle = RadioStation(
            id = 5,
            name = "Yle 1",
            url = "https://stream/yle1",
            countryCode = "FI",
            category = "YLE",
            isFavorite = true
        )
        val stations = allStations + yle
        val scope = CuratedStationScope.SingleCountry("EE")

        assertEquals(
            StationListFilter.CATEGORY_FAVORITES,
            StationNavigationPolicy.resolveEffectiveCategoryForSingleCountry(
                allStations = stations,
                scope = scope,
                selectedCategory = StationListFilter.CATEGORY_FAVORITES,
                currentStationId = r2.id
            )
        )
        assertEquals(
            StationListFilter.CATEGORY_ALL,
            StationNavigationPolicy.resolveEffectiveCategoryForSingleCountry(
                allStations = stations,
                scope = scope,
                selectedCategory = StationListFilter.CATEGORY_FAVORITES,
                currentStationId = elmar.id
            )
        )
        assertEquals(
            StationListFilter.CATEGORY_ALL,
            StationNavigationPolicy.resolveEffectiveCategoryForSingleCountry(
                allStations = stations,
                scope = scope,
                selectedCategory = StationListFilter.CATEGORY_FAVORITES,
                currentStationId = yle.id
            )
        )
        assertEquals(
            StationListFilter.CATEGORY_ALL,
            StationNavigationPolicy.resolveEffectiveCategoryForSingleCountry(
                allStations = stations,
                scope = scope,
                selectedCategory = "EE",
                currentStationId = r2.id
            )
        )
    }
}
