package dev.chargebench.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Ink = Color(0xFF0B1016)
internal val Panel = Color(0xFF151C24)
internal val Raised = Color(0xFF212B35)
internal val Line = Color(0xFF2B3642)
internal val Paper = Color(0xFFF4F7FB)
internal val Muted = Color(0xFFA8B6C5)
internal val Lime = Color(0xFFBEFA73)
internal val Sky = Color(0xFF8FC8FF)
internal val Lilac = Color(0xFFC1AAFF)
internal val Peach = Color(0xFFFFAD87)
internal val Coral = Color(0xFFFF9995)
internal val Rounded = RoundedCornerShape(20.dp)

@Composable
fun ChargeBenchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Lime, onPrimary = Ink, secondary = Sky, onSecondary = Ink,
            background = Ink, onBackground = Paper, surface = Panel, onSurface = Paper,
            surfaceVariant = Raised, onSurfaceVariant = Muted, outline = Line,
            surfaceContainerHigh = Raised, error = Coral,
        ),
        content = content,
    )
}

@Composable
internal fun PanelBox(
    modifier: Modifier = Modifier,
    padding: Int = 16,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.clip(Rounded).background(Panel).border(1.dp, Line, Rounded).padding(padding.dp),
        content = content,
    )
}

@Composable
internal fun Brand(compact: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        val size = if (compact) 27 else 32
        Box(Modifier.size(size.dp).background(Lime, RoundedCornerShape(9.dp)), Alignment.Center) {
            Glyph(Symbol.Bolt, Ink, size - 9)
        }
        Text("ChargeBench", fontSize = (if (compact) 18 else 22).sp, fontWeight = FontWeight.Bold,
            color = Paper, letterSpacing = (-0.75).sp)
    }
}

@Composable
internal fun Eyebrow(text: String, color: Color = Muted) {
    Text(text, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 1.2.sp,
        fontWeight = FontWeight.Bold, color = color)
}

@Composable
internal fun Caption(text: String, modifier: Modifier = Modifier, color: Color = Muted) {
    Text(text, modifier, color = color, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
internal fun Action(
    label: String,
    symbol: Symbol,
    enabled: Boolean = true,
    color: Color = Lime,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick, enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Ink),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(symbol, Ink, 20)
            Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun EmptyState(
    symbol: Symbol, title: String, description: String, onLive: () -> Unit,
) {
    PanelBox(Modifier.fillMaxWidth(), 24) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(52.dp).background(Lime.copy(alpha = .10f), CircleShape), Alignment.Center) {
                Glyph(symbol, Lime, 26)
            }
            Text(title, color = Paper, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(description, fontSize = 15.sp, lineHeight = 22.sp, color = Muted)
            Action("Go to dashboard", Symbol.Wave, onClick = onLive)
        }
    }
}
