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

    fun resolveNavigationList(
        allStations: List<RadioStation>,
        hideCuratedStations: Boolean,
        selectedCategory: String,
        selectedSubCategories: Set<String> = emptySet(),
        currentStationId: Int = -1,
        currentStationName: String = "",
        currentStreamUrl: String = ""
    ): List<RadioStation> {
        val visibleStations = StationListFilter.visibleStations(allStations, hideCuratedStations)
        if (visibleStations.isEmpty()) return emptyList()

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
        hideCuratedStations: Boolean,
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
            hideCuratedStations = hideCuratedStations,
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
        hideCuratedStations: Boolean,
        selectedCategory: String,
        selectedSubCategories: Set<String> = emptySet(),
        currentStationId: Int = -1,
        currentStationName: String = "",
        currentStreamUrl: String = ""
    ): Boolean {
        return resolveAdjacentStation(
            allStations = allStations,
            hideCuratedStations = hideCuratedStations,
            selectedCategory = selectedCategory,
            selectedSubCategories = selectedSubCategories,
            currentStationId = currentStationId,
            currentStationName = currentStationName,
            currentStreamUrl = currentStreamUrl,
            offset = 1
        ) != null
    }
}
