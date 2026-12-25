package app.arsenal

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.arsenal.reminders.fire
import app.arsenal.ui.ArsenalTheme
import app.arsenal.ui.HomeScreen
import app.arsenal.ui.Page
import uk.akane.omni.ui.MainActivity

sealed interface Screen {
    data object Home : Screen
    data object Today : Screen
    data object Cabinet : Screen
    data object Events : Screen
    data class Editor(val medicineId: String?) : Screen

    val key: String
        get() = when (this) {
            Home -> "home"
            Today -> "today"
            Cabinet -> "cabinet"
            Events -> "events"
            is Editor -> "editor:" + medicineId.orEmpty()
        }

    companion object {
        fun of(key: String): Screen = when (key) {
            "today" -> Today
            "cabinet" -> Cabinet
            "events" -> Events
            else ->
                if (key.startsWith("editor:")) Editor(key.removePrefix("editor:").ifEmpty { null })
                else Home
        }
    }
}

class ArsenalActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { ArsenalTheme { App() } }
    }

    override fun onStart() {
        super.onStart()
        // Also restores the alarm if the system dropped it.
        fire(this)
    }

    @Composable
    private fun App() {
        var stack by rememberSaveable { mutableStateOf(listOf(Screen.Home.key)) }
        val open = { screen: Screen -> stack = stack + screen.key }
        val back = { stack = stack.dropLast(1) }
        BackHandler(enabled = stack.size > 1) { back() }

        when (Screen.of(stack.last())) {
            Screen.Home -> HomeScreen(onOpen = open, onTool = ::openTool)
            Screen.Today -> Page("Today", back) {}
            Screen.Cabinet -> Page("Medicines", back) {}
            Screen.Events -> Page("Events", back) {}
            is Screen.Editor -> Page("Medicine", back) {}
        }
    }

    private fun openTool(id: Int) {
        startActivity(Intent(this, MainActivity::class.java).putExtra("targetFragment", id))
    }
}
