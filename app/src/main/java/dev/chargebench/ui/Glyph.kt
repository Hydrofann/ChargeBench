package dev.chargebench.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

/** Small, local 24-unit line icons keep the APK free of an extended icon library. */
internal enum class Symbol {
    Wave, History, Card, Info, Bolt, Current, Temperature, Battery, Record, Stop,
    Export, Compare, Check, Back, Right, Trash, Sun, Moon, Clock, Close, List,
}

@Composable
internal fun Glyph(symbol: Symbol, color: Color, side: Int = 22) {
    Canvas(Modifier.size(side.dp)) {
        val stroke = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x: Int, y: Int, endX: Int, endY: Int) = drawLine(
            color, Offset(x.toFloat(), y.toFloat()), Offset(endX.toFloat(), endY.toFloat()),
            strokeWidth = 1.9f, cap = StrokeCap.Round,
        )
        fun outline(x: Float, y: Float, w: Float, h: Float, r: Float) = drawRoundRect(
            color, Offset(x, y), Size(w, h), CornerRadius(r), style = stroke,
        )
        fun path(fill: Boolean = false, draw: Path.() -> Unit) {
            val p = Path().apply(draw)
            if (fill) drawPath(p, color) else drawPath(p, color, style = stroke)
        }
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            val center = Offset(12f, 12f)
            when (symbol) {
                Symbol.Wave -> path {
                    moveTo(2f, 12f); lineTo(6f, 12f); lineTo(9f, 4f); lineTo(14f, 20f)
                    lineTo(17f, 12f); lineTo(22f, 12f)
                }
                Symbol.History -> {
                    drawArc(color, 215f, 309f, false, Offset(3f, 3f), Size(18f, 18f), style = stroke)
                    line(2, 4, 2, 9); line(2, 9, 7, 9); line(12, 7, 12, 12); line(12, 12, 15, 14)
                }
                Symbol.Card -> {
                    outline(2f, 4f, 20f, 16f, 3f); line(6, 9, 12, 9); line(6, 15, 9, 15)
                    line(14, 15, 14, 13); line(18, 15, 18, 10)
                }
                Symbol.Info -> {
                    drawCircle(color, 9.5f, center, style = stroke)
                    drawCircle(color, 1.25f, Offset(12f, 7.8f)); line(12, 12, 12, 16)
                }
                Symbol.Bolt -> path(true) {
                    moveTo(14f, 1f); lineTo(3.5f, 14f); lineTo(10.5f, 14f); lineTo(9f, 23f)
                    lineTo(21f, 9f); lineTo(13.5f, 9f); close()
                }
                Symbol.Current -> path {
                    moveTo(2f, 12f); cubicTo(6f, -1f, 8f, 1f, 12f, 12f)
                    cubicTo(16f, 23f, 18f, 25f, 22f, 12f)
                }
                Symbol.Temperature -> {
                    path {
                        moveTo(9f, 13f); lineTo(9f, 5f); cubicTo(9f, 1f, 15f, 1f, 15f, 5f)
                        lineTo(15f, 13f); cubicTo(19f, 16f, 17f, 22f, 12f, 22f)
                        cubicTo(7f, 22f, 5f, 16f, 9f, 13f); close()
                    }
                    line(12, 10, 12, 17); drawCircle(color, 2f, Offset(12f, 17f))
                }
                Symbol.Battery -> {
                    outline(1.5f, 6f, 18f, 12f, 2.5f); line(22, 10, 22, 14)
                    drawRoundRect(color, Offset(4.5f, 9f), Size(10f, 6f), CornerRadius(1f))
                }
                Symbol.Record -> {
                    drawCircle(color, 9f, center, style = stroke); drawCircle(color, 5f, center)
                }
                Symbol.Stop -> drawRoundRect(color, Offset(4f, 4f), Size(16f, 16f), CornerRadius(3f))
                Symbol.Export -> {
                    line(12, 3, 12, 15); line(7, 10, 12, 15); line(12, 15, 17, 10)
                    path {
                        moveTo(3f, 15f); lineTo(3f, 19f); quadraticTo(3f, 21f, 5f, 21f)
                        lineTo(19f, 21f); quadraticTo(21f, 21f, 21f, 19f); lineTo(21f, 15f)
                    }
                }
                Symbol.Compare -> {
                    line(3, 7, 20, 7); line(16, 3, 20, 7); line(16, 11, 20, 7)
                    line(4, 17, 21, 17); line(8, 13, 4, 17); line(8, 21, 4, 17)
                }
                Symbol.Check -> { line(4, 12, 10, 18); line(10, 18, 20, 6) }
                Symbol.Back -> { line(4, 12, 20, 12); line(4, 12, 11, 5); line(4, 12, 11, 19) }
                Symbol.Right -> { line(9, 6, 15, 12); line(9, 18, 15, 12) }
                Symbol.Trash -> {
                    line(3, 6, 21, 6); line(9, 3, 15, 3); line(10, 10, 10, 16); line(14, 10, 14, 16)
                    path { moveTo(5f, 6f); lineTo(6.5f, 21f); lineTo(17.5f, 21f); lineTo(19f, 6f) }
                }
                Symbol.Sun -> {
                    drawCircle(color, 5f, center, style = stroke)
                    line(12, 2, 12, 4); line(12, 20, 12, 22); line(2, 12, 4, 12); line(20, 12, 22, 12)
                    line(5, 5, 6, 6); line(18, 18, 19, 19); line(5, 19, 6, 18); line(18, 6, 19, 5)
                }
                Symbol.Moon -> path {
                    moveTo(10f, 3f); cubicTo(0f, 6f, 2f, 21f, 12f, 21f)
                    cubicTo(17f, 21f, 20f, 18f, 21f, 15f); cubicTo(13f, 17f, 7f, 10f, 10f, 3f); close()
                }
                Symbol.Clock -> {
                    drawCircle(color, 9.5f, center, style = stroke); line(12, 7, 12, 12); line(12, 12, 16, 14)
                }
                Symbol.Close -> { line(5, 5, 19, 19); line(19, 5, 5, 19) }
                Symbol.List -> { line(3, 5, 21, 5); line(3, 12, 21, 12); line(3, 19, 21, 19) }
            }
        }
    }
}
