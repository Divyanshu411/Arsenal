package app.arsenal.password

import app.arsenal.design.R as DesignR
import uk.akane.omni.R
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.arsenal.ui.Arsenal
import app.arsenal.ui.Chip
import app.arsenal.ui.InkButton
import app.arsenal.ui.Label
import app.arsenal.ui.Page
import app.arsenal.ui.Panel
import kotlin.math.roundToInt

/** What to make; only these are remembered, never what was made. */
private data class Options(
    val length: Int = 16,
    val upper: Boolean = true,
    val lower: Boolean = true,
    val digits: Boolean = true,
    val symbols: Boolean = true,
    val noLookAlikes: Boolean = true,
)

private fun load(context: Context): Options {
    val p = context.getSharedPreferences("password", Context.MODE_PRIVATE)
    val d = Options()
    return Options(
        p.getInt("length", d.length),
        p.getBoolean("upper", d.upper),
        p.getBoolean("lower", d.lower),
        p.getBoolean("digits", d.digits),
        p.getBoolean("symbols", d.symbols),
        p.getBoolean("noLookAlikes", d.noLookAlikes),
    )
}

private fun save(context: Context, o: Options) {
    context.getSharedPreferences("password", Context.MODE_PRIVATE).edit()
        .putInt("length", o.length)
        .putBoolean("upper", o.upper)
        .putBoolean("lower", o.lower)
        .putBoolean("digits", o.digits)
        .putBoolean("symbols", o.symbols)
        .putBoolean("noLookAlikes", o.noLookAlikes)
        .apply()
}

private fun generate(o: Options): Result<String> = runCatching {
    String(
        PasswordGenerator().generatePassword(
            o.length, o.upper, o.lower, o.digits,
            minus = false, underline = false, space = false, specials = o.symbols,
            brackets = false, extended = false, considerChars = "", ignoreChars = "",
            atLeastOneFromEach = true, excludeAmbiguousChar = o.noLookAlikes,
        ),
    )
}

/** Copies without the text showing in the clipboard preview. */
private fun copySecret(context: Context, text: String) {
    val clip = ClipData.newPlainText("Password", text)
    clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    // From Android 13 the system says so itself.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PasswordScreen() {
    val context = LocalContext.current
    val type = MaterialTheme.typography
    val ink = Arsenal.colors.ink
    var options by remember { mutableStateOf(load(context)) }
    // Kept in memory only, so it never reaches saved state or disk.
    var result by remember { mutableStateOf(generate(options)) }

    fun change(next: Options) {
        options = next
        save(context, next)
        result = generate(next)
    }

    Page("Password") {
        Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.yellow) {
            val made = result.getOrNull()
            if (made == null) Label("Cannot make one")
            Text(
                made ?: result.exceptionOrNull()?.message ?: "Something went wrong.",
                style = if (made != null) type.bodySmall.copy(fontSize = 22.sp, lineHeight = 30.sp) else type.bodyLarge,
                color = ink,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
            InkButton("New", { result = generate(options) }, icon = DesignR.drawable.ic_ui_refresh)
            result.getOrNull()?.let { made ->
                InkButton("Copy", { copySecret(context, made) }, color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_copy)
            }
        }

        Count("Length", options.length, 8..64) { change(options.copy(length = it)) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("A–Z", options.upper) { change(options.copy(upper = !options.upper)) }
            Chip("a–z", options.lower) { change(options.copy(lower = !options.lower)) }
            Chip("0–9", options.digits) { change(options.copy(digits = !options.digits)) }
            Chip("!@#", options.symbols) { change(options.copy(symbols = !options.symbols)) }
            Chip("Skip look-alikes", options.noLookAlikes) { change(options.copy(noLookAlikes = !options.noLookAlikes)) }
        }
    }
}

@Composable
private fun Count(name: String, value: Int, range: IntRange, onSet: (Int) -> Unit) {
    val ink = Arsenal.colors.ink
    Panel(Modifier.fillMaxWidth()) {
        Label(name)
        Text("$value", style = MaterialTheme.typography.titleLarge, color = ink)
        Slider(
            value = value.toFloat(),
            onValueChange = { if (it.roundToInt() != value) onSet(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            colors = SliderDefaults.colors(thumbColor = ink, activeTrackColor = ink, inactiveTrackColor = Arsenal.colors.yellow),
            modifier = Modifier.semantics { contentDescription = name },
        )
    }
}
