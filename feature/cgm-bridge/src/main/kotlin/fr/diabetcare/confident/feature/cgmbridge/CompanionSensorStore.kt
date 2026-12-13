package fr.diabetcare.confident.feature.cgmbridge

import android.content.Context
import fr.diabetcare.confident.core.model.GlucoseFreshness
import fr.diabetcare.confident.core.model.GlucoseReading

/** What the companion listener last saw: the sensor in use and its latest reading (plain prefs, no secret). */
class CompanionSensorStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Own file: saveSensorSeen clears the sensor prefs, the forgotten names must survive it.
    private val forgotten = context.applicationContext.getSharedPreferences(FORGOTTEN_PREFS_NAME, Context.MODE_PRIVATE)

    data class Snapshot(val sensorName: String?, val reading: GlucoseReading?)

    fun load(): Snapshot {
        val name = prefs.getString(KEY_SENSOR, null)
        val timestamp = prefs.getLong(KEY_TIMESTAMP, 0L)
        val reading =
            if (timestamp > 0L) {
                GlucoseReading(
                    valueMgDl = prefs.getInt(KEY_VALUE, 0),
                    trend = prefs.getString(KEY_TREND, "NONE").orEmpty(),
                    deltaMgDl = prefs.getInt(KEY_DELTA, 0),
                    timestampEpochMs = timestamp,
                    stale = false,
                )
            } else {
                null
            }
        return Snapshot(name, reading)
    }

    /**
     * « Changer de capteur »: the sensor in use is forgotten for good (it may stay bonded and keep
     * talking to the phone for a while) and its reading is dropped, so the search waits for the new one.
     */
    fun forgetCurrentSensor() {
        val current = prefs.getString(KEY_SENSOR, null)
        if (current != null) {
            val names = forgotten.getStringSet(KEY_FORGOTTEN, emptySet()).orEmpty() + current
            forgotten.edit().putStringSet(KEY_FORGOTTEN, names).apply()
        }
        prefs.edit().clear().apply()
    }

    /** True for a sensor the user replaced with « Changer de capteur ». */
    fun isForgotten(sensorName: String): Boolean =
        sensorName in forgotten.getStringSet(KEY_FORGOTTEN, emptySet()).orEmpty()

    /** The sensor the Dexcom app just connected to: the one in use. Another name drops the old reading. */
    fun saveSensorSeen(sensorName: String) {
        if (isForgotten(sensorName)) return
        if (prefs.getString(KEY_SENSOR, null) == sensorName) return
        prefs.edit().clear().putString(KEY_SENSOR, sensorName).apply()
    }

    /**
     * Keeps [message] if it is usable and newer than the stored reading (backfill can repeat one).
     * Returns the reading saved, or null when nothing changed.
     */
    fun record(sensorName: String, message: G7GlucoseMessage, receivedAtEpochMs: Long): GlucoseReading? {
        if (!message.usable || isForgotten(sensorName)) return null
        saveSensorSeen(sensorName)
        val previous = load().reading
        val reading = message.toReading(receivedAtEpochMs, previous)
        // A stored reading dated in the future (phone clock set back since) must not block the next ones.
        if (previous != null &&
            !GlucoseFreshness.isInFuture(previous.timestampEpochMs, receivedAtEpochMs) &&
            reading.timestampEpochMs <= previous.timestampEpochMs + SAME_READING_MS
        ) {
            return null
        }
        prefs.edit()
            .putInt(KEY_VALUE, reading.valueMgDl)
            .putString(KEY_TREND, reading.trend)
            .putInt(KEY_DELTA, reading.deltaMgDl)
            .putLong(KEY_TIMESTAMP, reading.timestampEpochMs)
            .apply()
        return reading
    }

    private companion object {
        const val PREFS_NAME = "ble_companion_sensor"
        const val FORGOTTEN_PREFS_NAME = "ble_companion_forgotten"
        const val KEY_FORGOTTEN = "names"
        const val KEY_SENSOR = "sensor_name"
        const val KEY_VALUE = "value_mg_dl"
        const val KEY_TREND = "trend"
        const val KEY_DELTA = "delta_mg_dl"
        const val KEY_TIMESTAMP = "timestamp_ms"

        /** Readings come every 5 min: within 1 min it is the same one sent again. */
        const val SAME_READING_MS = 60_000L
    }
}
