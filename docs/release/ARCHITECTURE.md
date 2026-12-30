# Technical Architecture (as built, 1.0.0)

The design follows [Phase 0 · 02-architecture.md](../phase-0/02-architecture.md); this document records the final structure.

## Modules
| Gradle module | Contents | Depends on |
|---------------|----------|-----------|
| `:core:domain` | Pure Kotlin/JVM: `money` (Money, CurrencyRules, MoneyParser, MoneyMath), `time` (Periods, Recurrence), `finance` (balances, totals, budgets, net worth), `goals`, `habits`, `projects` (progress, ownership cost), `crypto` (ChunkedAead, streaming AEAD, hashing), `backup` (BackupContainer, PasswordStrength), `security` (PinHasher, LockoutPolicy), `text` (Markdown), `export` (CSV) | coroutines only |
| `:app` | Android app | `:core:domain`, AndroidX |

## `:app` packages (`com.sfary.namaa`)
| Package | Responsibility |
|---------|----------------|
| `NamaaApp`, `MainActivity`, `AppContainer` | Application, single activity (lock overlay, deep links, recovery screen), hand-written DI container |
| `core` | `Formatters` (locale + digit + date preferences), `TimeProvider` |
| `data.db` | `NamaaDatabase` (Room, schema v7), entities, DAOs (Note, Finance, Planning, Calendar, Vault, Reports, Relations, LinkSearch, Meta, Attachment, Link, Activity), converters, migrations |
| `data.repo` | Repositories with validation: Notes, Finance, Planning (goals/tasks/habits), Calendar, Vault (projects/documents/assets), Reports, Attachment, Link |
| `data.settings` | DataStore-backed `SettingsRepository` |
| `security` | `KeystoreCipher`, `DatabaseKeyProvider`, `AppLock` |
| `attachments` | `AttachmentStore` (envelope-encrypted files) |
| `reminders` | `ReminderPlanner`, `AlarmScheduler`, receivers (fire, actions, system events), `ReminderSync` + worker, notifications, budget alerts |
| `backup` | `BackupManager` (create/verify/restore with rollback), `DatabaseExporter` (SQLCipher / plain), `DataExporter` (CSV/Markdown) |
| `ui.*` | Compose screens per module, shared components, theme, navigation |

### Modules added in phases 12–16
| Package | Contents |
|---------|----------|
| `adhkar` | `AdhkarContent`: fixed Arabic texts (morning, evening, counter dhikrs); exported for review by `scripts/export_adhkar.py` |
| `data.repo` | `AdhkarRepository`, `SubscriptionRepository`, `MedicationRepository`, `FamilyRepository`, `HouseholdRepository` (one per module, same pattern as the others) |
| `ui.adhkar`, `ui.subscriptions`, `ui.medications`, `ui.family`, `ui.household` | Screens; dashboard cards in `ui.home.LifeCards` |
| `:core:domain` | `adhkar` (counter state, goal periods, streak, list progress), `subscriptions` (cycles, cost, drift-free renewals), `medications` (dose schedule, stock), `family` (next occasion, 29 Feb), `home` (chore dates, rotation, shopping totals) |

All new reminders go through the same `ReminderPlanner` → `AlarmScheduler` path, with their own notification channels
(Adhkar, Medications, Family, Home) and settings switches; medication notifications carry a *Taken* action.

## Key flows
- **Reads**: DAO `Flow` → repository → ViewModel `StateFlow` (or `collectAsStateWithLifecycle` directly) → Compose. Room invalidation refreshes every screen after any write.
- **Writes**: repository validates (`ValidationException(messageRes)`), writes in `withTransaction`, then `onDataChanged()` → debounced reminder re-plan + budget alert check.
- **Reminders**: `ReminderPlanner` (14-day horizon, ≤150 alarms) → `AlarmScheduler` (exact if permitted, else inexact; bookkeeping table for cancellation) → `ReminderReceiver` → notification with Done/Snooze → re-plan.
- **Backup**: plaintext DB snapshot (`sqlcipher_export`) + decrypted attachments → ZIP → `BackupContainer` stream → verify → copy to SAF URI → re-read and compare SHA-256.
- **Restore**: copy → verify password → decrypt and check every hash → integrity_check → preview → move current data to `restore-safety/` → import (`sqlcipher_export` into a new encrypted DB, attachments re-encrypted) → open through Room (migrations) → compare counts → delete safety copy, or roll back.

## Toolchain
AGP 9.5.3 (built-in Kotlin), Gradle 9.9.4, Kotlin 2.3.21, KSP 2.3.16, Compose BOM 2026.12.00, Room 2.8.5, SQLCipher 4.22.0, WorkManager 2.12.0, DataStore 1.3.0, Biometric 1.4.0, Navigation 2.10.2, compileSdk 37.2, targetSdk 36, minSdk 26, JVM target 17. Release builds use R8 (minify + resource shrinking).
