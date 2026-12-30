package app.radiorecalarm

import android.media.AudioDeviceInfo
import java.util.Locale

enum class AudioOutputCategory(val isPrivateExternal: Boolean) {
    SPEAKER(false),
    WIRED_HEADSET(true),
    USB_AUDIO(true),
    BLUETOOTH_A2DP(true),
    BLUETOOTH_LE_HEADSET(true),
    BLUETOOTH_LE_SPEAKER(false),
    HEARING_AID(true),
    OTHER_EXTERNAL(false)
}

data class AudioOutputRoute(
    val key: String,
    val category: AudioOutputCategory,
    val displayLabel: String = ""
) {
    val isPrivateExternal: Boolean
        get() = category.isPrivateExternal
}

data class AudioOutputDeviceDescriptor(
    val type: Int,
    val productName: String = "",
    val address: String = "",
    val isSink: Boolean = true
)

object AudioOutputRouteResolver {

    private val NON_TOKEN_CHARS = Regex("[^a-z0-9:._-]+")
    private val INVALID_ADDRESSES = setOf(
        "00:00:00:00:00:00",
        "02:00:00:00:00:00",
        "ff:ff:ff:ff:ff:ff"
    )

    private fun normalizeToken(raw: String): String? {
        val cleaned = raw.trim()
            .lowercase(Locale.ROOT)
            .replace(NON_TOKEN_CHARS, "_")
            .trim('_')
        return cleaned.takeIf { it.isNotEmpty() }
    }

    private fun normalizeAddress(raw: String): String? {
        val trimmed = raw.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty() || trimmed in INVALID_ADDRESSES || trimmed.startsWith("card=")) {
            return null
        }
        return normalizeToken(trimmed)
    }

    fun toRoute(descriptor: AudioOutputDeviceDescriptor): AudioOutputRoute? {
        if (!descriptor.isSink) return null
        val type = descriptor.type
        if (type == AudioDeviceInfo.TYPE_TELEPHONY || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
            return null
        }

        val name = normalizeToken(descriptor.productName)
        val addr = normalizeAddress(descriptor.address)
        val label = descriptor.productName.trim()

        return when (type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> AudioOutputRoute(
                key = "speaker",
                category = AudioOutputCategory.SPEAKER,
                displayLabel = label.ifEmpty { "speaker" }
            )

            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> {
                val key = when {
                    addr != null -> "bt_a2dp:addr:$addr"
                    name != null -> "bt_a2dp:name:$name"
                    else -> "bt_a2dp:default"
                }
                AudioOutputRoute(
                    key = key,
                    category = AudioOutputCategory.BLUETOOTH_A2DP,
                    displayLabel = label.ifEmpty { key }
                )
            }

            AudioDeviceInfo.TYPE_BLE_HEADSET -> {
                val key = when {
                    name != null -> "ble_headset:name:$name"
                    addr != null -> "ble_headset:addr:$addr"
                    else -> "ble_headset:default"
                }
                AudioOutputRoute(
                    key = key,
                    category = AudioOutputCategory.BLUETOOTH_LE_HEADSET,
                    displayLabel = label.ifEmpty { key }
                )
            }

            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST -> {
                val key = when {
                    name != null -> "ble_speaker:name:$name"
                    addr != null -> "ble_speaker:addr:$addr"
                    else -> "ble_speaker:default"
                }
                AudioOutputRoute(
                    key = key,
                    category = AudioOutputCategory.BLUETOOTH_LE_SPEAKER,
                    displayLabel = label.ifEmpty { key }
                )
            }

            AudioDeviceInfo.TYPE_HEARING_AID -> {
                val key = when {
                    name != null -> "hearing_aid:name:$name"
                    addr != null -> "hearing_aid:addr:$addr"
                    else -> "hearing_aid:default"
                }
                AudioOutputRoute(
                    key = key,
                    category = AudioOutputCategory.HEARING_AID,
                    displayLabel = label.ifEmpty { key }
                )
            }

            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> {
                val key = if (name != null) "usb:name:$name" else "usb:default"
                AudioOutputRoute(
                    key = key,
                    category = AudioOutputCategory.USB_AUDIO,
                    displayLabel = label.ifEmpty { key }
                )
            }

            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> AudioOutputRoute(
                key = "wired:default",
                category = AudioOutputCategory.WIRED_HEADSET,
                displayLabel = label.ifEmpty { "wired" }
            )

            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_LINE_DIGITAL,
            AudioDeviceInfo.TYPE_AUX_LINE,
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_HDMI_ARC,
            AudioDeviceInfo.TYPE_HDMI_EARC -> {
                val key = if (name != null) "external:name:$name" else "external:type_$type"
                AudioOutputRoute(
                    key = key,
                    category = AudioOutputCategory.OTHER_EXTERNAL,
                    displayLabel = label.ifEmpty { key }
                )
            }

            else -> null
        }
    }

    fun resolveActiveRoute(
        devices: List<AudioOutputDeviceDescriptor>,
        isBluetoothA2dpOn: Boolean? = null
    ): AudioOutputRoute? {
        val routes = devices.mapNotNull { toRoute(it) }
        if (routes.isEmpty()) return null

        val hasUsbOrWired = routes.any {
            it.category == AudioOutputCategory.USB_AUDIO ||
                it.category == AudioOutputCategory.WIRED_HEADSET
        }
        val preferUsbOrWiredOverA2dp = isBluetoothA2dpOn == false && hasUsbOrWired

        val priorityOrder = if (preferUsbOrWiredOverA2dp) {
            listOf(
                AudioOutputCategory.BLUETOOTH_LE_HEADSET,
                AudioOutputCategory.HEARING_AID,
                AudioOutputCategory.USB_AUDIO,
                AudioOutputCategory.WIRED_HEADSET,
                AudioOutputCategory.BLUETOOTH_A2DP,
                AudioOutputCategory.BLUETOOTH_LE_SPEAKER,
                AudioOutputCategory.OTHER_EXTERNAL,
                AudioOutputCategory.SPEAKER
            )
        } else {
            listOf(
                AudioOutputCategory.BLUETOOTH_LE_HEADSET,
                AudioOutputCategory.BLUETOOTH_A2DP,
                AudioOutputCategory.HEARING_AID,
                AudioOutputCategory.USB_AUDIO,
                AudioOutputCategory.WIRED_HEADSET,
                AudioOutputCategory.BLUETOOTH_LE_SPEAKER,
                AudioOutputCategory.OTHER_EXTERNAL,
                AudioOutputCategory.SPEAKER
            )
        }

        for (category in priorityOrder) {
            routes.firstOrNull { it.category == category }?.let { return it }
        }
        return null
    }
}

interface AudioVolumeGateway {
    fun getActiveOutputRoute(): AudioOutputRoute?
    fun getConnectedOutputRoutes(): List<AudioOutputRoute> =
        listOfNotNull(getActiveOutputRoute())
    fun getCurrentMusicVolume(): Int
    fun getMinMusicVolume(): Int
    fun getMaxMusicVolume(): Int
    fun setMusicVolume(volumeIndex: Int)
}

interface AudioRouteVolumeStore {
    fun loadAll(): Map<String, Int>
    fun saveAll(volumes: Map<String, Int>)
}

fun interface CancellableTask {
    fun cancel()
}

fun interface DelayedTaskScheduler {
    fun schedule(delayMs: Long, action: () -> Unit): CancellableTask
}

/**
 * Tracks and restores per-output-route STREAM_MUSIC volume during active playback.
 * Pure Kotlin state machine with injected platform seams for deterministic JVM testing.
 */
class AudioRouteVolumeCoordinator(
    private val gateway: AudioVolumeGateway,
    private val store: AudioRouteVolumeStore,
    private val scheduler: DelayedTaskScheduler,
    private val clock: () -> Long,
    private val settlingWindowMs: Long = AppConfig.Audio.ROUTE_SETTLING_WINDOW_MS,
    private val verifyDelayMs: Long = AppConfig.Audio.AVRCP_VERIFY_DELAY_MS,
    private val programmaticWriteGuardMs: Long = AppConfig.Audio.PROGRAMMATIC_WRITE_GUARD_MS,
    private val maxStoredRoutes: Int = AppConfig.Audio.MAX_STORED_ROUTES,
    private val logger: (String) -> Unit = {}
) {
    private val savedVolumes = LinkedHashMap<String, Int>()
    private var isPlaybackActive: Boolean = false
    private var activeRoute: AudioOutputRoute? = null
    private var routeEnteredAtMs: Long = 0L
    private var recentPrivateHandoffAtMs: Long = Long.MIN_VALUE
    private var pendingVerifyTask: CancellableTask? = null
    private var pendingBaselineTask: CancellableTask? = null
    private var isApplyingProgrammaticWrite: Boolean = false
    private var lastProgrammaticWriteVolume: Int? = null
    private var lastProgrammaticWriteAtMs: Long = Long.MIN_VALUE

    init {
        val loaded = store.loadAll()
        for ((key, value) in loaded) {
            if (key.isNotBlank() && value >= 0) {
                savedVolumes[key] = value
            }
        }
        trimToMaxRoutes()
    }

    fun getSavedVolume(routeKey: String): Int? = savedVolumes[routeKey]

    fun getCurrentRoute(): AudioOutputRoute? = activeRoute

    fun setPlaybackActive(active: Boolean) {
        if (active == isPlaybackActive) return
        isPlaybackActive = active
        if (!active) {
            cancelPendingTasks()
            activeRoute = null
            recentPrivateHandoffAtMs = Long.MIN_VALUE
            logger("AudioRouteVol: playback inactive; cleared active route and cancelled pending tasks")
            return
        }

        val route = gateway.getActiveOutputRoute()
        activeRoute = route
        routeEnteredAtMs = clock()
        recentPrivateHandoffAtMs = Long.MIN_VALUE
        logger("AudioRouteVol: playback active on route=${route?.key ?: "unknown"}")
        if (route != null) {
            scheduleBaselineCapture(route.key, routeEnteredAtMs)
        }
    }

    fun onRouteChanged() {
        if (!isPlaybackActive) return
        refreshActiveRoute()
    }

    /**
     * Determines whether an incoming ACTION_AUDIO_BECOMING_NOISY represents a handoff to
     * another private external output (e.g., car BT disconnecting while earbuds stay connected)
     * rather than a fallback to the built-in speaker.
     */
    fun resolvePrivateExternalOutputOnNoisy(): Boolean {
        val previousRoute = activeRoute
        val currentActiveRoute = gateway.getActiveOutputRoute()
        val connectedRoutes = gateway.getConnectedOutputRoutes()
        val now = clock()

        // Case 1: Active route already switched to another private external output before AudioDeviceCallback ran.
        if (previousRoute != null &&
            currentActiveRoute != null &&
            currentActiveRoute.isPrivateExternal &&
            !isSamePhysicalDevice(previousRoute, currentActiveRoute)
        ) {
            if (isPlaybackActive) {
                refreshActiveRoute()
            }
            recentPrivateHandoffAtMs = Long.MIN_VALUE
            logger("AudioRouteVol: noisy treated as handoff ${previousRoute.key} -> ${currentActiveRoute.key}")
            return true
        }

        // Case 2: AudioDeviceCallback already handled the private-to-private handoff just before noisy arrived.
        val isRecentPrivateHandoff = recentPrivateHandoffAtMs != Long.MIN_VALUE &&
            (now - recentPrivateHandoffAtMs) in 0L..settlingWindowMs
        if (isRecentPrivateHandoff && currentActiveRoute?.isPrivateExternal == true) {
            recentPrivateHandoffAtMs = Long.MIN_VALUE
            logger("AudioRouteVol: noisy matched recent private handoff to ${currentActiveRoute.key}")
            return true
        }

        // Case 3: Active route already fell back to speaker / non-private / null.
        if (currentActiveRoute == null || !currentActiveRoute.isPrivateExternal) {
            logger("AudioRouteVol: noisy confirmed speaker/non-private fallback (active=${currentActiveRoute?.key})")
            return false
        }

        // Case 4: During BECOMING_NOISY_DELAY_MS Android may still report the disconnecting device as active.
        val distinctPrivateRoutes = mutableListOf<AudioOutputRoute>()
        for (route in connectedRoutes) {
            if (!route.isPrivateExternal) continue
            if (distinctPrivateRoutes.none { isSamePhysicalDevice(it, route) }) {
                distinctPrivateRoutes.add(route)
            }
        }
        val hasOtherPrivateOutput = if (previousRoute != null) {
            distinctPrivateRoutes.any { !isSamePhysicalDevice(it, previousRoute) }
        } else {
            distinctPrivateRoutes.size >= 2
        }
        logger(
            "AudioRouteVol: noisy delay check prev=${previousRoute?.key} active=${currentActiveRoute.key} " +
                "privateCount=${distinctPrivateRoutes.size} handoff=$hasOtherPrivateOutput"
        )
        return hasOtherPrivateOutput
    }

    private fun isSamePhysicalDevice(a: AudioOutputRoute, b: AudioOutputRoute): Boolean {
        if (a.key == b.key) return true
        val isDualModeBtPair =
            (a.category == AudioOutputCategory.BLUETOOTH_A2DP && b.category == AudioOutputCategory.BLUETOOTH_LE_HEADSET) ||
                (a.category == AudioOutputCategory.BLUETOOTH_LE_HEADSET && b.category == AudioOutputCategory.BLUETOOTH_A2DP)
        return isDualModeBtPair &&
            a.displayLabel.isNotBlank() &&
            b.displayLabel.isNotBlank() &&
            a.displayLabel.equals(b.displayLabel, ignoreCase = true)
    }

    fun refreshActiveRoute(): Boolean {
        val newRoute = gateway.getActiveOutputRoute()
        if (newRoute?.key == activeRoute?.key) {
            return false
        }

        cancelPendingTasks()
        val previousRoute = activeRoute
        activeRoute = newRoute
        val now = clock()
        routeEnteredAtMs = now
        recentPrivateHandoffAtMs = if (
            previousRoute != null &&
            newRoute != null &&
            previousRoute.isPrivateExternal &&
            newRoute.isPrivateExternal &&
            !isSamePhysicalDevice(previousRoute, newRoute)
        ) {
            now
        } else {
            Long.MIN_VALUE
        }

        if (newRoute == null) {
            logger("AudioRouteVol: active route cleared (was ${previousRoute?.key})")
            return true
        }

        if (previousRoute == null) {
            logger("AudioRouteVol: initial route discovered=${newRoute.key}")
            scheduleBaselineCapture(newRoute.key, now)
            return true
        }

        logger("AudioRouteVol: route switched ${previousRoute.key} -> ${newRoute.key}")
        val saved = savedVolumes[newRoute.key]
        if (saved == null) {
            logger("AudioRouteVol: unknown route=${newRoute.key}; leaving volume untouched")
            scheduleBaselineCapture(newRoute.key, now)
            return true
        }

        val target = clampVolume(saved)
        val current = gateway.getCurrentMusicVolume()
        if (current != target) {
            logger("AudioRouteVol: immediate restore route=${newRoute.key} $current -> $target")
            applyProgrammaticVolume(target, now)
        } else {
            logger("AudioRouteVol: no-op restore route=${newRoute.key} already at $current")
        }

        scheduleSingleAvrcpVerify(newRoute.key)
        return true
    }

    fun onVolumeChanged(newVolume: Int) {
        if (isApplyingProgrammaticWrite) return
        if (!isPlaybackActive) return
        if (refreshActiveRoute()) return

        val route = activeRoute ?: return
        val now = clock()

        val isProgrammaticEcho =
            lastProgrammaticWriteVolume == newVolume &&
                lastProgrammaticWriteAtMs != Long.MIN_VALUE &&
                (now - lastProgrammaticWriteAtMs) in 0L..programmaticWriteGuardMs
        if (isProgrammaticEcho) {
            logger("AudioRouteVol: ignored programmatic echo vol=$newVolume on route=${route.key}")
            return
        }

        val elapsedSinceSwitch = now - routeEnteredAtMs
        if (elapsedSinceSwitch < settlingWindowMs) {
            logger(
                "AudioRouteVol: ignored settling-window vol=$newVolume on route=${route.key} " +
                    "(${elapsedSinceSwitch}ms < ${settlingWindowMs}ms)"
            )
            return
        }

        cancelBaselineTask()
        persistVolume(route.key, clampVolume(newVolume))
    }

    private fun scheduleSingleAvrcpVerify(expectedRouteKey: String) {
        pendingVerifyTask = scheduler.schedule(verifyDelayMs) {
            pendingVerifyTask = null
            if (!isPlaybackActive) return@schedule
            if (activeRoute?.key != expectedRouteKey || gateway.getActiveOutputRoute()?.key != expectedRouteKey) {
                refreshActiveRoute()
                return@schedule
            }
            val saved = savedVolumes[expectedRouteKey] ?: return@schedule
            val verifyTarget = clampVolume(saved)
            val current = gateway.getCurrentMusicVolume()
            if (current != verifyTarget) {
                logger("AudioRouteVol: AVRCP verify restore route=$expectedRouteKey $current -> $verifyTarget")
                applyProgrammaticVolume(verifyTarget, clock())
            } else {
                logger("AudioRouteVol: AVRCP verify ok route=$expectedRouteKey vol=$current")
            }
        }
    }

    private fun scheduleBaselineCapture(expectedRouteKey: String, expectedEnteredAtMs: Long) {
        cancelBaselineTask()
        pendingBaselineTask = scheduler.schedule(settlingWindowMs) {
            pendingBaselineTask = null
            if (!isPlaybackActive) return@schedule
            if (routeEnteredAtMs != expectedEnteredAtMs || activeRoute?.key != expectedRouteKey) {
                return@schedule
            }
            if (gateway.getActiveOutputRoute()?.key != expectedRouteKey) {
                refreshActiveRoute()
                return@schedule
            }
            val current = clampVolume(gateway.getCurrentMusicVolume())
            logger("AudioRouteVol: baseline captured route=$expectedRouteKey vol=$current")
            persistVolume(expectedRouteKey, current)
        }
    }

    private fun persistVolume(routeKey: String, clampedVolume: Int) {
        val previous = savedVolumes[routeKey]
        if (previous == clampedVolume) return
        savedVolumes.remove(routeKey)
        savedVolumes[routeKey] = clampedVolume
        trimToMaxRoutes()
        store.saveAll(LinkedHashMap(savedVolumes))
        logger("AudioRouteVol: learned route=$routeKey vol=$clampedVolume")
    }

    private fun trimToMaxRoutes() {
        val limit = maxStoredRoutes.coerceAtLeast(1)
        val iterator = savedVolumes.entries.iterator()
        while (savedVolumes.size > limit && iterator.hasNext()) {
            iterator.next()
            iterator.remove()
        }
    }

    private fun clampVolume(rawVolume: Int): Int {
        val min = gateway.getMinMusicVolume()
        val max = gateway.getMaxMusicVolume().coerceAtLeast(min)
        return rawVolume.coerceIn(min, max)
    }

    private fun applyProgrammaticVolume(targetVolume: Int, now: Long) {
        lastProgrammaticWriteVolume = targetVolume
        lastProgrammaticWriteAtMs = now
        isApplyingProgrammaticWrite = true
        try {
            gateway.setMusicVolume(targetVolume)
        } finally {
            isApplyingProgrammaticWrite = false
        }
    }

    private fun cancelPendingTasks() {
        pendingVerifyTask?.cancel()
        pendingVerifyTask = null
        cancelBaselineTask()
    }

    private fun cancelBaselineTask() {
        pendingBaselineTask?.cancel()
        pendingBaselineTask = null
    }
}
