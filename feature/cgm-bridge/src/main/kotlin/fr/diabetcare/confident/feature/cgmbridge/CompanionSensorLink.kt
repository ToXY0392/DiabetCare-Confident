package fr.diabetcare.confident.feature.cgmbridge

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import fr.diabetcare.confident.core.model.GlucoseFreshness

/**
 * Real [SensorLink] in companion mode: the Dexcom app stays connected to the sensor and the
 * phone listens to the readings it receives (see G7CompanionListener). This class only reports
 * what was last heard, saved by [store].
 */
class CompanionSensorLink(
    private val store: CompanionSensorStore,
    private val bluetoothOn: () -> Boolean,
    private val permissionGranted: () -> Boolean,
    private val nowEpochMs: () -> Long = System::currentTimeMillis,
) : SensorLink {
    override fun state(): SensorLinkState {
        if (!permissionGranted()) return SensorLinkState.PermissionMissing
        if (!bluetoothOn()) return SensorLinkState.BluetoothOff
        val snapshot = store.load()
        val name = snapshot.sensorName ?: return SensorLinkState.Searching
        val reading = snapshot.reading ?: return SensorLinkState.Found(name)
        val now = nowEpochMs()
        val stale = GlucoseFreshness.isStale(reading.timestampEpochMs, now)
        val current = reading.copy(stale = stale)
        return if (stale) SensorLinkState.Lost(name, current) else SensorLinkState.Connected(name, current)
    }

    companion object {
        fun create(context: Context): CompanionSensorLink {
            val appContext = context.applicationContext
            return CompanionSensorLink(
                store = CompanionSensorStore(appContext),
                bluetoothOn = {
                    appContext.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
                },
                permissionGranted = { hasConnectPermission(appContext) },
            )
        }

        /** Android 12+ needs BLUETOOTH_CONNECT to talk to a bonded device; older versions grant it at install. */
        fun hasConnectPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
    }
}
