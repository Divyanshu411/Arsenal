package app.arsenal.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.arsenal.design.R

data class ArsenalColors(
    val paper: Color,
    val ink: Color,
    val surface: Color,
    val red: Color,
    val sky: Color,
    val yellow: Color,
    val leaf: Color,
)

private val LocalColors = staticCompositionLocalOf<ArsenalColors> { error("No ArsenalTheme") }

object Arsenal {
    val colors: ArsenalColors
        @Composable @ReadOnlyComposable get() = LocalColors.current

    val border = 2.5.dp
    val thinBorder = 1.5.dp
    val shadow = 4.dp
    /** Between panels and buttons. */
    val gap = 14.dp
    /** Between things inside one panel, or an icon and its words. */
    val tight = 8.dp
    val shape = RoundedCornerShape(4.dp)
}

@OptIn(ExperimentalTextApi::class)
private fun grotesk(weight: Int) = Font(
    R.font.space_grotesk,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private val Display = FontFamily(grotesk(400), grotesk(500), grotesk(700))
private val Mono = FontFamily(
    Font(R.font.dm_mono_regular),
    Font(R.font.dm_mono_medium, FontWeight.Medium),
)

private fun display(size: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Display,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * 1.2f).sp,
    letterSpacing = if (size >= 20) (-0.03).em else 0.em,
)

private fun mono(size: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Mono,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * 1.4f).sp,
    letterSpacing = 0.06.em,
)

private val Type = Typography(
    displayLarge = display(48, FontWeight.Bold),
    displayMedium = display(40, FontWeight.Bold),
    displaySmall = display(34, FontWeight.Bold),
    headlineLarge = display(32, FontWeight.Bold),
    headlineMedium = display(28, FontWeight.Bold),
    headlineSmall = display(24, FontWeight.Bold),
    titleLarge = display(21, FontWeight.Bold),
    titleMedium = display(18, FontWeight.Bold),
    titleSmall = display(15, FontWeight.Medium),
    bodyLarge = display(16),
    bodyMedium = display(14),
    bodySmall = mono(12),
    labelLarge = mono(13, FontWeight.Medium),
    labelMedium = mono(12),
    labelSmall = mono(11),
)

@Composable
fun ArsenalTheme(content: @Composable () -> Unit) {
    val c = ArsenalColors(
        paper = colorResource(R.color.arsenal_paper),
        ink = colorResource(R.color.arsenal_ink),
        surface = colorResource(R.color.arsenal_surface),
        red = colorResource(R.color.arsenal_red),
        sky = colorResource(R.color.arsenal_sky),
        yellow = colorResource(R.color.arsenal_yellow),
        leaf = colorResource(R.color.arsenal_leaf),
    )
    val scheme = lightColorScheme(
        primary = c.ink, onPrimary = c.paper,
        primaryContainer = c.yellow, onPrimaryContainer = c.ink,
        secondary = c.ink, onSecondary = c.paper,
        secondaryContainer = c.sky, onSecondaryContainer = c.ink,
        tertiary = c.ink, onTertiary = c.paper,
        tertiaryContainer = c.yellow, onTertiaryContainer = c.ink,
        error = c.red, onError = c.ink,
        background = c.paper, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink,
        surfaceVariant = c.paper, onSurfaceVariant = c.ink,
        surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface,
        surfaceContainer = c.surface, surfaceContainerHigh = c.surface,
        surfaceContainerHighest = c.paper,
        outline = c.ink, outlineVariant = c.ink,
    )
    val shapes = Shapes(Arsenal.shape, Arsenal.shape, Arsenal.shape, Arsenal.shape, Arsenal.shape)
    CompositionLocalProvider(LocalColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = Type, shapes = shapes, content = content)
    }
}
