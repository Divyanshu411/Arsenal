# Arsenal Plan 2: Spin Wheel, Password Generator, Document Scanner

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the three tools Plan 1 did not cover, reusing open-source code.

**Architecture:** Wheel and password generator are new screens in `:app`, built around copied logic. The scanner is FairScan itself, brought in as two library modules with its own activity. All three open from the Tools screen.

**Tech Stack:** As Plan 1, plus `me.gosimple:nbvcxz:1.5.1`. Part C upgrades the toolchain (Task 4).

**Spec:** `docs/superpowers/specs/2026-12-25-arsenal-design.md` (read `CONTEXT.md` first)

**Status of Plan 1:** built on branch `arsenal`. Do not redo it.

## Parts

Each part works on its own. Build in this order.

| Part | Tool | Tasks | Size |
|---|---|---|---|
| A | Spin the wheel | 1 | Small |
| B | Password generator | 2, 3 | Small |
| C | Document scanner | 4, 5, 6 | Large. **Ask the user before starting it**: their Samsung camera already scans, and they asked for nothing the phone already has. |

## Sources

Clone into a scratch folder, never into the project root.

| Tool | Repository | Use |
|---|---|---|
| Wheel | https://github.com/Gosunet/wheel-cmp (archived) | `composeApp/src/commonMain/kotlin/org/gosunet/wheel/{SpinWheel,SpinWheelSlice,SpinWheelState}.kt` |
| Password | https://github.com/Kunzisoft/KeePassDX | `app/src/main/java/com/kunzisoft/keepass/password/{PasswordGenerator,PassphraseGenerator}.kt` |
| Scanner | https://github.com/pynicolas/FairScan at `a6f0a07` | `app/` and `imageprocessing/` |

## Global Constraints

- Plan 1's constraints still hold: minSdk 26, applicationId `app.arsenal`, namespace `uk.akane.omni`, new code in `app.arsenal`, light theme only, no database, no DI or navigation library in our code.
- Our own screens use `ui/Components.kt` and `ui/Theme.kt`; follow `manga-design-reference.html`.
- Large imported projects (FairScan) keep their own look. Only force light theme.
- Home keeps its two rows. New tools go in `ToolsScreen`; update the Tools tile's icons and line.
- New screens are added to `Screen` in `ArsenalActivity.kt`, including `key` and `of`.
- `JAVA_HOME=C:/Users/divya/.jdks/openjdk-19.0.2`; check with `./gradlew testDebugUnitTest assembleRelease`.
- Every commit ends with the attribution line given in that session. Never push.

## Review Focus

1. Wheel stops on a different slice from the announced winner (Task 1).
2. Excluding characters leaves nothing to pick from: a message, no crash (Task 2).
3. A passphrase word with a hyphen (`t-shirt`) changes the word count (Task 2).
4. A generated password is stored or shown on the clipboard preview (Task 3).
5. The toolchain upgrade breaks reminders in the release build (Task 4).

---

### Task 1: Spin the wheel

**Files:** Create `app/arsenal/wheel/{Wheel,WheelScreen,WheelCanvas}.kt`, `app/src/test/java/app/arsenal/wheel/WheelTest.kt`; Modify `reminders/Model.kt`, `ui/HomeScreen.kt`, `ArsenalActivity.kt`

**Interfaces — Produces:**
- `@Serializable data class Wheel(val id: String, val name: String, val options: List<String>)`; `AppData.wheels: List<Wheel> = emptyList()` (so saving and backup already cover it)
- `fun pickIndex(count: Int, random: Random = SecureRandom()): Int`
- `fun targetRotation(current: Float, index: Int, count: Int, turns: Int, jitter: Float): Float` (`jitter` in -0.45..0.45 of a slice)
- `fun indexAt(rotation: Float, count: Int): Int` (slice under the top pointer)

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun stopsOnThePickedSlice() {
    for (n in 2..20) for (i in 0 until n) for (j in listOf(-0.45f, 0f, 0.45f))
        assertEquals(i, indexAt(targetRotation(1234.5f, i, n, 3, j), n))
}
@Test fun alwaysTurnsForward() = assertTrue(targetRotation(1234.5f, 0, 6, 3, 0f) >= 1234.5f + 3 * 360f)
@Test fun oldBackupHasNoWheels() = assertTrue(decode("""{"version":1}""")!!.wheels.isEmpty())
```

- [ ] **Step 2:** Run, expect FAIL.
- [ ] **Step 3:** Implement. Take the rotation formula from `SpinWheelState.stoppingWheel` and `getDegreeFromSectionWithRandom`, and the arc drawing from `SpinWheelSlice`. Drop its image resources, gradients, endless spin and immutable-collections dependency. Draw ink outlines, a pointer and hub in Canvas; slice colours cycle red, yellow, sky, leaf, surface.
- [ ] **Step 4:** Tests PASS.
- [ ] **Step 5:** Screen (section 02 of the mockup): saved wheels as chips, new / rename / delete (confirm), add and remove options (2 to 20, blanks ignored), names on the slices and in a list, Spin button, "Last pick" panel. Pick the winner first, then animate 4 seconds to it. Disable spin and editing while turning.
- [ ] **Step 6:** Add to Tools. On the emulator: spin several times, pointer matches the panel; reopen the app, wheels are still there. Commit.

### Task 2: Password and passphrase logic

**Files:** Create `app/arsenal/password/{PasswordGenerator,PassphraseGenerator}.kt`, `app/src/test/java/app/arsenal/password/GeneratorTest.kt`; Modify `gradle/libs.versions.toml`, `app/build.gradle.kts`

**Interfaces — Produces:** KeePassDX's `generatePassword(...)` and `generatePassphrase(wordCount, wordSeparator, wordCase): CharArray` with unchanged parameters; neither class takes a constructor argument.

- [ ] **Step 1:** Copy both files. Remove `Resources`, `R`, Android colour and span code and the `kunzisoft` import; write the error texts in English. In `PassphraseGenerator` set `TEMP_SPLIT = " "` (the word list has hyphenated words).
- [ ] **Step 2: Failing tests** (`gen(...)` is a test helper with named defaults)

```kotlin
@Test fun hasOneOfEachChosenKind() = repeat(200) {
    val p = String(gen(length = 8, upper = true, lower = true, digits = true, atLeastOne = true))
    assertTrue(p.length == 8 && p.any(Char::isUpperCase) && p.any(Char::isLowerCase) && p.any(Char::isDigit))
}
@Test(expected = IllegalArgumentException::class)
fun everythingExcludedIsAnError() { gen(digits = true, ignore = "0123456789") }
@Test fun wordCountSurvivesCaseChange() = repeat(500) {
    val s = String(PassphraseGenerator().generatePassphrase(5, "|", WordCase.TITLE_CASE))
    assertEquals(5, s.split("|").size)
}
```

- [ ] **Step 3:** Run; `everythingExcludedIsAnError` fails with an index error. Throw `IllegalArgumentException` when no characters are left to choose from.
- [ ] **Step 4:** Tests PASS. Commit.

### Task 3: Password screen

**Files:** Create `app/arsenal/password/PasswordScreen.kt`; Modify `ui/HomeScreen.kt`, `ArsenalActivity.kt`

- [ ] **Step 1:** Two chips, Password and Passphrase. Password: length 8 to 64 (default 16), upper, lower, digits, symbols, skip look-alikes (all on). Passphrase: 3 to 10 words (default 5), separator, case. Result in DM Mono, New and Copy buttons; errors shown in a panel.
- [ ] **Step 2:** Save only the options (SharedPreferences). Hold the result in `remember`, never `rememberSaveable`. Mark the clip with `android.content.extra.IS_SENSITIVE`.
- [ ] **Step 3:** `assembleRelease`, install, generate a passphrase in the release build (R8 must keep the word list; add a keep rule if it crashes). Copy and check the preview is hidden. Commit.

### Task 4: Upgrade the toolchain

**Files:** `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, `app/build.gradle.kts`, `build.gradle.kts`, `gradle.properties`

Values (FairScan's): AGP 9.5.1, Kotlin 2.4.21, Gradle 9.8.2, compileSdk 37, Compose BOM 2026.09.00, activity 1.13.0, serialization 1.12.0. targetSdk stays 36.

- [ ] **Step 1:** Apply. AGP 9 has Kotlin built in: remove the `kotlin-android` plugin and replace `kotlinOptions` with `kotlin { compilerOptions }`. Remove build flags and the `PackageAndroidArtifact` workaround if the build rejects them.
- [ ] **Step 2:** `./gradlew testDebugUnitTest assembleRelease`. Expected: all pass.
- [ ] **Step 3:** Install the release build; check each screen, a medicine reminder a few minutes ahead, and the compass tile. Commit.

### Task 5: Bring FairScan in

**Files:** Create modules `scanner/` (from FairScan `app/`) and `imageprocessing/`; Modify `settings.gradle.kts` (add both and the JitPack repository), `app/build.gradle.kts`, `ArsenalApp.kt`

- [ ] **Step 1:** Copy the two modules with sources, resources and ProGuard rules; skip `evaluation`. Merge FairScan's version catalogue entries.
- [ ] **Step 2:** Make `scanner` an Android library (namespace `org.fairscan.app`): drop application ID, version code, signing and ABI splits; keep the model download task; add `buildConfigField` `VERSION_NAME = "2.5.0"`; ProGuard rules become consumer rules.
- [ ] **Step 3:** Delete the About and Libraries screens, their menu entry and the aboutlibraries plugin and dependency. Delete `FairScanApp` (keep `AppContainerHolder`); call `AppContainerHolder.init(this)` in `ArsenalApp.onCreate`.
- [ ] **Step 4:** Library manifest: no `application` attributes, `MainActivity` not exported and without intent filters; keep the FileProvider and camera permission.
- [ ] **Step 5:** ABI filters: `arm64-v8a` in release, plus `x86_64` in debug.
- [ ] **Step 6:** Start it with `adb shell am start` or a temporary button. Expected: scan a page, adjust corners, save a PDF, run OCR after downloading a language. Commit.

### Task 6: Open the scanner from Arsenal

**Files:** Modify `scanner/.../ui/theme/Theme.kt` (one line), `app/.../ui/HomeScreen.kt`, `ArsenalActivity.kt`

**Keep FairScan's look.** Do not restyle its colours, fonts, buttons, dialogs or layouts.

- [ ] **Step 1:** Set `darkTheme` to default to `false`, so it stays light like the rest of the app. Change nothing else in its theme or screens.
- [ ] **Step 2:** Add a Scanner tile to Arsenal's Tools screen (manga style, drawn icon) that starts `org.fairscan.app.MainActivity`.
- [ ] **Step 3:** On the user's phone: scan, export, OCR, then confirm a reminder still arrives. Note the APK size (3.4 MB before the scanner). Commit.

## Not in this plan

The open minor reminder issues listed in `CONTEXT.md`.
