package dev.chargebench.core

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/** Normalized plot coordinates, with separate segments across missing readings or pauses. */
data class PowerWindow(
    val bottom: Double,
    val top: Double,
    val segments: List<List<Point>>,
) {
    data class Point(val x: Float, val y: Float)

    companion object {
        fun of(history: List<Reading>, seconds: Int): PowerWindow {
            require(seconds > 0)
            val span = seconds * 1000L
            val start = (history.lastOrNull()?.elapsedMs ?: 0L) - span
            val readings = history.filter { it.elapsedMs >= start }
            val values = readings.mapNotNull { it.watts }
            if (values.isEmpty()) return PowerWindow(0.0, 1.0, emptyList())
            val min = values.min()
            val max = values.max()
            val margin = max(0.12, (max - min) * 0.15)
            val step = 10.0.pow(floor(log10(max - min + 2 * margin))).coerceAtLeast(1.0) / 10.0
            val low = floor((min - margin) / step) * step
            val high = ceil((max + margin) / step) * step
            val segments = mutableListOf<MutableList<Point>>()
            var lastTime: Long? = null
            for (reading in readings) {
                val watts = reading.watts
                if (watts == null) {
                    lastTime = null
                    continue
                }
                if (lastTime == null || reading.elapsedMs - lastTime > 2500L) segments.add(mutableListOf())
                val x = (reading.elapsedMs - start).toFloat() / span
                val y = ((high - watts) / (high - low)).toFloat()
                segments.last().add(Point(x, y))
                lastTime = reading.elapsedMs
            }
            return PowerWindow(low, high, segments)
        }
    }
}
