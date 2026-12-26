package dev.chargebench.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chargebench.Monitor
import dev.chargebench.core.Session
import dev.chargebench.core.timestamp

private enum class Tab(val title: String, val icon: Symbol) {
    LIVE("Dashboard", Symbol.Wave), SESSIONS("Sessions", Symbol.History), CARD("Listing Card", Symbol.Card)
}

@Composable
fun Shell(monitor: Monitor, start: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.LIVE) }
    var info by rememberSaveable { mutableStateOf(false) }
    var fromHistory by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableLongStateOf(-1L) }
    var exportId by rememberSaveable { mutableLongStateOf(-1L) }
    val document = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null && exportId != -1L) monitor.export(exportId, uri)
        exportId = -1L
    }
    val export: (Session) -> Unit = { session ->
        exportId = session.id
        val stamp = timestamp(session.startedAtMs, "yyyyMMdd-HHmmss")
        document.launch("ChargeBench-$stamp-${session.id}.csv")
    }
    val snackbar = remember { SnackbarHostState() }
    val message = monitor.message
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            monitor.dismissMessage()
        }
    }
    BackHandler(tab != Tab.LIVE) {
        tab = if (tab == Tab.CARD && fromHistory) Tab.SESSIONS else Tab.LIVE
        fromHistory = false
    }
    Box(Modifier.fillMaxSize().background(Ink).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(start = 19.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Brand()
                Spacer(Modifier.weight(1f))
                if (monitor.recording != null && tab != Tab.LIVE) {
                    TextButton(onClick = { tab = Tab.LIVE }) {
                        Box(Modifier.size(7.dp).background(Coral, CircleShape))
                        Text(" REC", color = Coral, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                IconButton(onClick = { info = true },
                    modifier = Modifier.semantics { contentDescription = "About the measurements" }) {
                    Glyph(Symbol.Info, Muted, 22)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                if (tab != Tab.LIVE && !monitor.loaded) Caption("Loading sessions…") else when (tab) {
                    Tab.LIVE -> Dashboard(monitor.live, monitor.recording, monitor.changing, start, { monitor.finish() })
                    Tab.SESSIONS -> Sessions(monitor.saved, onOpen = {
                        selectedId = it.id
                        fromHistory = true
                        tab = Tab.CARD
                    }, onLive = { tab = Tab.LIVE }, canExport = !monitor.exporting, onExport = export)
                    Tab.CARD -> ListingCard(
                        monitor.saved.firstOrNull { it.id == selectedId } ?: monitor.saved.firstOrNull(),
                        onChoose = { tab = Tab.SESSIONS }, onLive = { tab = Tab.LIVE },
                        canExport = !monitor.exporting, onExport = export,
                        onDelete = { monitor.delete(it.id); tab = Tab.SESSIONS },
                    )
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = if (tab == Tab.LIVE) 72.dp else 0.dp))
            }
            HorizontalDivider(color = Line)
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                for (item in Tab.entries) {
                    val selected = tab == item
                    val color = if (selected) Lime else Muted
                    Column(
                        Modifier.weight(1f).selectable(selected, role = Role.Tab) {
                            if (item == Tab.CARD && tab == Tab.LIVE) selectedId = -1L
                            fromHistory = false
                            tab = item
                        }.heightIn(min = 68.dp).padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Glyph(item.icon, color, 23)
                        Spacer(Modifier.height(4.dp))
                        Text(item.title, fontSize = 12.sp, lineHeight = 16.sp, color = color,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
    if (info) MeasurementNotes { info = false }
}

@Composable
private fun MeasurementNotes(dismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("About the measurements") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Battery power is voltage × current. Positive means power entering the battery and negative means discharge. It measures the cell, not the wall charger.")
                Text("Android is polled every second. Some phones refresh more slowly, report reversed signs or omit readings. A dash means unavailable.")
                Text("Screen on means Android is interactive. Drain uses only unplugged intervals. Positive rates mean a loss. The charge counter gives mAh, or ≈ marks an estimate from current.")
                Text("Recording keeps the CPU awake, which adds some drain. Stop from the dashboard or notification. Android can still suspend or end a recording.")
                Text("Sessions stay on this device. Export writes a CSV only to the destination you choose.")
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Got it") } },
    )
}
