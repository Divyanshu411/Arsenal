package app.arsenal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import uk.akane.omni.BuildConfig
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.arsenal.update.Release
import app.arsenal.update.findUpdate
import app.arsenal.update.updateNow
import kotlinx.coroutines.launch
import app.arsenal.design.R as DesignR

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val dark = isDarkChosen(context)
    Page("Settings") {
        Panel(Modifier.fillMaxWidth()) {
            Label("Theme")
            Row(horizontalArrangement = Arrangement.spacedBy(Arsenal.tight)) {
                Chip("Light", !dark) { chooseDark(context, false) }
                Chip("Dark", dark) { chooseDark(context, true) }
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            Label("Version")
            Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.titleLarge)
            UpdateButton()
        }
        Panel(Modifier.fillMaxWidth()) {
            Label("Author")
            Text("Divine", style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Its words say where the check stands. */
@Composable
private fun UpdateButton() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var words by remember { mutableStateOf("Check for update") }
    var found by remember { mutableStateOf<Release?>(null) }
    var busy by remember { mutableStateOf(false) }
    InkButton(
        words,
        {
            val release = found
            if (release != null) {
                updateNow(context)
                words = "Updating…"
                busy = true
            } else {
                words = "Checking…"
                busy = true
                scope.launch {
                    runCatching { findUpdate() }
                        .onSuccess {
                            found = it
                            words = if (it == null) "Up to date" else "Update to ${it.version}"
                        }
                        .onFailure { words = "Could not check" }
                    busy = false
                }
            }
        },
        icon = DesignR.drawable.ic_ui_refresh,
        enabled = !busy,
    )
}
