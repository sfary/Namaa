# 06 — Development Plan, Test Strategy and Risks

## Repository placement
The Namaa project lives in `namaa/` at the root of this repository, separate from the existing Saydalia (.NET) solution, which is left untouched. It can be moved to its own repository later without changes (it has its own Gradle wrapper and settings).

## Phases
| Phase | Scope | Exit criteria |
|-------|-------|---------------|
| 0 | This document set | Internal consistency checks in 00-INDEX pass |
| 1 | Gradle project, `:core:domain`, Room + SQLCipher + migrations scaffolding, DataStore settings, theme, localization (ar/en), navigation shell with all top-level destinations, settings (language/theme), About screen, CI workflow | assembleDebug + unit tests + Robolectric tests green; instrumented smoke tests green on CI emulator: AT-001, 002, 004, 014, 015, 022, 023, 024 |
| 2 | Notes & knowledge, attachments store, links | AT-003, AT-004 (notes) |
| 3 | Personal finance | AT-005..AT-008 with independent hand-computed cases |
| 4 | Goals, tasks, habits | AT-009..AT-011 |
| 5 | Calendar, reminder planner, alarms, notifications, boot/time receivers | AT-012, AT-013 |
| 6 | Projects, documents, assets | AT-016 |
| 7 | Dashboard (customizable) + reports + reviews | AT-021 |
| 8 | App lock, PIN, biometric, FLAG_SECURE, backup/restore, export | AT-017..AT-019 |
| 9 | Integration, regression, large-dataset performance, release build (R8) | AT-020, full suite green |
| 10 | Release APK/AAB, docs (user guides AR/EN, DB doc, test report, release notes) | Deliverables present |

Each phase ends with `namaa/docs/phase-N/PHASE-N-REPORT.md` containing the required completion report and raw test output.

## Test strategy
| Level | Tooling | Runs where |
|-------|---------|-----------|
| Domain unit tests | JUnit4 on `:core:domain` | local + CI |
| Data tests (DAO SQL, repositories, migrations) | Robolectric + Room in-memory (framework SQLite) | local + CI |
| ViewModel tests | kotlinx-coroutines-test + fake/in-memory repositories | local + CI |
| Compose UI tests | Robolectric Compose (JVM) for screens; `androidTest` for end-to-end | local (JVM) + CI emulator |
| Instrumented tests | AndroidX Test on emulator API 34 (SQLCipher, Keystore, alarms, notifications, locale) | CI emulator (KVM) |
| Manual | Install APK on device/emulator, scripted checklist in each phase report | where a device is available |

Financial tests are written from hand-computed expectations (amounts chosen so mistakes show), never from the code's own output.

## Environment constraints (honest statement)
The development container has no Android SDK, no KVM (no hardware-accelerated emulator) and, initially, no access to `dl.google.com` (Android SDK, Google Maven). Mitigations:
1. Pure business logic lives in `:core:domain`, which builds and tests with only Maven Central.
2. Access to `dl.google.com` is requested so the SDK and AndroidX can be installed for local builds and Robolectric tests.
3. A GitHub Actions workflow (`.github/workflows/namaa-android.yml`) builds the APK, runs unit and Robolectric tests, and runs instrumented tests on a KVM-accelerated emulator, uploading APKs and test reports as artifacts.
4. Anything verified only on an emulator (not a physical phone) is reported as such. Physical-device testing of notification delivery under OEM battery policies remains a manual step for the owner.

## Risks
| Risk | Impact | Mitigation |
|------|--------|-----------|
| OEM battery managers delay alarms | Late reminders | Exact alarms when granted, daily re-plan worker, battery-optimization guidance in settings, no delivery guarantee claimed |
| Lost backup password | Backup unusable | Clear warning at creation; password confirmation; strength hint |
| Keystore key invalidated (device reset of lock screen on some OEMs) | DB unreadable | Keys created without user-auth binding; documented recovery = restore from backup |
| Multi-currency totals misunderstood | Wrong conclusions | Totals always grouped by currency, never mixed |
| Large attachment sets | Slow backup | Streamed chunked encryption, progress indicator |
| SQLCipher native lib size | APK +~7 MB | Accepted for security; ABI splits possible in AAB |
