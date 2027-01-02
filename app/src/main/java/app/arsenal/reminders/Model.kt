package app.arsenal.reminders

import app.arsenal.tracker.Product
import app.arsenal.wheel.Wheel
import app.arsenal.wheel.withDefaultSettings
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import java.time.LocalDateTime

/** How it is taken; [one] and [many] name the amount. */
enum class MedicineForm(val label: String, val one: String, val many: String) {
    TABLET("Tablet", "tablet", "tablets"),
    PILL("Pill", "pill", "pills"),
    LIQUID("Liquid", "ml", "ml"),
    SACHET("Sachet", "sachet", "sachets"),
}

@Serializable
data class Medicine(
    val id: String,
    val name: String,
    val dose: String = "",
    val note: String = "",
    val expiry: String? = null,
    val stock: Int? = null,
    val perDose: Int = 1,
    val lowStockAt: Int = 5,
    val schedule: Schedule? = null,
    val form: MedicineForm = MedicineForm.TABLET,
    /** What it is for. */
    val purpose: String = "",
    val packets: Int? = null,
    /** Used up: kept in storage, out of sight, and nothing rings for it. */
    val finished: Boolean = false,
)

/** "2 pills · 500 mg"; [Medicine.dose] is the strength. */
fun doseLine(m: Medicine): String {
    val amount = "${m.perDose} ${if (m.perDose == 1) m.form.one else m.form.many}"
    return listOf(amount, m.dose).filter { it.isNotBlank() }.joinToString(" · ")
}

/**
 * [times] are minutes of the day. No dose is due before [since]. [anchor] is the date an
 * every-N-days cycle counts from, the date of [since] when absent.
 */
@Serializable
data class Schedule(
    val times: List<Int>,
    val since: String,
    val repeat: Repeat = Repeat.Daily,
    val end: String? = null,
    val anchor: String? = null,
)

@Serializable
sealed class Repeat {
    @Serializable @SerialName("daily")
    data object Daily : Repeat()

    /** 1 = Monday. */
    @Serializable @SerialName("weekdays")
    data class Weekdays(val days: Set<Int>) : Repeat()

    @Serializable @SerialName("every")
    data class EveryDays(val n: Int) : Repeat()
}

@Serializable
data class Event(
    val id: String,
    val title: String,
    val date: String,
    val minute: Int = 540,
    val yearly: Boolean = false,
    val remindDaysBefore: List<Int> = listOf(0),
    val icon: String = "bell",
)

enum class DoseStatus { TAKEN, SKIPPED }

/** [used] is how much stock the dose took, so that undoing it gives back exactly that. */
@Serializable
data class DoseLog(val medicineId: String, val due: String, val status: DoseStatus, val used: Int = 0)

@Serializable
data class Snooze(val medicineId: String, val due: String, val until: String)

/** A dose that has rung and is not answered yet; it rings again at [at]. */
@Serializable
data class Nag(val medicineId: String, val due: String, val at: String)

@Serializable
data class AppData(
    val version: Int = 1,
    val medicines: List<Medicine> = emptyList(),
    val events: List<Event> = emptyList(),
    val log: List<DoseLog> = emptyList(),
    val snoozes: List<Snooze> = emptyList(),
    val wheels: List<Wheel> = emptyList(),
    val lastFired: String? = null,
    val products: List<Product> = emptyList(),
    /** How often prices are checked. */
    val priceHours: Int = 6,
    val nags: List<Nag> = emptyList(),
    /** Missing from files saved before the wheel's settings changed. */
    val wheelDefaults: Int = 1,
)

private val json = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
}

fun encode(data: AppData): String = json.encodeToString(AppData.serializer(), data)

/** Returns null for anything that is not a usable Arsenal file. */
fun decode(text: String): AppData? = runCatching {
    val tree: JsonObject = json.parseToJsonElement(text).jsonObject
    require("version" in tree)
    val data = json.decodeFromJsonElement<AppData>(tree).also(::check)
    if ("wheelDefaults" in tree) data else data.copy(wheels = data.wheels.map { it.withDefaultSettings() })
}.getOrNull()

/** Throws on values that would crash the app later. */
private fun check(data: AppData) {
    require(data.version == 1)
    fun minute(m: Int) = require(m in 0..1439)
    data.medicines.forEach { m ->
        m.expiry?.let(LocalDate::parse)
        require(m.perDose >= 0)
        m.schedule?.let { s ->
            LocalDateTime.parse(s.since)
            s.end?.let(LocalDate::parse)
            s.anchor?.let(LocalDate::parse)
            s.times.forEach(::minute)
            (s.repeat as? Repeat.EveryDays)?.let { require(it.n >= 1) }
        }
    }
    data.events.forEach {
        LocalDate.parse(it.date)
        minute(it.minute)
    }
    data.log.forEach { LocalDateTime.parse(it.due) }
    data.snoozes.forEach {
        LocalDateTime.parse(it.due)
        LocalDateTime.parse(it.until)
    }
    data.nags.forEach {
        LocalDateTime.parse(it.due)
        LocalDateTime.parse(it.at)
    }
    data.lastFired?.let(LocalDateTime::parse)
    require(data.priceHours >= 1)
}
