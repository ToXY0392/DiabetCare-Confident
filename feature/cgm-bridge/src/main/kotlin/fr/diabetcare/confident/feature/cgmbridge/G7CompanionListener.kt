package fr.diabetcare.confident.feature.cgmbridge

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattConnectionSettings
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import fr.diabetcare.confident.core.model.GlucoseReading
import java.util.UUID

/**
 * Companion mode: the Dexcom app keeps the sensor. Each time it connects (about every 5 min),
 * Android announces the link; for a sensor already bonded to the phone we open our own GATT
 * client on that link and listen to what the sensor sends. We never write to the sensor.
 * Method observed in the open-source xDrip+ project, written here from scratch.
 */
class G7CompanionListener(
    context: Context,
    /** (nom du capteur, lecture) — appelé sur le thread Bluetooth. */
    private val onNewReading: (String, GlucoseReading) -> Unit,
) {
    private val appContext = context.applicationContext
    private val store = CompanionSensorStore(appContext)
    private var registered = false

    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
                val device =
                    IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        ?: return
                onDeviceConnected(device)
            }
        }

    fun start() {
        if (registered) return
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(BluetoothDevice.ACTION_ACL_CONNECTED),
            // Sent by the Bluetooth app (its own uid, not system): a not-exported receiver never gets it.
            // Safe: ACL_CONNECTED is a protected broadcast that only the system can send.
            ContextCompat.RECEIVER_EXPORTED,
        )
        registered = true
        Log.i(TAG, "listening")
    }

    fun stop() {
        if (!registered) return
        runCatching { appContext.unregisterReceiver(receiver) }
        registered = false
        Log.i(TAG, "stopped")
    }

    @SuppressLint("MissingPermission") // checked by hasConnectPermission
    private fun onDeviceConnected(device: BluetoothDevice) {
        if (!CompanionSensorLink.hasConnectPermission(appContext)) {
            Log.i(TAG, "skip no_connect_permission")
            return
        }
        val name = runCatching { device.name }.getOrNull()
        if (name == null) {
            Log.i(TAG, "skip no_name")
            return
        }
        // Only a sensor the phone already trusts: the bond made by the Dexcom app.
        if (!name.startsWith(SENSOR_PREFIX)) return
        if (device.bondState != BluetoothDevice.BOND_BONDED) {
            Log.i(TAG, "skip not_bonded name=$name")
            return
        }
        if (store.isForgotten(name)) {
            Log.i(TAG, "skip forgotten name=$name")
            return
        }
        Log.i(TAG, "sensor_link name=$name")
        store.saveSensorSeen(name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            val settings =
                BluetoothGattConnectionSettings.Builder()
                    .setAutoConnectEnabled(false)
                    .setTransport(BluetoothDevice.TRANSPORT_LE)
                    .build()
            // Direct executor: callbacks stay on the Bluetooth binder thread, as with the old overload.
            device.connectGatt(settings, { it.run() }, GattListener(name))
        } else {
            @Suppress("DEPRECATION")
            device.connectGatt(appContext, false, GattListener(name), BluetoothDevice.TRANSPORT_LE)
        }
    }

    @SuppressLint("MissingPermission") // only reached after onDeviceConnected checked the permission
    private inner class GattListener(private val sensorName: String) : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            Log.i(TAG, "gatt_state status=$status state=$newState")
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> gatt.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> gatt.close()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val service = gatt.getService(CGM_SERVICE)
            Log.i(TAG, "services status=$status cgm=${service != null}")
            if (service == null) return
            // Local routing only: the Dexcom app already switched the notifications on.
            for (uuid in LISTENED) {
                service.getCharacteristic(uuid)?.let { gatt.setCharacteristicNotification(it, true) }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) = handle(characteristic, value)

        @Deprecated("Android 12 and older")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                characteristic.value?.let { handle(characteristic, it) }
            }
        }

        private fun handle(characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            // Opcode and length only: never a glucose value in the logs.
            val opcode = value.firstOrNull()?.let { "0x%02X".format(it) } ?: "none"
            Log.i(TAG, "notify char=${characteristic.uuid.toString().take(8)} op=$opcode len=${value.size}")
            val message = G7GlucoseMessage.parse(value)
            if (message == null) {
                Log.i(TAG, "skip not_usable op=$opcode")
                return
            }
            if (!message.usable) {
                val inRange = message.glucoseMgDl in 40..400
                Log.i(TAG, "skip unusable state=0x%02X inRange=$inRange ageS=${message.ageSeconds}".format(message.state))
                return
            }
            val reading = store.record(sensorName, message, System.currentTimeMillis())
            if (reading == null) {
                Log.i(TAG, "skip duplicate seq=${message.sequence}")
                return
            }
            Log.i(TAG, "reading seq=${message.sequence} ageS=${message.ageSeconds}")
            onNewReading(sensorName, reading)
        }
    }

    private companion object {
        const val TAG = "DCC.G7Companion"
        const val SENSOR_PREFIX = "DXC"
        val CGM_SERVICE: UUID = UUID.fromString("F8083532-849E-531C-C594-30F1F86A4EA5")
        val CONTROL: UUID = UUID.fromString("F8083534-849E-531C-C594-30F1F86A4EA5")
        val BACKFILL: UUID = UUID.fromString("F8083536-849E-531C-C594-30F1F86A4EA5")
        val LISTENED = listOf(CONTROL, BACKFILL)
    }
}
