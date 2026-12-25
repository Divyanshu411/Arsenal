package app.arsenal.password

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
    val phrase: Boolean = false,
    val length: Int = 16,
    val upper: Boolean = true,
    val lower: Boolean = true,
    val digits: Boolean = true,
    val symbols: Boolean = true,
    val noLookAlikes: Boolean = true,
    val words: Int = 5,
    val separator: String = "-",
    val case: PassphraseGenerator.WordCase = PassphraseGenerator.WordCase.LOWER_CASE,
)

private fun load(context: Context): Options {
    val p = context.getSharedPreferences("password", Context.MODE_PRIVATE)
    val d = Options()
    return Options(
        p.getBoolean("phrase", d.phrase),
        p.getInt("length", d.length),
        p.getBoolean("upper", d.upper),
        p.getBoolean("lower", d.lower),
        p.getBoolean("digits", d.digits),
        p.getBoolean("symbols", d.symbols),
        p.getBoolean("noLookAlikes", d.noLookAlikes),
        p.getInt("words", d.words),
        p.getString("separator", d.separator) ?: d.separator,
        PassphraseGenerator.WordCase.getByOrdinal(p.getInt("case", 0)),
    )
}

private fun save(context: Context, o: Options) {
    context.getSharedPreferences("password", Context.MODE_PRIVATE).edit()
        .putBoolean("phrase", o.phrase)
        .putInt("length", o.length)
        .putBoolean("upper", o.upper)
        .putBoolean("lower", o.lower)
        .putBoolean("digits", o.digits)
        .putBoolean("symbols", o.symbols)
        .putBoolean("noLookAlikes", o.noLookAlikes)
        .putInt("words", o.words)
        .putString("separator", o.separator)
        .putInt("case", o.case.ordinal)
        .apply()
}

private fun generate(o: Options): Result<String> = runCatching {
    if (o.phrase) {
        String(PassphraseGenerator().generatePassphrase(o.words, o.separator, o.case))
    } else {
        String(
            PasswordGenerator().generatePassword(
                o.length, o.upper, o.lower, o.digits,
                minus = false, underline = false, space = false, specials = o.symbols,
                brackets = false, extended = false, considerChars = "", ignoreChars = "",
                atLeastOneFromEach = true, excludeAmbiguousChar = o.noLookAlikes,
            ),
        )
    }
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
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Password", !options.phrase) { change(options.copy(phrase = false)) }
            Chip("Passphrase", options.phrase) { change(options.copy(phrase = true)) }
        }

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
            InkButton("New", { result = generate(options) }, icon = R.drawable.ic_ui_refresh)
            result.getOrNull()?.let { made ->
                InkButton("Copy", { copySecret(context, made) }, color = Arsenal.colors.surface, icon = R.drawable.ic_ui_copy)
            }
        }

        if (options.phrase) {
            Count("Words", options.words, 3..10) { change(options.copy(words = it)) }
            Label("Between words")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("-" to "Dash", " " to "Space", "." to "Dot", "_" to "Underscore").forEach { (mark, name) ->
                    Chip(name, options.separator == mark) { change(options.copy(separator = mark)) }
                }
            }
            Label("Letters")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PassphraseGenerator.WordCase.LOWER_CASE to "lower",
                    PassphraseGenerator.WordCase.UPPER_CASE to "UPPER",
                    PassphraseGenerator.WordCase.TITLE_CASE to "Title",
                ).forEach { (case, name) ->
                    Chip(name, options.case == case) { change(options.copy(case = case)) }
                }
            }
        } else {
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
