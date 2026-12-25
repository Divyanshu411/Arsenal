# Arsenal Plan 1: App Base and Reminders Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An installable Arsenal app with a Manga-style home screen, Omni's four tools, and medicine and event reminders.

**Architecture:** Omni's `MainActivity` stays as the host for the sensor tools. A new Compose `ArsenalActivity` is the launcher. Reminder logic is pure Kotlin over one `AppData` object saved as JSON; a single alarm is always set for the next thing due.

**Tech Stack:** Kotlin 2.2.0, AGP 8.12.0, Gradle 8.14.3 (all as in Omni), Compose BOM 2025.09.00, kotlinx-serialization-json 1.9.0, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-25-arsenal-design.md`

## Global Constraints

- minSdk 26, compileSdk/targetSdk 36, JVM target 17.
- applicationId `app.arsenal`; namespace stays `uk.akane.omni`; new code in package `app.arsenal`.
- No database, no dependency injection, no navigation library, no new dependency beyond the Tech Stack.
- Light theme only. Colours, borders, shadows and type come from `ui/Theme.kt` or `res/values`; screens never hard-code them.
- Screens are built from `ui/Components.kt`; a new pattern goes there first.
- Times are `LocalDateTime`; stored as ISO strings; minutes of day as `Int`.
- Build shell: `export JAVA_HOME="C:/Users/divya/Downloads/Program/jdk-19_windows-x64_bin/jdk-19.0.2"`; `adb` is in `$LOCALAPPDATA/Android/Sdk/platform-tools`; emulator AVD `Pixel_10_Pro_XL`.
- Every commit message ends with `Co-Authored-By: Claude Sonnet 5.6 <noreply@anthropic.com>`. Never push.

## Review Focus

1. Phone was off over several doses: notices only for the last 12 hours, once each (Task 4).
2. Taken pressed twice for one dose: stock drops once (Task 5).
3. Medicine added at 14:00 with a 09:00 time: not "Missed" today (Tasks 4, 5).
4. Clock or time zone moved back: an already logged dose is not announced again (Task 4).
5. Damaged data file or wrong import file: existing file is left untouched (Tasks 3, 10).

## File structure

All paths are under `app/src/main/java/app/arsenal/` unless shown.

| File | Holds |
|---|---|
| `ArsenalActivity.kt` | Launcher, screen back stack |
| `ui/Theme.kt`, `ui/Components.kt` | Manga tokens and components |
| `ui/HomeScreen.kt` | Dashboard |
| `reminders/Model.kt`, `Store.kt` | Data and saving |
| `reminders/Schedule.kt` | What is due and when |
| `reminders/Actions.kt` | Taken, skip, snooze, stock, expiry, today list |
| `reminders/Alarms.kt`, `Notifications.kt`, `Receivers.kt` | Android side |
| `reminders/ui/{CabinetScreen,MedicineEditor,TodayScreen,EventsScreen,BackupSection}.kt` | Screens |

---

### Task 1: Bring Omni in and build it

**Files:** project root; `settings.gradle.kts`, `app/build.gradle.kts`, `app/src/main/res/values*/strings.xml` (`app_name`), `.gitignore`, `local.properties`

- [ ] **Step 1:** Clone `https://github.com/FoedusProgramme/Omni` into an empty scratch folder, move everything including `.git` into the project root without overwriting the existing design files and `docs/`, then `git checkout -b arsenal 0e94710`.
- [ ] **Step 2:** Set `rootProject.name = "Arsenal"`, `applicationId = "app.arsenal"`, `app_name` = `Arsenal`. Add `local.properties` with `sdk.dir` and make sure `.gitignore` lists it.
- [ ] **Step 3:** Delete `res/xml/shortcuts.xml` and its `meta-data` in the manifest (they point at the old package).
- [ ] **Step 4:** Run `./gradlew assembleDebug`. Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 5:** Start the emulator, `./gradlew installDebug`, open the app. Expected: compass screen appears, no crash in `adb logcat`.
- [ ] **Step 6:** Commit.

### Task 2: Design system, shell and home screen

**Files:** Create `ArsenalActivity.kt`, `ui/Theme.kt`, `ui/Components.kt`, `ui/HomeScreen.kt`. Modify `gradle/libs.versions.toml`, `app/build.gradle.kts`, `AndroidManifest.xml`, `ui/MainActivity.kt` (Omni).

**Interfaces — Produces:**
- `ArsenalTheme(content: @Composable () -> Unit)`; `Arsenal.colors: ArsenalColors(paper, ink, surface, red, sky, yellow, leaf)`
- `Panel(modifier, color, content)`, `InkButton(text, onClick, modifier, color)`, `Stamp(text, color)`, `SectionHeading(text)`
- `sealed interface Screen { Home, Today, Cabinet, Events, Editor(medicineId: String?) }`
- `HomeScreen(onOpen: (Screen) -> Unit, onTool: (Int) -> Unit)`; tool ids 0 compass, 1 level, 2 ruler, 3 flashlight

Values: Day paper `#F4EFDF`, ink `#171714`, surface `#FFFDF6`, red `#ED5B48`, sky `#83B8E2`, yellow `#F4CA55`, leaf `#89B77B`. Borders 2.5 dp; hard shadow 4 dp, no blur; pressed buttons shift into the shadow. Paper background carries a dot grain (ink at 8% alpha, 8 dp grid). Display and body font Space Grotesk; labels DM Mono uppercase. Layout follows section 01 of `manga-design-reference.html`.

- [ ] **Step 1:** Add the Compose compiler and serialization plugins (version `kotlin`), `buildFeatures.compose = true`, `compose-bom`, `material3`, `activity-compose` (version `activity`), `kotlinx-serialization-json`.
- [ ] **Step 2:** Download Space Grotesk and DM Mono (Regular, Medium, Bold where offered) from the Google Fonts repository into `res/font/`.
- [ ] **Step 3:** Implement theme, components, `HomeScreen` (headline, Reminders and Medicines panels, four tool tiles) and `ArsenalActivity` with a saveable back stack and `BackHandler`. Tools open `Intent(this, MainActivity::class.java).putExtra("targetFragment", id)`.
- [ ] **Step 4:** Make `ArsenalActivity` the only launcher; keep the quick-settings preferences filter on `MainActivity`.
- [ ] **Step 5:** In `MainActivity`, open the requested tool with `replace` and no back-stack entry (`savedInstanceState == null` only), so Back returns home. Delete the `Log.d` line. Its keep-screen-on flag stays: it now covers only the sensor tools.
- [ ] **Step 6:** Build and install. Expected: home matches the mockup, also with the phone in dark mode; each tile opens its tool; one Back returns home. Commit.

### Task 2b: Restyle Omni's screens

**Files:** Modify `res/values/{themes,colors,theme_overlays}.xml`, `res/layout*/` for the compass, level, ruler, flashlight, settings and switch sheet, the custom views in `ui/components/`; Delete `res/values-night*` and night drawables; Create `res/drawable/manga_panel.xml`, `manga_button.xml`

**Interfaces — Consumes:** the colour values and fonts from Task 2.

- [ ] **Step 1:** Switch the theme parent to `Theme.Material3.Light.NoActionBar` (no dynamic colour), map Material colour roles to the Arsenal palette, set the two fonts.
- [ ] **Step 2:** Give cards and buttons the 2.5 dp ink border and hard shadow through the two drawables; recolour the compass, level and ruler drawing from theme attributes.
- [ ] **Step 3:** Screenshot each tool, settings and the switch sheet on the emulator, in portrait and compass landscape, with the phone in dark mode. Expected: all light, same palette, borders and fonts as home; nothing clipped. Commit.

### Task 3: Data model and store

**Files:** Create `reminders/Model.kt`, `reminders/Store.kt`; Test `app/src/test/java/app/arsenal/reminders/StoreTest.kt`

**Interfaces — Produces** (all `@Serializable` data classes, all list fields default empty):
- `Medicine(id: String, name: String, dose: String = "", note: String = "", expiry: String? = null, stock: Int? = null, perDose: Int = 1, lowStockAt: Int = 5, schedule: Schedule? = null)`
- `Schedule(times: List<Int>, since: String, repeat: Repeat = Repeat.Daily, end: String? = null)`; `since` is the date-time the schedule was set
- `sealed class Repeat { object Daily; data class Weekdays(val days: Set<Int>) /* 1 = Monday */; data class EveryDays(val n: Int) }`
- `Event(id, title, date: String, minute: Int = 540, yearly: Boolean = false, remindDaysBefore: List<Int> = listOf(0))`
- `enum DoseStatus { TAKEN, SKIPPED }`, `DoseLog(medicineId, due: String, status: DoseStatus)`, `Snooze(medicineId, due: String, until: String)`
- `AppData(version: Int = 1, medicines, events, log, snoozes, lastFired: String? = null)`
- `fun decode(text: String): AppData?`, `fun encode(data: AppData): String`
- `class Store(file: File) { val data: StateFlow<AppData>; val damaged: Boolean; fun update(f: (AppData) -> AppData) }`

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun savesAndReloads() {
    val f = tmp.newFile().also { it.delete() }
    Store(f).update { it.copy(medicines = listOf(Medicine("1", "Paracetamol", stock = 10))) }
    assertEquals("Paracetamol", Store(f).data.value.medicines.single().name)
}
@Test fun damagedFileIsNotOverwritten() {
    val f = tmp.newFile().apply { writeText("{not json") }
    val s = Store(f)
    assertTrue(s.damaged)
    s.update { it.copy(medicines = listOf(Medicine("1", "x"))) }
    assertEquals("{not json", f.readText())
}
@Test fun otherJsonIsRejected() { assertNull(decode("""{"foo":1}""")) }
```

`version` must be present for `decode` to accept a file.

- [ ] **Step 2:** `./gradlew testDebugUnitTest`. Expected: FAIL, unresolved references.
- [ ] **Step 3:** Implement. Write to `<file>.tmp`, then `Files.move` with `ATOMIC_MOVE` and `REPLACE_EXISTING`; `update` is `@Synchronized`.
- [ ] **Step 4:** Tests PASS. Commit.

### Task 4: Schedule logic

**Files:** Create `reminders/Schedule.kt`; Test `ScheduleTest.kt`

**Interfaces — Produces:**
- `data class Dose(val medicineId: String, val due: LocalDateTime)`
- `sealed interface Due { DoseDue(dose, at); EventDue(eventId, daysBefore, at); ExpiryDue(medicineId, daysLeft, at) }`, each with `at: LocalDateTime`
- `fun occursOn(s: Schedule, date: LocalDate): Boolean` (every-N counts from the `since` date; `end` inclusive)
- `fun doses(data: AppData, from: LocalDate, to: LocalDate): List<Dose>` (never before `since`)
- `fun nextOccurrence(e: Event, from: LocalDate): LocalDate?` (yearly 29 Feb falls on 28 Feb in other years)
- `fun dueBetween(data, after: LocalDateTime, upTo: LocalDateTime): List<Due>` (after exclusive, upTo inclusive; logged doses left out; snoozes appear as `DoseDue` at `until`; expiry at 09:00 when daysLeft is 30, 7 or 0)
- `fun catchUpStart(lastFired: LocalDateTime?, now: LocalDateTime): LocalDateTime` = now if null, else `lastFired` clamped to `[now - 12h, now]`
- `fun nextAlarm(data, now): LocalDateTime?` (strictly after now, looking 400 days ahead)

- [ ] **Step 1: Failing tests.** Shared medicine: times `[540, 1260]`, `since = "2026-01-01T14:00"`.

```kotlin
@Test fun noDoseBeforeItWasSet() =
    assertEquals(listOf(at("2026-01-01T21:00")), doses(data, day("2026-01-01"), day("2026-01-01")).map { it.due })
@Test fun nextAlarmIsNextDose() =
    assertEquals(at("2026-01-02T09:00"), nextAlarm(data, at("2026-01-01T21:00")))
@Test fun everyThirdDay() =
    assertEquals(listOf(true, false, false, true), (1..4).map { occursOn(every3, day("2026-01-0$it")) })
@Test fun weekdaysOnly() { assertTrue(occursOn(mondays, day("2026-01-05"))); assertFalse(occursOn(mondays, day("2026-01-06"))) }
@Test fun catchUpIsAtMost12Hours() =
    assertEquals(at("2026-01-04T10:00"), catchUpStart(at("2026-01-01T00:00"), at("2026-01-04T22:00")))
@Test fun clockMovedBack() = assertEquals(now, catchUpStart(now.plusDays(1), now))
@Test fun loggedDoseIsNotDueAgain() =
    assertTrue(dueBetween(logged0900, at("2026-01-02T08:00"), at("2026-01-02T10:00")).isEmpty())
@Test fun expiryNotice30DaysBefore() =
    assertEquals(at("2026-03-01T09:00"), dueBetween(expiring("2026-03-31"), at("2026-03-01T00:00"), at("2026-03-01T23:00")).single().at)
@Test fun leapDayEvent() = assertEquals(day("2027-02-28"), nextOccurrence(leapYearly, day("2027-01-01")))
```

- [ ] **Step 2:** Run tests, expect FAIL. **Step 3:** Implement. **Step 4:** Expect PASS. Commit.

### Task 5: Actions

**Files:** Create `reminders/Actions.kt`; Test `ActionsTest.kt`

**Interfaces — Produces:**
- `fun record(data, dose: Dose, status: DoseStatus, now: LocalDateTime): AppData` (one log entry per dose; TAKEN subtracts `perDose`, floor 0; changing TAKEN to SKIPPED gives it back; clears the dose's snooze; drops log older than 30 days)
- `fun snooze(data, dose: Dose, now: LocalDateTime, minutes: Long = 10): AppData`
- `fun expiryFromMonth(year: Int, month: Int): LocalDate`
- `enum ExpiryState { NONE, OK, SOON, EXPIRED }`; `fun expiryState(m: Medicine, today: LocalDate): ExpiryState` (SOON: 0 to 30 days left)
- `fun isLow(m: Medicine): Boolean` (stock not null and `<= lowStockAt`)
- `fun streak(data, today: LocalDate): Int` (days in a row, ending yesterday or today, with every scheduled dose TAKEN; days with no dose do not break it; at most 30)
- `fun cabinet(data, query: String): List<Medicine>` (case-insensitive name match; earliest expiry first, no expiry last)
- `enum TodayState { UPCOMING, DUE, MISSED, TAKEN, SKIPPED }`; `fun today(data, now): List<Pair<Dose, TodayState>>` (MISSED when over 2 hours late)

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun takenTwiceCountsOnce() =
    assertEquals(9, record(record(stock10, dose, TAKEN, now), dose, TAKEN, now).medicines.single().stock)
@Test fun undoByskippingRestoresStock() =
    assertEquals(10, record(record(stock10, dose, TAKEN, now), dose, SKIPPED, now).medicines.single().stock)
@Test fun monthMeansLastDay() = assertEquals(day("2028-02-29"), expiryFromMonth(2028, 2))
@Test fun expiryStates() {
    assertEquals(EXPIRED, expiryState(expiring("2026-01-01"), day("2026-01-02")))
    assertEquals(SOON, expiryState(expiring("2026-02-01"), day("2026-01-02")))
    assertEquals(OK, expiryState(expiring("2026-02-02"), day("2026-01-02")))
}
@Test fun cabinetSortsByExpiry() = assertEquals(listOf("soon", "later", "none"), cabinet(three, "").map { it.name })
@Test fun streakStopsAtASkippedDay() = assertEquals(2, streak(takenTakenAfterSkip, day("2026-01-04")))
@Test fun missedAfterTwoHours() =
    assertEquals(MISSED, today(data, at("2026-01-02T11:01")).first().second)
```

- [ ] **Step 2:** FAIL. **Step 3:** Implement. **Step 4:** PASS. Commit.

### Task 6: Alarms and notifications

**Files:** Create `reminders/Alarms.kt`, `Notifications.kt`, `Receivers.kt`, `app/arsenal/ArsenalApp.kt` (replaces `.Omni` as application class); Modify `AndroidManifest.xml`

**Interfaces — Produces:**
- `ArsenalApp.store: Store` (file `filesDir/arsenal.json`)
- `fun reschedule(context: Context)`: cancel, then `setAlarmClock` for `nextAlarm`; also call after every user edit
- `fun fire(context: Context)`: notify everything in `dueBetween(catchUpStart(...), now)`, save `lastFired = now`, reschedule

Permissions: `USE_EXACT_ALARM`; `SCHEDULE_EXACT_ALARM` with `maxSdkVersion="32"`; `RECEIVE_BOOT_COMPLETED`; `POST_NOTIFICATIONS` (already present). Receivers: the alarm; the actions Taken, Skip, Snooze (not exported); and `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, which call `fire`. Channels: `doses` (high importance), `events` (default), `stock` (default, also for expiry). One notification per dose, id from medicine id and due time. Text: title is the medicine name, body is dose and note. After Taken, post a low-stock notice if `isLow` turned true.

- [ ] **Step 1:** Implement.
- [ ] **Step 2:** Verify on the emulator with a temporary debug-only seed: a dose 2 minutes ahead. Expected: notification on time with three buttons; `adb shell dumpsys alarm | grep app.arsenal` shows one pending alarm.
- [ ] **Step 3:** `adb reboot` before the next seeded dose, unlock. Expected: it still fires. Remove the seed. Commit.

### Task 7: Medicine list and editor

**Files:** Create `reminders/ui/CabinetScreen.kt`, `MedicineEditor.kt`; Modify `ArsenalActivity.kt`

**Interfaces — Consumes:** `cabinet`, `expiryState`, `isLow`, `expiryFromMonth`, `Store.update`, `reschedule`.

- [ ] **Step 1:** List with search box, an Add button, and rows showing name, dose, "Exp MM/YYYY", stock, and a stamp: Expired (red), Expires soon (yellow), Low stock (sky). Empty state says how to add one.
- [ ] **Step 2:** Editor: name (required), dose, note, expiry month and year, stock, per dose, low-stock level, "Remind me" switch with times (Material time picker), repeat choice, end date. Delete asks for confirmation. Changing times or repeat sets `since = now`; editing other fields keeps it.
- [ ] **Step 3:** On first opening any reminder screen, request notification permission; if refused, show a panel saying reminders will not appear, with a button to app settings.
- [ ] **Step 4:** On the emulator: add, edit, search, delete; kill and reopen the app, data is still there. Commit.

### Task 8: Today screen and home card

**Files:** Create `reminders/ui/TodayScreen.kt`; Modify `ui/HomeScreen.kt`

- [ ] **Step 1:** Today list from `today(data, now)` with state stamps, Taken and Skip buttons, refreshed each minute; below it the streak panel and a 30-day history grouped by date. Layout follows section 03 of the mockup.
- [ ] **Step 2:** Home card: first DUE or MISSED dose, else next UPCOMING, with a Taken button; otherwise "Nothing due".
- [ ] **Step 3:** If the store is `damaged`, the home screen says the data file cannot be read and offers import.
- [ ] **Step 4:** Check on the emulator that Taken in the notification and in the app agree and stock drops once. Commit.

### Task 9: Events

**Files:** Create `reminders/ui/EventsScreen.kt`; Modify `ArsenalActivity.kt`, `ui/HomeScreen.kt`

- [ ] **Step 1:** List sorted by next occurrence showing "Today", "N days left" or "Passed". Editor: title, date, time, yearly, remind on the day / 1 day / 7 days before; delete with confirmation.
- [ ] **Step 2:** Add an Events panel to home. Verify a seeded event notifies. Commit.

### Task 10: Backup and final check

**Files:** Create `reminders/ui/BackupSection.kt` (shown at the bottom of the cabinet screen)

- [ ] **Step 1:** Export with `CreateDocument("application/json")` using `encode`. Import with `OpenDocument`: `decode`; on null show "This is not an Arsenal backup" and change nothing; otherwise confirm replacing current data, save, reschedule. A confirmed import may replace a damaged file.
- [ ] **Step 2:** Add `Store.replace(data: AppData)` for that case, with a test that it writes over a damaged file.
- [ ] **Step 3:** `./gradlew testDebugUnitTest assembleRelease`. Expected: tests pass, `BUILD SUCCESSFUL`. Add a debug signing config to `release` so it installs, and note the APK size.
- [ ] **Step 4:** Install on the user's phone (USB debugging on). Set a dose a few minutes ahead, lock the phone, confirm it arrives. Turn off battery restrictions for Arsenal if it does not. Commit.

## Later plans

Written when reached, after reading the source code in detail: **Plan 2** spin wheel (section 02 of the mockup) and password generator, using the same components; **Plan 3** document scanner (needs a newer build toolchain).
