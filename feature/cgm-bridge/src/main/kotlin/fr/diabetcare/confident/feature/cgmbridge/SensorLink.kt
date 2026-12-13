package fr.diabetcare.confident.feature.cgmbridge

import fr.diabetcare.confident.core.model.GlucoseReading

/** Bluetooth link between the phone and the glucose sensor. */
interface SensorLink {
    fun state(): SensorLinkState
}

/** What the phone currently knows about the sensor over Bluetooth. */
sealed interface SensorLinkState {
    data object BluetoothOff : SensorLinkState

    data object PermissionMissing : SensorLinkState

    /** Bluetooth is on and allowed, no sensor found yet. */
    data object Searching : SensorLinkState

    /** Sensor found, no reading received yet. */
    data class Found(val sensorName: String) : SensorLinkState

    data class Connected(val sensorName: String, val reading: GlucoseReading) : SensorLinkState

    /** Sensor no longer reachable; [lastReading] is the last one received. */
    data class Lost(val sensorName: String, val lastReading: GlucoseReading) : SensorLinkState
}
