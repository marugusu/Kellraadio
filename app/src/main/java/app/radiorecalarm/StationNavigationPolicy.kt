package app.radiorecalarm

/**
 * Pure station-navigation policy shared between [RadioService] and [app.radiorecalarm.ui.MainViewModel]
 * so Previous/Next station switching always follows the active filtered station list consistently.
 */
internal object StationNavigationPolicy {

    fun findStationIndex(
        stations: List<RadioStation>,
        currentStationId: Int = -1,
        currentStationName: String = "",
        currentStreamUrl: String = ""
    ): Int {
        if (stations.isEmpty()) return -1
        if (currentStationId != -1) {
            val byId = stations.indexOfFirst { it.id == currentStationId }
            if (byId != -1) return byId
        }
        val cleanUrl = currentStreamUrl.trim()
        if (cleanUrl.isNotEmpty() && !PlaybackStatusSync.isLocalStreamUri(cleanUrl)) {
            val byUrl = stations.indexOfFirst { it.url == cleanUrl }
            if (byUrl != -1) return byUrl
        }
        val cleanName = currentStationName.trim()
        if (cleanName.isNotEmpty()) {
            val byName = stations.indexOfFirst { it.name == cleanName }
            if (byName != -1) return byName
        }
        return -1
    }

    fun resolveEffectiveCategoryForSingleCountry(
        allStations: List<RadioStation>,
        scope: CuratedStationScope.SingleCountry,
        selectedCategory: String,
        currentStationId: Int = -1,
        currentStationName: String = "",
        currentStreamUrl: String = ""
    ): String {
        if (selectedCategory != StationListFilter.CATEGORY_FAVORITES) {
            return StationListFilter.CATEGORY_ALL
        }
        val layout = SingleCountryStationSections.build(allStations, scope)
        val favoritesList = layout.favoritesNavigationList()
        val hasCurrentIdentity = currentStationId != -1 ||
            currentStationName.isNotBlank() ||
            (currentStreamUrl.isNotBlank() && !PlaybackStatusSync.isLocalStreamUri(currentStreamUrl))

        return if (favoritesList.isNotEmpty() && (
                !hasCurrentIdentity ||
                    findStationIndex(favoritesList, currentStationId, currentStationName, currentStreamUrl) != -1
                )
        ) {
            StationListFilter.CATEGORY_FAVORITES
        } else {
            StationListFilter.CATEGORY_ALL
        }
    }

    fun resolveNavigationList(
        allStations: List<RadioStation>,
        curatedScope: CuratedStationScope,
        selectedCategory: String,
        selectedSubCategories: Set<String> = emptySet(),
        currentStationId: Int = -1,
        currentStationName: String = "",
        currentStreamUrl: String = ""
    ): List<RadioStation> {
        val visibleStations = StationListFilter.visibleStations(allStations, curatedScope)
        if (visibleStations.isEmpty()) return emptyList()

        if (curatedScope is CuratedStationScope.SingleCountry) {
            val layout = SingleCountryStationSections.build(allStations, curatedScope)
            val effectiveCategory = resolveEffectiveCategoryForSingleCountry(
                allStations = allStations,
                scope = curatedScope,
                selectedCategory = selectedCategory,
                currentStationId = currentStationId,
                currentStationName = currentStationName,
                currentStreamUrl = currentStreamUrl
            )
            return if (effectiveCategory == StationListFilter.CATEGORY_FAVORITES) {
                layout.favoritesNavigationList()
            } else {
                layout.allSectionsNavigationList()
            }
        }

        val filteredList = StationListFilter.filterAndSortStations(
            stations = visibleStations,
            category = selectedCategory,
            subCategories = selectedSubCategories
        )

        val hasCurrentIdentity = currentStationId != -1 ||
            currentStationName.isNotBlank() ||
            (currentStreamUrl.isNotBlank() && !PlaybackStatusSync.isLocalStreamUri(currentStreamUrl))

        return if (filteredList.isNotEmpty() && (
                !hasCurrentIdentity ||
                    findStationIndex(filteredList, currentStationId, currentStationName, currentStreamUrl) != -1
                )
        ) {
            filteredList
        } else {
            visibleStations
        }
    }

    fun resolveAdjacentStation(
        allStations: List<RadioStation>,
        curatedScope: CuratedStationScope,
        selectedCategory: String,
        selectedSubCategories: Set<String> = emptySet(),
        currentStationId: Int = -1,
        currentStationName: String = "",
        currentStreamUrl: String = "",
        offset: Int
    ): RadioStation? {
        if (offset == 0) return null
        val navList = resolveNavigationList(
            allStations = allStations,
            curatedScope = curatedScope,
            selectedCategory = selectedCategory,
            selectedSubCategories = selectedSubCategories,
            currentStationId = currentStationId,
            currentStationName = currentStationName,
            currentStreamUrl = currentStreamUrl
        )
        if (navList.isEmpty()) return null

        val currentIndex = findStationIndex(
            stations = navList,
            currentStationId = currentStationId,
            currentStationName = currentStationName,
            currentStreamUrl = currentStreamUrl
        )
        if (currentIndex == -1) {
            return if (offset > 0) navList.first() else navList.last()
        }
        if (navList.size <= 1) return null

        val targetIndex = Math.floorMod(currentIndex + offset, navList.size)
        return navList[targetIndex]
    }

    fun canSkipStation(
        allStations: List<RadioStation>,
        curatedScope: CuratedStationScope,
        selectedCategory: String,
        selectedSubCategories: Set<String> = emptySet(),
        currentStationId: Int = -1,
        currentStationName: String = "",
        currentStreamUrl: String = ""
    ): Boolean {
        return resolveAdjacentStation(
            allStations = allStations,
            curatedScope = curatedScope,
            selectedCategory = selectedCategory,
            selectedSubCategories = selectedSubCategories,
            currentStationId = currentStationId,
            currentStationName = currentStationName,
            currentStreamUrl = currentStreamUrl,
            offset = 1
        ) != null
    }
}
