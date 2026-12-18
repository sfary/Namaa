# Test Report — Namaa 1.0.0

All tests run automatically on every push in GitHub Actions (`.github/workflows/namaa-android.yml`):
JVM domain tests → Robolectric/unit tests → lint → debug/release APK + AAB → instrumented tests on an Android 14 (API 34)
emulator → release APK installed and launched on the emulator. Each test case and the totals are printed in the job log
(`scripts/test_summary.py`).

## Totals (final CI run)
| Suite | Tests | Result |
|-------|-------|--------|
| `:core:domain` (pure Kotlin) | 56 | ✅ all pass (also run locally) |
| `:app` unit + Robolectric (JVM) | 81 | ✅ all pass |
| **JVM total** | **137** | ✅ 137 / 137 |
| Instrumented (emulator, API 34) | RESULT_INSTRUMENTED | RESULT_INSTRUMENTED_STATUS |
| Release APK smoke test (install + launch, R8 build) | 1 | RESULT_SMOKE |
| Lint (`abortOnError`) | — | RESULT_LINT |

## Acceptance tests
| ID | Requirement | Evidence | Result |
|----|-------------|----------|--------|
| AT-001 | Install and launch | `LaunchAndPrivacyTest.appLaunchesToMainNavigation` (emulator); release smoke test | RESULT_DEVICE |
| AT-002 | Works without internet | No INTERNET / ACCESS_NETWORK_STATE in merged manifest: `PrivacyManifestTest`, `LaunchAndPrivacyTest.installedPackageHasNoInternetPermission` | ✅ JVM · RESULT_DEVICE |
| AT-003 | Create, edit, search, delete a note | `NotesRepositoryTest`, `NotesUiTest` (autosave, search, recycle bin) | ✅ |
| AT-004 | Data kept after restart | `EncryptedDatabaseTest`, `NotesOnDeviceTest` (close/reopen encrypted DB) | RESULT_DEVICE |
| AT-005 | Record income and expenses | `FinanceRepositoryTest`, `FinanceUiTest.recordExpenseUpdatesBalance` | ✅ |
| AT-006 | Account balances correct | Hand-computed scenario in `FinanceTest` + `FinanceRepositoryTest` (SQL = paper = domain) | ✅ |
| AT-007 | Transfers are not income/expense | `FinanceTest.transfersConserveMoney…`, `FinanceRepositoryTest.monthlyTotalsExcludeTransfers…`, `DashboardTest` | ✅ |
| AT-008 | Monthly budget calculations | `FinanceTest.budgets`, `FinanceRepositoryTest.budgetsUse…` | ✅ |
| AT-009 | Goal with related tasks | `PlanningRepositoryTest.goalWithRelatedTasks` | ✅ |
| AT-010 | Goal progress | `GoalProgressTest` (all modes), `PlanningRepositoryTest.financialGoalFollowsLinkedSavingsAccount` | ✅ |
| AT-011 | Recurring tasks | `RecurrenceTest`, `PlanningRepositoryTest.recurringTask…` (month-end, weekdays, until, missed dates) | ✅ |
| AT-012 | Scheduled notification delivered | `RemindersOnDeviceTest.scheduledReminderIsDelivered` (real alarm → notification within 60 s); `RemindersTest` (JVM) | RESULT_DEVICE |
| AT-013 | Reminders survive restart | `RemindersOnDeviceTest.remindersAreRescheduledAfterBoot`; `RemindersTest` time-zone/DST | RESULT_DEVICE |
| AT-014 | Switch Arabic/English | `LocaleSwitchTest` (emulator), `LayoutDirectionTest`, `AboutScreenTest` Arabic | RESULT_DEVICE |
| AT-015 | RTL / LTR layouts | `LocaleSwitchTest` (decor view direction), `LayoutDirectionTest` | RESULT_DEVICE |
| AT-016 | Attach and retrieve a document | `VaultRepositoryTest.documents…`, `AttachmentStoreTest`, `NotesOnDeviceTest` (Keystore) | ✅ · RESULT_DEVICE |
| AT-017 | Create and restore a backup | `BackupRestoreTest` (round trip, verified copy), `BackupOnDeviceTest` (SQLCipher) | ✅ · RESULT_DEVICE |
| AT-018 | Reject corrupted backups | `SecurityAndBackupTest`, `BackupRestoreTest.damagedOrForeignBackupsAreRejected…`, `…RollsBack…` | ✅ |
| AT-019 | Sensitive information protected | Encrypted DB file (`EncryptedDatabaseTest`), encrypted attachments (`AttachmentStoreTest`), PIN hashing/lockout (`AppLockTest`, `SecurityAndBackupTest`), FLAG_SECURE (`SensitiveDocumentUiTest`), lock screen (`LockScreenUiTest`) | ✅ · RESULT_DEVICE |
| AT-020 | Large datasets | `LargeDatasetTest` (20k transactions, 5k notes, 2k tasks; each query < 3 s), `LargeDatasetOnDeviceTest` (SQLCipher) | ✅ · RESULT_DEVICE |
| AT-021 | Dashboard = database | `DashboardTest.dashboardMatchesIndependentSql` + on-screen values | ✅ |
| AT-022 | About screen information | `AboutScreenTest` (English and Arabic) | ✅ |
| AT-023 | Real version and build number | `AboutScreenTest.versionComesFromBuildConfig`; release APK badging: versionName 1.0.0, versionCode 1 | ✅ |
| AT-024 | No external AI or cloud | `PrivacyManifestTest.noAnalyticsOrCloudLibrariesOnClasspath`, no network permissions | ✅ |

## Defects found by the tests and fixed
| Found by | Defect | Fix |
|----------|--------|-----|
| PrivacyManifestTest | WorkManager merged `ACCESS_NETWORK_STATE` | removed at manifest merge |
| NotesRepositoryTest | FTS4 prefix query used FTS5 syntax → no results | `"word*"` |
| Design review (Phase 3) | monthly items on the 31st drifted to the 28th | schema v2 anchors + migration 1→2 |
| RemindersTest | `isScheduled()` never matched scheduled alarms | match PendingIntent action |
| Lint | `Context` cast to `Activity` | `LocalActivity` |
| Lint (NewApi) | `OutputStream.nullOutputStream()` needs API 33 → crash on Android 8–12 during backup | own discarding stream |
| Several UI tests | races with Room notifications / shared DataStore across Robolectric tests (test harness) | wait helper, per-test settings store |

## Not covered by automation
- Physical phones from different manufacturers (battery managers, real fingerprint sensors). Recommended manual checklist:
  install → set PIN + biometrics → add account/expense → task with reminder in 2 minutes with the screen off → backup → uninstall →
  reinstall → restore.
- Visual review of every screen in both languages on small and large phones.
