package app.radiorecalarm.ui

import android.content.SharedPreferences
import app.radiorecalarm.AppConfig

enum class LandscapePaneSlot {
    NAVIGATION_RAIL,
    PLAYER,
    CONTENT
}

enum class LandscapeMainPane {
    PLAYER,
    CONTENT
}

enum class ClockTimeFormat(val storageValue: String) {
    SYSTEM("system"),
    HOUR_24("24h"),
    HOUR_12("12h");

    fun resolveIs24Hour(systemIs24Hour: Boolean): Boolean = when (this) {
        SYSTEM -> systemIs24Hour
        HOUR_24 -> true
        HOUR_12 -> false
    }

    companion object {
        fun fromStorageValue(raw: String?): ClockTimeFormat {
            return entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: SYSTEM
        }
    }
}

object DeviceDisplayPrefs {
    const val PREF_LANDSCAPE_PLAYER_ON_RIGHT = AppConfig.UI.Layout.PREF_LANDSCAPE_PLAYER_ON_RIGHT
    const val PREF_SHOW_CLOCK = AppConfig.UI.Layout.PREF_SHOW_CLOCK
    const val PREF_CLOCK_TIME_FORMAT = AppConfig.UI.Layout.PREF_CLOCK_TIME_FORMAT

    fun resolveLandscapePlayerOnRight(
        isTvDevice: Boolean,
        readBooleanOrNull: (String) -> Boolean?
    ): Boolean = readBooleanOrNull(PREF_LANDSCAPE_PLAYER_ON_RIGHT) ?: isTvDevice

    fun loadLandscapePlayerOnRight(
        prefs: SharedPreferences,
        isTvDevice: Boolean
    ): Boolean = resolveLandscapePlayerOnRight(
        isTvDevice = isTvDevice,
        readBooleanOrNull = { key ->
            if (prefs.contains(key)) prefs.getBoolean(key, isTvDevice) else null
        }
    )

    fun saveLandscapePlayerOnRight(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit().putBoolean(PREF_LANDSCAPE_PLAYER_ON_RIGHT, enabled).apply()
    }

    fun resolveShowClock(
        isTvDevice: Boolean,
        readBooleanOrNull: (String) -> Boolean?
    ): Boolean = readBooleanOrNull(PREF_SHOW_CLOCK) ?: isTvDevice

    fun loadShowClock(
        prefs: SharedPreferences,
        isTvDevice: Boolean
    ): Boolean = resolveShowClock(
        isTvDevice = isTvDevice,
        readBooleanOrNull = { key ->
            if (prefs.contains(key)) prefs.getBoolean(key, isTvDevice) else null
        }
    )

    fun saveShowClock(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit().putBoolean(PREF_SHOW_CLOCK, enabled).apply()
    }

    fun resolveClockTimeFormat(
        readStringOrNull: (String) -> String?
    ): ClockTimeFormat = ClockTimeFormat.fromStorageValue(readStringOrNull(PREF_CLOCK_TIME_FORMAT))

    fun loadClockTimeFormat(prefs: SharedPreferences): ClockTimeFormat =
        resolveClockTimeFormat { key ->
            if (prefs.contains(key)) prefs.getString(key, null) else null
        }

    fun saveClockTimeFormat(prefs: SharedPreferences, format: ClockTimeFormat) {
        prefs.edit().putString(PREF_CLOCK_TIME_FORMAT, format.storageValue).apply()
    }

    fun resolveLandscapeMainPaneOrder(playerOnRight: Boolean): List<LandscapeMainPane> {
        return if (playerOnRight) {
            listOf(LandscapeMainPane.CONTENT, LandscapeMainPane.PLAYER)
        } else {
            listOf(LandscapeMainPane.PLAYER, LandscapeMainPane.CONTENT)
        }
    }

    fun resolveLandscapePaneOrder(playerOnRight: Boolean): List<LandscapePaneSlot> {
        return listOf(LandscapePaneSlot.NAVIGATION_RAIL) +
            resolveLandscapeMainPaneOrder(playerOnRight).map { mainPane ->
                when (mainPane) {
                    LandscapeMainPane.PLAYER -> LandscapePaneSlot.PLAYER
                    LandscapeMainPane.CONTENT -> LandscapePaneSlot.CONTENT
                }
            }
    }
}
