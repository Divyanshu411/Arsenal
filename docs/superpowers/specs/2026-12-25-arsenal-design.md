# Arsenal design

## Intent
One lightweight personal Android app that replaces several small ones. Personal use only, not published.

## Tools

| Tool | Source | Plan |
|---|---|---|
| Reminders (medicines, medicine list with expiry, events) | New, small | 1 |
| Compass, level, ruler, flashlight | Omni, restyled | 1 |
| Spin the wheel | wheel-cmp | 2 |
| Password generator | KeePassDX generators | 2 |
| Document scanner | FairScan | 3 |

Random tools and calculators are out.

## Home screen (changed 2026-12-25, during the build)
The quote card, then a grid of at most two rows with a drawn icon per feature:
- Row 1: **Medicine** (today's doses, list, history and backup inside; the dose due now and its Taken button on the tile) and **Events** (next event with its icon).
- Row 2: **Tools** (compass, level, ruler, flashlight), full width.

Medicine has a form (tablet, pill or liquid) with its own icon; amounts and stock are counted in that unit (ml for liquids). An event has an icon picked from a fixed set.

The phone is a Samsung: no alarm clock or other apps it already ships with.

## Non-goals
Database, accounts, cloud sync, multiple people, drug information, barcode scanning, home screen widgets, full-screen alarm.

## Constraints
- Reuse existing code where it fits. Licences are not checked (personal use).
- Built on the Omni repository (commit 0e94710). Its sensor screens keep their logic and XML layouts but are restyled.
- **Light theme only.** Night and Nord are out.
- Every screen, including Omni's tools, settings, dialogs and notifications' accent colour, follows `MANGA_DESIGN_GUIDE.md` and `manga-design-reference.html`. New screens are Jetpack Compose. Exception: large imported projects (FairScan) keep their own look, in light theme.
- Fonts Space Grotesk and DM Mono are bundled in the app.
- No database: one JSON file in app storage.
- Works offline. Minimum Android 8 (API 26).

## Approaches
- **Strip down MedTimer:** has stock, history and widgets, but is built around a database and dependency injection. Rejected: the user wants it simple.
- **New small reminder feature (chosen):** one JSON file and one alarm. One feature serves medicines and events.
- Base: Omni with a new Compose home screen that opens Omni's tools in their existing activity (chosen), rather than a fresh project or rebuilding the sensor screens.

## Reminders behaviour

**Medicine list (cabinet).** Every medicine at home, with or without reminders: name, dose text, note (such as "after food"), expiry, stock, amount per dose. Expiry is entered as month and year, as printed on the pack, and means the last day of that month. The list can be searched and is sorted by expiry. Each row shows Expired, Expires soon (30 days or less) or Low stock.

**Reminder times.** Any number of times a day; every day, chosen weekdays, or every N days; optional end date.

**Notification.** Taken, Skip, Snooze 10 minutes. Taken lowers the stock.

**Today.** Today's doses as Upcoming, Due, Taken, Skipped or Missed (2 hours late). A dose can be marked from here. History is kept for 30 days.

**Alerts.** At 09:00, a notice 30 days and 7 days before expiry and on the expiry date. A notice when stock reaches the low level (default 5).

**Streak.** Days in a row with every dose taken, shown as in the mockup.

**Events.** Title, date, time (default 09:00), repeats yearly or not, remind on the day and/or days before. Shows days left.

**Backup.** Export and import the JSON file. This matters because it is the only copy.

**Reliability.** Reminders are set again after restart, app update, clock or time zone change. After the phone was off, only doses from the last 12 hours are announced. A damaged data file is never overwritten.

**Known limit.** After a restart, nothing fires until the phone is unlocked once.

## My calls (change any)
App name Arsenal. One Gradle module.

## Build order
Shared look first (colours, type, components), then each feature with its logic tested first and its screen built from those components. No separate design pass at the end.
