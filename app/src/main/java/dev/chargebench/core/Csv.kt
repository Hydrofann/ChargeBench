package dev.chargebench.core

import java.io.Writer
import java.time.Instant
import java.util.Locale

/** One portable, rectangular CSV. Session totals repeat so a filtered subset retains its context. */
class Csv(private val writer: Writer, private val session: Session) {
    private val summary = session.metrics.run {
        listOf(
            session.id, escape(session.model), Instant.ofEpochMilli(session.startedAtMs),
            session.interrupted, durationMs, averageWatts.fixed(6), minTempC, maxTempC,
            screenOn.durationMs, screenOn.unpluggedMs, screenOn.percentPerHour.fixed(6),
            screenOn.mahPerHour.fixed(6), screenOn.estimated,
            screenOff.durationMs, screenOff.unpluggedMs, screenOff.percentPerHour.fixed(6),
            screenOff.mahPerHour.fixed(6), screenOff.estimated,
        ).joinToString(",") { it?.toString().orEmpty() }
    }

    init {
        writer.write(
            "timestamp_utc,elapsed_ms,screen_on,battery_pct,voltage_mv,current_ma,power_w," +
                "temperature_c,charge_uah,plug_type,status,session_id,device,started_utc," +
                "interrupted,duration_ms,avg_power_w,min_temp_c,max_temp_c," +
                "on_ms,on_unplugged_ms,on_pct_per_h,on_mah_per_h,on_estimated," +
                "off_ms,off_unplugged_ms,off_pct_per_h,off_mah_per_h,off_estimated\r\n",
        )
    }

    fun row(reading: Reading) = with(reading) {
        val sample = listOf(
            Instant.ofEpochMilli(timeMs), elapsedMs, screenOn, levelPct.fixed(4), voltageMv,
            currentMa.fixed(3), watts.fixed(9), tempC, chargeUah, source.label, status.label,
        ).joinToString(",") { it?.toString().orEmpty() }
        writer.write("$sample,$summary\r\n")
    }

    private fun Double?.fixed(digits: Int) = this?.let { String.format(Locale.ROOT, "%.${digits}f", it) }

    private fun escape(value: String): String {
        val text = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value
        return "\"" + text.replace("\"", "\"\"") + "\""
    }
}
