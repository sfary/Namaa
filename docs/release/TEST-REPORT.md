# Test Report — Tadbeer Life 1.0.0

All tests run automatically on every push in GitHub Actions (`.github/workflows/namaa-android.yml`):
JVM domain tests → Robolectric/unit tests → lint → debug/release APK + AAB → instrumented tests on an Android 14 (API 34)
emulator → release APK installed and launched on the emulator. Each test case and the totals are printed in the job log
(`scripts/test_summary.py`).

## Totals (CI run 52695505324 in sfary/Namaa, commit 2d99b88 — phases 0–17)
| Suite | Tests | Result |
|-------|-------|--------|
| `:core:domain` (pure Kotlin) | 85 | ✅ all pass (also run locally) |
| `:app` unit + Robolectric (JVM) | 127 | ✅ all pass |
| **JVM total** | **212** | ✅ 212 / 212 |
| Instrumented (emulator, API 34) | 9 | ✅ 9 / 9 |
| Release APK smoke test (install + launch, R8 build, package `io.github.sfary.tadbeer`) | 1 | ✅ launched and running |
| Lint (`abortOnError`) | — | ✅ 0 errors (warnings only) |

## Instrumented tests (emulator, final run)
| Test | Time |
|------|------|
| BackupOnDeviceTest.backupAndRestoreThroughSqlCipher | 72.7 s |
| EncryptedDatabaseTest.dataSurvivesReopenAndFileIsEncrypted | 0.9 s |
| LargeDatasetOnDeviceTest.encryptedDatabaseStaysResponsive | 4.0 s |
| LaunchAndPrivacyTest.installedPackageHasNoInternetPermission | 4.4 s |
| LaunchAndPrivacyTest.appLaunchesToMainNavigation | 5.9 s |
| LocaleSwitchTest.switchingLanguageMirrorsLayout | 10.7 s |
| NotesOnDeviceTest.ftsPersistenceAndAttachments | 2.7 s |
| RemindersOnDeviceTest.remindersAreRescheduledAfterBoot | 5.5 s |
| RemindersOnDeviceTest.scheduledReminderIsDelivered | 8.7 s (reminder scheduled 8 s ahead, notification posted) |

## Modules added in phases 11–17
| Module | Tests | What they check | Result |
|--------|-------|-----------------|--------|
| Identity | `AboutScreenTest`, `PrivacyPolicyScreenTest` | New name, developer copyright, no company anywhere, working policy link | ✅ |
| Adhkar | `AdhkarTest` (domain, 11), `AdhkarRepositoryTest` (7), `AdhkarContentTest` (2), `AdhkarUiTest` (3) | Completion exactly once at the target, continue / start over / undo, statistics kept, goals per period, streak, list progress capped per item, reminders skipped when done, 24 + 22 adhkar and the requested dhikrs | ✅ |
| Subscriptions | `SubscriptionsTest` (domain, 5), `SubscriptionRepositoryTest` (5), `SubscriptionUiTest` (1) | Yearly / monthly cost per currency, month-end renewals without drift, renewal records the expense, account currency, reminders and trial end | ✅ |
| Medications | `MedicationsTest` (domain, 5), `MedicationRepositoryTest` (5), `MedicationUiTest` (1) | Dose times on chosen days, taken / skipped / undo and stock, low stock, reminders, the notification's Taken button | ✅ |
| Family | `OccasionsTest` (domain, 4), `FamilyRepositoryTest` (5), `FamilyUiTest` (1) | Birthdays and ages, 29 February, one-time occasions, gift ideas, links to documents, reminders | ✅ |
| Home and shopping | `HouseholdTest` (domain, 4), `HouseholdRepositoryTest` (4), `HouseholdUiTest` (1) | Lists, favorites, clearing, purchase as one expense, chore rotation, missed weeks skipped, reminders naming the turn | ✅ |
| Database | `MigrationTest` (8) | Each migration 1→2 … 6→7 against Room's exported schemas, and a full 1 → 7 upgrade keeping data | ✅ |
| Dashboard | `LifeCardsTest` | New cards show live database figures | ✅ |

## Acceptance tests
| ID | Requirement | Evidence | Result |
|----|-------------|----------|--------|
| AT-001 | Install and launch | `LaunchAndPrivacyTest.appLaunchesToMainNavigation` (emulator); release smoke test | ✅ emulator |
| AT-002 | Works without internet | No INTERNET / ACCESS_NETWORK_STATE in merged manifest: `PrivacyManifestTest`, `LaunchAndPrivacyTest.installedPackageHasNoInternetPermission` | ✅ JVM · ✅ emulator |
| AT-003 | Create, edit, search, delete a note | `NotesRepositoryTest`, `NotesUiTest` (autosave, search, recycle bin) | ✅ |
| AT-004 | Data kept after restart | `EncryptedDatabaseTest`, `NotesOnDeviceTest` (close/reopen encrypted DB) | ✅ emulator |
| AT-005 | Record income and expenses | `FinanceRepositoryTest`, `FinanceUiTest.recordExpenseUpdatesBalance` | ✅ |
| AT-006 | Account balances correct | Hand-computed scenario in `FinanceTest` + `FinanceRepositoryTest` (SQL = paper = domain) | ✅ |
| AT-007 | Transfers are not income/expense | `FinanceTest.transfersConserveMoney…`, `FinanceRepositoryTest.monthlyTotalsExcludeTransfers…`, `DashboardTest` | ✅ |
| AT-008 | Monthly budget calculations | `FinanceTest.budgets`, `FinanceRepositoryTest.budgetsUse…` | ✅ |
| AT-009 | Goal with related tasks | `PlanningRepositoryTest.goalWithRelatedTasks` | ✅ |
| AT-010 | Goal progress | `GoalProgressTest` (all modes), `PlanningRepositoryTest.financialGoalFollowsLinkedSavingsAccount` | ✅ |
| AT-011 | Recurring tasks | `RecurrenceTest`, `PlanningRepositoryTest.recurringTask…` (month-end, weekdays, until, missed dates) | ✅ |
| AT-012 | Scheduled notification delivered | `RemindersOnDeviceTest.scheduledReminderIsDelivered` (real alarm → notification within 60 s); `RemindersTest` (JVM) | ✅ emulator |
| AT-013 | Reminders survive restart | `RemindersOnDeviceTest.remindersAreRescheduledAfterBoot`; `RemindersTest` time-zone/DST | ✅ emulator |
| AT-014 | Switch Arabic/English | `LocaleSwitchTest` (emulator), `LayoutDirectionTest`, `AboutScreenTest` Arabic | ✅ emulator |
| AT-015 | RTL / LTR layouts | `LocaleSwitchTest` (decor view direction), `LayoutDirectionTest` | ✅ emulator |
| AT-016 | Attach and retrieve a document | `VaultRepositoryTest.documents…`, `AttachmentStoreTest`, `NotesOnDeviceTest` (Keystore) | ✅ · ✅ emulator |
| AT-017 | Create and restore a backup | `BackupRestoreTest` (round trip, verified copy), `BackupOnDeviceTest` (SQLCipher) | ✅ · ✅ emulator |
| AT-018 | Reject corrupted backups | `SecurityAndBackupTest`, `BackupRestoreTest.damagedOrForeignBackupsAreRejected…`, `…RollsBack…` | ✅ |
| AT-019 | Sensitive information protected | Encrypted DB file (`EncryptedDatabaseTest`), encrypted attachments (`AttachmentStoreTest`), PIN hashing/lockout (`AppLockTest`, `SecurityAndBackupTest`), FLAG_SECURE (`SensitiveDocumentUiTest`), lock screen (`LockScreenUiTest`) | ✅ · ✅ emulator |
| AT-020 | Large datasets | `LargeDatasetTest` (20k transactions, 5k notes, 2k tasks; each query < 3 s), `LargeDatasetOnDeviceTest` (SQLCipher) | ✅ · ✅ emulator |
| AT-021 | Dashboard = database | `DashboardTest.dashboardMatchesIndependentSql` + on-screen values | ✅ |
| AT-022 | About screen information | `AboutScreenTest` (English and Arabic) | ✅ |
| AT-023 | Real version and build number | `AboutScreenTest.versionComesFromBuildConfig`; release APK badging: versionName 1.0.0, versionCode 1 | ✅ |
| AT-024 | No external AI or cloud | `PrivacyManifestTest.noAnalyticsOrCloudLibrariesOnClasspath`, no network permissions | ✅ |

## Privacy policy
| Check | Evidence | Result |
|-------|----------|--------|
| Policy shown offline in English and Arabic, every section | `PrivacyPolicyScreenTest.showsEverySectionInEnglish`, `showsArabicPolicy` | ✅ |
| Policy names the developer and company and states no data collection | `PrivacyPolicyScreenTest.policyNamesTheDeveloperAndStatesNoDataCollection` | ✅ |
| Reachable from About | `PrivacyPolicyScreenTest.aboutLinksToThePolicy` | ✅ |
| Both languages have the same sections | CI step "Privacy policy text is complete in both languages" | ✅ |
| Public page live | https://sfary.github.io/Namaa/privacy-policy/ returned HTTP 200 with 12 English and 12 Arabic sections (18 Dec 2026) | ✅ |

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
| Lint (Compose) | `context.getString()` inside composables is not configuration-aware | `LocalResources` |
| CI | emulator job exceeded time / disk limits | build APKs before the emulator, free runner disk |

## Not covered by automation
- Physical phones from different manufacturers (battery managers, real fingerprint sensors). Recommended manual checklist:
  install → set PIN + biometrics → add account/expense → task with reminder in 2 minutes with the screen off → backup → uninstall →
  reinstall → restore.
- Visual review of every screen in both languages on small and large phones.
