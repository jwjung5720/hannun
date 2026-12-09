package app.hannun.feature.learn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal enum class LearnSymbol { CLOSE, UNDO, MORE, SOUND, ZOOM, CHECK, STOP }

@Composable
internal fun LearnIcon(
    symbol: LearnSymbol,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    Canvas(modifier.size(22.dp)) {
        val factor = size.width / 24f

        fun point(
            x: Float,
            y: Float,
        ) = Offset(x * factor, y * factor)

        fun line(
            x1: Float,
            y1: Float,
            x2: Float,
            y2: Float,
        ) = drawLine(color, point(x1, y1), point(x2, y2), 1.7f * factor, StrokeCap.Round)
        when (symbol) {
            LearnSymbol.STOP -> {
                line(6f, 6f, 18f, 6f)
                line(18f, 6f, 18f, 18f)
                line(18f, 18f, 6f, 18f)
                line(6f, 18f, 6f, 6f)
            }
            LearnSymbol.CLOSE -> {
                line(6f, 6f, 18f, 18f)
                line(6f, 18f, 18f, 6f)
            }
            LearnSymbol.CHECK -> {
                line(5f, 12f, 10f, 17f)
                line(10f, 17f, 19f, 7f)
            }
            LearnSymbol.MORE -> listOf(5f, 12f, 19f).forEach { drawCircle(color, factor, point(it, 12f)) }
            LearnSymbol.ZOOM -> {
                drawCircle(color, 6f * factor, point(10f, 10f), style = Stroke(1.7f * factor))
                line(15f, 15f, 21f, 21f)
                line(7f, 10f, 13f, 10f)
                line(10f, 7f, 10f, 13f)
            }
            LearnSymbol.UNDO -> {
                line(9f, 3f, 4f, 8f)
                line(4f, 8f, 9f, 13f)
                val path =
                    Path().apply {
                        moveTo(4f * factor, 8f * factor)
                        lineTo(13f * factor, 8f * factor)
                        cubicTo(21f * factor, 8f * factor, 21f * factor, 20f * factor, 13f * factor, 20f * factor)
                    }
                drawPath(path, color, style = Stroke(1.7f * factor, cap = StrokeCap.Round))
            }
            LearnSymbol.SOUND -> {
                val path =
                    Path().apply {
                        moveTo(11f * factor, 4f * factor)
                        lineTo(6f * factor, 8f * factor)
                        lineTo(3f * factor, 8f * factor)
                        lineTo(3f * factor, 16f * factor)
                        lineTo(6f * factor, 16f * factor)
                        lineTo(11f * factor, 20f * factor)
                        close()
                    }
                drawPath(path, color, style = Stroke(1.7f * factor))
                drawArc(
                    color,
                    -45f,
                    90f,
                    false,
                    point(9f, 4f),
                    androidx.compose.ui.geometry
                        .Size(12f * factor, 16f * factor),
                    style =
                        Stroke(
                            1.7f * factor,
                        ),
                )
            }
        }
    }
}
