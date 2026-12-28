package app.arsenal

import app.arsenal.password.PasswordScreen
import android.widget.Toast
import app.arsenal.tracker.firstUrl
import app.arsenal.tracker.ui.PickScreen
import app.arsenal.tracker.ui.PricesScreen
import app.arsenal.tracker.ui.ProductScreen
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import app.arsenal.design.R as DesignR
import uk.akane.omni.BuildConfig
import kotlinx.coroutines.launch
import app.arsenal.update.EXTRA_UPDATE
import app.arsenal.update.updateNow
import app.arsenal.update.findUpdate
import app.arsenal.update.Release
import app.arsenal.ui.InkDialog
import androidx.lifecycle.lifecycleScope
import androidx.compose.material3.Text
import app.arsenal.ui.isDarkChosen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import app.arsenal.reminders.fire
import app.arsenal.ui.ArsenalTheme
import app.arsenal.ui.HomeScreen
import app.arsenal.reminders.ui.EventEditor
import app.arsenal.reminders.ui.EventsScreen
import app.arsenal.reminders.ui.MedicineEditor
import app.arsenal.reminders.ui.MedicineScreen
import app.arsenal.reminders.ui.ReminderEditor
import app.arsenal.ui.SettingsScreen
import app.arsenal.wheel.WheelScreen
import uk.akane.omni.ui.MainActivity

/** Which screen a widget asks for. */
const val EXTRA_SCREEN = "screen"

sealed interface Screen {
    data object Home : Screen
    data object Medicine : Screen
    data object Events : Screen
    data object Wheel : Screen
    data object Password : Screen
    data object Settings : Screen
    data object Prices : Screen
    data class Product(val productId: String) : Screen
    /** Picking a price: a new link, or a [productId] whose price was lost. */
    data class Pick(val link: String?) : Screen
    data class Repick(val productId: String) : Screen
    data class Reminder(val medicineId: String?) : Screen
    data class Editor(val medicineId: String?) : Screen
    data class EventEditor(val eventId: String?) : Screen

    val key: String
        get() = when (this) {
            Home -> "home"
            Medicine -> "medicine"
            Events -> "events"
            Wheel -> "wheel"
            Password -> "password"
            Settings -> "settings"
            Prices -> "prices"
            is Product -> "product:$productId"
            is Pick -> "pick:" + link.orEmpty()
            is Repick -> "repick:$productId"
            is Reminder -> "reminder:" + medicineId.orEmpty()
            is Editor -> "editor:" + medicineId.orEmpty()
            is EventEditor -> "event:" + eventId.orEmpty()
        }

    companion object {
        fun of(key: String): Screen {
            val id = key.substringAfter(':', "").ifEmpty { null }
            return when (key.substringBefore(':')) {
                "medicine" -> Medicine
                "events" -> Events
                "wheel" -> Wheel
                "password" -> Password
                "settings" -> Settings
                "prices" -> Prices
                "product" -> Product(id.orEmpty())
                "pick" -> Pick(id)
                "repick" -> Repick(id.orEmpty())
                "reminder" -> Reminder(id)
                "editor" -> Editor(id)
                "event" -> EventEditor(id)
                else -> Home
            }
        }
    }
}

class ArsenalActivity : AppCompatActivity() {
    private var update by mutableStateOf<Release?>(null)
    /** The release answered "Later", so that coming back from a tool does not ask again. */
    private var putOff = 0
    /** The screen a widget was tapped for, until it is shown. */
    private var asked by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = if (isDarkChosen(this)) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        // Not after a rotation or a restart of the process: the screens are restored as they were.
        if (savedInstanceState == null) {
            asked = screenFor(intent)
            if (intent.getBooleanExtra(EXTRA_UPDATE, false)) updateNow(this)
        }
        setContent { ArsenalTheme { App() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        asked = screenFor(intent)
        if (intent.getBooleanExtra(EXTRA_UPDATE, false)) updateNow(this)
    }

    /** A widget or notification names its screen; a link shared from a shop opens it to pick the price. */
    private fun screenFor(intent: Intent): String? {
        if (intent.action != Intent.ACTION_SEND) return intent.getStringExtra(EXTRA_SCREEN)
        // Android keeps a share's action but not its text when it reopens the app after closing it.
        val link = firstUrl(intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null)
        if (link == null) Toast.makeText(this, "No link in what was shared", Toast.LENGTH_LONG).show()
        return link?.let { Screen.Pick(it).key }
    }

    override fun onStart() {
        super.onStart()
        // Also restores the alarm if the system dropped it.
        fire(this)
        // A debug build is another package, which a release cannot be installed over.
        if (!BuildConfig.DEBUG) lifecycleScope.launch {
            // Offline or GitHub unreachable: stay quiet, the next opening tries again.
            val found = runCatching { findUpdate() }.getOrNull()
            update = found?.takeIf { it.code != putOff }
        }
    }

    @Composable
    private fun App() {
        var stack by rememberSaveable { mutableStateOf(listOf(Screen.Home.key)) }
        // Keeps each screen's tab, search and scroll while another is on top of it.
        val states = rememberSaveableStateHolder()
        val open = { screen: Screen -> stack = stack + screen.key }
        val back = {
            if (stack.size > 1) {
                states.removeState(stack.lastIndex.toString() + stack.last())
                stack = stack.dropLast(1)
            }
        }
        BackHandler(enabled = stack.size > 1) { back() }
        LaunchedEffect(asked) {
            val screen = asked ?: return@LaunchedEffect
            // Back from it goes home, whatever was open before.
            if (stack.last() != screen) stack = listOf(Screen.Home.key, screen)
            asked = null
        }
        update?.let { release ->
            InkDialog(
                "Version ${release.version} is out", "Update",
                onConfirm = { update = null; updateNow(this) },
                onDismiss = { putOff = release.code; update = null },
                confirmIcon = DesignR.drawable.ic_ui_refresh,
                dismiss = "Later",
            ) { Text("Android will ask you to confirm.") }
        }

        val key = stack.lastIndex.toString() + stack.last()
        states.SaveableStateProvider(key) {
            when (val screen = Screen.of(stack.last())) {
                Screen.Home -> HomeScreen(open, ::openTool)
                Screen.Medicine -> MedicineScreen(open)
                Screen.Events -> EventsScreen(open)
                Screen.Wheel -> WheelScreen()
                Screen.Password -> PasswordScreen()
                Screen.Settings -> SettingsScreen()
                Screen.Prices -> PricesScreen(open)
                is Screen.Product -> ProductScreen(screen.productId, open, back)
                is Screen.Pick -> PickScreen(screen.link, null, open, back)
                is Screen.Repick -> PickScreen(null, screen.productId, open, back)
                is Screen.Reminder -> ReminderEditor(screen.medicineId, open, back)
                is Screen.Editor -> MedicineEditor(screen.medicineId, back)
                is Screen.EventEditor -> EventEditor(screen.eventId, back)
            }
        }
    }

    private fun openTool(id: Int) {
        startActivity(Intent(this, MainActivity::class.java).putExtra("targetFragment", id))
    }
}
