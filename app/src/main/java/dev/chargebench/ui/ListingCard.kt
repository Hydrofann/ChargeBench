package dev.chargebench.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chargebench.core.Session
import dev.chargebench.core.decimal
import dev.chargebench.core.duration
import dev.chargebench.core.timestamp

@Composable
internal fun ListingCard(
    session: Session?, onChoose: () -> Unit, onLive: () -> Unit,
    canExport: Boolean, onExport: (Session) -> Unit, onDelete: (Session) -> Unit,
) {
    var confirm by rememberSaveable(session?.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Listing Card", Modifier.weight(1f), color = Paper, fontWeight = FontWeight.Bold,
                fontSize = 26.sp, letterSpacing = (-.7).sp)
            if (session != null) TextButton(onClick = onChoose) { Text("Choose session") }
        }
        if (session == null) {
            EmptyState(Symbol.Card, "Your first card starts here",
                "Save a session to create a card with your device model, duration, average power and temperature range.", onLive)
            return@Column
        }
        Summary(session)
        Action(if (canExport) "Export CSV" else "Exporting…", Symbol.Export, canExport) { onExport(session) }
        DrainPanel(session.metrics)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Caption("${session.metrics.count} readings", Modifier.weight(1f))
            TextButton(onClick = { confirm = true }, enabled = canExport) {
                Glyph(Symbol.Trash, Coral, 17)
                Spacer(Modifier.width(7.dp))
                Text("Delete session", color = Coral)
            }
        }
        Spacer(Modifier.height(2.dp))
    }
    if (confirm && session != null) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete session #${session.id}?") },
            text = { Text("The card and its recorded samples will be removed from this device. This can’t be undone.") },
            confirmButton = {
                TextButton(onClick = { confirm = false; onDelete(session) }) { Text("Delete", color = Coral) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun Summary(session: Session) {
    val metrics = session.metrics
    val shape = RoundedCornerShape(25.dp)
    val gradient = Brush.linearGradient(listOf(Color(0xFF23332C), Color(0xFF18232A), Panel))
    Column(Modifier.fillMaxWidth().background(gradient, shape).border(1.dp, Color(0xFF3D5147), shape)
        .padding(horizontal = 20.dp, vertical = 22.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Brand(compact = true)
            Spacer(Modifier.weight(1f))
            Eyebrow("#${session.id}", Lime)
        }
        Spacer(Modifier.height(22.dp))
        Text(session.model, color = Paper, fontWeight = FontWeight.Bold, fontSize = 26.sp,
            lineHeight = 32.sp, letterSpacing = (-.7).sp)
        Caption(timestamp(session.startedAtMs), Modifier.padding(top = 5.dp))
        if (session.interrupted) Caption("Interrupted · last checkpoint", Modifier.padding(top = 6.dp), Peach)
        HorizontalDivider(Modifier.padding(vertical = 20.dp), color = Muted.copy(alpha = .22f))
        Eyebrow("AVERAGE BATTERY POWER")
        FitValue("${metrics.averageWatts.decimal(2, true)} W", Modifier.padding(top = 3.dp), 46, 19, Lime)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Glyph(Symbol.Clock, Muted, 18)
            Caption("Duration", Modifier.weight(1f).padding(start = 7.dp))
            FitValue(duration(metrics.durationMs), size = 20)
        }
        HorizontalDivider(Modifier.padding(vertical = 17.dp), color = Muted.copy(alpha = .22f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.weight(1f)) { Temperature("Min temp", metrics.minTempC, Sky) }
            Box(Modifier.weight(1f)) { Temperature("Max temp", metrics.maxTempC, Peach) }
        }
    }
}

@Composable
private fun Temperature(label: String, temp: Double?, tint: Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Glyph(Symbol.Temperature, tint, 16)
            Caption(label)
        }
        FitValue("${temp.decimal()} °C", Modifier.padding(top = 5.dp), 22)
    }
}
