# Phase 15 — Family and occasions

## Features implemented
- Family members (relation, birth date, notes) with automatic birthdays and age.
- Anniversaries and occasions (yearly or one-time, optional member, reminder days, budget); 29 February kept on the 28th in other years.
- “Coming up” for 60 days; reminders N days before and on the day; gift ideas with prices and budget comparison.
- Members linkable to their documents through the existing link system.
- Database v6 with a tested migration.

## Files
See the phase 15 commit in `git log` (each phase is one or two commits with a description of every change).

## Tests
Domain (pure Kotlin), repository (Robolectric), reminder-planner, migration and UI tests were added for this phase and run in
CI on every push together with all earlier tests, lint, the debug/release builds and the emulator tests. The totals of the
final run are in [TEST-REPORT.md](../release/TEST-REPORT.md).

## Known issues
- None known.

## Acceptance
Accepted when its tests, the full JVM suite, lint and the emulator tests pass in CI (see the test report).
