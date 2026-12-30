# Phase 13 — Subscriptions

## Features implemented
- Subscriptions with cycle (week, month, 3 months, 6 months, year), next renewal, optional account (its currency) and category, free-trial end, reminder days, status.
- Confirming a renewal records the expense (or only marks it), logs the renewal and moves to the next date from the first renewal (no month-end drift).
- Monthly (average) and yearly cost per currency; reminders before renewal and the day before a trial ends.
- Database v4 with a tested migration.

## Files
See the phase 13 commit in `git log` (each phase is one or two commits with a description of every change).

## Tests
Domain (pure Kotlin), repository (Robolectric), reminder-planner, migration and UI tests were added for this phase and run in
CI on every push together with all earlier tests, lint, the debug/release builds and the emulator tests. The totals of the
final run are in [TEST-REPORT.md](../release/TEST-REPORT.md).

## Known issues
- None known.

## Acceptance
Accepted when its tests, the full JVM suite, lint and the emulator tests pass in CI (see the test report).
