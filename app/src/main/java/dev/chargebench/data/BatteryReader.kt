package dev.chargebench.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import dev.chargebench.core.Reading
import dev.chargebench.core.Source
import dev.chargebench.core.Status

class BatteryReader(private val context: Context) {
    private val battery = context.getSystemService(BatteryManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    fun read(interactive: Boolean? = null): Reading {
        val time = System.currentTimeMillis()
        val tick = SystemClock.elapsedRealtime()
        val intent = context.registerReceiver(null, filter)
        val level = intent?.extra(BatteryManager.EXTRA_LEVEL)
        val scale = intent?.extra(BatteryManager.EXTRA_SCALE)
        val percent = if (level != null && scale != null && scale > 0 && level in 0..scale) {
            level * 100.0 / scale
        } else property(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }?.toDouble()
        val charge = property(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            ?.takeIf { it > 0 || (it == 0 && percent == 0.0) }
        return Reading(
            timeMs = time,
            elapsedMs = tick,
            screenOn = interactive ?: (power?.isInteractive == true),
            levelPct = percent,
            voltageMv = intent?.extra(BatteryManager.EXTRA_VOLTAGE)?.takeIf { it > 0 },
            currentUa = property(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
            tempDeciC = intent?.extra(BatteryManager.EXTRA_TEMPERATURE),
            chargeUah = charge,
            source = when (intent?.extra(BatteryManager.EXTRA_PLUGGED)) {
                null -> Source.UNKNOWN
                0 -> Source.BATTERY
                BatteryManager.BATTERY_PLUGGED_AC -> Source.AC
                BatteryManager.BATTERY_PLUGGED_USB -> Source.USB
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> Source.WIRELESS
                BatteryManager.BATTERY_PLUGGED_DOCK -> Source.DOCK
                else -> Source.OTHER
            },
            status = when (property(BatteryManager.BATTERY_PROPERTY_STATUS)
                ?: intent?.extra(BatteryManager.EXTRA_STATUS)) {
                BatteryManager.BATTERY_STATUS_CHARGING -> Status.CHARGING
                BatteryManager.BATTERY_STATUS_DISCHARGING -> Status.DISCHARGING
                BatteryManager.BATTERY_STATUS_FULL -> Status.FULL
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> Status.NOT_CHARGING
                else -> Status.UNKNOWN
            },
        )
    }

    // getLongProperty has an unambiguous missing value, including on Android 8.x.
    private fun property(id: Int): Int? = runCatching { battery?.getLongProperty(id) }.getOrNull()
        ?.takeIf { it > Int.MIN_VALUE.toLong() && it <= Int.MAX_VALUE.toLong() }?.toInt()

    private fun Intent.extra(key: String) = getIntExtra(key, Int.MIN_VALUE).takeUnless { it == Int.MIN_VALUE }
}

fun deviceModel(): String {
    val make = Build.MANUFACTURER.trim()
    val model = Build.MODEL.trim()
    return if (model.startsWith(make, ignoreCase = true)) model else {
        (make.replaceFirstChar { it.uppercaseChar() } + " " + model).trim()
    }.ifBlank { "Android device" }
}
