# Phase 12 — Adhkar

## Features implemented
- Morning (24) and evening (22) adhkar from Hisn al-Muslim with per-item counting, daily progress, completion message, start over.
- Tasbeeh counter: 16 built-in dhikrs (including the requested istighfar forms, the Ibrahimi prayer, tasbih, tahmid, tahlil, takbir and *subhan Allah wa bihamdih, subhan Allah al-azim*) and custom dhikrs; targets 10/33/100/1000 or any number; tap anywhere; vibration (switchable); undo; start over; screen kept on; completion screen “أتممتَ الوِرد، والحمد لله” with Start over / Continue.
- Daily, monthly and yearly goals with progress, streak and optional reminder; totals for today, month and year.
- Reminders for morning and evening (skipped once completed) and daily goals (skipped once met).
- Database v3 with a tested migration seeding the built-in dhikrs. Texts exported for review: `docs/adhkar/ADHKAR-TEXTS.md`.

## Files
See the phase 12 commit in `git log` (each phase is one or two commits with a description of every change).

## Tests
Domain (pure Kotlin), repository (Robolectric), reminder-planner, migration and UI tests were added for this phase and run in
CI on every push together with all earlier tests, lint, the debug/release builds and the emulator tests. The totals of the
final run are in [TEST-REPORT.md](../release/TEST-REPORT.md).

## Known issues
- The adhkar texts must be reviewed against a printed source before publishing (written without diacritics on purpose).

## Acceptance
Accepted when its tests, the full JVM suite, lint and the emulator tests pass in CI (see the test report).
