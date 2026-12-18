# 01 — Final Requirements

## 1. Product identity (fixed for v1.0.0)

| Item | Value |
|------|-------|
| Name | Namaa / نماء |
| Subtitle | Personal Life Center |
| Tagline | Organize Your Life. Manage Your Future. |
| Developer | Mohammed Ali Hamad |
| Company | Sfary Technology |
| First release | 2026 |
| Version | 1.0.0 (`versionName`), build number = `versionCode`, both read at runtime from `BuildConfig` |
| Application id | `com.sfary.namaa` |
| Platform | Android 8.0+ (minSdk 26), native Kotlin + Jetpack Compose |
| Languages | Arabic (RTL) and English (LTR), switchable in-app |
| Mode | Offline-first, local-only. No account, no cloud, no analytics, no AI |

The About screen shows exactly these values. No website, e-mail or social links are invented; the privacy-policy row is shown as "not yet available" until a URL is supplied.

## 2. Non-functional requirements

| ID | Requirement |
|----|-------------|
| NFR-01 | The app works with no network. The manifest does not declare `android.permission.INTERNET`; this is verified by an automated manifest test (AT-024). |
| NFR-02 | All data lives in app-private storage. The SQLite database is encrypted with SQLCipher (AES-256); the key is random and wrapped by an Android Keystore key. Attachments are encrypted at rest with a Keystore-backed AES-GCM key. |
| NFR-03 | Android cloud auto-backup and device-transfer extraction are disabled, so personal data never leaves the device except in a backup file the user explicitly creates. |
| NFR-04 | Money is stored as `Long` minor units with an ISO-4217 currency code. Arithmetic uses `Long`/`BigDecimal` only. `Float`/`Double` are never used for amounts. |
| NFR-05 | Every schema change ships a Room migration; migrations are covered by tests. |
| NFR-06 | UI text comes from Android string resources (`values/` and `values-ar/`); no user-visible literal strings in logic. |
| NFR-07 | Lists with 10 000+ rows stay responsive: indexed queries, paging-friendly queries, FTS for note search (AT-020). |
| NFR-08 | Edits are saved automatically (notes debounce-save on every change and on `ON_STOP`) so a crash or process death loses at most the last ~0.5 s of typing. |
| NFR-09 | Reminders are scheduled with `AlarmManager` (exact when the user has granted it, inexact otherwise), re-planned after reboot, time change, time-zone change, app update, and daily by WorkManager. The UI states clearly when permissions prevent delivery. |
| NFR-10 | Light, dark and follow-system themes. |
| NFR-11 | Optional PIN and biometric lock with auto-lock timeout and optional screenshot blocking (`FLAG_SECURE`). |

## 3. Functional requirements by module

### M01 Dashboard
Date header; per-currency financial summary (balance, month income, month expenses, month savings); active goals with progress; today's tasks; upcoming appointments (7 days); upcoming bills (14 days); active projects; documents expiring (30 days); quick actions (new expense, income, task, note, event). Cards can be shown/hidden and reordered; the configuration is persisted. All figures come from database queries; there is no sample data in production builds.

### M02 Notes & Knowledge
Notes and daily journal entries; lightweight rich text (Markdown subset: headings, bold, italic, bullet and check lists, quotes) with edit/preview; folders; free-text category; tags (many-to-many); full-text search (FTS4); pin; archive; recycle bin with restore and permanent delete; attachments (images, PDF, any file) stored encrypted; internal links to notes, goals, tasks, projects, documents, assets, transactions; created/modified timestamps; automatic saving.

### M03 Personal Finance
- Accounts: cash, bank, savings, e-wallet, custom; one currency per account; any number of accounts and currencies; opening balance; archive.
- Transactions: income, expense, transfer. Fields: amount, currency (from account), date, account, category, description, payment method, attachments, related goal / project / asset.
- Transfers move money between two accounts (with a separate received amount when currencies differ). Transfers are excluded from all income/expense totals, budgets, and savings rate.
- Categories: seeded defaults (salary, additional income, bonus, business, other income; food, transportation, housing, bills, education, healthcare, shopping, entertainment, other expense) plus user-defined ones; each income or expense; fixed/variable flag for expense categories.
- Recurring items (salary, bills, subscriptions): schedule with frequency, next due date, reminder days before; "mark as paid/received" posts a real transaction and advances the schedule.
- Budgets: monthly or annual; for one category or all expenses; per currency; alert threshold; shows planned, actual, remaining, percent; notification when threshold is crossed.
- Debts and obligations: owed to me / I owe; principal; due date; optional installment plan; partial payments (optionally posting a linked transaction); outstanding balance; closing.
- Net worth: per currency = account balances (included accounts) + asset current values (included assets) − outstanding amounts I owe + outstanding amounts owed to me.
- Reports: daily, weekly, monthly, annual: income vs expenses, expense distribution by category, savings rate, account balances, budget performance, debt summary, monthly trend (12 months).
- Multi-currency rule: amounts in different currencies are never summed together. Every total is grouped by currency. (No exchange-rate service is used, since the app is offline.)

### M04 Goals
Categories: personal, financial, professional, educational, family, health & lifestyle, custom. Fields: name, description, category, start date, target date, priority, status, target value + unit (or target amount + currency for financial goals), current progress, notes (linked), related tasks, projects, transactions, documents, milestones. Progress modes: manual percent, target value, financial (linked account balance against target amount), milestones completed, tasks completed. History timeline from the activity log.

### M05 Tasks & Habits
Tasks: create, edit, delete, complete/uncomplete, postpone (tomorrow / next week / pick date), priority, category, due date and optional time, reminder, subtasks, link to project and goal, recurrence (daily / weekly on chosen weekdays / monthly / yearly with interval). Completing a recurring task records the completion and creates the next occurrence.
Habits: daily, weekly or monthly with a target count per period; check-in log; current and best streak; completion rate; optional daily reminder time.

### M06 Calendar & Reminders
Month, week and day views. Shows appointments/events (with recurrence), task deadlines, bill and recurring-income due dates, debt due dates, document expiry dates, maintenance due dates, custom reminders. Notifications with Done and Snooze actions; snooze persists across reboot. Permission handling: POST_NOTIFICATIONS (Android 13+), SCHEDULE_EXACT_ALARM (Android 12+, user-granted), RECEIVE_BOOT_COMPLETED. Times are stored as local wall-clock times so reminders keep their clock time across time-zone and DST changes.

### M07 Projects
Name, description, start and expected completion dates, budget (amount + currency), priority, status, progress (automatic from milestones and tasks, or manual), milestones, tasks, notes, attachments, expenses (transactions linked to the project, compared with budget), risks (probability, impact, mitigation, status), history. Overdue tasks and milestones are highlighted.

### M08 Document Vault
Categories: personal ID, contract, invoice, receipt, vehicle, warranty, insurance, certificate, other/custom. Fields: title, category, issue date, expiry date, description, attachments, related project or asset, expiry reminder (days before), sensitive flag. Sensitive documents require re-authentication (biometric/PIN) to open when app lock is enabled, and are hidden from recents previews by `FLAG_SECURE`.

### M09 Assets & Maintenance
Types: car, electronics, household equipment, furniture, real estate, other. Fields: name, type, purchase date, purchase value, current value, currency, serial number, warranty end, notes, next maintenance date, maintenance interval, documents (via M08), maintenance history (date, description, cost, repair flag, optional linked expense). Ownership cost report = purchase value + maintenance/repair costs + linked expenses, per asset and in total (per currency).

### M10 Reports & Personal Review
Reports for finance, goals, tasks, habits, projects, assets, obligations, achievements (completed goals, milestones, tasks, habit streaks) over a chosen period. Daily, weekly, monthly and annual reviews: auto-generated period statistics plus the user's own wins, challenges, lessons and plans, stored per period.

### Settings
Language (system / Arabic / English), theme, primary currency, date format, digit style (Western/Arabic-Indic), first day of week, notification preferences per reminder type and default reminder time, security (PIN, biometric, auto-lock delay, screenshot blocking), backup, restore, export (CSV of transactions, tasks; Markdown of notes), storage information, data & uninstall explanation, About Namaa.

### Backup & Restore
Encrypted, password-protected backup file (`.namaabak`) written to a user-selected location through the Storage Access Framework. Contents: database snapshot, all attachments, manifest (app version, build, schema version, creation time, record counts, SHA-256 of every file). Success is reported only after the written file has been read back, decrypted and verified. Restore validates format, password, integrity and schema version, shows a summary, warns before replacing data, takes a safety snapshot of current data, and rolls back automatically if anything fails. Older backups are upgraded by Room migrations on first open.

### Data ownership statement (shown in Settings → Data & Storage)
All data is stored only on this device inside Namaa's private storage. Uninstalling Namaa, or "Clear storage" in Android settings, permanently deletes all data, including attachments and the encryption keys. Android cloud backup is disabled for Namaa. The only way to keep data is an encrypted backup file you create and store yourself (and remember its password; it cannot be recovered).

## 4. Out of scope for 1.0.0
AI features, cloud sync, accounts/login, exchange-rate download, home-screen widgets, Wear OS, tablet-specific layouts (phone layouts scale), OCR.

## 5. Acceptance tests

| ID | Test | Phase | Method |
|----|------|-------|--------|
| AT-001 | Install and launch | 1 | CI emulator instrumented test + `adb install` |
| AT-002 | Operates without internet | 1 | No INTERNET permission (manifest unit test); instrumented run in airplane-equivalent emulator |
| AT-003 | Create, edit, search, delete a note | 2 | DAO/repository tests + Compose UI test |
| AT-004 | Data preserved after restart | 1/2 | Instrumented test closes and reopens the encrypted DB |
| AT-005 | Register income and expenses | 3 | Repository tests + UI test |
| AT-006 | Account balances correct | 3 | Independent hand-computed test cases |
| AT-007 | Transfers not counted as income/expense | 3 | Dedicated tests on every aggregate |
| AT-008 | Monthly budget calculation | 3 | Domain + DAO tests |
| AT-009 | Goal with related tasks | 4 | Repository tests |
| AT-010 | Goal progress calculation | 4 | Domain tests for every progress mode |
| AT-011 | Recurring tasks | 4 | Recurrence engine tests + completion spawns next occurrence |
| AT-012 | Scheduled notification delivered | 5 | Instrumented test on emulator (alarm → receiver → notification posted) |
| AT-013 | Reminders survive reboot | 5 | Boot receiver re-plans alarms (instrumented: broadcast BOOT_COMPLETED to receiver, assert alarms scheduled) |
| AT-014 | Switch Arabic/English | 1 | Instrumented locale switch test |
| AT-015 | RTL and LTR layouts | 1 | Compose test asserting layout direction under each locale |
| AT-016 | Attach and retrieve a document | 6 | Encrypted attachment round-trip test |
| AT-017 | Create and restore a backup | 8 | Instrumented end-to-end backup → wipe → restore → compare |
| AT-018 | Reject corrupted backups | 8 | Bit-flip, truncation, wrong password, wrong magic tests |
| AT-019 | Sensitive information protected | 8 | DB file not readable as plain SQLite; attachment bytes ≠ plaintext; PIN hash not reversible; FLAG_SECURE flag |
| AT-020 | Large datasets | 9 | Seed 20 000 transactions / 5 000 notes; time key queries |
| AT-021 | Dashboard matches database | 7 | Compare dashboard state with independent SQL sums |
| AT-022 | About screen information | 1 | Compose UI test for every required string |
| AT-023 | Version and build number | 1 | Test asserting About shows `BuildConfig.VERSION_NAME`/`VERSION_CODE` |
| AT-024 | No external AI/cloud needed | 1 | Manifest and dependency audit test |
