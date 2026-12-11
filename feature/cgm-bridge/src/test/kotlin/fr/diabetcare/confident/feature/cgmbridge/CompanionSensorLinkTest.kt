package fr.diabetcare.confident.feature.cgmbridge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class CompanionSensorLinkTest {
    private val now = 1_700_000_000_000L
    private lateinit var store: CompanionSensorStore

    private fun message(glucose: Int = 123, age: Int = 0, state: Int = 0x06) =
        G7GlucoseMessage(sequence = 1, ageSeconds = age, glucoseMgDl = glucose, state = state, trendRate = 0.0, predictedMgDl = glucose)

    private fun link(bluetooth: Boolean = true, permission: Boolean = true, at: Long = now) =
        CompanionSensorLink(store, bluetoothOn = { bluetooth }, permissionGranted = { permission }, nowEpochMs = { at })

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("ble_companion_sensor", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("ble_companion_forgotten", Context.MODE_PRIVATE).edit().clear().commit()
        store = CompanionSensorStore(context)
    }

    @Test
    fun permission_then_bluetooth_come_first() {
        assertEquals(SensorLinkState.PermissionMissing, link(permission = false, bluetooth = false).state())
        assertEquals(SensorLinkState.BluetoothOff, link(bluetooth = false).state())
    }

    @Test
    fun searching_until_the_dexcom_app_connects() {
        assertEquals(SensorLinkState.Searching, link().state())

        store.saveSensorSeen("DXCMNV")
        assertEquals(SensorLinkState.Found("DXCMNV"), link().state())
    }

    @Test
    fun connected_with_a_fresh_reading_then_lost() {
        store.record("DXCMNV", message(glucose = 123), now)

        val connected = link().state() as SensorLinkState.Connected
        assertEquals("DXCMNV", connected.sensorName)
        assertEquals(123, connected.reading.valueMgDl)

        val lost = link(at = now + 20 * 60_000L).state() as SensorLinkState.Lost
        assertEquals(123, lost.lastReading.valueMgDl)
        assertTrue(lost.lastReading.stale)
    }

    @Test
    fun store_ignores_repeats_and_unusable_readings_and_computes_delta() {
        store.record("DXCMNV", message(glucose = 115), now)

        assertNull(store.record("DXCMNV", message(glucose = 115), now + 20_000L))
        assertNull(store.record("DXCMNV", message(glucose = 130, state = 0x02), now + 5 * 60_000L))

        val next = store.record("DXCMNV", message(glucose = 123), now + 5 * 60_000L)!!
        assertEquals(8, next.deltaMgDl)
    }

    @Test
    fun reading_dated_in_future_does_not_block_the_next_ones() {
        // Phone clock was 2 h ahead, then corrected.
        store.record("DXCMNV", message(glucose = 115), now + 2 * 60 * 60_000L)

        val next = store.record("DXCMNV", message(glucose = 123), now)

        assertEquals(123, next?.valueMgDl)
        val connected = link().state() as SensorLinkState.Connected
        assertEquals(123, connected.reading.valueMgDl)
    }

    @Test
    fun a_new_sensor_drops_the_old_reading() {
        store.record("DXCMNV", message(glucose = 115), now)

        store.saveSensorSeen("DXCMAB")

        assertEquals(SensorLinkState.Found("DXCMAB"), link().state())
    }

    @Test
    fun changing_sensor_forgets_the_old_one_and_waits_for_the_new_one() {
        store.record("DXCMAB", message(), now)
        store.forgetCurrentSensor()

        assertTrue(store.isForgotten("DXCMAB"))
        assertNull(store.load().sensorName)
        assertNull(store.load().reading)

        // The old sensor still bonded and talking: ignored.
        store.saveSensorSeen("DXCMAB")
        assertNull(store.record("DXCMAB", message(), now + 300_000L))
        assertNull(store.load().sensorName)

        // The new one is taken.
        assertFalse(store.isForgotten("DXCMCD"))
        store.record("DXCMCD", message(glucose = 140), now + 600_000L)
        assertEquals("DXCMCD", store.load().sensorName)
        assertEquals(140, store.load().reading?.valueMgDl)
    }
}
