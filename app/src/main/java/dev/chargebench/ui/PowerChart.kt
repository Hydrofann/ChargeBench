package dev.chargebench.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chargebench.core.PowerWindow
import dev.chargebench.core.Reading
import dev.chargebench.core.decimal

@Composable
internal fun PowerChart(history: List<Reading>, seconds: Int) {
    val window = remember(history, seconds) { PowerWindow.of(history, seconds) }
    val empty = window.segments.isEmpty()
    val desc = if (empty) "No power samples" else {
        "Battery power over the last $seconds seconds, from ${window.bottom.decimal()} to ${window.top.decimal()} watts"
    }
    Column(Modifier.fillMaxWidth().semantics { contentDescription = desc }) {
        Row(Modifier.height(120.dp).fillMaxWidth()) {
            if (!empty) {
                Column(Modifier.width(42.dp).height(120.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    AxisLabel(window.top.decimal())
                    AxisLabel(((window.top + window.bottom) / 2).decimal(2).removeSuffix("0"))
                    AxisLabel(window.bottom.decimal())
                }
            }
            Box(Modifier.weight(1f).height(120.dp), Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(vertical = 8.dp, horizontal = 4.dp)) {
                    val w = size.width
                    val h = size.height
                    val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
                    for (i in 0..4) {
                        val y = h * i / 4
                        drawLine(if (i % 2 == 0) Line else Line.copy(alpha = .6f),
                            Offset(0f, y), Offset(w, y), 1.dp.toPx(), pathEffect = if (i % 2 == 0) null else dash)
                    }
                    if (window.bottom < 0 && window.top > 0) {
                        val y = (window.top / (window.top - window.bottom)).toFloat() * h
                        drawLine(Muted.copy(alpha = .55f), Offset(0f, y), Offset(w, y), 1.dp.toPx(), pathEffect = dash)
                    }
                    val fill = Brush.verticalGradient(listOf(Lime.copy(alpha = .27f), Lime.copy(alpha = .01f)))
                    for (segment in window.segments) {
                        val first = segment.first()
                        val last = segment.last()
                        val path = Path().apply {
                            moveTo(first.x * w, first.y * h)
                            for (i in 1..segment.lastIndex) lineTo(segment[i].x * w, segment[i].y * h)
                        }
                        val area = Path().apply {
                            addPath(path)
                            lineTo(last.x * w, h); lineTo(first.x * w, h); close()
                        }
                        drawPath(area, fill)
                        drawPath(path, Lime, style = Stroke(2.15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        val end = Offset(last.x * w, last.y * h)
                        if (segment.size == 1) drawCircle(Lime, 1.7.dp.toPx(), end)
                        if (last.x == 1f) {
                            drawCircle(Lime.copy(alpha = .16f), 8.dp.toPx(), end)
                            drawCircle(Lime, 3.8.dp.toPx(), end)
                        }
                    }
                }
                if (empty) Caption(if (history.isEmpty()) "Reading battery…" else "Power reading unavailable")
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().padding(start = if (empty) 0.dp else 42.dp),
            horizontalArrangement = Arrangement.SpaceBetween) {
            AxisLabel(if (seconds == 60) "−60s" else "−5m")
            AxisLabel(if (seconds == 60) "−30s" else "−2m 30s")
            AxisLabel("Now")
        }
    }
}

@Composable
private fun AxisLabel(label: String) {
    Text(label, color = Color(0xFF9DAEBE), fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1)
}
