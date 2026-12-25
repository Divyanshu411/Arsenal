package app.arsenal.wheel

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.arsenal.ui.Arsenal
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The hub in the middle, as a part of the dial's width. */
const val HUB = 0.27f
private const val NAMES = 0.83f
private const val DISC = 0.89f

private fun DrawScope.polar(degrees: Float, distance: Float): Offset {
    val a = Math.toRadians(degrees.toDouble())
    return Offset(center.x + distance * cos(a).toFloat(), center.y + distance * sin(a).toFloat())
}

/**
 * The turning dial, in the manner of the compass: a paper rim with fine graduations around flat
 * slices of yellow and paper, parted by thin lines. The [winner] is the one red mark.
 */
@Composable
fun WheelDial(options: List<String>, winner: Int?, modifier: Modifier = Modifier) {
    val c = Arsenal.colors
    val measurer = rememberTextMeasurer()
    val names = MaterialTheme.typography.titleMedium

    Canvas(modifier) {
        val radius = size.minDimension / 2
        val disc = radius * DISC
        val line = Arsenal.border.toPx()
        val thin = Arsenal.thinBorder.toPx()
        drawCircle(c.surface, radius)
        drawCircle(c.ink, radius - line / 2, style = Stroke(line))

        val count = options.size
        if (count < MIN_OPTIONS) {
            drawCircle(c.yellow, disc)
            return@Canvas
        }
        val slice = 360f / count

        // Graduations: fine ones all round, an inked one where two slices meet.
        val parts = (slice / 3).roundToInt().coerceAtLeast(1)
        for (i in 0 until count) {
            for (part in 0 until parts) {
                val angle = -90f + i * slice + part * slice / parts
                drawLine(
                    c.ink.copy(alpha = if (part == 0) 1f else 0.3f),
                    polar(angle, radius * 0.915f),
                    polar(angle, radius * 0.955f),
                    strokeWidth = (if (part == 0) 2.dp else 1.dp).toPx(),
                )
            }
        }

        val corner = Offset(center.x - disc, center.y - disc)
        val square = Size(disc * 2, disc * 2)
        for (i in 0 until count) {
            val fill = when {
                winner == i -> c.red
                // An odd number would put two yellows side by side; the last one takes blue.
                i == count - 1 && i % 2 == 0 -> c.sky
                i % 2 == 0 -> c.yellow
                else -> c.paper
            }
            drawArc(fill, -90f + i * slice, slice, useCenter = true, topLeft = corner, size = square)
        }
        for (i in 0 until count) {
            drawLine(c.ink, center, polar(-90f + i * slice, disc), strokeWidth = thin)
        }
        drawCircle(c.ink, disc, style = Stroke(thin))

        val room = (radius * (NAMES - HUB) - 12.dp.toPx()).toInt().coerceAtLeast(1)
        val fontSize = (slice * 0.6f).coerceIn(12f, 19f).sp
        val style = names.copy(color = c.ink, fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.Medium)
        options.forEachIndexed { i, name ->
            val text = measurer.measure(
                name, style,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = room),
            )
            rotate(-90f + (i + 0.5f) * slice) {
                drawText(text, topLeft = Offset(center.x + radius * NAMES - text.size.width, center.y - text.size.height / 2))
            }
        }
    }
}
