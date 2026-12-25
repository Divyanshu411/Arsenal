package app.arsenal.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import uk.akane.omni.BuildConfig

@Composable
fun SettingsScreen() {
    Page("Settings") {
        Panel(Modifier.fillMaxWidth()) {
            Label("Version")
            Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.titleLarge)
        }
        Panel(Modifier.fillMaxWidth()) {
            Label("Author")
            Text("Divine", style = MaterialTheme.typography.titleLarge)
        }
    }
}
