package dev.chargebench.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chargebench.core.Session
import dev.chargebench.core.chargeRate
import dev.chargebench.core.decimal
import dev.chargebench.core.duration
import dev.chargebench.core.timestamp

@Composable
internal fun Sessions(
    sessions: List<Session>, onOpen: (Session) -> Unit, onLive: () -> Unit,
    canExport: Boolean, onExport: (Session) -> Unit,
) {
    var selecting by rememberSaveable { mutableStateOf(false) }
    var comparing by rememberSaveable { mutableStateOf(false) }
    var first by rememberSaveable { mutableLongStateOf(-1L) }
    var second by rememberSaveable { mutableLongStateOf(-1L) }
    val a = sessions.firstOrNull { it.id == first }
    val b = sessions.firstOrNull { it.id == second }
    fun clear() {
        selecting = false
        comparing = false
        first = -1L
        second = -1L
    }
    BackHandler(enabled = selecting) { if (comparing) comparing = false else clear() }
    if (comparing && a != null && b != null) {
        Comparison(a, b, onBack = { comparing = false })
        return
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionTitle(if (selecting) "Select two" else "Sessions")
                if (sessions.isNotEmpty()) Caption(if (selecting) "Choose sessions to compare" else
                    "${sessions.size} saved on this device")
            }
            if (sessions.size > 1) {
                TextButton(onClick = { if (selecting) clear() else selecting = true }) {
                    Glyph(if (selecting) Symbol.Close else Symbol.Compare, Lime, 18)
                    Spacer(Modifier.width(6.dp))
                    Text(if (selecting) "Cancel" else "Compare")
                }
            }
        }
        if (sessions.isEmpty()) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                EmptyState(Symbol.History, "No saved sessions",
                    "Start a recording on the dashboard, then tap Stop & save to see its readings here.", onLive)
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(sessions, key = { it.id }) { session ->
                    val letter = when (session.id) { first -> "A"; second -> "B"; else -> null }
                    SessionRow(session, selecting, letter, canExport, onExport) {
                        when {
                            !selecting -> onOpen(session)
                            session.id == first -> { first = second; second = -1L }
                            session.id == second -> second = -1L
                            first == -1L -> first = session.id
                            else -> second = session.id
                        }
                    }
                }
                item { Spacer(Modifier.height(6.dp)) }
            }
            if (selecting) {
                Box(Modifier.padding(vertical = 12.dp)) {
                    Action("Compare sessions  (${listOfNotNull(a, b).size}/2)", Symbol.Compare,
                        enabled = a != null && b != null) { comparing = true }
                }
            }
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 33.sp,
        letterSpacing = (-.7).sp, color = Paper)
}

@Composable
private fun SessionRow(
    session: Session, selecting: Boolean, letter: String?, canExport: Boolean,
    onExport: (Session) -> Unit, onClick: () -> Unit,
) {
    val tint = if (letter == "B") Sky else Lime
    val border = if (letter != null) Modifier.border(1.5.dp, tint, Rounded) else Modifier
    PanelBox(Modifier.fillMaxWidth().clip(Rounded).clickable(
        onClickLabel = if (selecting) "Select session" else "Open Listing Card", onClick = onClick,
    ).then(border)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Session #${session.id}", color = Paper, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Caption(timestamp(session.startedAtMs), Modifier.padding(top = 2.dp))
            }
            if (selecting) {
                Box(Modifier.size(29.dp).border(1.dp, if (letter != null) tint else Muted, CircleShape)
                    .background(if (letter != null) tint else Color.Transparent, CircleShape), Alignment.Center) {
                    if (letter != null) Text(letter, color = Ink, fontWeight = FontWeight.Bold)
                }
            } else Glyph(Symbol.Right, Muted, 20)
        }
        if (session.interrupted) Caption("Interrupted · last checkpoint", Modifier.padding(top = 6.dp), Peach)
        Spacer(Modifier.height(14.dp))
        with(session.metrics) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniStat(Modifier.weight(1f), "Duration", duration(durationMs))
                MiniStat(Modifier.weight(1f), "Avg power", "${averageWatts.decimal(2, true)} W", Lime)
                MiniStat(Modifier.weight(1f), "Peak temp", "${maxTempC.decimal()} °C")
            }
            HorizontalDivider(Modifier.padding(top = 14.dp), color = Line)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Caption("${startPct.decimal(0)}%  →  ${endPct.decimal(0)}%", Modifier.weight(1f))
                if (!selecting) {
                    TextButton(enabled = canExport, onClick = { onExport(session) }) {
                        Glyph(Symbol.Export, Lime, 17)
                        Spacer(Modifier.width(7.dp))
                        Text("Export CSV")
                    }
                } else Caption("${count} readings", Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun MiniStat(modifier: Modifier, label: String, text: String, tint: Color = Paper) {
    Column(modifier) {
        Caption(label)
        Spacer(Modifier.height(3.dp))
        FitValue(text, size = 17, minimum = 11, color = tint)
    }
}

@Composable
private fun Comparison(first: Session, second: Session, onBack: () -> Unit) {
    val a = first.metrics
    val b = second.metrics
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Comparison")
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("Change") }
        }
        Spacer(Modifier.height(12.dp))
        PanelBox(Modifier.fillMaxWidth(), 14) {
            CompareHeading("A", first, Lime)
            Spacer(Modifier.height(10.dp))
            CompareHeading("B", second, Sky)
            HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Line)
            CompareLine("Session", "A", "B")
            CompareLine("Duration", duration(a.durationMs), duration(b.durationMs))
            CompareLine("Avg W", a.averageWatts.decimal(2, true), b.averageWatts.decimal(2, true))
            CompareLine("Min °C", a.minTempC.decimal(), b.minTempC.decimal())
            CompareLine("Max °C", a.maxTempC.decimal(), b.maxTempC.decimal())
            for (screenOn in listOf(true, false)) {
                val left = if (screenOn) a.screenOn else a.screenOff
                val right = if (screenOn) b.screenOn else b.screenOff
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Line)
                CompareLine(if (screenOn) "Screen on" else "Screen off", "A", "B")
                CompareLine("Duration", duration(left.durationMs), duration(right.durationMs))
                CompareLine("Unplugged", duration(left.unpluggedMs), duration(right.unpluggedMs))
                CompareLine("%/h", left.percentPerHour.decimal(), right.percentPerHour.decimal())
                CompareLine("mAh/h", left.chargeRate(), right.chargeRate())
            }
        }
        Caption("Drain uses unplugged intervals. ≈ marks estimates from current. A dash means no usable reading.",
            Modifier.padding(vertical = 16.dp))
    }
}

@Composable
private fun CompareHeading(letter: String, session: Session, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(27.dp).background(tint, CircleShape), Alignment.Center) {
            Text(letter, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text("#${session.id}  ·  ${timestamp(session.startedAtMs, "MMM d, HH:mm:ss")}",
                color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (session.interrupted) Caption("Interrupted", color = Peach)
        }
    }
}

@Composable
private fun CompareLine(label: String, a: String, b: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = if (a == "A") Paper else Muted, modifier = Modifier.weight(1.15f),
            fontWeight = if (a == "A") FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp, lineHeight = 18.sp)
        for ((value, tint) in listOf(a to Lime, b to Sky)) {
            Box(Modifier.weight(1f), Alignment.CenterEnd) {
                FitValue(value, size = 16, minimum = 11, color = tint)
            }
        }
    }
}
