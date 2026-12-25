# Arsenal context (last updated 2026-12-25)

## Project
One lightweight personal Android app ("Arsenal") replacing several small ones. Personal use only, so licences are not checked. Kotlin + Jetpack Compose, built on Omni (https://github.com/FoedusProgramme/Omni, commit 0e94710). The user's phone is a Samsung: no alarm clock or other apps it already ships with.

## Done
Plans 1 and 2 are built on branch `main`, pushed to https://github.com/Divyanshu411/Arsenal (`upstream` is Omni). Tested on the emulator only.
- Home: every tool is a tile in one grid; hold a tile to move it (order kept in SharedPreferences "home").
- Look rules: icons on buttons (`ic_ui_*`), no helper text, `Arsenal.gap`/`tight` spacing; no on-screen Back button anywhere in Arsenal or the scanner, forms included (system back gesture).
- Medicine and event reminders, backup, compass/level/ruler/flashlight, manga look.
- Wheel: tap it to spin (no button); per-option colours, background takes the winning colour; sliders for repeats, text size, spin length, speed; 50 options, 100 slices.
- Password generator (from KeePassDX); passphrases removed at the user's request.
- Medicine tabs: Today, Storage, Calendar. Storage only tracks what is owned (purpose, expiry, packets, stock); "Add reminder" on Today picks a stored medicine and sets amount and times (`ReminderEditor`). "Mark finished" hides a medicine and stops its reminder; Restore brings it back. Forms include sachet.
- Calendar: month view of taken, missed, skipped and scheduled doses; past and today can be marked; what was taken is kept two years. Unmarked doses vanish from past days if that reminder is removed or retimed.
- Home has a floating settings button (version, author "Divine"). The compass, level, ruler and flashlight settings no longer have an About section or a back arrow.
- Scanner: FairScan 2.5.0 in modules `scanner/` and `imageprocessing/`, wears Arsenal's look (theme and controls from module `design/`), light only.
- Torrent: LibreTorrent 4.1.1 in module `torrent/`, keeps its own look (user's choice), light only, so its theme setting does nothing. Its crash reporter and launcher entry were removed; `TorrentApp.init` runs from `ArsenalApp`. It opens magnet links and `.torrent` files.
- AGP 9.5, Kotlin 2.4, compileSdk 37. Release APK about 36 MB (4 MB without the scanner and torrent).

## Releases
- Push to `main` runs `.github/workflows/release.yml`: versionCode 100 + run number, release `v<code>`. A local build is code 5, so it cannot install over a released one.
- Needs the repo secret `SIGNING_KEYSTORE` (the debug keystore) and a public repo (the app reads releases without a token).
- App side: `app/arsenal/update/`, checks every 6 h; offers a notification while in use, installs otherwise. Test with `-PupdateUrl=...`.

## Pointers
- The spec, plans and design guide are on this PC only (git ignores them).
- Spec: `docs/superpowers/specs/2026-12-25-arsenal-design.md`
- Plans: `docs/superpowers/plans/`
- Look: `MANGA_DESIGN_GUIDE.md`, `manga-design-reference.html` / `.png`
- APK: `app/build/outputs/apk/release/app-release.apk` (arm64 only)
- LibreTorrent source: https://github.com/proninyaroslav/libretorrent at 0dffe56
- FairScan source: https://github.com/pynicolas/FairScan at a6f0a07

## Environment
- `JAVA_HOME=C:/Users/divya/.jdks/openjdk-19.0.2`; SDK in `%LOCALAPPDATA%/Android/Sdk`; emulator AVD `Pixel_10_Pro_XL`.
- `./gradlew testDebugUnitTest assembleRelease`
- On the emulator add `-PemulatorAbi=x86_64`, or the release build has no native libraries for it.
- The first build downloads the scanner's segmentation model from GitHub.

## Next
1. The user installs on the phone (USB debugging) and tests: a reminder with the phone locked, a camera scan, text recognition, the compass Quick Settings tile.
2. Set Arsenal to "Never sleeping apps" in Samsung battery settings.

## Not verified
- Updates: tried on the emulator up to Android's "allow installs" prompt; the workflow has not run, silent second update untried.
- Torrent: a real download (only the list, settings and the Add torrent screen for a made-up magnet were tried), background downloading, RSS.
- Home medicine tile with a dose due (restyled, not seen on screen).
- Scanner: OCR, save and share since the restyle (capture, corners, export and settings screens were tried on the emulator).
- Password copy: that the clipboard preview hides it.
- Wheel: speed/duration sliders by eye, wheel rename/delete, 50 options, landscape.
- Storage on a narrow (360dp) screen; finishing a medicine that has reminders (unit tests only).
