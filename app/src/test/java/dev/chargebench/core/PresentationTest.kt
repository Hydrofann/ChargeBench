package dev.chargebench.core

import java.io.StringWriter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresentationTest {
    @Test fun csvHasStableColumnsAndUtcTimeRegardlessOfPhoneLocale() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val r = sample(0, current = -125_250, charge = null, temp = null)
            val session = Session(12, "Test phone", r.timeMs, metrics(r), true)
            val output = StringWriter()
            Csv(output, session).row(r)
            val lines = output.toString().split("\r\n")
            val keys = lines[0].split(',')
            val data = lines[1].split(',')
            assertEquals(29, keys.size)
            assertEquals(keys.size, data.size)
            val row = keys.zip(data).toMap()
            assertEquals("2023-11-14T22:13:20Z", row["timestamp_utc"])
            assertEquals("-125.250", row["current_ma"])
            assertEquals("-0.501000000", row["power_w"])
            assertEquals("", row["temperature_c"])
            assertEquals("", row["charge_uah"])
            assertEquals("true", row["interrupted"])
            assertEquals("", row["off_mah_per_h"])
        } finally { Locale.setDefault(original) }
    }

    @Test fun csvQuotesModelNamesAndEscapesFormulaLikeValues() {
        val r = sample(0)
        val output = StringWriter()
        Csv(output, Session(1, "=Phone, \"XL\"", r.timeMs, metrics(r))).row(r)
        assertTrue(output.toString().contains(",\"'=Phone, \"\"XL\"\"\","))
    }

    @Test fun durationDoesNotWrapAfterOneDayAndNegativeZeroIsHidden() {
        assertEquals("27:01:05", duration(97_265_999))
        assertEquals("0.00", (-.0001).decimal(2, true))
        assertEquals("+1.25", 1.25.decimal(2, true))
        assertEquals("−1.25", (-1.25).decimal(2, true))
        assertEquals("—", Double.NaN.decimal())
        assertEquals("—", (null as Double?).decimal())
    }

    @Test fun chartUsesElapsedTimeAndBreaksLinesAcrossGaps() {
        val graph = PowerWindow.of(listOf(
            sample(0), sample(1000), sample(2000), sample(3000, current = null), sample(4000),
            sample(60_000, current = 2_000_000), sample(61_000, current = 2_000_000),
        ), 60)
        assertEquals(listOf(2, 1, 2), graph.segments.map { it.size })
        assertEquals(0f, graph.segments.first().first().x, 0f)
        assertEquals(1f, graph.segments.last().last().x, 0f)
        assertTrue(graph.top > 8.0 && graph.bottom < -2.0)
        assertTrue(graph.segments.flatten().all { it.x in 0f..1f && it.y in 0f..1f })
    }

    @Test fun emptyAndFlatGraphsAreWellDefined() {
        assertTrue(PowerWindow.of(emptyList(), 60).segments.isEmpty())
        assertTrue(PowerWindow.of(listOf(sample(0, current = null)), 60).segments.isEmpty())
        val flat = PowerWindow.of(listOf(sample(0), sample(1000)), 300)
        assertTrue(flat.top > flat.bottom)
        assertFalse(flat.segments.single().last().y.isNaN())
    }
}
