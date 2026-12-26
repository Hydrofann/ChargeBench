package dev.chargebench.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun sample(
    ms: Long,
    on: Boolean = true,
    pct: Double? = 75.0,
    charge: Int? = 3_000_000,
    current: Int? = -500_000,
    temp: Int? = 325,
    source: Source = Source.BATTERY,
    status: Status = Status.DISCHARGING,
) = Reading(1_700_000_000_000L + ms, ms, on, pct, 4000, current, temp, charge, source, status)

internal fun metrics(vararg readings: Reading) = Accumulator().apply { readings.forEach(::add) }.metrics()

class MeasurementsTest {
    @Test fun convertsUnitsAndPreservesSign() {
        val input = sample(0, current = 1_250_000, temp = 287).copy(voltageMv = 4200)
        assertEquals(1250.0, input.currentMa!!, 1e-9)
        assertEquals(5.25, input.watts!!, 1e-9)
        assertEquals(28.7, input.tempC!!, 1e-9)
        assertEquals(-2.0, sample(0).watts!!, 1e-9)
        assertEquals(0.0, sample(0, current = 0).watts!!, 1e-9)
        assertNull(input.copy(voltageMv = null).watts)
        assertNull(input.copy(currentUa = null).watts)
    }

    @Test fun leftBoundaryAttributesTimeAndDrainAcrossMultipleScreenChanges() {
        val m = metrics(
            sample(0, true, 90.0, 4_500_000),
            sample(900_000, false, 88.0, 4_400_000),
            sample(2_700_000, true, 87.0, 4_350_000),
            sample(3_600_000, false, 85.0, 4_250_000),
        )
        assertEquals(3_600_000L, m.durationMs)
        assertEquals(1_800_000L, m.screenOn.durationMs)
        assertEquals(1_800_000L, m.screenOff.durationMs)
        assertEquals(8.0, m.screenOn.percentPerHour!!, 1e-9)
        assertEquals(2.0, m.screenOff.percentPerHour!!, 1e-9)
        assertEquals(400.0, m.screenOn.mahPerHour!!, 1e-9)
        assertEquals(100.0, m.screenOff.mahPerHour!!, 1e-9)
        assertFalse(m.screenOn.estimated)
    }

    @Test fun pluggedTimeAndTransitionsAreExcludedFromBothRateDenominators() {
        val m = metrics(
            sample(0, pct = 95.0, charge = 4_750_000),
            sample(900_000, pct = 94.0, charge = 4_700_000),
            sample(1_800_000, pct = 99.0, charge = 4_950_000, source = Source.USB),
            sample(2_700_000, pct = 100.0, charge = 5_000_000, source = Source.AC),
            sample(3_600_000, pct = 98.0, charge = 4_900_000),
        )
        assertEquals(3_600_000L, m.screenOn.durationMs)
        assertEquals(900_000L, m.screenOn.unpluggedMs)
        assertEquals(4.0, m.screenOn.percentPerHour!!, 1e-9)
        assertEquals(200.0, m.screenOn.mahPerHour!!, 1e-9)
    }

    @Test fun chargingAndUnknownPlugGiveNoDrainEvenWithCurrent() {
        val m = metrics(sample(0, status = Status.CHARGING), sample(1000), sample(2000, source = Source.UNKNOWN))
        assertNull(m.screenOn.percentPerHour)
        assertNull(m.screenOn.mahPerHour)
        assertEquals(0L, m.screenOn.unpluggedMs)
        assertEquals(2_000L, m.screenOn.durationMs)
    }

    @Test fun fallbackIntegratesSignedCurrentOnlyAcrossShortIntervals() {
        val m = metrics(sample(0, charge = null, current = -250_000),
            sample(1000, charge = null, current = -750_000), sample(61_000, charge = null, current = -1_000_000))
        assertEquals(500.0, m.screenOn.mahPerHour!!, 1e-8)
        assertTrue(m.screenOn.estimated)
        assertEquals(-2.0, m.averageWatts!!, 1e-9)
    }

    @Test fun unsupportedPropertiesLeaveIndependentCoverageAndNoSyntheticZeros() {
        val m = metrics(sample(0, pct = null, charge = null, current = null, temp = null),
            sample(1000, pct = null, charge = null, current = null, temp = null))
        assertNull(m.screenOn.mahPerHour)
        assertNull(m.screenOn.percentPerHour)
        assertNull(m.averageWatts)
        assertNull(m.minTempC)
        assertNull(m.maxTempC)
        assertNull(m.screenOff.mahPerHour)
    }

    @Test fun backedOutCounterFluctuationsDoNotOverstateNetDrain() {
        val m = metrics(sample(0, charge = 3_000_000), sample(1000, charge = 3_000_100),
            sample(2000, charge = 2_999_900))
        assertEquals(180.0, m.screenOn.mahPerHour!!, 1e-9)
        assertEquals(0.0, m.screenOn.percentPerHour!!, 1e-9)
    }

    @Test fun irregularTicksUseTimeWeightedNetPowerAndMonotonicDuration() {
        val m = metrics(
            sample(1000, current = 0, temp = 290),
            sample(2000, current = 1_000_000, temp = null),
            sample(5000, current = 1_000_000, temp = 315).copy(timeMs = 0),
        )
        assertEquals(3.5, m.averageWatts!!, 1e-9)
        assertEquals(4_000L, m.durationMs)
        assertEquals(29.0, m.minTempC!!, 1e-9)
        assertEquals(31.5, m.maxTempC!!, 1e-9)
        assertEquals(3L, m.count)
    }

    @Test fun zeroLengthAndRepeatedTicksDoNotDivideByZero() {
        val m = metrics(sample(0), sample(0, on = false))
        assertNull(m.screenOn.percentPerHour)
        assertNull(m.screenOn.mahPerHour)
        assertEquals(-2.0, m.averageWatts!!, 1e-9)
        assertEquals(0L, m.durationMs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonMonotonicReadings() { metrics(sample(1000), sample(999)) }
}
