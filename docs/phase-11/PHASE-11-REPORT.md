# Phase 11 — Identity: Tadbeer Life

## Features implemented
- App renamed to **تدبير حياتي / Tadbeer Life** in every user-visible string (Arabic and English).
- New helm icon: adaptive launcher icon on navy (with a monochrome layer for themed icons), in-app logo, notification icon.
- `applicationId` → `io.github.sfary.tadbeer`; the Kotlin namespace `com.sfary.namaa` and internal identifiers are unchanged (users never see them).
- Company removed (personal developer account): About shows the developer only; copyright © 2026 Mohammed Ali Hamad; privacy policy names the independent developer.
- Backup files `.tadbeerbak` (format unchanged, older `.namaabak` files still restore); export file names renamed; privacy website updated.

## Files
See the phase 11 commit in `git log` (each phase is one or two commits with a description of every change).

## Tests
Domain (pure Kotlin), repository (Robolectric), reminder-planner, migration and UI tests were added for this phase and run in
CI on every push together with all earlier tests, lint, the debug/release builds and the emulator tests. The totals of the
final run are in [TEST-REPORT.md](../release/TEST-REPORT.md).

## Known issues
- A general rename also rewrote the GitHub Pages URL inside the app; the tightened `PrivacyPolicyScreenTest` caught it and it was fixed.
- The repository and the privacy page URL keep the name *Namaa* until the owner renames the repository on GitHub.

## Acceptance
Accepted when its tests, the full JVM suite, lint and the emulator tests pass in CI (see the test report).
