package dev.chargebench.core

/** Values are kept in the units reported by Android until presentation or integration. */
enum class Source(val label: String) {
    BATTERY("Unplugged"), AC("AC"), USB("USB"), WIRELESS("Wireless"), DOCK("Dock"),
    OTHER("Other"), UNKNOWN("Unknown")
}

enum class Status(val label: String) {
    CHARGING("Charging"), DISCHARGING("Discharging"), FULL("Full"),
    NOT_CHARGING("Not charging"), UNKNOWN("Unknown")
}

data class Reading(
    val timeMs: Long,
    val elapsedMs: Long,
    val screenOn: Boolean,
    val levelPct: Double?,
    val voltageMv: Int?,
    val currentUa: Int?,
    val tempDeciC: Int?,
    val chargeUah: Int?,
    val source: Source,
    val status: Status,
) {
    val currentMa: Double? get() = currentUa?.div(1000.0)
    val watts: Double? get() = if (voltageMv != null && currentUa != null) {
        voltageMv.toDouble() * currentUa / 1_000_000_000.0
    } else null
    val tempC: Double? get() = tempDeciC?.div(10.0)
    val onBattery: Boolean get() = source == Source.BATTERY && status != Status.CHARGING
}

data class Drain(
    val durationMs: Long = 0,
    val unpluggedMs: Long = 0,
    val percentPerHour: Double? = null,
    val mahPerHour: Double? = null,
    val estimated: Boolean = false,
)

data class Metrics(
    val durationMs: Long,
    val count: Long,
    val averageWatts: Double?,
    val minTempC: Double?,
    val maxTempC: Double?,
    val startPct: Double?,
    val endPct: Double?,
    val screenOn: Drain,
    val screenOff: Drain,
)

data class Session(
    val id: Long,
    val model: String,
    val startedAtMs: Long,
    val metrics: Metrics,
    val interrupted: Boolean = false,
)

private const val MS_PER_HOUR = 3_600_000.0
private const val MAX_INTEGRATION_GAP_MS = 5_000L

/** Interval totals use the state at the left boundary. A transition reading closes that interval. */
private class DrainAccumulator {
    private var duration = 0L
    private var unplugged = 0L
    private var percentTime = 0L
    private var chargeTime = 0L
    private var percentagePoints = 0.0
    private var milliampHours = 0.0
    private var estimated = false

    fun add(a: Reading, b: Reading, dt: Long) {
        duration += dt
        // Do not attribute a plug transition or charging interval to the battery drain rate.
        if (!a.onBattery || !b.onBattery) return
        unplugged += dt
        if (a.levelPct != null && b.levelPct != null) {
            percentagePoints += a.levelPct - b.levelPct
            percentTime += dt
        }
        if (a.chargeUah != null && b.chargeUah != null) {
            milliampHours += (a.chargeUah.toDouble() - b.chargeUah) / 1000.0
        } else if (dt <= MAX_INTEGRATION_GAP_MS && a.currentUa != null && b.currentUa != null) {
            // Current is signed positive into the cell. The integral below is positive for drain.
            val meanMa = (a.currentUa.toDouble() + b.currentUa) / 2000.0
            milliampHours -= meanMa * dt / MS_PER_HOUR
            estimated = true
        } else return
        chargeTime += dt
    }

    fun result() = Drain(
        duration, unplugged,
        percentPerHour = if (percentTime > 0) percentagePoints * MS_PER_HOUR / percentTime else null,
        mahPerHour = if (chargeTime > 0) milliampHours * MS_PER_HOUR / chargeTime else null,
        estimated = estimated,
    )
}

/** Streaming, constant-space session statistics. elapsedMs is monotonic, independent of wall time. */
class Accumulator {
    private val on = DrainAccumulator()
    private val off = DrainAccumulator()
    private var first: Reading? = null
    private var last: Reading? = null
    private var count = 0L
    private var wattMilliseconds = 0.0
    private var wattTime = 0L
    private var sampledWatts = 0.0
    private var powerCount = 0L
    private var minTemp: Double? = null
    private var maxTemp: Double? = null

    fun add(reading: Reading) {
        val previous = last
        if (previous == null) first = reading else {
            val dt = reading.elapsedMs - previous.elapsedMs
            require(dt >= 0) { "Samples must be in elapsed time order" }
            if (dt > 0) {
                (if (previous.screenOn) on else off).add(previous, reading, dt)
                val left = previous.watts
                val right = reading.watts
                if (left != null && right != null && dt <= MAX_INTEGRATION_GAP_MS) {
                    wattMilliseconds += (left + right) * 0.5 * dt
                    wattTime += dt
                }
            }
        }
        reading.watts?.let { sampledWatts += it; powerCount++ }
        reading.tempC?.let {
            minTemp = minOf(minTemp ?: it, it)
            maxTemp = maxOf(maxTemp ?: it, it)
        }
        count++
        last = reading
    }

    fun metrics(): Metrics {
        val start = checkNotNull(first)
        val end = checkNotNull(last)
        return Metrics(
            durationMs = end.elapsedMs - start.elapsedMs,
            count = count,
            averageWatts = when {
                wattTime > 0 -> wattMilliseconds / wattTime
                powerCount > 0 -> sampledWatts / powerCount
                else -> null
            },
            minTempC = minTemp,
            maxTempC = maxTemp,
            startPct = start.levelPct,
            endPct = end.levelPct,
            screenOn = on.result(),
            screenOff = off.result(),
        )
    }
}
