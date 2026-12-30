# Phase 16 — Home and shopping

## Features implemented
- Shopping lists with items, quantity, optional price, ticks, favorites for quick adding, totals per currency.
- Record ticked items as one expense in a chosen account; bought items removed, favorites kept.
- Chores (daily, weekly, monthly × interval) shared in turns among family members, missed occurrences skipped, history, reminder naming whose turn it is.
- Database v7 with a tested migration and a full 1 → 7 upgrade test.

## Files
See the phase 16 commit in `git log` (each phase is one or two commits with a description of every change).

## Tests
Domain (pure Kotlin), repository (Robolectric), reminder-planner, migration and UI tests were added for this phase and run in
CI on every push together with all earlier tests, lint, the debug/release builds and the emulator tests. The totals of the
final run are in [TEST-REPORT.md](../release/TEST-REPORT.md).

## Known issues
- None known.

## Acceptance
Accepted when its tests, the full JVM suite, lint and the emulator tests pass in CI (see the test report).
