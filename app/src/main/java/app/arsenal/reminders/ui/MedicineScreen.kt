package app.arsenal.reminders.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.arsenal.Screen
import app.arsenal.store
import app.arsenal.ui.Chip
import app.arsenal.ui.Page

private val tabs = listOf("Today", "Medicines", "History")

/** Everything about medicine, in one place. */
@Composable
fun MedicineScreen(onBack: () -> Unit, onOpen: (Screen) -> Unit) {
    val data by LocalContext.current.store.data.collectAsState()
    var tab by rememberSaveable { mutableStateOf(0) }

    Page("Medicine", onBack) {
        NotificationGate()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tabs.forEachIndexed { i, name -> Chip(name, tab == i) { tab = i } }
        }
        when (tab) {
            0 -> TodayTab(data, onOpen)
            1 -> CabinetTab(data, onOpen)
            else -> HistoryTab(data)
        }
    }
}
