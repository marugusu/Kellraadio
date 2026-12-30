package app.radiorecalarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.database.ContentObserver
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat

class AndroidAudioVolumeGateway(
    private val context: Context,
    private val audioManager: AudioManager,
    private val handler: Handler
) : AudioVolumeGateway {

    private val mediaAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var isObserving = false
    private var onRouteChangedCallback: (() -> Unit)? = null
    private var onVolumeChangedCallback: ((Int) -> Unit)? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            onRouteChangedCallback?.invoke()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            onRouteChangedCallback?.invoke()
        }
    }

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_VOLUME_CHANGED) return
            val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)
            if (streamType != AudioManager.STREAM_MUSIC) return
            val value = intent.getIntExtra(EXTRA_VOLUME_STREAM_VALUE, getCurrentMusicVolume())
            onVolumeChangedCallback?.invoke(value)
        }
    }

    private val volumeSettingsObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            val segment = uri?.lastPathSegment ?: return
            if (segment.contains("volume_music", ignoreCase = true)) {
                onVolumeChangedCallback?.invoke(getCurrentMusicVolume())
            }
        }
    }

    fun startObserving(
        onRouteChanged: () -> Unit,
        onVolumeChanged: (Int) -> Unit
    ) {
        if (isObserving) return
        onRouteChangedCallback = onRouteChanged
        onVolumeChangedCallback = onVolumeChanged
        isObserving = true

        audioManager.registerAudioDeviceCallback(deviceCallback, handler)
        try {
            ContextCompat.registerReceiver(
                context,
                volumeReceiver,
                IntentFilter(ACTION_VOLUME_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register volume broadcast receiver: ${e.message}")
        }
        try {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeSettingsObserver
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register volume ContentObserver: ${e.message}")
        }
    }

    fun stopObserving() {
        if (!isObserving) return
        isObserving = false
        onRouteChangedCallback = null
        onVolumeChangedCallback = null

        try {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
        } catch (_: Exception) {
        }
        try {
            context.unregisterReceiver(volumeReceiver)
        } catch (_: Exception) {
        }
        try {
            context.contentResolver.unregisterContentObserver(volumeSettingsObserver)
        } catch (_: Exception) {
        }
    }

    override fun getActiveOutputRoute(): AudioOutputRoute? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val activeDevices = audioManager.getAudioDevicesForAttributes(mediaAudioAttributes)
                val descriptors = activeDevices.map { it.toDescriptor() }
                AudioOutputRouteResolver.resolveActiveRoute(descriptors, isBluetoothA2dpOn = null)?.let {
                    return it
                }
            } catch (e: Exception) {
                Log.w(TAG, "getAudioDevicesForAttributes failed: ${e.message}")
            }
        }

        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val descriptors = outputs.map { it.toDescriptor() }
        @Suppress("DEPRECATION")
        val a2dpOn = audioManager.isBluetoothA2dpOn
        return AudioOutputRouteResolver.resolveActiveRoute(descriptors, isBluetoothA2dpOn = a2dpOn)
    }

    override fun getConnectedOutputRoutes(): List<AudioOutputRoute> {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val seenKeys = LinkedHashSet<String>()
        val routes = mutableListOf<AudioOutputRoute>()
        for (device in outputs) {
            val route = AudioOutputRouteResolver.toRoute(device.toDescriptor()) ?: continue
            if (seenKeys.add(route.key)) {
                routes.add(route)
            }
        }
        return routes
    }

    override fun getCurrentMusicVolume(): Int =
        audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

    override fun getMinMusicVolume(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        } else {
            0
        }

    override fun getMaxMusicVolume(): Int =
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    override fun setMusicVolume(volumeIndex: Int) {
        val min = getMinMusicVolume()
        val max = getMaxMusicVolume().coerceAtLeast(min)
        val clamped = volumeIndex.coerceIn(min, max)
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to set STREAM_MUSIC volume to $clamped: ${e.message}")
        }
    }

    private fun AudioDeviceInfo.toDescriptor(): AudioOutputDeviceDescriptor =
        AudioOutputDeviceDescriptor(
            type = type,
            productName = productName?.toString().orEmpty(),
            address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) address.orEmpty() else "",
            isSink = isSink
        )

    companion object {
        private const val TAG = "AndroidAudioVolGateway"
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        private const val EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE"
    }
}

class SharedPreferencesAudioRouteVolumeStore(
    private val prefs: SharedPreferences
) : AudioRouteVolumeStore {

    override fun loadAll(): Map<String, Int> {
        val result = LinkedHashMap<String, Int>()
        val allEntries = prefs.all

        val orderedKeys = (allEntries[KEY_ORDER] as? String)
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            .orEmpty()

        for (key in orderedKeys) {
            val value = allEntries["$KEY_PREFIX$key"] as? Int ?: continue
            if (value >= 0) {
                result[key] = value
            }
        }

        for ((prefKey, prefValue) in allEntries) {
            if (prefKey == KEY_ORDER || !prefKey.startsWith(KEY_PREFIX)) continue
            val routeKey = prefKey.removePrefix(KEY_PREFIX)
            val intValue = prefValue as? Int ?: continue
            if (routeKey.isNotBlank() && intValue >= 0 && !result.containsKey(routeKey)) {
                result[routeKey] = intValue
            }
        }

        return result
    }

    override fun saveAll(volumes: Map<String, Int>) {
        val editor = prefs.edit()
        val desiredPrefKeys = volumes.keys.map { "$KEY_PREFIX$it" }.toSet()

        for (existingKey in prefs.all.keys) {
            if (existingKey != KEY_ORDER && existingKey.startsWith(KEY_PREFIX) && existingKey !in desiredPrefKeys) {
                editor.remove(existingKey)
            }
        }

        for ((routeKey, value) in volumes) {
            editor.putInt("$KEY_PREFIX$routeKey", value)
        }
        editor.putString(KEY_ORDER, volumes.keys.joinToString("\n"))
        editor.apply()
    }

    companion object {
        private const val KEY_PREFIX = "route_vol_"
        private const val KEY_ORDER = "route_vol_order"
    }
}

class HandlerDelayedTaskScheduler(
    private val handler: Handler
) : DelayedTaskScheduler {
    override fun schedule(delayMs: Long, action: () -> Unit): CancellableTask {
        val runnable = Runnable { action() }
        handler.postDelayed(runnable, delayMs.coerceAtLeast(0L))
        return CancellableTask { handler.removeCallbacks(runnable) }
    }
}
