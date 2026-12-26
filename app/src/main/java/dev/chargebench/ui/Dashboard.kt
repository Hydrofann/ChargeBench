package dev.chargebench.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chargebench.core.Drain
import dev.chargebench.core.Metrics
import dev.chargebench.core.Reading
import dev.chargebench.core.Session
import dev.chargebench.core.chargeRate
import dev.chargebench.core.decimal
import dev.chargebench.core.duration

@Composable
internal fun Dashboard(
    history: List<Reading>, recording: Session?, changing: Boolean,
    onStart: () -> Unit, onStop: () -> Unit,
) {
    val reading = history.lastOrNull()
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PowerPanel(history)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric(Modifier.weight(1f), Symbol.Bolt, Sky, "Voltage", reading?.voltageMv?.toString() ?: "—", "mV")
                Metric(Modifier.weight(1f), Symbol.Current, Lime, "Current", reading?.currentMa.decimal(1, true), "mA")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric(Modifier.weight(1f), Symbol.Temperature, Peach, "Temperature", reading?.tempC.decimal(), "°C")
                Metric(Modifier.weight(1f), Symbol.Battery, Lilac, "Charge counter",
                    reading?.chargeUah?.toString() ?: "—", "µAh")
            }
            if (recording != null) DrainPanel(recording.metrics)
            else Caption("Recording keeps the CPU awake to sample every second, including with the screen off.",
                Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
        }
        Box(Modifier.padding(top = 8.dp, bottom = 14.dp)) {
            if (recording == null) {
                Action(if (changing) "Starting…" else "Start session", Symbol.Record,
                    enabled = !changing, onClick = onStart)
            } else {
                Action(if (changing) "Saving…" else "Stop & save  ·  ${duration(recording.metrics.durationMs)}",
                    Symbol.Stop, enabled = !changing, color = Coral, onClick = onStop)
            }
        }
    }
}

@Composable
private fun PowerPanel(history: List<Reading>) {
    val reading = history.lastOrNull()
    var seconds by rememberSaveable { mutableIntStateOf(60) }
    PanelBox(Modifier.fillMaxWidth(), 17) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(Lime, CircleShape))
            Spacer(Modifier.width(8.dp))
            Eyebrow("LIVE POWER", Lime)
            Spacer(Modifier.weight(1f))
            Row(Modifier.clip(CircleShape).background(Ink).selectableGroup().padding(3.dp)) {
                for (period in listOf(60, 300)) {
                    val selected = seconds == period
                    Box(
                        Modifier.clip(CircleShape).background(if (selected) Raised else Color.Transparent)
                            .selectable(selected, role = Role.RadioButton) { seconds = period }
                            .heightIn(min = 32.dp).padding(horizontal = 12.dp), Alignment.Center,
                    ) {
                        Text("${period / 60}m", fontSize = 13.sp, lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold, color = if (selected) Paper else Muted)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                FitValue(reading?.watts.decimal(2, true), Modifier.weight(1f, fill = false), 54, 24)
                Text(" W", color = Lime, fontWeight = FontWeight.Medium, fontSize = 26.sp)
            }
            Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(Symbol.Battery, Lime, 22)
                Text("${reading?.levelPct.decimal(0)}%", color = Paper, fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold)
            }
        }
        Text(if (reading == null) "Checking battery…" else "${reading.status.label}  ·  ${reading.source.label}",
            color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(17.dp))
        PowerChart(history, seconds)
    }
}

@Composable
internal fun FitValue(
    text: String, modifier: Modifier = Modifier, size: Int = 24, minimum: Int = 13, color: Color = Paper,
) {
    BasicText(
        text = text, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = color, fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum", letterSpacing = (if (size >= 40) -1.6 else -0.45).sp),
        autoSize = TextAutoSize.StepBased(minFontSize = minimum.sp, maxFontSize = size.sp, stepSize = 1.sp),
    )
}

@Composable
private fun Metric(modifier: Modifier, icon: Symbol, tint: Color, title: String, value: String, unit: String) {
    PanelBox(modifier, 14) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Glyph(icon, tint, 18)
            Text(title, fontSize = 13.sp, lineHeight = 17.sp, color = Muted, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
            FitValue(value, Modifier.weight(1f, fill = false))
            Text(" $unit", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Muted)
        }
    }
}

@Composable
internal fun DrainPanel(metrics: Metrics) {
    PanelBox(Modifier.fillMaxWidth()) {
        Text("Battery drain", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Paper)
        Spacer(Modifier.height(14.dp))
        DrainRow("Screen on", Symbol.Sun, Peach, metrics.screenOn)
        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Line)
        DrainRow("Screen off", Symbol.Moon, Lilac, metrics.screenOff)
        Spacer(Modifier.height(14.dp))
        Caption("Rates use unplugged time only. Short tests can show 0%/h until the battery level changes.")
        if (metrics.screenOn.estimated || metrics.screenOff.estimated) {
            Caption("≈ includes an estimate from current.", Modifier.padding(top = 5.dp))
        }
    }
}

@Composable
private fun DrainRow(label: String, symbol: Symbol, tint: Color, drain: Drain) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1.15f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Glyph(symbol, tint, 17)
                Text(label, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp, color = Paper)
            }
            Caption(duration(drain.durationMs), Modifier.padding(top = 4.dp))
        }
        Column(Modifier.weight(.9f), horizontalAlignment = Alignment.End) {
            FitValue(drain.percentPerHour.decimal(), size = 18)
            Caption("%/h")
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            FitValue(drain.chargeRate(), size = 18)
            Caption("mAh/h")
        }
    }
}
