# Phase 1 — Technical Foundation · Completion Report

**Acceptance decision: APPROVED** (all Phase 1 tests pass on CI, JVM and emulator; one defect found and fixed during the phase).

## Features implemented
- Gradle project `namaa/` (AGP 9.5.3, Gradle 9.9.4, Kotlin 2.3.21, KSP 2.3.16, compileSdk 37.2, targetSdk 36, minSdk 26). Versions verified against Google Maven / Maven Central on 2026-12-18.
- `:core:domain` pure-Kotlin module: `Money`, `CurrencyRules` (ISO-4217 minor digits), `MoneyParser` (Western and Arabic-Indic digits, rejects excess decimals), `MoneyMath`, `Periods`/`DateRange`.
- Full v1 Room schema (30 tables incl. FTS4) on **SQLCipher** with a 32-byte random key wrapped by an Android Keystore AES-GCM key (`DatabaseKeyProvider`). Schema exported to `app/schemas/`.
- DataStore settings (`SettingsRepository`), Material 3 theme with brand palette and dark mode, shared components, navigation shell (5 bottom destinations + More), Settings (language, theme, currency, date format, digits, week start), data-ownership statement, About screen.
- Bilingual resources (`values/`, `values-ar/`), per-app language switching through AppCompat (`locales_config.xml`).
- Privacy hardening: no `INTERNET` permission, `allowBackup=false`, data-extraction rules exclude everything.
- CI workflow `.github/workflows/namaa-android.yml`: domain tests, Robolectric tests, lint, debug/release APK, AAB, instrumented tests on a KVM emulator (API 34).

## Files
`namaa/settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `core/domain/**`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/**`, `app/src/main/java/com/sfary/namaa/{NamaaApp,MainActivity,AppContainer}.kt`, `core/`, `data/db/**`, `data/settings/**`, `security/**`, `ui/{theme,components,navigation,settings,about,home,more}/**`, tests under `app/src/test` and `app/src/androidTest`.

## Results
| Check | Where | Result |
|-------|-------|--------|
| Build `assembleDebug`, `assembleRelease` (R8), `bundleRelease` | local + CI | ✅ (release APK 10.1 MB) |
| Lint (`lintDebug`, abortOnError) | CI | ✅ |
| Domain unit tests (MoneyTest 7, PeriodsTest 4) | local + CI | ✅ 11/11 |
| Robolectric: ResourceParityTest, PrivacyManifestTest, DatabaseSchemaTest, SettingsRepositoryTest, FormattersTest, AboutScreenTest, LayoutDirectionTest | CI | ✅ all pass (after fix below) |
| Instrumented (emulator API 34): LaunchAndPrivacyTest (AT-001, AT-002, AT-024), EncryptedDatabaseTest (AT-004, AT-019 DB part), LocaleSwitchTest (AT-014, AT-015) | CI run 50259085779 | ✅ |

Acceptance tests covered: AT-001, AT-002, AT-004 (DB), AT-014, AT-015, AT-019 (database encryption), AT-022, AT-023, AT-024.

## Issues
| Issue | Status |
|-------|--------|
| PrivacyManifestTest failed: WorkManager merges `ACCESS_NETWORK_STATE` into the manifest. | **Resolved** — removed with `tools:node="remove"`; test re-run green. |
| Robolectric's 165 MB native SQLite runtime is rate-limited (HTTP 429) by Maven Central from the dev container, so Robolectric tests run on CI only. | Environment limitation, documented. |
| No physical device available; device checks run on the CI emulator. | Known limitation. |
