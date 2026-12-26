package dev.chargebench.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

fun Double?.decimal(places: Int = 1, positiveSign: Boolean = false): String {
    if (this == null || !isFinite()) return "—"
    val magnitude = String.format(Locale.US, "%.${places}f", abs(this))
    val sign = when {
        magnitude.none { it in '1'..'9' } -> ""
        this < 0 -> "−"
        positiveSign -> "+"
        else -> ""
    }
    return sign + magnitude
}

fun duration(ms: Long): String {
    val seconds = ms / 1000
    return String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}

fun timestamp(ms: Long, pattern: String = "MMM d, yyyy  ·  HH:mm:ss"): String =
    DateTimeFormatter.ofPattern(pattern, Locale.US).withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(ms))

fun Drain.chargeRate() = (if (estimated) "≈" else "") + mahPerHour.decimal()
