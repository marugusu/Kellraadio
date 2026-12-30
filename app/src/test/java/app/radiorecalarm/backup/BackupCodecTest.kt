package app.radiorecalarm.backup

import android.content.SharedPreferences
import app.radiorecalarm.Alarm
import app.radiorecalarm.AppConfig
import app.radiorecalarm.CuratedStationScope
import app.radiorecalarm.RadioStation
import app.radiorecalarm.ui.ClockTimeFormat
import app.radiorecalarm.ui.DeviceDisplayPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BackupCodecTest {

    @Test
    fun `encode and decode roundtrip preserves stations favorites alarms with recordAudio and settings`() {
        val alarms = listOf(
            Alarm(
                id = 7,
                hour = 7,
                minute = 30,
                days = setOf(Calendar.MONDAY, Calendar.FRIDAY),
                stationName = "Vikerraadio",
                stationUrl = "https://icecast.err.ee/vikerraadio.mp3",
                isEnabled = true,
                recordAudio = true
            ),
            Alarm(
                id = 8,
                hour = 9,
                minute = 0,
                days = emptySet(),
                stationName = "Raadio 2",
                stationUrl = "https://icecast.err.ee/raadio2.mp3",
                isEnabled = false,
                recordAudio = false
            )
        )
        val stations = listOf(
            RadioStation(
                id = 1,
                name = "Vikerraadio",
                url = "https://icecast.err.ee/vikerraadio.mp3",
                isFavorite = true,
                isUserStation = false,
                favoriteOrder = 1
            ),
            RadioStation(
                id = 10000,
                name = "Minu Jazz",
                url = "https://example.com/jazz.mp3",
                category = "Jazz",
                countryCode = "EE",
                isFavorite = true,
                isUserStation = true,
                favoriteOrder = 2,
                iconUrl = "https://example.com/jazz.png"
            )
        )
        val settings = BackupSettings(
            colsPortrait = 4,
            colsLandscape = 5,
            showFlags = false,
            hideRemoteStations = true,
            widgetTransparency = 0.6f,
            continuousRecording = true,
            minTrackDurationSeconds = 20L,
            preRollSeconds = 12L,
            postRollSeconds = 8L
        )

        val created = BackupCodec.createBackupData(
            alarms = alarms,
            stations = stations,
            settings = settings,
            exportedAt = 1763890000000L
        )
        val encoded = BackupCodec.encode(created)
        val decoded = BackupCodec.decode(encoded)

        assertEquals(BackupCodec.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(1763890000000L, decoded.exportedAt)
        assertEquals(1, decoded.customStations.size)
        assertEquals("Minu Jazz", decoded.customStations.first().name)
        assertEquals("https://example.com/jazz.png", decoded.customStations.first().iconUrl)
        assertEquals(1, decoded.favoriteUrls.size)
        assertEquals(1, decoded.favoriteUrls.first().stationId)
        assertEquals("Vikerraadio", decoded.favoriteUrls.first().stationName)
        assertEquals(2, decoded.alarms.size)
        assertTrue(decoded.alarms[0].recordAudio)
        assertFalse(decoded.alarms[1].recordAudio)
        assertEquals(settings, decoded.settings)
    }

    @Test
    fun `decode supports legacy backup without schemaVersion settings recordAudio or favorite metadata`() {
        val legacyJson = """
            {
              "customStations": [
                {
                  "name": "Legacy Custom",
                  "url": "https://example.com/stream",
                  "category": "Rock",
                  "countryCode": "EE",
                  "favoriteOrder": 1
                }
              ],
              "favoriteUrls": [
                {
                  "url": "https://icecast.err.ee/vikerraadio.mp3",
                  "favoriteOrder": 2
                }
              ],
              "alarms": [
                {
                  "hour": 6,
                  "minute": 45,
                  "days": [2, 3],
                  "stationName": "Vikerraadio",
                  "stationUrl": "https://icecast.err.ee/vikerraadio.mp3",
                  "isEnabled": true
                }
              ]
            }
        """.trimIndent()

        val decoded = BackupCodec.decode(legacyJson)

        assertEquals(1, decoded.customStations.size)
        assertTrue(decoded.customStations.first().isFavorite)
        assertEquals(1, decoded.favoriteUrls.size)
        assertNull(decoded.favoriteUrls.first().stationId)
        assertNull(decoded.favoriteUrls.first().stationName)
        assertEquals(1, decoded.alarms.size)
        assertFalse(decoded.alarms.first().recordAudio)
        assertNull(decoded.settings)
        assertNull(decoded.exportedAt)
    }

    @Test
    fun `decode ignores unknown future keys`() {
        val futureJson = """
            {
              "schemaVersion": 99,
              "futureFeatureFlag": true,
              "customStations": [],
              "favoriteUrls": [],
              "alarms": []
            }
        """.trimIndent()

        val decoded = BackupCodec.decode(futureJson)
        assertEquals(99, decoded.schemaVersion)
        assertTrue(decoded.customStations.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `decode rejects blank input`() {
        BackupCodec.decode("   ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `decode rejects unrelated json object without backup keys`() {
        BackupCodec.decode("""{"foo": "bar"}""")
    }

    @Test
    fun `findCuratedFavoriteMatch prefers id then url then exact name and skips user stations`() {
        val curatedById = RadioStation(
            id = 5,
            name = "Vikerraadio",
            url = "https://new-url.err.ee/viker.mp3",
            isUserStation = false
        )
        val curatedByUrl = RadioStation(
            id = 6,
            name = "Raadio 2 New Name",
            url = "https://icecast.err.ee/r2.mp3",
            isUserStation = false
        )
        val curatedByName = RadioStation(
            id = 7,
            name = "Klassikaraadio",
            url = "https://new-cdn.err.ee/klassika.mp3",
            isUserStation = false
        )
        val userStationSameName = RadioStation(
            id = 10000,
            name = "OnlyUser",
            url = "https://user.example/stream",
            isUserStation = true
        )
        val all = listOf(curatedById, curatedByUrl, curatedByName, userStationSameName)

        // 1. Match by ID even if URL and name changed
        val matchId = BackupCodec.findCuratedFavoriteMatch(
            BackupFavorite(url = "https://old-url.err.ee/viker.mp3", stationId = 5, stationName = "Old"),
            all
        )
        assertEquals(curatedById, matchId)

        // 2. Match by URL when ID doesn't match
        val matchUrl = BackupCodec.findCuratedFavoriteMatch(
            BackupFavorite(url = "https://icecast.err.ee/r2.mp3", stationId = 999, stationName = "Raadio 2"),
            all
        )
        assertEquals(curatedByUrl, matchUrl)

        // 3. Match by exact name when ID absent and URL changed
        val matchName = BackupCodec.findCuratedFavoriteMatch(
            BackupFavorite(url = "https://old-cdn.err.ee/klassika.mp3", stationId = null, stationName = "Klassikaraadio"),
            all
        )
        assertEquals(curatedByName, matchName)

        // 4. Never match user stations
        val matchUser = BackupCodec.findCuratedFavoriteMatch(
            BackupFavorite(url = "https://user.example/stream", stationId = 10000, stationName = "OnlyUser"),
            all
        )
        assertNull(matchUser)
    }

    @Test
    fun `buildRestoredUserStations assigns sequential ids starting at 10000 and matching priorities`() {
        val restored = BackupCodec.buildRestoredUserStations(
            customStations = listOf(
                BackupStation(name = "A", url = "https://a.test/1"),
                BackupStation(name = "B", url = "https://b.test/2")
            ),
            maxExistingId = 120,
            uuidProvider = { "fixed-uuid" }
        )

        assertEquals(2, restored.size)
        assertEquals(10000, restored[0].id)
        assertEquals(10000, restored[0].priority)
        assertEquals(10001, restored[1].id)
        assertEquals(10001, restored[1].priority)
        assertTrue(restored.all { it.isUserStation && it.uuid == "fixed-uuid" })
    }

    @Test
    fun `buildRestoredAlarms preserves recordAudio and sanitizes time and days`() {
        val restored = BackupCodec.buildRestoredAlarms(
            listOf(
                BackupAlarm(
                    hour = 25,
                    minute = -3,
                    days = listOf(Calendar.MONDAY, 99, Calendar.SUNDAY),
                    stationName = "Test",
                    stationUrl = "https://test.ee/stream",
                    isEnabled = true,
                    recordAudio = true
                )
            )
        )

        assertEquals(1, restored.size)
        assertEquals(23, restored[0].hour)
        assertEquals(0, restored[0].minute)
        assertEquals(setOf(Calendar.MONDAY, Calendar.SUNDAY), restored[0].days)
        assertTrue(restored[0].recordAudio)
    }

    @Test
    fun `sanitizeSettings clamps invalid bounds and preserves fallback for nulls`() {
        val fallback = BackupSettings(
            colsPortrait = 3,
            colsLandscape = 4,
            showFlags = true,
            hideRemoteStations = false,
            widgetTransparency = 0.25f,
            continuousRecording = false,
            minTrackDurationSeconds = 15L,
            preRollSeconds = 10L,
            postRollSeconds = 5L
        )
        val raw = BackupSettings(
            colsPortrait = 99,
            colsLandscape = 0,
            showFlags = null,
            hideRemoteStations = true,
            widgetTransparency = Float.NaN,
            continuousRecording = true,
            minTrackDurationSeconds = 999L,
            preRollSeconds = -5L,
            postRollSeconds = null
        )

        val sanitized = BackupCodec.sanitizeSettings(raw, fallback)

        assertEquals(6, sanitized.colsPortrait)
        assertEquals(1, sanitized.colsLandscape)
        assertTrue(sanitized.showFlags)
        assertTrue(sanitized.hideRemoteStations)
        assertEquals(CuratedStationScope.Hidden, sanitized.curatedStationsScope)
        assertEquals(0.25f, sanitized.widgetTransparency, 0.0001f)
        assertTrue(sanitized.continuousRecording)
        assertEquals(AppConfig.Recording.MIN_DURATION_MAX_SECONDS, sanitized.minTrackDurationSeconds)
        assertEquals(0L, sanitized.preRollSeconds)
        assertEquals(5L, sanitized.postRollSeconds)
    }

    @Test
    fun `curatedStationsScope roundtrips all modes through prefs encode decode and restore`() {
        listOf(
            CuratedStationScope.AllCountries,
            CuratedStationScope.SingleCountry("EE"),
            CuratedStationScope.Hidden
        ).forEach { expectedScope ->
            val sourcePrefs = InMemorySharedPreferences()
            CuratedStationScope.save(sourcePrefs, expectedScope)

            val encoded = BackupCodec.encode(
                BackupCodec.createBackupData(
                    alarms = emptyList(),
                    stations = emptyList(),
                    settings = BackupCodec.readSettingsFromPrefs(sourcePrefs),
                    exportedAt = 1763890000000L
                )
            )
            val decoded = BackupCodec.decode(encoded)
            assertEquals(expectedScope.toStorageValue(), decoded.settings?.curatedStationsScope)
            assertEquals(expectedScope.isHidden, decoded.settings?.hideRemoteStations)

            val targetPrefs = InMemorySharedPreferences()
            val sanitized = BackupCodec.sanitizeSettings(
                raw = decoded.settings!!,
                fallback = BackupCodec.readSettingsFromPrefs(targetPrefs)
            )
            assertEquals(expectedScope, sanitized.curatedStationsScope)
            BackupCodec.writeSettingsToPrefs(targetPrefs, sanitized)
            assertEquals(expectedScope, CuratedStationScope.load(targetPrefs))
            assertEquals(expectedScope.isHidden, targetPrefs.getBoolean(CuratedStationScope.LEGACY_PREF_HIDE_REMOTE, !expectedScope.isHidden))
        }
    }

    @Test
    fun `legacy backup with only hideRemoteStations migrates cleanly and partial settings keep fallback`() {
        val eeFallback = BackupSettings(
            hideRemoteStations = false,
            curatedStationsScope = "EE"
        )

        val legacyHiddenJson = """
            {
              "schemaVersion": 1,
              "settings": { "hideRemoteStations": true }
            }
        """.trimIndent()
        val hiddenSanitized = BackupCodec.sanitizeSettings(
            raw = BackupCodec.decode(legacyHiddenJson).settings!!,
            fallback = eeFallback
        )
        assertEquals(CuratedStationScope.Hidden, hiddenSanitized.curatedStationsScope)

        val legacyShownJson = """
            {
              "schemaVersion": 1,
              "settings": { "hideRemoteStations": false }
            }
        """.trimIndent()
        val shownSanitized = BackupCodec.sanitizeSettings(
            raw = BackupCodec.decode(legacyShownJson).settings!!,
            fallback = eeFallback
        )
        assertEquals(CuratedStationScope.AllCountries, shownSanitized.curatedStationsScope)

        val partialJson = """
            {
              "schemaVersion": 1,
              "settings": { "colsPortrait": 4 }
            }
        """.trimIndent()
        val partialSanitized = BackupCodec.sanitizeSettings(
            raw = BackupCodec.decode(partialJson).settings!!,
            fallback = eeFallback
        )
        assertEquals(CuratedStationScope.SingleCountry("EE"), partialSanitized.curatedStationsScope)

        val invalidScopeJson = """
            {
              "schemaVersion": 1,
              "settings": { "curatedStationsScope": "INVALID_CODE" }
            }
        """.trimIndent()
        val invalidSanitized = BackupCodec.sanitizeSettings(
            raw = BackupCodec.decode(invalidScopeJson).settings!!,
            fallback = eeFallback
        )
        assertEquals(CuratedStationScope.SingleCountry("EE"), invalidSanitized.curatedStationsScope)
    }

    @Test
    fun `resolveSelectedStationAfterRestore matches shifted user station by url and name or returns null`() {
        val previousUser = RadioStation(
            id = 10005,
            name = "My Station",
            url = "https://my.stream/live",
            isUserStation = true
        )
        val shiftedUser = previousUser.copy(id = 10000)
        val curated = RadioStation(id = 1, name = "Vikerraadio", url = "https://err.ee/viker")

        val resolved = BackupCodec.resolveSelectedStationAfterRestore(
            previousSelectedStation = previousUser,
            stationsAfterRestore = listOf(curated, shiftedUser)
        )
        assertNotNull(resolved)
        assertEquals(10000, resolved?.id)

        val missing = BackupCodec.resolveSelectedStationAfterRestore(
            previousSelectedStation = previousUser,
            stationsAfterRestore = listOf(curated)
        )
        assertNull(missing)
    }

    @Test
    fun `backup export excludes device-specific landscape player on right setting`() {
        val prefs = InMemorySharedPreferences(
            mapOf(
                "cols_portrait" to 3,
                "cols_landscape" to 4,
                AppConfig.UI.Layout.PREF_LANDSCAPE_PLAYER_ON_RIGHT to true
            )
        )

        val settings = BackupCodec.readSettingsFromPrefs(prefs)
        val encoded = BackupCodec.encode(
            BackupCodec.createBackupData(
                alarms = emptyList(),
                stations = emptyList(),
                settings = settings,
                exportedAt = 1763890000000L
            )
        )

        assertFalse(encoded.contains("landscape_player_on_right"))
        assertFalse(encoded.contains("landscapePlayerOnRight"))
    }

    @Test
    fun `backup restore preserves target device local or default landscape player on right setting`() {
        val phoneBackupJson = """
            {
              "schemaVersion": 1,
              "settings": {
                "colsPortrait": 3,
                "colsLandscape": 2,
                "showFlags": false,
                "hideRemoteStations": false,
                "widgetTransparency": 0.4,
                "landscapePlayerOnRight": false
              }
            }
        """.trimIndent()

        // 1. Unset TV restoring a phone backup keeps TV default (true)
        val unsetTvPrefs = InMemorySharedPreferences()
        val decoded = BackupCodec.decode(phoneBackupJson)
        val sanitizedForUnsetTv = BackupCodec.sanitizeSettings(
            raw = decoded.settings!!,
            fallback = BackupCodec.readSettingsFromPrefs(unsetTvPrefs)
        )
        BackupCodec.writeSettingsToPrefs(unsetTvPrefs, sanitizedForUnsetTv)

        assertEquals(3, unsetTvPrefs.getInt("cols_portrait", -1))
        assertFalse(unsetTvPrefs.contains(AppConfig.UI.Layout.PREF_LANDSCAPE_PLAYER_ON_RIGHT))
        assertTrue(DeviceDisplayPrefs.loadLandscapePlayerOnRight(unsetTvPrefs, isTvDevice = true))

        // 2. TV with explicit true restoring phone backup keeps true
        val explicitTvPrefs = InMemorySharedPreferences(
            mapOf(AppConfig.UI.Layout.PREF_LANDSCAPE_PLAYER_ON_RIGHT to true)
        )
        val sanitizedForExplicitTv = BackupCodec.sanitizeSettings(
            raw = decoded.settings!!,
            fallback = BackupCodec.readSettingsFromPrefs(explicitTvPrefs)
        )
        BackupCodec.writeSettingsToPrefs(explicitTvPrefs, sanitizedForExplicitTv)

        assertTrue(explicitTvPrefs.contains(AppConfig.UI.Layout.PREF_LANDSCAPE_PLAYER_ON_RIGHT))
        assertTrue(DeviceDisplayPrefs.loadLandscapePlayerOnRight(explicitTvPrefs, isTvDevice = true))

        // 3. Phone with explicit false restoring TV backup (with landscapePlayerOnRight: true) keeps false
        val tvBackupJson = phoneBackupJson.replace("\"landscapePlayerOnRight\": false", "\"landscapePlayerOnRight\": true")
        val explicitPhonePrefs = InMemorySharedPreferences(
            mapOf(AppConfig.UI.Layout.PREF_LANDSCAPE_PLAYER_ON_RIGHT to false)
        )
        val decodedTv = BackupCodec.decode(tvBackupJson)
        val sanitizedForPhone = BackupCodec.sanitizeSettings(
            raw = decodedTv.settings!!,
            fallback = BackupCodec.readSettingsFromPrefs(explicitPhonePrefs)
        )
        BackupCodec.writeSettingsToPrefs(explicitPhonePrefs, sanitizedForPhone)

        assertTrue(explicitPhonePrefs.contains(AppConfig.UI.Layout.PREF_LANDSCAPE_PLAYER_ON_RIGHT))
        assertFalse(DeviceDisplayPrefs.loadLandscapePlayerOnRight(explicitPhonePrefs, isTvDevice = false))
    }

    @Test
    fun `backup export excludes device-specific show clock setting`() {
        val prefs = InMemorySharedPreferences(
            mapOf(
                "cols_portrait" to 3,
                "cols_landscape" to 4,
                AppConfig.UI.Layout.PREF_SHOW_CLOCK to true
            )
        )

        val settings = BackupCodec.readSettingsFromPrefs(prefs)
        val encoded = BackupCodec.encode(
            BackupCodec.createBackupData(
                alarms = emptyList(),
                stations = emptyList(),
                settings = settings,
                exportedAt = 1763890000000L
            )
        )

        assertFalse(encoded.contains("show_clock"))
        assertFalse(encoded.contains("showClock"))
    }

    @Test
    fun `backup restore preserves target device local or default show clock setting`() {
        val phoneBackupJson = """
            {
              "schemaVersion": 1,
              "settings": {
                "colsPortrait": 3,
                "colsLandscape": 2,
                "showFlags": false,
                "hideRemoteStations": false,
                "widgetTransparency": 0.4,
                "showClock": false
              }
            }
        """.trimIndent()

        // 1. Unset TV restoring a phone backup keeps TV default (true)
        val unsetTvPrefs = InMemorySharedPreferences()
        val decoded = BackupCodec.decode(phoneBackupJson)
        val sanitizedForUnsetTv = BackupCodec.sanitizeSettings(
            raw = decoded.settings!!,
            fallback = BackupCodec.readSettingsFromPrefs(unsetTvPrefs)
        )
        BackupCodec.writeSettingsToPrefs(unsetTvPrefs, sanitizedForUnsetTv)

        assertEquals(3, unsetTvPrefs.getInt("cols_portrait", -1))
        assertFalse(unsetTvPrefs.contains(AppConfig.UI.Layout.PREF_SHOW_CLOCK))
        assertTrue(DeviceDisplayPrefs.loadShowClock(unsetTvPrefs, isTvDevice = true))

        // 2. TV with explicit true restoring phone backup keeps true
        val explicitTvPrefs = InMemorySharedPreferences(
            mapOf(AppConfig.UI.Layout.PREF_SHOW_CLOCK to true)
        )
        val sanitizedForExplicitTv = BackupCodec.sanitizeSettings(
            raw = decoded.settings!!,
            fallback = BackupCodec.readSettingsFromPrefs(explicitTvPrefs)
        )
        BackupCodec.writeSettingsToPrefs(explicitTvPrefs, sanitizedForExplicitTv)

        assertTrue(explicitTvPrefs.contains(AppConfig.UI.Layout.PREF_SHOW_CLOCK))
        assertTrue(DeviceDisplayPrefs.loadShowClock(explicitTvPrefs, isTvDevice = true))

        // 3. Phone with explicit false restoring TV backup (with showClock: true) keeps false
        val tvBackupJson = phoneBackupJson.replace("\"showClock\": false", "\"showClock\": true")
        val explicitPhonePrefs = InMemorySharedPreferences(
            mapOf(AppConfig.UI.Layout.PREF_SHOW_CLOCK to false)
        )
        val decodedTv = BackupCodec.decode(tvBackupJson)
        val sanitizedForPhone = BackupCodec.sanitizeSettings(
            raw = decodedTv.settings!!,
            fallback = BackupCodec.readSettingsFromPrefs(explicitPhonePrefs)
        )
        BackupCodec.writeSettingsToPrefs(explicitPhonePrefs, sanitizedForPhone)

        assertTrue(explicitPhonePrefs.contains(AppConfig.UI.Layout.PREF_SHOW_CLOCK))
        assertFalse(DeviceDisplayPrefs.loadShowClock(explicitPhonePrefs, isTvDevice = false))
    }

    @Test
    fun `backup export excludes device-specific clock time format setting`() {
        val prefs = InMemorySharedPreferences(
            mapOf(
                "cols_portrait" to 3,
                "cols_landscape" to 4,
                AppConfig.UI.Layout.PREF_CLOCK_TIME_FORMAT to ClockTimeFormat.HOUR_12.storageValue
            )
        )

        val settings = BackupCodec.readSettingsFromPrefs(prefs)
        val encoded = BackupCodec.encode(
            BackupCodec.createBackupData(
                alarms = emptyList(),
                stations = emptyList(),
                settings = settings,
                exportedAt = 1763890000000L
            )
        )

        assertFalse(encoded.contains("clock_time_format"))
        assertFalse(encoded.contains("clockTimeFormat"))
    }

    @Test
    fun `backup restore preserves target device local or default clock time format setting`() {
        val backupJson = """
            {
              "schemaVersion": 1,
              "settings": {
                "colsPortrait": 3,
                "colsLandscape": 2,
                "showFlags": false,
                "hideRemoteStations": false,
                "widgetTransparency": 0.4,
                "clockTimeFormat": "12h"
              }
            }
        """.trimIndent()

        // 1. Unset device keeps default (SYSTEM)
        val unsetPrefs = InMemorySharedPreferences()
        val decoded = BackupCodec.decode(backupJson)
        val sanitizedForUnset = BackupCodec.sanitizeSettings(
            raw = decoded.settings!!,
            fallback = BackupCodec.readSettingsFromPrefs(unsetPrefs)
        )
        BackupCodec.writeSettingsToPrefs(unsetPrefs, sanitizedForUnset)

        assertEquals(3, unsetPrefs.getInt("cols_portrait", -1))
        assertFalse(unsetPrefs.contains(AppConfig.UI.Layout.PREF_CLOCK_TIME_FORMAT))
        assertEquals(ClockTimeFormat.SYSTEM, DeviceDisplayPrefs.loadClockTimeFormat(unsetPrefs))

        // 2. Device with explicit HOUR_24 keeps HOUR_24 when restoring backup with "12h"
        val explicit24Prefs = InMemorySharedPreferences(
            mapOf(AppConfig.UI.Layout.PREF_CLOCK_TIME_FORMAT to ClockTimeFormat.HOUR_24.storageValue)
        )
        val sanitizedFor24 = BackupCodec.sanitizeSettings(
            raw = decoded.settings!!,
            fallback = BackupCodec.readSettingsFromPrefs(explicit24Prefs)
        )
        BackupCodec.writeSettingsToPrefs(explicit24Prefs, sanitizedFor24)

        assertEquals(ClockTimeFormat.HOUR_24, DeviceDisplayPrefs.loadClockTimeFormat(explicit24Prefs))

        // 3. Device with explicit HOUR_12 keeps HOUR_12 when restoring backup with "24h"
        val backup24Json = backupJson.replace("\"clockTimeFormat\": \"12h\"", "\"clockTimeFormat\": \"24h\"")
        val explicit12Prefs = InMemorySharedPreferences(
            mapOf(AppConfig.UI.Layout.PREF_CLOCK_TIME_FORMAT to ClockTimeFormat.HOUR_12.storageValue)
        )
        val decoded24 = BackupCodec.decode(backup24Json)
        val sanitizedFor12 = BackupCodec.sanitizeSettings(
            raw = decoded24.settings!!,
            fallback = BackupCodec.readSettingsFromPrefs(explicit12Prefs)
        )
        BackupCodec.writeSettingsToPrefs(explicit12Prefs, sanitizedFor12)

        assertEquals(ClockTimeFormat.HOUR_12, DeviceDisplayPrefs.loadClockTimeFormat(explicit12Prefs))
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
