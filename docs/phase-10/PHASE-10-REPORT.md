# Phase 10 — Final Release · Completion Report

## Deliverables
| Item | Location |
|------|----------|
| Android Studio / Gradle project | `namaa/` (open the folder in Android Studio) |
| Release APK (R8, signed with the development key) | built by `./gradlew :app:assembleRelease`; also produced by CI (artifact `namaa-apks`) and handed over as `namaa-1.0.0-release.apk` |
| Release AAB | `./gradlew :app:bundleRelease` → `app/build/outputs/bundle/release/app-release.aab` |
| Database documentation | [release/DATABASE.md](../release/DATABASE.md), [phase-0/03-database-schema.md](../phase-0/03-database-schema.md) |
| Technical architecture | [release/ARCHITECTURE.md](../release/ARCHITECTURE.md), [phase-0/02-architecture.md](../phase-0/02-architecture.md) |
| Test reports | [release/TEST-REPORT.md](../release/TEST-REPORT.md), `phase-1` … `phase-9` reports |
| User guide (Arabic / English) | [release/USER-GUIDE-AR.md](../release/USER-GUIDE-AR.md), [release/USER-GUIDE-EN.md](../release/USER-GUIDE-EN.md) |
| Version and release notes | [release/RELEASE-NOTES-1.0.0.md](../release/RELEASE-NOTES-1.0.0.md) |
| Build and installation instructions | [release/BUILD-AND-INSTALL.md](../release/BUILD-AND-INSTALL.md), [README](../../README.md) |

## Release identity
NAMAA | نماء · Personal Life Center · version 1.0.0 (versionCode 1) · first release 2026 · developed by Mohammed Ali Hamad · Sfary Technology ·
package `com.sfary.namaa` · minSdk 26 · targetSdk 36.

## Owner actions before public distribution
1. Create a private release key and rebuild (the delivered APK uses the development key).
2. Install on two or three physical phones (different manufacturers) and run the manual checklist in the test report.
3. Publish a privacy-policy URL if distributing through a store, and add it to the About screen.
