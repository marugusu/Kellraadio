package app.radiorecalarm

import android.content.SharedPreferences
import java.util.Locale

data class CuratedCountryOption(
    val countryCode: String,
    val stationCount: Int
)

/**
 * Ühtne valik kureeritud jaamade nähtavusele (ADR-0015):
 * - [AllCountries]: kuvatakse kõik kureeritud jaamad (vaikimisi)
 * - [SingleCountry]: kuvatakse ainult valitud riigi kureeritud jaamad (+ kõik Minu jaamad)
 * - [Hidden]: kureeritud jaamad on peidetud (kuvatakse ainult Minu jaamad)
 */
sealed interface CuratedStationScope {
    data object AllCountries : CuratedStationScope
    data class SingleCountry(val countryCode: String) : CuratedStationScope
    data object Hidden : CuratedStationScope

    val isHidden: Boolean
        get() = this is Hidden

    val singleCountryCodeOrNull: String?
        get() = (this as? SingleCountry)?.countryCode

    fun toStorageValue(): String = when (this) {
        AllCountries -> VALUE_ALL
        is SingleCountry -> normalizeCountryCode(countryCode) ?: countryCode.trim().uppercase(Locale.US)
        Hidden -> VALUE_HIDDEN
    }

    companion object {
        const val PREF_KEY = "curated_stations_scope"
        const val LEGACY_PREF_HIDE_REMOTE = "hide_remote_stations"
        const val VALUE_ALL = "ALL"
        const val VALUE_HIDDEN = "HIDDEN"

        fun normalizeCountryCode(raw: String?): String? {
            val trimmed = raw?.trim()?.uppercase(Locale.US) ?: return null
            if (trimmed.length != 2) return null
            return if (trimmed[0] in 'A'..'Z' && trimmed[1] in 'A'..'Z') trimmed else null
        }

        fun singleCountryOrNull(countryCode: String?): SingleCountry? =
            normalizeCountryCode(countryCode)?.let(::SingleCountry)

        fun fromStorageValue(raw: String?): CuratedStationScope? {
            val normalized = raw?.trim()?.uppercase(Locale.US) ?: return null
            if (normalized.isEmpty()) return null
            return when (normalized) {
                VALUE_ALL -> AllCountries
                VALUE_HIDDEN -> Hidden
                else -> singleCountryOrNull(normalized)
            }
        }

        fun fromLegacyHideFlag(hideRemoteStations: Boolean): CuratedStationScope =
            if (hideRemoteStations) Hidden else AllCountries

        fun load(prefs: SharedPreferences): CuratedStationScope {
            val stored = fromStorageValue(prefs.getString(PREF_KEY, null))
            if (stored != null) return stored
            return fromLegacyHideFlag(prefs.getBoolean(LEGACY_PREF_HIDE_REMOTE, false))
        }

        fun save(prefs: SharedPreferences, scope: CuratedStationScope) {
            prefs.edit()
                .putString(PREF_KEY, scope.toStorageValue())
                .putBoolean(LEGACY_PREF_HIDE_REMOTE, scope.isHidden)
                .apply()
        }
    }
}
