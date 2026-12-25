package app.arsenal.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.pow

/** Both palettes must stay readable: text on its background, and the hard shadow against the page. */
class PaletteTest {
    private fun colours(folder: String): Map<String, String> {
        val file = File("../design/src/main/res/$folder/colors.xml")
        return Regex("""<color name="(\w+)">#([0-9A-Fa-f]{6})</color>""")
            .findAll(file.readText()).associate { it.groupValues[1] to it.groupValues[2] }
    }

    private fun luminance(hex: String): Double {
        val (r, g, b) = listOf(0, 2, 4).map {
            val c = hex.substring(it, it + 2).toInt(16) / 255.0
            if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrast(a: String, b: String): Double {
        val (low, high) = listOf(luminance(a), luminance(b)).sorted()
        return (high + 0.05) / (low + 0.05)
    }

    private fun check(palette: Map<String, String>) {
        fun atLeast(min: Double, front: String, back: String) {
            val got = contrast(palette.getValue("arsenal_$front"), palette.getValue("arsenal_$back"))
            assertTrue("$front on $back is $got, needs $min", got >= min)
        }
        for (back in listOf("paper", "surface")) {
            atLeast(7.0, "ink", back)
            atLeast(4.5, "muted", back)
        }
        for (accent in listOf("red", "sky", "yellow", "leaf")) atLeast(4.5, "on_accent", accent)
        atLeast(2.0, "shadow", "paper")
    }

    @Test
    fun lightIsReadable() = check(colours("values"))

    // Night only overrides what changes; the rest comes from the light file.
    @Test
    fun darkIsReadable() = check(colours("values") + colours("values-night"))
}
