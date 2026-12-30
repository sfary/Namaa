# Phase 17 — Integration and release

## Features implemented
- Dashboard cards for adhkar, medications, subscriptions, family and home (each can be hidden or reordered).
- More menu entries, notification settings switches and channels for every new module.
- Privacy policy (in-app and website) lists the new kinds of data, all kept on the device; About description updated.
- User guides (Arabic, English), release notes, database and architecture documents, Play Console guide (Health apps declaration, religious content) updated.

## Files
See the phase 17 commit in `git log` (each phase is one or two commits with a description of every change).

## Tests
Domain (pure Kotlin), repository (Robolectric), reminder-planner, migration and UI tests were added for this phase and run in
CI on every push together with all earlier tests, lint, the debug/release builds and the emulator tests. The totals of the
final run are in [TEST-REPORT.md](../release/TEST-REPORT.md).

## Known issues
- Not yet tested on physical phones; signing with the owner's upload key is still to be done before publishing.

## Acceptance
Accepted when its tests, the full JVM suite, lint and the emulator tests pass in CI (see the test report).
