package app.arsenal.reminders.ui

import app.arsenal.design.R as DesignR
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import uk.akane.omni.R
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.arsenal.reminders.AppData
import app.arsenal.reminders.decode
import app.arsenal.reminders.encode
import app.arsenal.reminders.reschedule
import app.arsenal.store
import app.arsenal.tracker.scheduleChecks
import app.arsenal.ui.Arsenal
import app.arsenal.ui.InkButton
import app.arsenal.ui.InkDialog
import app.arsenal.ui.Label
import app.arsenal.ui.Panel
import java.time.LocalDateTime

private fun say(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

private fun export(context: Context, uri: Uri) {
    val done = runCatching {
        // "wt" so that saving over a longer file does not leave its tail behind.
        context.contentResolver.openOutputStream(uri, "wt")!!.use {
            it.write(encode(context.store.data.value).toByteArray())
        }
    }.isSuccess
    say(context, if (done) "Backup saved" else "Could not save the backup")
}

/** Pick a backup, check it, confirm, then replace everything with it. */
@Composable
fun ImportButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var chosen by remember { mutableStateOf<AppData?>(null) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        chosen = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { decode(it.readBytes().decodeToString()) }
        }.getOrNull()
        if (chosen == null) say(context, "This is not an Arsenal backup")
    }

    InkButton(
        "Import", { open.launch(arrayOf("*/*")) }, modifier,
        color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_import,
    )

    chosen?.let { backup ->
        InkDialog(
            title = "Replace everything?",
            confirm = "Replace",
            onConfirm = {
                chosen = null
                context.getSystemService(NotificationManager::class.java).cancelAll()
                // Start announcing from now, not from when the backup was made.
                val saved = context.store.replace(backup.copy(lastFired = LocalDateTime.now().toString()))
                reschedule(context)
                scheduleChecks(context, backup.priceHours)
                say(context, if (saved) "Backup imported" else "Could not save the backup on this phone")
            },
            onDismiss = { chosen = null },
        ) {
            Text(
                "The backup has ${backup.medicines.size} medicines, ${backup.events.size} events, " +
                    "${backup.wheels.size} wheels and ${backup.products.size} tracked prices. " +
                    "What is in the app now will be replaced.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
fun BackupSection() {
    val context = LocalContext.current
    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) export(context, uri) }

    Panel(Modifier.fillMaxWidth()) {
        Label("Backup")
        Row(horizontalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
            if (!context.store.damaged) {
                InkButton(
                    "Export", { save.launch("arsenal-backup.json") },
                    Modifier.weight(1f), icon = DesignR.drawable.ic_ui_export,
                )
            }
            ImportButton(Modifier.weight(1f))
        }
    }
}
