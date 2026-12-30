package app.radiorecalarm

/**
 * Ühine tõeallikas jaamade nähtavuse, peagruppide, alamgruppide ja filtreeritud järjekorra jaoks.
 * Kasutavad nii UI (`MainActivity`, `StationList`) kui ka taustateenus (`RadioService`).
 */
object StationListFilter {

    const val CATEGORY_FAVORITES = "Favorites"
    const val CATEGORY_MY = "My"
    const val CATEGORY_ALL = "All"

    fun visibleStations(
        allStations: List<RadioStation>,
        curatedScope: CuratedStationScope
    ): List<RadioStation> {
        return when (curatedScope) {
            CuratedStationScope.AllCountries -> allStations
            CuratedStationScope.Hidden -> allStations.filter { it.isUserStation }
            is CuratedStationScope.SingleCountry -> allStations.filter {
                it.isUserStation || it.countryCode.equals(curatedScope.countryCode, ignoreCase = true)
            }
        }
    }

    fun buildMainCategories(
        stations: List<RadioStation>,
        curatedScope: CuratedStationScope,
        countrySortKey: (String) -> String = { it }
    ): List<String> {
        if (stations.isEmpty()) return emptyList()

        val groups = mutableListOf<String>()
        if (stations.any { it.isFavorite }) groups.add(CATEGORY_FAVORITES)
        if (stations.any { it.isUserStation }) groups.add(CATEGORY_MY)

        val sortedCountries = stations
            .map { it.countryCode }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith(
                compareBy<String> { code ->
                    val index = AppConfig.UI.PREFERRED_COUNTRY_ORDER.indexOf(code)
                    if (index != -1) index else Int.MAX_VALUE
                }.thenBy { countrySortKey(it) }
            )

        groups.addAll(sortedCountries)
        if (curatedScope !is CuratedStationScope.Hidden) {
            groups.add(CATEGORY_ALL)
        }
        return groups
    }

    fun buildCuratedCountryOptions(
        allStations: List<RadioStation>,
        selectedScope: CuratedStationScope? = null,
        countrySortKey: (String) -> String = { it }
    ): List<CuratedCountryOption> {
        val countsByCountry = linkedMapOf<String, Int>()
        allStations.forEach { station ->
            if (!station.isUserStation) {
                val normalized = CuratedStationScope.normalizeCountryCode(station.countryCode)
                if (normalized != null) {
                    countsByCountry[normalized] = (countsByCountry[normalized] ?: 0) + 1
                }
            }
        }

        val selectedCode = (selectedScope as? CuratedStationScope.SingleCountry)
            ?.let { CuratedStationScope.normalizeCountryCode(it.countryCode) }
        if (selectedCode != null && !countsByCountry.containsKey(selectedCode)) {
            countsByCountry[selectedCode] = 0
        }

        return countsByCountry.entries
            .map { (code, count) -> CuratedCountryOption(countryCode = code, stationCount = count) }
            .sortedWith(
                compareBy<CuratedCountryOption> { option ->
                    val index = AppConfig.UI.PREFERRED_COUNTRY_ORDER.indexOf(option.countryCode)
                    if (index != -1) index else Int.MAX_VALUE
                }.thenBy { countrySortKey(it.countryCode) }
            )
    }

    fun resolveValidCategory(selectedCategory: String, availableCategories: List<String>): String {
        if (availableCategories.isEmpty()) return selectedCategory
        return if (availableCategories.contains(selectedCategory)) {
            selectedCategory
        } else {
            availableCategories.first()
        }
    }

    fun isCountryCategory(category: String): Boolean {
        return category.length == 2 && category != CATEGORY_MY
    }

    private fun supportsSubCategories(category: String): Boolean {
        return isCountryCategory(category) || category == CATEGORY_ALL || category == CATEGORY_MY
    }

    fun buildSubCategories(selectedCategory: String, stations: List<RadioStation>): List<String> {
        if (!supportsSubCategories(selectedCategory)) {
            return emptyList()
        }

        val stationsInGroup = when (selectedCategory) {
            CATEGORY_ALL -> stations
            CATEGORY_MY -> stations.filter { it.isUserStation }
            else -> stations.filter { it.countryCode == selectedCategory }
        }

        // Ignoreerime ajaloolist kunstlikku "My" väärtust kasutaja enda jaamadel,
        // sest kasutaja jaamade jaoks on peagruppides olemas eraldi "Minu jaamad" vaheleht.
        val subGroups = stationsInGroup
            .filter { !(it.isUserStation && it.category.equals(CATEGORY_MY, ignoreCase = true)) }
            .map { it.category.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val customOrder = if (selectedCategory == "EE") AppConfig.UI.ESTONIAN_SUB_CATEGORY_ORDER else emptyList()

        return subGroups.sortedWith(
            compareBy<String> { sub ->
                val index = customOrder.indexOf(sub)
                if (index != -1) index else Int.MAX_VALUE
            }.thenBy { it }
        )
    }

    fun filterAndSortStations(
        stations: List<RadioStation>,
        category: String,
        subCategories: Set<String> = emptySet()
    ): List<RadioStation> {
        val baseList = when (category) {
            CATEGORY_FAVORITES -> stations
                .filter { it.isFavorite }
                .sortedWith(compareBy<RadioStation> { it.favoriteOrder }.thenBy { it.priority }.thenBy { it.name })
            CATEGORY_MY -> stations.filter { it.isUserStation }
            CATEGORY_ALL, "" -> stations
            else -> stations.filter { it.countryCode == category }
        }

        return if (!supportsSubCategories(category) || subCategories.isEmpty()) {
            baseList
        } else {
            baseList.filter { station -> subCategories.contains(station.category.trim()) }
        }
    }
}
