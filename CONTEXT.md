# Arsenal context (last updated 2026-12-25)

## Project
One lightweight personal Android app ("Arsenal", first briefed as "PocketTools") replacing several small ones. Personal use only, so licences are not checked. Kotlin + Jetpack Compose, built on the Omni repo. **No app code yet**: the folder holds design files and docs only, and is not a git repo.

Tools: medicine reminders, medicine list with expiry, events/countdowns; compass, level, ruler, flashlight (Omni); spin wheel, password generator, document scanner. Random tools and calculators were removed by the user.

## Done
- Researched open-source sources and read Omni's code.
- Wrote the design spec and Plan 1 (app base, restyle, reminders).

## Pointers
- **Plan to execute:** `docs/superpowers/plans/2026-12-25-arsenal-reminders.md`
- Spec: `docs/superpowers/specs/2026-12-25-arsenal-design.md`
- Look: `MANGA_DESIGN_GUIDE.md`, `manga-design-reference.html` / `.png`
- Omni: https://github.com/FoedusProgramme/Omni (commit 0e94710)
- Plan 2 sources: https://github.com/Gosunet/wheel-cmp (archived), https://github.com/Kunzisoft/KeePassDX (password generators)
- Plan 3 source: https://github.com/pynicolas/FairScan

User decisions:
- Light theme only; every screen, Omni's included, matches the mockup.
- No database; medicine reminders stay simple.
- Reuse existing open-source code where it fits.
- MedTimer may be stripped or a small reminder written; the plan writes a small one.

Environment:
- Build with `JAVA_HOME=C:/Users/divya/Downloads/Program/jdk-19_windows-x64_bin/jdk-19.0.2` (PATH Java is 11).
- SDK in `%LOCALAPPDATA%/Android/Sdk` (android-36 installed); emulator AVD `Pixel_10_Pro_XL`.
- Android Studio is installed; the user need not use it.

## Left off
- **Waiting for the user to say "start"** before building Plan 1. Proposed method: build task by task in one session (`superpowers:executing-plans`), then one reviewer at the end. This includes downloading Space Grotesk and DM Mono from Google Fonts, Gradle libraries, and creating a local git repo (never push).
- Plans 2 (wheel, password) and 3 (scanner) are not written. Suggested after Plan 1 runs on the phone.
- Nothing has been built or run.
- Known plan gap: the spec asks for the palette accent colour on notifications, but Task 6 does not mention it.
- Phone model and Android version unknown (minimum is Android 8).

## Next
1. Get the user's go-ahead.
2. Run Plan 1 from Task 1; add the notification accent colour in Task 6.
3. At Task 10, the user enables USB debugging and tests a reminder with the phone locked.
4. Write Plan 2, then Plan 3.
