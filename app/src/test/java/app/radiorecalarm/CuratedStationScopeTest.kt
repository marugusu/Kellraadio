package app.radiorecalarm

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CuratedStationScopeTest {

    @Test
    fun `storage value roundtrips all modes and normalizes country codes`() {
        assertEquals(CuratedStationScope.AllCountries, CuratedStationScope.fromStorageValue("ALL"))
        assertEquals(CuratedStationScope.AllCountries, CuratedStationScope.fromStorageValue(" all "))
        assertEquals(CuratedStationScope.Hidden, CuratedStationScope.fromStorageValue("HIDDEN"))
        assertEquals(CuratedStationScope.Hidden, CuratedStationScope.fromStorageValue("hidden"))
        assertEquals(CuratedStationScope.SingleCountry("EE"), CuratedStationScope.fromStorageValue("ee"))
        assertEquals(CuratedStationScope.SingleCountry("MY"), CuratedStationScope.fromStorageValue("my"))

        assertEquals("ALL", CuratedStationScope.AllCountries.toStorageValue())
        assertEquals("HIDDEN", CuratedStationScope.Hidden.toStorageValue())
        assertEquals("EE", CuratedStationScope.SingleCountry("ee").toStorageValue())
        assertEquals("EE", CuratedStationScope.SingleCountry("EE").singleCountryCodeOrNull)
        assertNull(CuratedStationScope.AllCountries.singleCountryCodeOrNull)
        assertNull(CuratedStationScope.Hidden.singleCountryCodeOrNull)
    }

    @Test
    fun `fromStorageValue rejects blank and invalid values`() {
        assertNull(CuratedStationScope.fromStorageValue(null))
        assertNull(CuratedStationScope.fromStorageValue(""))
        assertNull(CuratedStationScope.fromStorageValue("   "))
        assertNull(CuratedStationScope.fromStorageValue("EST"))
        assertNull(CuratedStationScope.fromStorageValue("E"))
        assertNull(CuratedStationScope.fromStorageValue("12"))
        assertNull(CuratedStationScope.fromStorageValue("E1"))
        assertNull(CuratedStationScope.fromStorageValue("UNKNOWN"))
    }

    @Test
    fun `load migrates legacy hide_remote_stations preference and prefers explicit new key`() {
        val legacyHidden = InMemorySharedPreferences(
            mapOf(CuratedStationScope.LEGACY_PREF_HIDE_REMOTE to true)
        )
        assertEquals(CuratedStationScope.Hidden, CuratedStationScope.load(legacyHidden))

        val legacyShown = InMemorySharedPreferences(
            mapOf(CuratedStationScope.LEGACY_PREF_HIDE_REMOTE to false)
        )
        assertEquals(CuratedStationScope.AllCountries, CuratedStationScope.load(legacyShown))

        val emptyPrefs = InMemorySharedPreferences()
        assertEquals(CuratedStationScope.AllCountries, CuratedStationScope.load(emptyPrefs))

        val explicitOverridesLegacy = InMemorySharedPreferences(
            mapOf(
                CuratedStationScope.PREF_KEY to "EE",
                CuratedStationScope.LEGACY_PREF_HIDE_REMOTE to true
            )
        )
        assertEquals(CuratedStationScope.SingleCountry("EE"), CuratedStationScope.load(explicitOverridesLegacy))
    }

    @Test
    fun `save persists both new scope key and legacy hide flag in sync`() {
        val prefs = InMemorySharedPreferences()

        CuratedStationScope.save(prefs, CuratedStationScope.SingleCountry("fi"))
        assertEquals("FI", prefs.getString(CuratedStationScope.PREF_KEY, null))
        assertFalse(prefs.getBoolean(CuratedStationScope.LEGACY_PREF_HIDE_REMOTE, true))
        assertEquals(CuratedStationScope.SingleCountry("FI"), CuratedStationScope.load(prefs))

        CuratedStationScope.save(prefs, CuratedStationScope.Hidden)
        assertEquals("HIDDEN", prefs.getString(CuratedStationScope.PREF_KEY, null))
        assertTrue(prefs.getBoolean(CuratedStationScope.LEGACY_PREF_HIDE_REMOTE, false))
        assertEquals(CuratedStationScope.Hidden, CuratedStationScope.load(prefs))

        CuratedStationScope.save(prefs, CuratedStationScope.AllCountries)
        assertEquals("ALL", prefs.getString(CuratedStationScope.PREF_KEY, null))
        assertFalse(prefs.getBoolean(CuratedStationScope.LEGACY_PREF_HIDE_REMOTE, true))
        assertEquals(CuratedStationScope.AllCountries, CuratedStationScope.load(prefs))
    }

    @Test
    fun `buildCuratedCountryOptions extracts curated countries only counts them sorts preferred first and keeps missing selected`() {
        val stations = listOf(
            RadioStation(id = 1, name = "Viker", url = "https://ee/1", countryCode = "EE", isUserStation = false),
            RadioStation(id = 2, name = "R2", url = "https://ee/2", countryCode = "ee", isUserStation = false),
            RadioStation(id = 3, name = "Yle 1", url = "https://fi/1", countryCode = "FI", isUserStation = false),
            RadioStation(id = 4, name = "BBC", url = "https://gb/1", countryCode = "GB", isUserStation = false),
            RadioStation(id = 5, name = "My German", url = "https://de/1", countryCode = "DE", isUserStation = true),
            RadioStation(id = 6, name = "No Country", url = "https://none/1", countryCode = "", isUserStation = false)
        )

        val options = StationListFilter.buildCuratedCountryOptions(
            allStations = stations,
            selectedScope = CuratedStationScope.AllCountries,
            countrySortKey = { it }
        )
        assertEquals(
            listOf(
                CuratedCountryOption("EE", 2),
                CuratedCountryOption("FI", 1),
                CuratedCountryOption("GB", 1)
            ),
            options
        )

        val withMissingSelected = StationListFilter.buildCuratedCountryOptions(
            allStations = stations,
            selectedScope = CuratedStationScope.SingleCountry("LV"),
            countrySortKey = { it }
        )
        assertEquals(
            listOf(
                CuratedCountryOption("EE", 2),
                CuratedCountryOption("FI", 1),
                CuratedCountryOption("GB", 1),
                CuratedCountryOption("LV", 0)
            ),
            withMissingSelected
        )
    }

    private class InMemorySharedPreferences(
        initial: Map<String, Any?> = emptyMap()
    ) : SharedPreferences {
        private val data = LinkedHashMap<String, Any?>(initial)

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues

        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (data[key] as? Boolean) ?: defValue

        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        private inner class EditorImpl : SharedPreferences.Editor {
            private val pending = LinkedHashMap<String, Any?>()
            private val removals = LinkedHashSet<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?) = apply {
                if (key != null) { pending[key] = value; removals.remove(key) }
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
                if (key != null) { pending[key] = values?.toSet(); removals.remove(key) }
            }

            override fun putInt(key: String?, value: Int) = apply {
                if (key != null) { pending[key] = value; removals.remove(key) }
            }

            override fun putLong(key: String?, value: Long) = apply {
                if (key != null) { pending[key] = value; removals.remove(key) }
            }

            override fun putFloat(key: String?, value: Float) = apply {
                if (key != null) { pending[key] = value; removals.remove(key) }
            }

            override fun putBoolean(key: String?, value: Boolean) = apply {
                if (key != null) { pending[key] = value; removals.remove(key) }
            }

            override fun remove(key: String?) = apply {
                if (key != null) { removals.add(key); pending.remove(key) }
            }

            override fun clear() = apply {
                clearAll = true
                pending.clear()
                removals.clear()
            }

            override fun commit(): Boolean {
                if (clearAll) data.clear()
                removals.forEach { data.remove(it) }
                pending.forEach { (k, v) ->
                    if (v == null) data.remove(k) else data[k] = v
                }
                return true
            }

            override fun apply() {
                commit()
            }
        }
    }
}
