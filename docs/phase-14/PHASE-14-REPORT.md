# Phase 14 — Medications (reminders and home stock only)

## Features implemented
- Medicines with dose, units per dose, daily times, every day or chosen weekdays, dates, “for whom”, notes.
- Dose reminders with a **Taken** button on the notification; today's doses with taken / skipped / undo.
- Optional home stock: taken doses come off the stock (never below zero), add stock, days left, daily low-stock alert.
- No measurements, health profile or records; no new permissions; a note says it is not medical advice.
- Database v5 with a tested migration.

## Files
See the phase 14 commit in `git log` (each phase is one or two commits with a description of every change).

## Tests
Domain (pure Kotlin), repository (Robolectric), reminder-planner, migration and UI tests were added for this phase and run in
CI on every push together with all earlier tests, lint, the debug/release builds and the emulator tests. The totals of the
final run are in [TEST-REPORT.md](../release/TEST-REPORT.md).

## Known issues
- Play Console's Health apps declaration must be filled (a declaration, not an approval).

## Acceptance
Accepted when its tests, the full JVM suite, lint and the emulator tests pass in CI (see the test report).
