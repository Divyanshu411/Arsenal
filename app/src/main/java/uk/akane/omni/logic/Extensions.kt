package uk.akane.omni.logic

import android.animation.TimeInterpolator
import android.content.Context
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.graphics.Color
import android.hardware.SensorManager
import androidx.core.graphics.Insets
import android.view.Surface
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.AppBarLayout

private const val FADE_MS = 300L

/** Between sensor readings, in microseconds: one for each frame of a 120 Hz screen. */
const val SENSOR_PERIOD_US = 8_333

@Suppress("NOTHING_TO_INLINE")
inline fun Context.doIHavePermission(perm: String) =
	ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED

val Context.isLocationPermissionGranted: Boolean
	get() = doIHavePermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
			|| doIHavePermission(android.Manifest.permission.ACCESS_FINE_LOCATION)

fun ComponentActivity.enableEdgeToEdgeProperly() {
	val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
	val bars = if (night) SystemBarStyle.dark(Color.TRANSPARENT)
		else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
	enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
}

fun View.fadOutAnimation(interpolator: TimeInterpolator, completion: () -> Unit = {}) {
	animate()
		.alpha(0f)
		.setDuration(FADE_MS)
		.setInterpolator(interpolator)
		.withEndAction {
			visibility = View.INVISIBLE
			completion()
		}
}

fun View.fadInAnimation(interpolator: TimeInterpolator, completion: () -> Unit = {}) {
	alpha = 0f
	visibility = View.VISIBLE
	animate()
		.alpha(1f)
		.setDuration(FADE_MS)
		.setInterpolator(interpolator)
		.withEndAction(completion)
}

fun TextView.setTextAnimation(
	text: CharSequence,
	fadeInInterpolator: TimeInterpolator,
	fadeOutInterpolator: TimeInterpolator
) {
	if (this.text == text) return
	fadOutAnimation(fadeOutInterpolator) {
		this.text = text
		fadInAnimation(fadeInInterpolator)
	}
}

fun SensorManager.checkSensorAvailability(sensorType: Int): Boolean =
	getDefaultSensor(sensorType) != null

/** A rotation matrix turned to match how the screen is held. */
fun FloatArray.remappedToDisplay(context: Context): FloatArray {
	val (newX, newY) = when (ContextCompat.getDisplayOrDefault(context).rotation) {
		Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
		Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
		Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
		else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
	}
	return FloatArray(size).also { SensorManager.remapCoordinateSystem(this, newX, newY, it) }
}

private val barsAndCutout = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()

/** Keeps the bar below the status bar, and passes on the other insets. */
fun AppBarLayout.padForSystemBars() {
	ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
		val bars = insets.getInsets(barsAndCutout)
		val hidden = insets.getInsetsIgnoringVisibility(barsAndCutout)
		children.forEach { it.setPadding(bars.left, 0, bars.right, 0) }
		setPadding(0, bars.top, 0, 0)
		WindowInsetsCompat.Builder(insets)
			.setInsets(barsAndCutout, Insets.of(bars.left, 0, bars.right, bars.bottom))
			.setInsetsIgnoringVisibility(barsAndCutout, Insets.of(hidden.left, 0, hidden.right, hidden.bottom))
			.build()
	}
}

/** Keeps the end of a scrolling list clear of the navigation bar. */
fun RecyclerView.padForSystemBars() {
	val left = paddingLeft
	val right = paddingRight
	val bottom = paddingBottom
	ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
		val bars = insets.getInsets(barsAndCutout)
		setPadding(left + bars.left, paddingTop, right + bars.right, bottom + bars.bottom)
		WindowInsetsCompat.Builder(insets)
			.setInsets(barsAndCutout, Insets.NONE)
			.setInsetsIgnoringVisibility(barsAndCutout, Insets.NONE)
			.build()
	}
}

@Suppress("NOTHING_TO_INLINE")
inline fun Int.dpToPx(context: Context): Int =
	(this.toFloat() * context.resources.displayMetrics.density).toInt()

@Suppress("NOTHING_TO_INLINE")
inline fun Float.dpToPx(context: Context): Float =
	(this * context.resources.displayMetrics.density)