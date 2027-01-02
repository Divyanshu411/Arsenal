package app.arsenal.wheel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.arsenal.ui.Arsenal
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** The slice colours, with names for screen readers. */
val wheelPalette = listOf(
    "Red" to Color(0xFFED5B48),
    "Yellow" to Color(0xFFF4CA55),
    "Blue" to Color(0xFF83B8E2),
    "Green" to Color(0xFF89B77B),
    "Pink" to Color(0xFFE7A9BD),
    "Orange" to Color(0xFFF0A35A),
    "Lilac" to Color(0xFFB7A6DF),
    "White" to Color(0xFFFFFDF6),
)

private fun DrawScope.polar(degrees: Float, distance: Float): Offset {
    val a = Math.toRadians(degrees.toDouble())
    return Offset(center.x + distance * cos(a).toFloat(), center.y + distance * sin(a).toFloat())
}

/** How far the hard shadow falls. */
private val DROP = 7.dp

/** The width of the outline round the wheel. */
private val RIM = 6.dp

/** The pointer's height; its tip rests on the rim, clear of the names. */
private val POINTER = 29.dp

/** How far the pointer hangs above the dial's own bounds, which whoever places it leaves free. */
val POINTER_HANG = POINTER - RIM - DROP

/** The hub's radius, as a share of the wheel's. */
private const val HUB = 0.13f

/** Room for the shadow. */
private fun DrawScope.dialRadius() = (size.minDimension - DROP.toPx() * 2) / 2

/** The width in dp a wheel is drawn at on the screen, which a small picture of it shrinks from. */
private val FULL_SIZE = 360.dp

/** [wheel] as it looks on the screen, scaled down whole: slices, names, rim and pointer. */
@Composable
fun WheelPicture(wheel: Wheel, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val scale = maxWidth / FULL_SIZE
        val slices = wheel.slices()
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
            WheelDial(
                names = slices.map { wheel.options[it] },
                fills = slices.map { wheelPalette[wheel.colorIndex(it).mod(wheelPalette.size)].second },
                // The first slice sits under the pointer, as on a wheel at rest.
                rotation = { -180f / slices.size.coerceAtLeast(1) },
                textSize = wheel.textSize,
                modifier = Modifier.fillMaxSize().padding(POINTER_HANG),
            )
        }
    }
}

/**
 * The wheel as an inked panel: flat slices, heavy outlines, a hard shadow, screentone shading and
 * a black wedge for a pointer. Only the slices and names turn.
 */
@Composable
fun WheelDial(
    names: List<String>,
    fills: List<Color>,
    rotation: () -> Float,
    textSize: Int,
    modifier: Modifier = Modifier,
) {
    val c = Arsenal.colors
    val measurer = rememberTextMeasurer(cacheSize = MAX_OPTIONS)
    val type = MaterialTheme.typography.labelLarge

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = dialRadius()
            drawCircle(c.shadow, radius, center + Offset(DROP.toPx(), DROP.toPx()))
            drawCircle(c.surface, radius)
        }
        // Painted once into a picture of its own, which a spin only turns.
        Canvas(
            Modifier.fillMaxSize().graphicsLayer {
                rotationZ = rotation()
                compositingStrategy = CompositingStrategy.Offscreen
            },
        ) {
            val count = names.size
            if (count < MIN_OPTIONS) return@Canvas
            val radius = dialRadius()
            val slice = 360f / count
            val corner = Offset(center.x - radius, center.y - radius)
            val square = Size(radius * 2, radius * 2)
            // Names start just inside the rim and stop short of the hub.
            val inset = RIM.toPx() + 3.dp.toPx()
            val room = (radius * 0.81f - inset).toInt().coerceAtLeast(1)
            val fontSize = wheelFontSize(slice, textSize).sp
            val style = type.copy(color = c.onAccent, fontSize = fontSize, lineHeight = fontSize)
            fills.forEachIndexed { i, fill ->
                drawArc(fill, -90f + i * slice, slice, useCenter = true, topLeft = corner, size = square)
            }
            // Thinner between thin slices, or the lines would black out their colours.
            val line = min(Arsenal.border.toPx(), radius * Math.toRadians(slice.toDouble()).toFloat() * 0.15f)
            if (line < Arsenal.border.toPx()) {
                // Tapered to nothing at the middle, or many lines would merge into a dark blot there.
                val spread = Math.toDegrees(line / 2.0 / radius).toFloat()
                val wedges = Path()
                for (i in 0 until count) {
                    val at = -90f + i * slice
                    val from = polar(at - spread, radius)
                    val to = polar(at + spread, radius)
                    wedges.moveTo(center.x, center.y)
                    wedges.lineTo(from.x, from.y)
                    wedges.lineTo(to.x, to.y)
                    wedges.close()
                }
                drawPath(wedges, c.onAccent)
            } else {
                for (i in 0 until count) {
                    drawLine(c.onAccent, center, polar(-90f + i * slice, radius), strokeWidth = line)
                }
            }
            // Names too small to see are not drawn.
            if (fontSize.value >= 2f) names.forEachIndexed { i, name ->
                val text = measurer.measure(
                    name.uppercase(), style,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = room),
                )
                // Turned half round, so a name starts at the rim and reads in towards the middle.
                rotate(90f + (i + 0.5f) * slice) {
                    val rimEnd = center.x - radius + inset
                    drawText(text, topLeft = Offset(rimEnd, center.y - text.size.height / 2))
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val rim = RIM.toPx()
            val radius = dialRadius()
            val disc = Rect(center, radius)

            // Screentone: dots that grow towards the lower right, as if lit from the upper left.
            clipPath(Path().apply { addOval(disc) }) {
                val step = 6.dp.toPx()
                val light = center - Offset(radius * 0.13f, radius * 0.13f)
                var y = disc.top
                var row = 0
                while (y < disc.bottom) {
                    var x = disc.left + if (row % 2 == 0) 0f else step / 2
                    while (x < disc.right) {
                        val depth = (hypot(x - light.x, y - light.y) - radius * 0.94f) / (radius * 0.24f)
                        if (depth > 0f) drawCircle(c.onAccent, step * 0.3f * depth.coerceAtMost(1f), Offset(x, y), alpha = 0.45f)
                        x += step
                    }
                    y += step * 0.87f
                    row++
                }
            }

            drawCircle(c.line, radius - rim / 2, style = Stroke(rim))
            // Big enough to cover where the slices crowd together, and clear of the names.
            drawCircle(c.surface, radius * HUB)
            drawCircle(c.line, radius * HUB, style = Stroke(rim * 0.7f))
            drawCircle(c.line, radius * 0.04f)

            val top = center.y - radius
            val half = 17.dp.toPx()
            val wedge = Path().apply {
                val tip = top + rim
                moveTo(center.x - half, tip - POINTER.toPx())
                lineTo(center.x + half, tip - POINTER.toPx())
                lineTo(center.x, tip)
                close()
            }
            drawPath(wedge, c.line)
            drawPath(wedge, c.surface, style = Stroke(1.5.dp.toPx()))
        }
    }
}
