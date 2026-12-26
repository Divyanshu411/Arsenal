package app.arsenal.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.arsenal.reminders.upcoming
import app.arsenal.store
import app.arsenal.ui.ArtIcon
import app.arsenal.ui.Arsenal
import app.arsenal.ui.ArsenalTheme
import app.arsenal.ui.Page
import app.arsenal.ui.Panel
import app.arsenal.ui.eventIcon
import app.arsenal.ui.isDarkChosen
import java.time.LocalDate

/** Picks the event one countdown widget shows. */
class PickEventActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Leaving without a choice leaves a new widget unplaced, and a placed one as it was.
        setResult(RESULT_CANCELED)
        val widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val ours = AppWidgetManager.getInstance(this)
            .getAppWidgetIds(ComponentName(this, DaysWidget::class.java))
        if (widget !in ours) return finish()

        val bars = if (isDarkChosen(this)) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)

        val events = upcoming(store.data.value, LocalDate.now())
        val current = chosenEvent(this, widget)?.takeIf { id -> events.any { it.first.id == id } }
        fun pick(event: String?) {
            chooseEvent(this, widget, event)
            updateWidgets(this)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget))
            finish()
        }
        setContent {
            ArsenalTheme {
                Page("Show on widget") {
                    Choice("Nearest event", null, current == null) { pick(null) }
                    events.forEach { (event, _) ->
                        Choice(event.title, eventIcon(event.icon), current == event.id) { pick(event.id) }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Choice(title: String, icon: Int?, selected: Boolean, onClick: () -> Unit) {
        Panel(
            Modifier.fillMaxWidth(),
            color = if (selected) Arsenal.colors.yellow else Arsenal.colors.surface,
            onClick = onClick,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Arsenal.tight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) ArtIcon(icon, Arsenal.gap * 2)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
