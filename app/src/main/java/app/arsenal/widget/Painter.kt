package app.arsenal.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import app.arsenal.ui.isDarkChosen
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import app.arsenal.design.R as DesignR

/** Room left round the panel, so a launcher that rounds widget corners does not cut the border. */
private const val INSET = 7f
private const val SHADOW = 4f
private const val BORDER = 2.5f

/**
 * Launchers cut widgets to rounded corners, some far rounder than others. With the panel this round
 * and [INSET] in, a launcher corner of up to 40dp stays clear of the border.
 */
private const val CORNER = 16f

/**
 * Draws one widget in the app's look: a bordered panel with a hard shadow. Drawn as a picture
 * because a widget's own views take neither Arsenal's fonts nor its own light or dark choice.
 * Everything is in dp.
 */
class Painter(context: Context, private val width: Int, private val height: Int, maxDensity: Float = 10f) {
    private val themed = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply {
            val night = if (isDarkChosen(context)) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            uiMode = uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or night
        },
    )
    private val dp = min(context.resources.displayMetrics.density, maxDensity)
    val bitmap: Bitmap = Bitmap.createBitmap((width * dp).toInt(), (height * dp).toInt(), Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap).apply { scale(dp, dp) }

    private fun color(id: Int) = themed.getColor(id)
    val ink = color(DesignR.color.arsenal_ink)
    val surface = color(DesignR.color.arsenal_surface)
    val muted = color(DesignR.color.arsenal_muted)
    val red = color(DesignR.color.arsenal_red)
    val sky = color(DesignR.color.arsenal_sky)
    val yellow = color(DesignR.color.arsenal_yellow)
    val leaf = color(DesignR.color.arsenal_leaf)
    val onAccent = color(DesignR.color.arsenal_on_accent)
    private val shadow = color(DesignR.color.arsenal_shadow)

    private val grotesk: Typeface = themed.resources.getFont(DesignR.font.space_grotesk)
    private val mono: Typeface = themed.resources.getFont(DesignR.font.dm_mono_medium)

    val panel = RectF(INSET, INSET, width - INSET - SHADOW, height - INSET - SHADOW)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    fun box(r: RectF, color: Int, offset: Float = 0f, border: Float = BORDER, corner: Float = 4f) {
        if (offset > 0) {
            fill.color = shadow
            canvas.drawRoundRect(r.left + offset, r.top + offset, r.right + offset, r.bottom + offset, corner, corner, fill)
        }
        fill.color = color
        canvas.drawRoundRect(r, corner, corner, fill)
        stroke.color = ink
        stroke.strokeWidth = border
        canvas.drawRoundRect(r, corner, corner, stroke)
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float = BORDER, color: Int = ink) {
        stroke.color = color
        stroke.strokeWidth = width
        canvas.drawLine(x1, y1, x2, y2, stroke)
    }

    /** The panel with a coloured title band across its top; returns where the body starts. */
    fun frame(band: Int, bandHeight: Float): Float {
        box(panel, surface, offset = SHADOW, corner = CORNER)
        val bottom = panel.top + bandHeight
        clipped(RectF(panel.left, panel.top, panel.right, bottom)) {
            fill.color = band
            canvas.drawRect(panel.left, panel.top, panel.right, bottom, fill)
            halftone(panel.right, panel.top, bandHeight)
        }
        line(panel.left, bottom, panel.right, bottom)
        stroke.color = ink
        stroke.strokeWidth = BORDER
        canvas.drawRoundRect(panel, CORNER, CORNER, stroke)
        return bottom
    }

    /** Screentone fading out leftwards from the top right corner. */
    private fun halftone(right: Float, top: Float, height: Float) {
        fill.color = onAccent
        fill.alpha = 60
        var row = 0
        var y = top + 4
        while (y < top + height) {
            var x = right - 4 - if (row % 2 == 1) 3f else 0f
            var radius = 1.8f
            while (radius > 0.3f) {
                canvas.drawCircle(x, y, radius, fill)
                x -= 6
                radius -= 0.11f
            }
            y += 5
            row++
        }
        fill.alpha = 255
    }

    /** Manga focus lines closing in on ([x], [y]) from outside [area]. */
    fun speedLines(area: RectF, x: Float, y: Float) = clipped(area) {
        fill.color = ink
        fill.alpha = 42
        val far = area.width() + area.height()
        val near = min(area.width(), area.height()) * 0.42f
        val wedge = Path()
        for (i in 0 until 40) {
            val angle = i * (Math.PI * 2 / 40)
            val start = near * (1f + (i * 7 % 5) * 0.09f)
            val spread = 0.025 + (i * 3 % 4) * 0.008
            wedge.rewind()
            wedge.moveTo(x + (cos(angle) * start).toFloat() * 1.3f, y + (sin(angle) * start).toFloat())
            wedge.lineTo(x + (cos(angle - spread) * far).toFloat(), y + (sin(angle - spread) * far).toFloat())
            wedge.lineTo(x + (cos(angle + spread) * far).toFloat(), y + (sin(angle + spread) * far).toFloat())
            wedge.close()
            canvas.drawPath(wedge, fill)
        }
        fill.alpha = 255
    }

    /** Draws within [r], and within the panel's rounded corners. */
    private fun clipped(r: RectF, draw: () -> Unit) {
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(panel, CORNER, CORNER, Path.Direction.CW) })
        canvas.clipRect(r)
        draw()
        canvas.restore()
    }

    private fun paint(size: Float, color: Int, monospaced: Boolean) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (monospaced) mono else grotesk
        if (!monospaced) fontVariationSettings = "'wght' 700"
    }

    /**
     * One line with its middle at [middle], cut with an ellipsis, or shrunk when [fit], to stay
     * within [max]. Returns the width it took.
     */
    fun text(
        value: String, x: Float, middle: Float, size: Float, color: Int = ink, max: Float = 1000f,
        monospaced: Boolean = false, align: Paint.Align = Paint.Align.LEFT, fit: Boolean = false,
    ): Float {
        val p = paint(size, color, monospaced)
        p.textAlign = align
        if (fit) p.textSize = min(size, size * max / p.measureText(value).coerceAtLeast(1f))
        val shown = TextUtils.ellipsize(value, p, max.coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
        canvas.drawText(shown, x, middle - (p.ascent() + p.descent()) / 2, p)
        return p.measureText(shown)
    }

    /** A small downward arrow with its middle at ([x], [y]). */
    fun chevron(x: Float, y: Float, color: Int) {
        line(x - 5, y - 2.5f, x, y + 2.5f, color = color)
        line(x, y + 2.5f, x + 5, y - 2.5f, color = color)
    }

    fun icon(res: Int, x: Float, y: Float, size: Float) {
        val drawable = themed.getDrawable(res) ?: return
        canvas.save()
        canvas.translate(x, y)
        drawable.setBounds(0, 0, (size * dp).toInt(), (size * dp).toInt())
        canvas.scale(1 / dp, 1 / dp)
        drawable.draw(canvas)
        canvas.restore()
    }
}
