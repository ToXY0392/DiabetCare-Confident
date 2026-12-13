package fr.diabetcare.confident.feature.cgmbridge

import fr.diabetcare.confident.core.model.GlucoseFreshness
import fr.diabetcare.confident.core.model.GlucoseReading
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Glucose message a Dexcom G7 sends to the app connected to it (opcode 0x4E), as observed by
 * the open-source xDrip+ project. Layout, little endian:
 * opcode(1) status(1) clock(4) sequence(2) unknown(2) age(2) glucose(2) state(1) trend(1) predicted(2).
 * Unofficial protocol: a Dexcom update may change it.
 */
data class G7GlucoseMessage(
    val sequence: Int,
    /** Seconds between the measure and the moment the message was sent. */
    val ageSeconds: Int,
    val glucoseMgDl: Int,
    /** Sensor algorithm state; only "OK" and "needs calibration" carry a usable value. */
    val state: Int,
    /** mg/dL per minute, null when the sensor gives none. */
    val trendRate: Double?,
    val predictedMgDl: Int,
) {
    val usable: Boolean
        get() = (state == STATE_OK || state == STATE_NEEDS_CALIBRATION) &&
            glucoseMgDl != NO_VALUE_ZERO && glucoseMgDl != NO_VALUE_MAX

    /**
     * Reading as the app knows it; [previous] (an earlier reading) gives the 5-minute delta.
     * Out-of-range values are kept at the 40 / 400 limits, which the watch shows as LOW / HI (like the Dexcom app).
     */
    fun toReading(receivedAtEpochMs: Long, previous: GlucoseReading?): GlucoseReading {
        val timestamp = receivedAtEpochMs - ageSeconds * 1_000L
        val value = glucoseMgDl.coerceIn(MIN_MG_DL, MAX_MG_DL)
        val delta =
            if (previous != null && timestamp - previous.timestampEpochMs in 1..MAX_DELTA_GAP_MS) {
                value - previous.valueMgDl
            } else {
                0
            }
        return GlucoseReading(
            valueMgDl = value,
            trend = trendToken(trendRate),
            deltaMgDl = delta,
            timestampEpochMs = timestamp,
            stale = GlucoseFreshness.isStale(timestamp, receivedAtEpochMs),
        )
    }

    companion object {
        const val OPCODE = 0x4E
        private const val MIN_LENGTH = 19
        private const val STATE_OK = 0x06
        private const val STATE_NEEDS_CALIBRATION = 0x07
        private const val NO_TREND = 127
        private const val MIN_MG_DL = 40
        private const val MAX_MG_DL = 400

        /** Assumed "no measure" markers (never observed): 0 and the 12-bit maximum. */
        private const val NO_VALUE_ZERO = 0
        private const val NO_VALUE_MAX = 0x0FFF
        private const val MAX_DELTA_GAP_MS = 10 * 60_000L

        /** Null when [bytes] is not a complete glucose message. */
        fun parse(bytes: ByteArray): G7GlucoseMessage? {
            if (bytes.size < MIN_LENGTH || bytes[0].toInt() and 0xFF != OPCODE) return null
            val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            data.position(6) // opcode, status, clock(4)
            val sequence = data.short.toInt() and 0xFFFF
            data.short // unknown
            val age = data.short.toInt() and 0xFFFF
            val glucose = data.short.toInt() and 0x0FFF
            val state = data.get().toInt() and 0xFF
            val trend = data.get().toInt()
            val predicted = data.short.toInt() and 0x03FF
            return G7GlucoseMessage(
                sequence = sequence,
                ageSeconds = age,
                glucoseMgDl = glucose,
                state = state,
                trendRate = if (trend == NO_TREND) null else trend / 10.0,
                predictedMgDl = predicted,
            )
        }

        /** Dexcom arrow bands (mg/dL/min) to the app tokens; no rate means no arrow, never "FLAT". */
        fun trendToken(rate: Double?): String = when {
            rate == null -> "NONE"
            rate >= 2.0 -> "UP"
            rate >= 1.0 -> "UP_RIGHT"
            rate > -1.0 -> "FLAT"
            rate > -2.0 -> "DOWN_RIGHT"
            else -> "DOWN"
        }
    }
}
