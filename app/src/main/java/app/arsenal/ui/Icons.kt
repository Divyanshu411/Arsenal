package app.arsenal.ui

import androidx.annotation.DrawableRes
import app.arsenal.reminders.MedicineForm
import uk.akane.omni.R

/** The icons an event can carry; the key is what is saved. */
class EventIcon(val key: String, val label: String, @DrawableRes val res: Int)

val eventIcons = listOf(
    EventIcon("bell", "Reminder", R.drawable.ic_art_bell),
    EventIcon("cake", "Birthday", R.drawable.ic_art_cake),
    EventIcon("gift", "Gift", R.drawable.ic_art_gift),
    EventIcon("heart", "Anniversary", R.drawable.ic_art_heart),
    EventIcon("plane", "Trip", R.drawable.ic_art_plane),
    EventIcon("car", "Car", R.drawable.ic_art_car),
    EventIcon("home", "Home", R.drawable.ic_art_home),
    EventIcon("money", "Payment", R.drawable.ic_art_money),
    EventIcon("document", "Renewal", R.drawable.ic_art_document),
    EventIcon("health", "Doctor", R.drawable.ic_art_health),
    EventIcon("work", "Work", R.drawable.ic_art_work),
    EventIcon("school", "Study", R.drawable.ic_art_school),
    EventIcon("paw", "Pet", R.drawable.ic_art_paw),
    EventIcon("star", "Special", R.drawable.ic_art_star),
)

@DrawableRes
fun eventIcon(key: String): Int = (eventIcons.firstOrNull { it.key == key } ?: eventIcons.first()).res

@DrawableRes
fun formIcon(form: MedicineForm): Int = when (form) {
    MedicineForm.TABLET -> R.drawable.ic_art_tablet
    MedicineForm.PILL -> R.drawable.ic_art_pill
    MedicineForm.LIQUID -> R.drawable.ic_art_liquid
    MedicineForm.SACHET -> R.drawable.ic_art_sachet
}
