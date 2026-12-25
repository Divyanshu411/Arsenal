# Arsenal context (last updated 2026-12-25)

## Project
One lightweight personal Android app ("Arsenal") replacing several small ones. Personal use only, so licences are not checked. Kotlin + Jetpack Compose, built on Omni (https://github.com/FoedusProgramme/Omni, commit 0e94710). The user's phone is a Samsung: no alarm clock or other apps it already ships with.

## Done
Plan 1 is built on branch `arsenal` (local git, never push): manga restyle, grid home, medicine (tablet/pill/liquid) and event reminders, backup, compass/level/ruler/flashlight, release APK. Tested on the emulator only.

## Pointers
- Spec: `docs/superpowers/specs/2026-12-25-arsenal-design.md`
- Plan 1 (done): `docs/superpowers/plans/2026-12-25-arsenal-reminders.md`
- Look: `MANGA_DESIGN_GUIDE.md`, `manga-design-reference.html` / `.png`
- APK: `app/build/outputs/apk/release/app-release.apk`
- **Plan 2 (next, not built):** `docs/superpowers/plans/2026-12-25-arsenal-remaining-tools.md`: spin wheel, password generator, document scanner. Ask before the scanner part (the Samsung camera already scans).
- Plan 2 sources: https://github.com/Gosunet/wheel-cmp (archived), https://github.com/Kunzisoft/KeePassDX
- Plan 3 source: https://github.com/pynicolas/FairScan

## Environment
- `JAVA_HOME=C:/Users/divya/.jdks/openjdk-19.0.2`; SDK in `%LOCALAPPDATA%/Android/Sdk`; emulator AVD `Pixel_10_Pro_XL`.
- `./gradlew testDebugUnitTest assembleRelease`

## Next
1. The user installs on the phone (USB debugging), tests a reminder with the phone locked, and sets Arsenal to "Never sleeping apps" in Samsung battery settings.
2. Ask whether to drop the flashlight (Samsung has one) and the planned scanner (Samsung camera scans).
3. Execute Plan 2: Tasks 1-3 (wheel, password), then 4-6 (scanner) if the user wants it.

## Open minor issues (from the final review)
- A damaged data file stops reminders without a notification.
- Saves are not forced to disk; a full disk would crash and leave no next alarm.
- Nothing is scheduled if the only item is over 400 days away.
- Tapping a notification can open a second copy of the screen.
- Deleting a medicine leaves its notification up.
- A last day in the past is accepted without a warning.
- A snooze ending over 2 hours late shows "Missed" as it rings.
- A blocked "Medicine doses" notification channel is not detected.
- History lists only marked doses, not missed ones.
