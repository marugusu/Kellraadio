package app.radiorecalarm.ui

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceDisplayPrefsTest {

    @Test
    fun `unset preference defaults to true on TV and false on phone or tablet`() {
        val prefs = InMemorySharedPreferences()

        assertTrue(DeviceDisplayPrefs.loadLandscapePlayerOnRight(prefs, isTvDevice = true))
        assertFalse(DeviceDisplayPrefs.loadLandscapePlayerOnRight(prefs, isTvDevice = false))
    }

    @Test
    fun `explicit preference overrides device default and persists across reloads`() {
        val tvPrefs = InMemorySharedPreferences()
        DeviceDisplayPrefs.saveLandscapePlayerOnRight(tvPrefs, false)
        assertFalse(DeviceDisplayPrefs.loadLandscapePlayerOnRight(tvPrefs, isTvDevice = true))

        val phonePrefs = InMemorySharedPreferences()
        DeviceDisplayPrefs.saveLandscapePlayerOnRight(phonePrefs, true)
        assertTrue(DeviceDisplayPrefs.loadLandscapePlayerOnRight(phonePrefs, isTvDevice = false))

        // Simulate app restart with a fresh SharedPreferences handle over the same backing map
        val reloadedTvPrefs = InMemorySharedPreferences(tvPrefs.snapshot())
        val reloadedPhonePrefs = InMemorySharedPreferences(phonePrefs.snapshot())
        assertFalse(DeviceDisplayPrefs.loadLandscapePlayerOnRight(reloadedTvPrefs, isTvDevice = true))
        assertTrue(DeviceDisplayPrefs.loadLandscapePlayerOnRight(reloadedPhonePrefs, isTvDevice = false))
    }

    @Test
    fun `unset show clock preference defaults to true on TV and false on phone or tablet`() {
        val prefs = InMemorySharedPreferences()

        assertTrue(DeviceDisplayPrefs.loadShowClock(prefs, isTvDevice = true))
        assertFalse(DeviceDisplayPrefs.loadShowClock(prefs, isTvDevice = false))
    }

    @Test
    fun `explicit show clock preference overrides device default persists and stays independent`() {
        val tvPrefs = InMemorySharedPreferences()
        DeviceDisplayPrefs.saveShowClock(tvPrefs, false)
        DeviceDisplayPrefs.saveLandscapePlayerOnRight(tvPrefs, true)

        val reloadedTvPrefs = InMemorySharedPreferences(tvPrefs.snapshot())
        assertFalse(DeviceDisplayPrefs.loadShowClock(reloadedTvPrefs, isTvDevice = true))
        assertTrue(DeviceDisplayPrefs.loadLandscapePlayerOnRight(reloadedTvPrefs, isTvDevice = true))

        val phonePrefs = InMemorySharedPreferences()
        DeviceDisplayPrefs.saveShowClock(phonePrefs, true)
        DeviceDisplayPrefs.saveLandscapePlayerOnRight(phonePrefs, false)

        val reloadedPhonePrefs = InMemorySharedPreferences(phonePrefs.snapshot())
        assertTrue(DeviceDisplayPrefs.loadShowClock(reloadedPhonePrefs, isTvDevice = false))
        assertFalse(DeviceDisplayPrefs.loadLandscapePlayerOnRight(reloadedPhonePrefs, isTvDevice = false))
    }

    @Test
    fun `clock time format parses storage values case-insensitively and falls back to system`() {
        assertEquals(ClockTimeFormat.SYSTEM, ClockTimeFormat.fromStorageValue("system"))
        assertEquals(ClockTimeFormat.SYSTEM, ClockTimeFormat.fromStorageValue("SYSTEM"))
        assertEquals(ClockTimeFormat.HOUR_24, ClockTimeFormat.fromStorageValue("24h"))
        assertEquals(ClockTimeFormat.HOUR_24, ClockTimeFormat.fromStorageValue("24H"))
        assertEquals(ClockTimeFormat.HOUR_12, ClockTimeFormat.fromStorageValue("12h"))
        assertEquals(ClockTimeFormat.HOUR_12, ClockTimeFormat.fromStorageValue("12H"))

        assertEquals(ClockTimeFormat.SYSTEM, ClockTimeFormat.fromStorageValue(null))
        assertEquals(ClockTimeFormat.SYSTEM, ClockTimeFormat.fromStorageValue(""))
        assertEquals(ClockTimeFormat.SYSTEM, ClockTimeFormat.fromStorageValue("   "))
        assertEquals(ClockTimeFormat.SYSTEM, ClockTimeFormat.fromStorageValue("unknown"))
    }

    @Test
    fun `clock time format resolveIs24Hour handles all format and system combinations`() {
        assertTrue(ClockTimeFormat.SYSTEM.resolveIs24Hour(systemIs24Hour = true))
        assertFalse(ClockTimeFormat.SYSTEM.resolveIs24Hour(systemIs24Hour = false))
        assertTrue(ClockTimeFormat.HOUR_24.resolveIs24Hour(systemIs24Hour = true))
        assertTrue(ClockTimeFormat.HOUR_24.resolveIs24Hour(systemIs24Hour = false))
        assertFalse(ClockTimeFormat.HOUR_12.resolveIs24Hour(systemIs24Hour = true))
        assertFalse(ClockTimeFormat.HOUR_12.resolveIs24Hour(systemIs24Hour = false))
    }

    @Test
    fun `clock time format defaults to system persists across reloads and stays independent`() {
        val prefs = InMemorySharedPreferences()
        assertEquals(ClockTimeFormat.SYSTEM, DeviceDisplayPrefs.loadClockTimeFormat(prefs))

        DeviceDisplayPrefs.saveShowClock(prefs, true)
        DeviceDisplayPrefs.saveLandscapePlayerOnRight(prefs, false)

        listOf(
            ClockTimeFormat.HOUR_24,
            ClockTimeFormat.HOUR_12,
            ClockTimeFormat.SYSTEM
        ).forEach { format ->
            DeviceDisplayPrefs.saveClockTimeFormat(prefs, format)
            val reloaded = InMemorySharedPreferences(prefs.snapshot())
            assertEquals(format, DeviceDisplayPrefs.loadClockTimeFormat(reloaded))
            assertTrue(DeviceDisplayPrefs.loadShowClock(reloaded, isTvDevice = false))
            assertFalse(DeviceDisplayPrefs.loadLandscapePlayerOnRight(reloaded, isTvDevice = true))
        }
    }

    @Test
    fun `resolveLandscapePaneOrder places content before player when enabled and preserves legacy order when disabled`() {
        assertEquals(
            listOf(LandscapeMainPane.CONTENT, LandscapeMainPane.PLAYER),
            DeviceDisplayPrefs.resolveLandscapeMainPaneOrder(playerOnRight = true)
        )
        assertEquals(
            listOf(
                LandscapePaneSlot.NAVIGATION_RAIL,
                LandscapePaneSlot.CONTENT,
                LandscapePaneSlot.PLAYER
            ),
            DeviceDisplayPrefs.resolveLandscapePaneOrder(playerOnRight = true)
        )

        assertEquals(
            listOf(LandscapeMainPane.PLAYER, LandscapeMainPane.CONTENT),
            DeviceDisplayPrefs.resolveLandscapeMainPaneOrder(playerOnRight = false)
        )
        assertEquals(
            listOf(
                LandscapePaneSlot.NAVIGATION_RAIL,
                LandscapePaneSlot.PLAYER,
                LandscapePaneSlot.CONTENT
            ),
            DeviceDisplayPrefs.resolveLandscapePaneOrder(playerOnRight = false)
        )
    }

    private class InMemorySharedPreferences(
        initial: Map<String, Any?> = emptyMap()
    ) : SharedPreferences {
        private val data = LinkedHashMap<String, Any?>(initial)

        fun snapshot(): Map<String, Any?> = LinkedHashMap(data)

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
