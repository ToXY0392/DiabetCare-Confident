package fr.diabetcare.confident.feature.cgmbridge

import fr.diabetcare.confident.core.model.GlucoseReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class G7GlucoseMessageTest {
    /** Builds a message by hand from the documented layout (test values, not a real sensor capture). */
    private fun packet(
        sequence: Int = 1234,
        age: Int = 30,
        glucose: Int = 123,
        state: Int = 0x06,
        trend: Int = 5,
        predicted: Int = 130,
        opcode: Int = 0x4E,
    ): ByteArray =
        ByteBuffer.allocate(19).order(ByteOrder.LITTLE_ENDIAN)
            .put(opcode.toByte())
            .put(0) // status
            .putInt(86_400) // clock
            .putShort(sequence.toShort())
            .putShort(0) // unknown
            .putShort(age.toShort())
            .putShort(glucose.toShort())
            .put(state.toByte())
            .put(trend.toByte())
            .putShort(predicted.toShort())
            .put(0)
            .array()

    @Test
    fun parses_all_fields() {
        val message = G7GlucoseMessage.parse(packet())!!

        assertEquals(1234, message.sequence)
        assertEquals(30, message.ageSeconds)
        assertEquals(123, message.glucoseMgDl)
        assertEquals(0x06, message.state)
        assertEquals(0.5, message.trendRate!!, 1e-9)
        assertEquals(130, message.predictedMgDl)
        assertTrue(message.usable)
    }

    @Test
    fun glucose_keeps_twelve_bits_and_negative_trend() {
        val message = G7GlucoseMessage.parse(packet(glucose = 0x1000 or 98, trend = -23))!!

        assertEquals(98, message.glucoseMgDl)
        assertEquals(-2.3, message.trendRate!!, 1e-9)
    }

    @Test
    fun rejects_other_opcodes_and_short_packets() {
        assertNull(G7GlucoseMessage.parse(packet(opcode = 0x4F)))
        assertNull(G7GlucoseMessage.parse(packet().copyOf(18)))
    }

    @Test
    fun no_trend_means_no_arrow() {
        val message = G7GlucoseMessage.parse(packet(trend = 127))!!

        assertNull(message.trendRate)
        assertEquals("NONE", G7GlucoseMessage.trendToken(message.trendRate))
    }

    @Test
    fun trend_bands_follow_dexcom_arrows() {
        assertEquals("UP", G7GlucoseMessage.trendToken(3.2))
        assertEquals("UP", G7GlucoseMessage.trendToken(2.0))
        assertEquals("UP_RIGHT", G7GlucoseMessage.trendToken(1.0))
        assertEquals("FLAT", G7GlucoseMessage.trendToken(0.9))
        assertEquals("FLAT", G7GlucoseMessage.trendToken(-0.9))
        assertEquals("DOWN_RIGHT", G7GlucoseMessage.trendToken(-1.0))
        assertEquals("DOWN", G7GlucoseMessage.trendToken(-2.0))
    }

    @Test
    fun warm_up_or_out_of_range_is_not_usable() {
        assertFalse(G7GlucoseMessage.parse(packet(state = 0x02))!!.usable)
        assertFalse(G7GlucoseMessage.parse(packet(glucose = 0))!!.usable)
        assertTrue(G7GlucoseMessage.parse(packet(state = 0x07))!!.usable)
    }

    @Test
    fun out_of_range_is_kept_at_low_and_high_limits() {
        val now = 1_700_000_000_000L
        fun value(glucose: Int) = G7GlucoseMessage.parse(packet(glucose = glucose))!!.toReading(now, null).valueMgDl

        assertEquals(40, value(39))
        assertEquals(40, value(40))
        assertEquals(400, value(400))
        assertEquals(400, value(450))
        assertTrue(G7GlucoseMessage.parse(packet(glucose = 450))!!.usable)
        assertFalse(G7GlucoseMessage.parse(packet(glucose = 0x0FFF))!!.usable)
    }

    @Test
    fun reading_uses_age_and_previous_value() {
        val now = 1_700_000_000_000L
        val previous = GlucoseReading(115, "FLAT", 0, now - 5 * 60_000L - 30_000L, stale = false)

        val reading = G7GlucoseMessage.parse(packet(age = 30, glucose = 123))!!.toReading(now, previous)

        assertEquals(now - 30_000L, reading.timestampEpochMs)
        assertEquals(8, reading.deltaMgDl)
        assertEquals("FLAT", reading.trend)
        assertFalse(reading.stale)
    }

    @Test
    fun no_delta_after_a_long_gap() {
        val now = 1_700_000_000_000L
        val previous = GlucoseReading(115, "FLAT", 0, now - 40 * 60_000L, stale = false)

        val reading = G7GlucoseMessage.parse(packet())!!.toReading(now, previous)

        assertEquals(0, reading.deltaMgDl)
    }
}
