# Arsenal

One Android app for everyday tools: medicine and event reminders, spin the wheel, passwords,
compass, level, ruler, flashlight, document scanner and torrent downloads. Android 8+, arm64.

## Install
Download `arsenal.apk` from the [latest release](https://github.com/Divyanshu411/Arsenal/releases/latest).
The app then updates itself from new releases; Android asks you to confirm the first update.
This needs the repository to be public.

## Releasing
Every push to `main` builds and publishes a new release.

Once, add the signing key as the repository secret `SIGNING_KEYSTORE`
(Settings, Secrets and variables, Actions). This copies it to the clipboard:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.android\debug.keystore")) | Set-Clipboard
```

Keep a copy of that file: without it, installed apps cannot be updated.

## Building
`./gradlew assembleRelease` (add `-PemulatorAbi=x86_64` for an emulator).

## Built on
[Omni](https://github.com/FoedusProgramme/Omni), [FairScan](https://github.com/pynicolas/FairScan),
[LibreTorrent](https://github.com/proninyaroslav/libretorrent) and
[KeePassDX](https://github.com/Kunzisoft/KeePassDX). Licensed under the [GPL-3.0](LICENSE).
