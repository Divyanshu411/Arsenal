# Arsenal context (last updated 2026-12-28)

## Project
Personal Android app replacing several small ones (licences not checked). Kotlin + Compose, built on Omni (commit 0e94710, remote `upstream`). `origin`: https://github.com/Divyanshu411/Arsenal (public); pass `-R Divyanshu411/Arsenal` to `gh`. The user's phone is a Samsung: don't add what it already ships (alarm clock etc.).
Modules: `app`, `design` (theme, controls, `ic_ui_*`), `scanner` + `imageprocessing` (FairScan), `torrent` (LibreTorrent, keeps its own look).

## Done
- Home tile grid (hold to move); main tile cycles through Days Matter events.
- Medicine (Today, Storage, Calendar), events as two-column cards, backup, compass/level/ruler/flashlight, wheel (with spin stats), password, scanner, torrent.
- Dark/light option in Arsenal settings.
- Releases and in-app updater (`app/arsenal/update/`): asks before installing; background only notifies.
- Widgets (`app/.../widget/`, bitmaps drawn in `Painter.kt`):
  - Events list (the user likes it; keep as is).
  - Medicine: scrolling list of every dose still to take, with "Taken" buttons.
  - Countdown: user picks the event (`PickEventActivity`, on placement or title tap); default nearest.

## Pointers
- Look rules: manga style, icons on buttons, no helper text, `Arsenal.gap` spacing, **no on-screen Back buttons**.
- Commits: as Divyanshu <divyanshukadyan411@gmail.com>, never mention or co-author Claude.
- Work on `dev`, merge to `main` by PR (rebase merge, then realign `dev` on `origin/main`). Use plain git commands.
- Push to `main` releases `v<100 + run>` "Arsenal 2.<run>" (`release.yml`; `**.md`, `docs/**` don't trigger). Don't wait for or watch it. Secret `SIGNING_KEYSTORE` is this PC's debug keystore; keep it.
- `spin-the-wheel.html` is the user's file: leave untracked.
- Never commit the user's Days Matter data (events, pictures, `.idmbaks` backup). Backup import was dropped.
- Spec, plans (`docs/superpowers/`) and `MANGA_DESIGN_GUIDE.md` are git-ignored.
- `JAVA_HOME=C:/Users/divya/.jdks/openjdk-19.0.2`; SDK `%LOCALAPPDATA%/Android/Sdk`; AVD `Pixel_10_Pro_XL` (start with `-no-snapshot-save`).
- `./gradlew :app:testDebugUnitTest :app:assembleDebug -PemulatorAbi=x86_64` (default APK is arm64 only).
- Test updates with release builds: `-PbuildNumber=N -PupdateUrl=http://10.0.2.2:8765/latest.json`.
- Local builds are code 5, so can't install over a release.
- On the emulator, the release app `app.arsenal` and `app.arsenal.debug` widgets are easy to confuse.
- Local `backup-with-omni` holds pre-rewrite history (never push).

## Left off
The new widgets were merged ([PR #6](https://github.com/Divyanshu411/Arsenal/pull/6), a9641fc), triggering a release; its result wasn't checked. `dev` and `main` were in step. This `CONTEXT.md` is uncommitted.

Not verified:
- Widgets and corners on the Samsung launcher; new widgets in dark mode and the Android 11-and-older fallback.
- Confirming the system "Update this app?" prompt through to install; the background "Tap to update" notification.
- A real torrent download, background downloading, RSS.
- Scanner OCR, save, share since restyle.
- Reminder with phone locked; compass tile; password clipboard preview.
- Home medicine tile with a dose due; narrow (360dp) screens.
- Wheel rename/delete, 50 options, landscape.

## Next
1. User updates the phone, drags any existing medicine widget taller, and tries the widgets.
2. Confirm the install prompt appears during that update.
3. Set Arsenal to "Never sleeping apps" in Samsung battery settings (not confirmed done).
4. Ask whether to remove the settings buttons on level, ruler and flashlight.
