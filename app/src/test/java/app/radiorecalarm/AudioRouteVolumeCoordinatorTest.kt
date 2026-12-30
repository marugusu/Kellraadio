package app.radiorecalarm

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioRouteVolumeCoordinatorTest {

    private class FakeClock(var nowMs: Long = 0L) {
        fun get(): Long = nowMs
    }

    private class FakeScheduler(private val clock: FakeClock) : DelayedTaskScheduler {
        private class Entry(
            val runAtMs: Long,
            val sequence: Long,
            val action: () -> Unit,
            var cancelled: Boolean = false
        )

        private var nextSequence = 0L
        private val entries = mutableListOf<Entry>()

        override fun schedule(delayMs: Long, action: () -> Unit): CancellableTask {
            val entry = Entry(
                runAtMs = clock.nowMs + delayMs.coerceAtLeast(0L),
                sequence = nextSequence++,
                action = action
            )
            entries.add(entry)
            return CancellableTask { entry.cancelled = true }
        }

        fun advanceBy(deltaMs: Long) {
            val targetMs = clock.nowMs + deltaMs
            while (true) {
                val next = entries
                    .filter { !it.cancelled && it.runAtMs <= targetMs }
                    .minWithOrNull(compareBy<Entry>({ it.runAtMs }, { it.sequence }))
                    ?: break
                entries.remove(next)
                clock.nowMs = next.runAtMs
                next.action()
            }
            clock.nowMs = targetMs
        }
    }

    private class FakeGateway(
        var activeRoute: AudioOutputRoute?,
        var currentVolume: Int,
        var minVolume: Int = 0,
        var maxVolume: Int = 15,
        var onSetVolume: ((Int) -> Unit)? = null,
        var connectedRoutes: List<AudioOutputRoute>? = null
    ) : AudioVolumeGateway {
        val writtenVolumes = mutableListOf<Int>()

        override fun getActiveOutputRoute(): AudioOutputRoute? = activeRoute
        override fun getConnectedOutputRoutes(): List<AudioOutputRoute> =
            connectedRoutes ?: listOfNotNull(activeRoute)
        override fun getCurrentMusicVolume(): Int = currentVolume
        override fun getMinMusicVolume(): Int = minVolume
        override fun getMaxMusicVolume(): Int = maxVolume

        override fun setMusicVolume(volumeIndex: Int) {
            writtenVolumes.add(volumeIndex)
            currentVolume = volumeIndex
            onSetVolume?.invoke(volumeIndex)
        }
    }

    private class InMemoryStore(initial: Map<String, Int> = emptyMap()) : AudioRouteVolumeStore {
        val data = LinkedHashMap<String, Int>(initial)
        var saveCallCount = 0

        override fun loadAll(): Map<String, Int> = LinkedHashMap(data)

        override fun saveAll(volumes: Map<String, Int>) {
            saveCallCount++
            data.clear()
            data.putAll(volumes)
        }
    }

    private val earbuds = AudioOutputRoute(
        key = "bt_a2dp:addr:11:22:33:44:55:66",
        category = AudioOutputCategory.BLUETOOTH_A2DP,
        displayLabel = "Sony WF-1000XM5"
    )
    private val car = AudioOutputRoute(
        key = "bt_a2dp:addr:aa:bb:cc:dd:ee:ff",
        category = AudioOutputCategory.BLUETOOTH_A2DP,
        displayLabel = "Skoda Octavia"
    )
    private val wired = AudioOutputRoute(
        key = "wired:default",
        category = AudioOutputCategory.WIRED_HEADSET,
        displayLabel = "wired"
    )
    private val speaker = AudioOutputRoute(
        key = "speaker",
        category = AudioOutputCategory.SPEAKER,
        displayLabel = "speaker"
    )

    private class TestHarness(
        initialRoute: AudioOutputRoute?,
        initialVolume: Int,
        initialSaved: Map<String, Int> = emptyMap(),
        minVolume: Int = 0,
        maxVolume: Int = 15,
        maxStoredRoutes: Int = AppConfig.Audio.MAX_STORED_ROUTES
    ) {
        val clock = FakeClock(nowMs = 10_000L)
        val scheduler = FakeScheduler(clock)
        val store = InMemoryStore(initialSaved)
        val gateway = FakeGateway(
            activeRoute = initialRoute,
            currentVolume = initialVolume,
            minVolume = minVolume,
            maxVolume = maxVolume
        )
        val coordinator = AudioRouteVolumeCoordinator(
            gateway = gateway,
            store = store,
            scheduler = scheduler,
            clock = clock::get,
            maxStoredRoutes = maxStoredRoutes
        )

        fun switchRoute(newRoute: AudioOutputRoute?, carriedOverVolume: Int? = null) {
            gateway.activeRoute = newRoute
            if (carriedOverVolume != null) {
                gateway.currentVolume = carriedOverVolume
            }
            coordinator.onRouteChanged()
        }
    }

    @Test
    fun `earbuds to car to earbuds restores each device remembered volume immediately`() {
        val h = TestHarness(
            initialRoute = earbuds,
            initialVolume = 5,
            initialSaved = mapOf(earbuds.key to 5, car.key to 13)
        )
        h.coordinator.setPlaybackActive(true)

        // Move earbuds -> car (volume carried over as 5)
        h.switchRoute(car, carriedOverVolume = 5)
        assertEquals(listOf(13), h.gateway.writtenVolumes)
        assertEquals(13, h.gateway.currentVolume)

        // Advance past AVRCP verify without overwrite -> no extra write
        h.scheduler.advanceBy(1000L)
        assertEquals(listOf(13), h.gateway.writtenVolumes)

        // Move car -> earbuds (volume carried over as 13)
        h.switchRoute(earbuds, carriedOverVolume = 13)
        assertEquals(listOf(13, 5), h.gateway.writtenVolumes)
        assertEquals(5, h.gateway.currentVolume)
    }

    @Test
    fun `no-op guard makes zero writes when Android already restored exact volume`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 12,
            initialSaved = mapOf(car.key to 12, earbuds.key to 4)
        )
        h.coordinator.setPlaybackActive(true)

        h.switchRoute(earbuds, carriedOverVolume = 4)
        assertTrue(h.gateway.writtenVolumes.isEmpty())

        h.scheduler.advanceBy(1000L)
        assertTrue(h.gateway.writtenVolumes.isEmpty())
    }

    @Test
    fun `unknown device is left untouched on first connection`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 12,
            initialSaved = mapOf(car.key to 12)
        )
        h.coordinator.setPlaybackActive(true)

        h.switchRoute(earbuds, carriedOverVolume = 12)
        assertTrue(h.gateway.writtenVolumes.isEmpty())
        assertEquals(12, h.gateway.currentVolume)
    }

    @Test
    fun `single 500ms AVRCP verification re-applies volume once after delayed overwrite`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        h.coordinator.setPlaybackActive(true)

        h.switchRoute(earbuds, carriedOverVolume = 13)
        assertEquals(listOf(5), h.gateway.writtenVolumes)

        // Simulate delayed AVRCP overwrite at 300ms
        h.scheduler.advanceBy(300L)
        h.gateway.currentVolume = 13
        h.coordinator.onVolumeChanged(13)
        // Still inside settling window, so saved volume must remain 5
        assertEquals(5, h.coordinator.getSavedVolume(earbuds.key))
        // Verify has not fired yet
        assertEquals(listOf(5), h.gateway.writtenVolumes)

        // At 500ms, the single verification restores 5
        h.scheduler.advanceBy(200L)
        assertEquals(listOf(5, 5), h.gateway.writtenVolumes)
        assertEquals(5, h.gateway.currentVolume)

        // A later change at 700ms (still < 1500ms) does NOT trigger a second verify
        h.scheduler.advanceBy(200L)
        h.gateway.currentVolume = 11
        h.coordinator.onVolumeChanged(11)
        h.scheduler.advanceBy(600L)
        assertEquals(listOf(5, 5), h.gateway.writtenVolumes)
        assertEquals(5, h.coordinator.getSavedVolume(earbuds.key))
    }

    @Test
    fun `rapid route switch cancels pending AVRCP verification from previous route`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5, wired.key to 7)
        )
        h.coordinator.setPlaybackActive(true)

        // car -> earbuds at t=0 (restores 5, schedules verify at t=500)
        h.switchRoute(earbuds, carriedOverVolume = 13)
        assertEquals(listOf(5), h.gateway.writtenVolumes)

        // earbuds -> wired at t=200 (cancels earbuds verify, restores 7, schedules wired verify at t=700)
        h.scheduler.advanceBy(200L)
        h.switchRoute(wired, carriedOverVolume = 5)
        assertEquals(listOf(5, 7), h.gateway.writtenVolumes)

        // At t=500 earbuds verify must NOT fire or overwrite wired volume
        h.scheduler.advanceBy(300L)
        assertEquals(listOf(5, 7), h.gateway.writtenVolumes)
        assertEquals(7, h.gateway.currentVolume)

        // At t=700 wired verify sees 7 already set -> still no extra write
        h.scheduler.advanceBy(200L)
        assertEquals(listOf(5, 7), h.gateway.writtenVolumes)
    }

    @Test
    fun `stopping playback cancels pending verification and baseline capture`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        h.coordinator.setPlaybackActive(true)

        h.switchRoute(earbuds, carriedOverVolume = 13)
        assertEquals(listOf(5), h.gateway.writtenVolumes)

        // Simulate overwrite while stopping
        h.scheduler.advanceBy(200L)
        h.coordinator.setPlaybackActive(false)
        h.gateway.currentVolume = 13

        h.scheduler.advanceBy(2000L)
        assertEquals(listOf(5), h.gateway.writtenVolumes)
    }

    @Test
    fun `settling window ignores carried-over spikes and learns only after 1500ms`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        h.coordinator.setPlaybackActive(true)

        h.switchRoute(earbuds, carriedOverVolume = 13)

        // Spikes before 1500ms must be ignored
        h.scheduler.advanceBy(100L)
        h.coordinator.onVolumeChanged(13)
        assertEquals(5, h.coordinator.getSavedVolume(earbuds.key))

        h.scheduler.advanceBy(400L) // t=500
        h.coordinator.onVolumeChanged(12)
        assertEquals(5, h.coordinator.getSavedVolume(earbuds.key))

        h.scheduler.advanceBy(999L) // t=1499
        h.coordinator.onVolumeChanged(11)
        assertEquals(5, h.coordinator.getSavedVolume(earbuds.key))

        // At t=1500 user adjustment IS learned
        h.scheduler.advanceBy(1L) // t=1500
        h.coordinator.onVolumeChanged(8)
        assertEquals(8, h.coordinator.getSavedVolume(earbuds.key))
        assertEquals(8, h.store.data[earbuds.key])
    }

    @Test
    fun `programmatic write echo is suppressed both synchronously and within guard window`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        // Fire synchronous callback inside setMusicVolume
        h.gateway.onSetVolume = { vol -> h.coordinator.onVolumeChanged(vol) }
        h.coordinator.setPlaybackActive(true)

        h.switchRoute(earbuds, carriedOverVolume = 13)
        assertEquals(listOf(5), h.gateway.writtenVolumes)
        assertEquals(5, h.coordinator.getSavedVolume(earbuds.key))
        assertEquals(0, h.store.saveCallCount)

        // Also test delayed echo within guard window after a long-running settling period
        val h2 = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        h2.coordinator.setPlaybackActive(true)
        h2.switchRoute(earbuds, carriedOverVolume = 13)
        // Overwrite at t=400, verify fires at t=500 writing 5
        h2.scheduler.advanceBy(400L)
        h2.gateway.currentVolume = 13
        h2.scheduler.advanceBy(100L) // t=500 -> writes 5
        assertEquals(listOf(5, 5), h2.gateway.writtenVolumes)

        // Delayed echo of programmatic 5 at t=700 must be ignored
        h2.scheduler.advanceBy(200L)
        h2.coordinator.onVolumeChanged(5)
        assertEquals(0, h2.store.saveCallCount)
    }

    @Test
    fun `unknown device learns volume after settling window and restores on subsequent return`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 12,
            initialSaved = mapOf(car.key to 12)
        )
        h.coordinator.setPlaybackActive(true)

        // Connect unknown earbuds with volume 6
        h.switchRoute(earbuds, carriedOverVolume = 6)
        assertTrue(h.gateway.writtenVolumes.isEmpty())
        assertNull(h.coordinator.getSavedVolume(earbuds.key))

        // After 1500ms baseline is captured
        h.scheduler.advanceBy(AppConfig.Audio.ROUTE_SETTLING_WINDOW_MS)
        assertEquals(6, h.coordinator.getSavedVolume(earbuds.key))

        // User lowers to 4 after settling
        h.coordinator.onVolumeChanged(4)
        assertEquals(4, h.coordinator.getSavedVolume(earbuds.key))

        // Switch to car (restores 12) and back to earbuds (restores 4)
        h.switchRoute(car, carriedOverVolume = 4)
        assertEquals(listOf(12), h.gateway.writtenVolumes)

        h.switchRoute(earbuds, carriedOverVolume = 12)
        assertEquals(listOf(12, 4), h.gateway.writtenVolumes)
    }

    @Test
    fun `saved per-device volumes persist across coordinator re-instantiation`() {
        val sharedStore = InMemoryStore()
        val clock1 = FakeClock(1000L)
        val scheduler1 = FakeScheduler(clock1)
        val gateway1 = FakeGateway(activeRoute = earbuds, currentVolume = 5)
        val coordinator1 = AudioRouteVolumeCoordinator(
            gateway = gateway1,
            store = sharedStore,
            scheduler = scheduler1,
            clock = clock1::get
        )
        coordinator1.setPlaybackActive(true)
        scheduler1.advanceBy(1500L)
        coordinator1.onVolumeChanged(4)

        gateway1.activeRoute = car
        gateway1.currentVolume = 13
        coordinator1.onRouteChanged()
        scheduler1.advanceBy(1500L)
        coordinator1.onVolumeChanged(13)

        // Simulate service stop + reboot with fresh coordinator reading same store
        val clock2 = FakeClock(50_000L)
        val scheduler2 = FakeScheduler(clock2)
        val gateway2 = FakeGateway(activeRoute = car, currentVolume = 13)
        val coordinator2 = AudioRouteVolumeCoordinator(
            gateway = gateway2,
            store = sharedStore,
            scheduler = scheduler2,
            clock = clock2::get
        )
        coordinator2.setPlaybackActive(true)

        gateway2.activeRoute = earbuds
        gateway2.currentVolume = 13
        coordinator2.onRouteChanged()
        assertEquals(listOf(4), gateway2.writtenVolumes)
    }

    @Test
    fun `restored volume is clamped to platform min and max bounds`() {
        val h = TestHarness(
            initialRoute = earbuds,
            initialVolume = 6,
            initialSaved = mapOf(earbuds.key to 1, car.key to 25),
            minVolume = 2,
            maxVolume = 15
        )
        h.coordinator.setPlaybackActive(true)

        // Car saved 25 clamps to max=15
        h.switchRoute(car, carriedOverVolume = 6)
        assertEquals(listOf(15), h.gateway.writtenVolumes)

        // Earbuds saved 1 clamps to min=2
        h.switchRoute(earbuds, carriedOverVolume = 15)
        assertEquals(listOf(15, 2), h.gateway.writtenVolumes)

        // When current already equals clamped value, no-op (zero extra writes)
        h.switchRoute(car, carriedOverVolume = 15)
        assertEquals(listOf(15, 2), h.gateway.writtenVolumes)
    }

    @Test
    fun `idle or stopped playback never writes volume or learns changes`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 12,
            initialSaved = mapOf(car.key to 12, earbuds.key to 5)
        )

        // Playback is NOT active
        h.switchRoute(earbuds, carriedOverVolume = 12)
        h.scheduler.advanceBy(2000L)
        h.coordinator.onVolumeChanged(14)

        assertTrue(h.gateway.writtenVolumes.isEmpty())
        assertEquals(5, h.coordinator.getSavedVolume(earbuds.key))
        assertEquals(12, h.coordinator.getSavedVolume(car.key))
        assertEquals(0, h.store.saveCallCount)
    }

    @Test
    fun `speaker alarm playback stays strictly isolated from bluetooth routes`() {
        val h = TestHarness(
            initialRoute = speaker,
            initialVolume = 11,
            initialSaved = mapOf(earbuds.key to 4, car.key to 13, speaker.key to 9)
        )
        // Starting playback directly on speaker must NOT overwrite speaker volume on alarm start
        h.coordinator.setPlaybackActive(true)
        assertTrue(h.gateway.writtenVolumes.isEmpty())

        // User changes alarm/speaker volume after settling
        h.scheduler.advanceBy(1500L)
        h.coordinator.onVolumeChanged(14)

        assertEquals(14, h.coordinator.getSavedVolume(speaker.key))
        assertEquals(4, h.coordinator.getSavedVolume(earbuds.key))
        assertEquals(13, h.coordinator.getSavedVolume(car.key))
    }

    @Test
    fun `unrelated route callback with same active route does not reset settling or cancel verify`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        h.coordinator.setPlaybackActive(true)

        h.switchRoute(earbuds, carriedOverVolume = 13)
        h.scheduler.advanceBy(300L)
        // Unrelated device callback while still on earbuds
        h.gateway.currentVolume = 13
        h.coordinator.onRouteChanged()

        // Verify should still fire at t=500
        h.scheduler.advanceBy(200L)
        assertEquals(listOf(5, 5), h.gateway.writtenVolumes)

        // Settling timer was NOT reset by unrelated callback, so at t=1500 adjustment IS learned
        h.scheduler.advanceBy(1000L)
        h.coordinator.onVolumeChanged(7)
        assertEquals(7, h.coordinator.getSavedVolume(earbuds.key))
    }

    @Test
    fun `route resolver distinguishes bluetooth earbuds, car, ble headset, wired, usb, and speaker`() {
        val earbudsRoute = AudioOutputRouteResolver.toRoute(
            AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "AirPods Pro", "11:22:33:44:55:66")
        )!!
        val carRoute = AudioOutputRouteResolver.toRoute(
            AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "Skoda", "AA:BB:CC:DD:EE:FF")
        )!!
        val redactedCarRoute = AudioOutputRouteResolver.toRoute(
            AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "VW MIB3", "02:00:00:00:00:00")
        )!!
        val redactedEarbudsRoute = AudioOutputRouteResolver.toRoute(
            AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "Galaxy Buds", "")
        )!!
        val bleRoute = AudioOutputRouteResolver.toRoute(
            AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BLE_HEADSET, "Pixel Buds Pro 2", "12:34:56:78:9A:BC")
        )!!
        val bleRouteRotatedAddr = AudioOutputRouteResolver.toRoute(
            AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BLE_HEADSET, "Pixel Buds Pro 2", "99:88:77:66:55:44")
        )!!
        val wiredRoute = AudioOutputRouteResolver.toRoute(
            AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_WIRED_HEADSET, "Pixel 8", "")
        )!!
        val usbRoute = AudioOutputRouteResolver.toRoute(
            AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_USB_HEADSET, "Apple USB-C", "card=1;device=0")
        )!!
        val speakerRoute = AudioOutputRouteResolver.toRoute(
            AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Pixel 8", "")
        )!!

        assertEquals(AudioOutputCategory.BLUETOOTH_A2DP, earbudsRoute.category)
        assertNotEquals(earbudsRoute.key, carRoute.key)
        assertEquals("bt_a2dp:name:vw_mib3", redactedCarRoute.key)
        assertNotEquals(redactedCarRoute.key, redactedEarbudsRoute.key)
        assertEquals(AudioOutputCategory.BLUETOOTH_LE_HEADSET, bleRoute.category)
        assertEquals(bleRoute.key, bleRouteRotatedAddr.key)
        assertEquals("wired:default", wiredRoute.key)
        assertEquals("usb:name:apple_usb-c", usbRoute.key)
        assertEquals("speaker", speakerRoute.key)

        assertTrue(earbudsRoute.isPrivateExternal)
        assertTrue(bleRoute.isPrivateExternal)
        assertTrue(wiredRoute.isPrivateExternal)
        assertTrue(usbRoute.isPrivateExternal)
        assertFalse(speakerRoute.isPrivateExternal)

        // Source (microphone) and telephony sinks are ignored
        assertNull(
            AudioOutputRouteResolver.toRoute(
                AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "Mic", "11:22:33:44:55:66", isSink = false)
            )
        )
        assertNull(
            AudioOutputRouteResolver.toRoute(
                AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_TELEPHONY, "Tel", "")
            )
        )

        // Fallback priority respects isBluetoothA2dpOn = false when wired headset is present
        val resolvedFallback = AudioOutputRouteResolver.resolveActiveRoute(
            devices = listOf(
                AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Phone"),
                AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "Car", "AA:BB:CC:DD:EE:FF"),
                AudioOutputDeviceDescriptor(AudioDeviceInfo.TYPE_WIRED_HEADSET, "Phone")
            ),
            isBluetoothA2dpOn = false
        )
        assertEquals("wired:default", resolvedFallback?.key)
    }

    @Test
    fun `bounded store evicts oldest routes when exceeding maxStoredRoutes`() {
        val h = TestHarness(
            initialRoute = earbuds,
            initialVolume = 5,
            maxStoredRoutes = 2
        )
        h.coordinator.setPlaybackActive(true)
        h.scheduler.advanceBy(1500L)
        h.coordinator.onVolumeChanged(5)

        h.switchRoute(car, carriedOverVolume = 12)
        h.scheduler.advanceBy(1500L)
        h.coordinator.onVolumeChanged(12)

        h.switchRoute(wired, carriedOverVolume = 7)
        h.scheduler.advanceBy(1500L)
        h.coordinator.onVolumeChanged(7)

        assertNull(h.coordinator.getSavedVolume(earbuds.key))
        assertEquals(12, h.coordinator.getSavedVolume(car.key))
        assertEquals(7, h.coordinator.getSavedVolume(wired.key))
        assertEquals(2, h.store.data.size)
    }

    @Test
    fun `resolvePrivateExternalOutputOnNoisy treats switched private route as handoff and restores volume`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        h.coordinator.setPlaybackActive(true)

        // Active route already moved to earbuds before AudioDeviceCallback ran
        h.gateway.activeRoute = earbuds
        h.gateway.currentVolume = 13
        h.gateway.connectedRoutes = listOf(earbuds, speaker)

        assertTrue(h.coordinator.resolvePrivateExternalOutputOnNoisy())
        assertEquals(listOf(5), h.gateway.writtenVolumes)
        assertEquals(5, h.gateway.currentVolume)
        assertEquals(earbuds.key, h.coordinator.getCurrentRoute()?.key)
    }

    @Test
    fun `resolvePrivateExternalOutputOnNoisy consumes recent handoff marker so next disconnect pauses`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        h.coordinator.setPlaybackActive(true)

        // AudioDeviceCallback ran first and switched car -> earbuds
        h.gateway.connectedRoutes = listOf(earbuds, speaker)
        h.switchRoute(earbuds, carriedOverVolume = 13)
        assertEquals(listOf(5), h.gateway.writtenVolumes)

        // First noisy belongs to the car disconnect handoff
        assertTrue(h.coordinator.resolvePrivateExternalOutputOnNoisy())

        // Subsequent noisy when only earbuds remain must NOT be treated as a handoff
        assertFalse(h.coordinator.resolvePrivateExternalOutputOnNoisy())
    }

    @Test
    fun `resolvePrivateExternalOutputOnNoisy detects other connected private output during noisy delay`() {
        val bleHeadset = AudioOutputRoute(
            key = "ble_headset:name:pixel_buds",
            category = AudioOutputCategory.BLUETOOTH_LE_HEADSET,
            displayLabel = "Pixel Buds"
        )
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        h.coordinator.setPlaybackActive(true)

        // During BECOMING_NOISY_DELAY_MS, car is still reported active while earbuds remain connected
        h.gateway.connectedRoutes = listOf(car, earbuds, speaker)
        assertTrue(h.coordinator.resolvePrivateExternalOutputOnNoisy())

        h.gateway.connectedRoutes = listOf(car, wired, speaker)
        assertTrue(h.coordinator.resolvePrivateExternalOutputOnNoisy())

        h.gateway.connectedRoutes = listOf(car, bleHeadset, speaker)
        assertTrue(h.coordinator.resolvePrivateExternalOutputOnNoisy())
    }

    @Test
    fun `resolvePrivateExternalOutputOnNoisy returns false on genuine speaker fallback`() {
        val h = TestHarness(
            initialRoute = earbuds,
            initialVolume = 5,
            initialSaved = mapOf(earbuds.key to 5, speaker.key to 10)
        )
        h.coordinator.setPlaybackActive(true)

        // Case A: disconnecting single earbuds still listed during BECOMING_NOISY_DELAY_MS
        h.gateway.connectedRoutes = listOf(earbuds, speaker)
        assertFalse(h.coordinator.resolvePrivateExternalOutputOnNoisy())

        // Case B: already fell back to speaker
        h.gateway.activeRoute = speaker
        h.gateway.connectedRoutes = listOf(speaker)
        assertFalse(h.coordinator.resolvePrivateExternalOutputOnNoisy())
    }

    @Test
    fun `resolvePrivateExternalOutputOnNoisy treats dual-mode A2DP and BLE headset with same label as one device`() {
        val a2dpBuds = AudioOutputRoute(
            key = "bt_a2dp:addr:11:22:33:44:55:66",
            category = AudioOutputCategory.BLUETOOTH_A2DP,
            displayLabel = "Pixel Buds Pro 2"
        )
        val bleBuds = AudioOutputRoute(
            key = "ble_headset:name:pixel_buds_pro_2",
            category = AudioOutputCategory.BLUETOOTH_LE_HEADSET,
            displayLabel = "pixel buds pro 2"
        )
        val h = TestHarness(
            initialRoute = a2dpBuds,
            initialVolume = 6
        )
        h.coordinator.setPlaybackActive(true)

        h.gateway.connectedRoutes = listOf(a2dpBuds, bleBuds, speaker)
        assertFalse(h.coordinator.resolvePrivateExternalOutputOnNoisy())

        // Even if active route switched from A2DP to BLE on the same physical earbuds
        h.gateway.activeRoute = bleBuds
        assertFalse(h.coordinator.resolvePrivateExternalOutputOnNoisy())
    }

    @Test
    fun `resolvePrivateExternalOutputOnNoisy never writes STREAM_MUSIC while playback is inactive`() {
        val h = TestHarness(
            initialRoute = car,
            initialVolume = 13,
            initialSaved = mapOf(car.key to 13, earbuds.key to 5)
        )
        h.coordinator.setPlaybackActive(true)
        // Simulate muted recording or paused playback
        h.coordinator.setPlaybackActive(false)

        h.gateway.activeRoute = earbuds
        h.gateway.currentVolume = 13
        h.gateway.connectedRoutes = listOf(earbuds, speaker)

        // Because playback is inactive, no STREAM_MUSIC write occurs
        assertFalse(h.coordinator.resolvePrivateExternalOutputOnNoisy())
        assertTrue(h.gateway.writtenVolumes.isEmpty())
    }
}
