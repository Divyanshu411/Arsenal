package app.arsenal.ui

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import app.arsenal.widget.updateWidgets

private fun prefs(context: Context) = context.getSharedPreferences("theme", Context.MODE_PRIVATE)

fun isDarkChosen(context: Context) = prefs(context).getBoolean("dark", false)

fun chooseDark(context: Context, dark: Boolean) {
    prefs(context).edit().putBoolean("dark", dark).apply()
    applyTheme(context)
    updateWidgets(context)
}

/** Sets every screen to the chosen theme, whatever the phone is set to. */
fun applyTheme(context: Context) {
    val dark = isDarkChosen(context)
    // The system draws the splash screen before the app runs, so it has to be told too.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(UiModeManager::class.java)
            .setApplicationNightMode(if (dark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO)
    }
    AppCompatDelegate.setDefaultNightMode(if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)
}
