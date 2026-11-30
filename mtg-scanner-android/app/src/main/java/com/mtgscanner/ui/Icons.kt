package com.mtgscanner.ui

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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Crisp, pixel-aligned vector icons drawn on a 24x24 viewport grid with consistent
 * round caps and joins so every screen shares a single cohesive iconography language.
 */
object AppIcons {

    @Composable
    fun ArrowBack(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            val p = Path().apply {
                moveTo(15f * u, 5f * u)
                lineTo(8f * u, 12f * u)
                lineTo(15f * u, 19f * u)
            }
            drawPath(p, color, style = stroke(2.1f * u))
        }
    }

    @Composable
    fun CollectionCards(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            // Back card peek
            drawRoundRect(
                color = color.copy(alpha = 0.65f),
                topLeft = Offset(3.5f * u, 5.5f * u),
                size = Size(11f * u, 14.5f * u),
                cornerRadius = CornerRadius(2f * u, 2f * u),
                style = stroke(1.7f * u),
            )
            // Front card
            drawRoundRect(
                color = color,
                topLeft = Offset(8.5f * u, 3.5f * u),
                size = Size(12f * u, 15.5f * u),
                cornerRadius = CornerRadius(2f * u, 2f * u),
                style = stroke(1.9f * u),
            )
            // Card header line
            drawLine(
                color = color,
                start = Offset(11.5f * u, 7.5f * u),
                end = Offset(17.5f * u, 7.5f * u),
                strokeWidth = 1.6f * u,
                cap = StrokeCap.Round,
            )
        }
    }

    @Composable
    fun Undo(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            // Curved undo arc
            val arc = Path().apply {
                moveTo(5.5f * u, 9.5f * u)
                lineTo(13.5f * u, 9.5f * u)
                cubicTo(17.5f * u, 9.5f * u, 19.5f * u, 11.8f * u, 19.5f * u, 14.5f * u)
                cubicTo(19.5f * u, 17.2f * u, 17.3f * u, 19.5f * u, 13.5f * u, 19.5f * u)
                lineTo(8.5f * u, 19.5f * u)
            }
            drawPath(arc, color, style = stroke(2.0f * u))
            // Arrowhead
            val head = Path().apply {
                moveTo(9.5f * u, 5.5f * u)
                lineTo(5.0f * u, 9.5f * u)
                lineTo(9.5f * u, 13.5f * u)
            }
            drawPath(head, color, style = stroke(2.0f * u))
        }
    }

    @Composable
    fun Pause(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            drawRoundRect(
                color = color,
                topLeft = Offset(6f * u, 5f * u),
                size = Size(4.2f * u, 14f * u),
                cornerRadius = CornerRadius(1.2f * u, 1.2f * u),
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(13.8f * u, 5f * u),
                size = Size(4.2f * u, 14f * u),
                cornerRadius = CornerRadius(1.2f * u, 1.2f * u),
            )
        }
    }

    @Composable
    fun Play(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            val p = Path().apply {
                moveTo(7f * u, 5f * u)
                lineTo(19f * u, 12f * u)
                lineTo(7f * u, 19f * u)
                close()
            }
            drawPath(p, color)
        }
    }

    @Composable
    fun FoilSparkle(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            val star = Path().apply {
                moveTo(12f * u, 2.5f * u)
                lineTo(14.3f * u, 9.7f * u)
                lineTo(21.5f * u, 12f * u)
                lineTo(14.3f * u, 14.3f * u)
                lineTo(12f * u, 21.5f * u)
                lineTo(9.7f * u, 14.3f * u)
                lineTo(2.5f * u, 12f * u)
                lineTo(9.7f * u, 9.7f * u)
                close()
            }
            drawPath(star, color, style = stroke(1.8f * u))
        }
    }

    @Composable
    fun Check(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            val p = Path().apply {
                moveTo(5f * u, 12.5f * u)
                lineTo(9.8f * u, 17.2f * u)
                lineTo(19f * u, 7.2f * u)
            }
            drawPath(p, color, style = stroke(2.3f * u))
        }
    }

    @Composable
    fun Plus(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            drawLine(color, Offset(12f * u, 5.5f * u), Offset(12f * u, 18.5f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
            drawLine(color, Offset(5.5f * u, 12f * u), Offset(18.5f * u, 12f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        }
    }

    @Composable
    fun Minus(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            drawLine(color, Offset(5.5f * u, 12f * u), Offset(18.5f * u, 12f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        }
    }

    @Composable
    fun Trash(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            // Top lid bar + handle
            drawLine(color, Offset(4.5f * u, 6.5f * u), Offset(19.5f * u, 6.5f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
            drawLine(color, Offset(9.5f * u, 4f * u), Offset(14.5f * u, 4f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
            // Can body
            val body = Path().apply {
                moveTo(6.5f * u, 6.5f * u)
                lineTo(7.5f * u, 19.5f * u)
                lineTo(16.5f * u, 19.5f * u)
                lineTo(17.5f * u, 6.5f * u)
            }
            drawPath(body, color, style = stroke(1.8f * u))
            // Inner ribs
            drawLine(color, Offset(10.3f * u, 10f * u), Offset(10.5f * u, 16f * u), strokeWidth = 1.5f * u, cap = StrokeCap.Round)
            drawLine(color, Offset(13.7f * u, 10f * u), Offset(13.5f * u, 16f * u), strokeWidth = 1.5f * u, cap = StrokeCap.Round)
        }
    }

    @Composable
    fun Download(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            drawLine(color, Offset(12f * u, 4f * u), Offset(12f * u, 15f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
            val arrow = Path().apply {
                moveTo(7.5f * u, 11f * u)
                lineTo(12f * u, 15.5f * u)
                lineTo(16.5f * u, 11f * u)
            }
            drawPath(arrow, color, style = stroke(2.0f * u))
            val tray = Path().apply {
                moveTo(4.5f * u, 16.5f * u)
                lineTo(4.5f * u, 19.5f * u)
                lineTo(19.5f * u, 19.5f * u)
                lineTo(19.5f * u, 16.5f * u)
            }
            drawPath(tray, color, style = stroke(2.0f * u))
        }
    }

    @Composable
    fun Share(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            drawLine(color, Offset(12f * u, 14.5f * u), Offset(12f * u, 4.5f * u), strokeWidth = 2.0f * u, cap = StrokeCap.Round)
            val arrow = Path().apply {
                moveTo(8f * u, 8.5f * u)
                lineTo(12f * u, 4.5f * u)
                lineTo(16f * u, 8.5f * u)
            }
            drawPath(arrow, color, style = stroke(2.0f * u))
            val tray = Path().apply {
                moveTo(5f * u, 13.5f * u)
                lineTo(5f * u, 19.5f * u)
                lineTo(19f * u, 19.5f * u)
                lineTo(19f * u, 13.5f * u)
            }
            drawPath(tray, color, style = stroke(2.0f * u))
        }
    }

    @Composable
    fun Viewfinder(color: Color, size: Dp = 72.dp, modifier: Modifier = Modifier) {
        IconCanvas(size, modifier) { u ->
            val w = 2.0f * u
            val corners = listOf(
                Path().apply { moveTo(3f * u, 8f * u); lineTo(3f * u, 3f * u); lineTo(8f * u, 3f * u) },
                Path().apply { moveTo(16f * u, 3f * u); lineTo(21f * u, 3f * u); lineTo(21f * u, 8f * u) },
                Path().apply { moveTo(3f * u, 16f * u); lineTo(3f * u, 21f * u); lineTo(8f * u, 21f * u) },
                Path().apply { moveTo(16f * u, 21f * u); lineTo(21f * u, 21f * u); lineTo(21f * u, 16f * u) },
            )
            corners.forEach { drawPath(it, color, style = stroke(w)) }
            // Inner card silhouette
            drawRoundRect(
                color = color.copy(alpha = 0.45f),
                topLeft = Offset(7.5f * u, 6.5f * u),
                size = Size(9f * u, 11f * u),
                cornerRadius = CornerRadius(1.5f * u, 1.5f * u),
                style = stroke(1.5f * u),
            )
        }
    }

    @Composable
    private fun IconCanvas(
        size: Dp,
        modifier: Modifier,
        block: DrawScope.(unit: Float) -> Unit,
    ) {
        Canvas(modifier.size(size)) {
            block(this.size.minDimension / 24f)
        }
    }

    private fun stroke(width: Float) = Stroke(
        width = width,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
}
