# 03 — Database Schema (Room on SQLCipher, schema version 1)

## Conventions
* Primary keys: `id INTEGER PRIMARY KEY AUTOINCREMENT`.
* Timestamps `createdAt`, `updatedAt`: epoch milliseconds (UTC instant).
* Calendar dates (`*Date`): `INTEGER` epoch day (`LocalDate.toEpochDay()`), timezone-free.
* Wall-clock date-times (`*At` for reminders/events): `TEXT` ISO-8601 `LocalDateTime` (`2026-12-18T09:30`), floating, interpreted in the device's current zone when scheduling. Lexicographic order = chronological order.
* Times of day: `INTEGER` minutes after midnight.
* Money: `INTEGER` minor units + `TEXT` ISO-4217 currency. Never REAL.
* Enums: `TEXT` enum name (robust to reordering).
* Foreign keys with `ON DELETE` rules as listed; every FK column is indexed.
* Room exports the schema JSON to `app/schemas/` for migration testing.

Owner-type enum used by polymorphic tables: `NOTE, TRANSACTION, GOAL, TASK, PROJECT, DOCUMENT, ASSET, EVENT, DEBT, HABIT, MAINTENANCE`.

## Notes & knowledge
| Table | Columns |
|-------|---------|
| `folders` | id, name, color (INT ARGB, nullable), createdAt |
| `notes` | id, title, body (Markdown), kind (`NOTE`/`JOURNAL`), journalDate?, folderId? → folders SET NULL, category?, isPinned, isArchived, deletedAt? (recycle bin), createdAt, updatedAt. Index: folderId, updatedAt, journalDate, (isArchived, deletedAt) |
| `notes_fts` | FTS4 external-content table over notes(title, body) |
| `tags` | id, name UNIQUE COLLATE NOCASE |
| `note_tags` | noteId → notes CASCADE, tagId → tags CASCADE, PK(noteId, tagId) |

## Cross-module
| Table | Columns |
|-------|---------|
| `attachments` | id, ownerType, ownerId, displayName, mimeType, sizeBytes, storedName (UUID file name), sha256 (of plaintext), createdAt. Index (ownerType, ownerId) |
| `links` | id, fromType, fromId, toType, toId, createdAt. UNIQUE(fromType, fromId, toType, toId); index (toType, toId). Used for note ↔ anything and document ↔ goal links |
| `activity_log` | id, ownerType, ownerId, action (`CREATED`, `UPDATED`, `STATUS`, `PROGRESS`, `COMPLETED`, `NOTE`, …), detail, at. Index (ownerType, ownerId, at) — goal/project history |

## Finance
| Table | Columns |
|-------|---------|
| `accounts` | id, name, type (`CASH`/`BANK`/`SAVINGS`/`EWALLET`/`CUSTOM`), currency, openingBalanceMinor, color?, includeInNetWorth, isArchived, sortOrder, createdAt, updatedAt |
| `categories` | id, systemKey? (seeded, localized by key), name? (user name or override), kind (`INCOME`/`EXPENSE`), costType (`FIXED`/`VARIABLE`/null), iconKey, color, isArchived, sortOrder |
| `transactions` | id, type (`INCOME`/`EXPENSE`/`TRANSFER`), amountMinor (>0), currency, accountId → accounts RESTRICT, toAccountId? → accounts RESTRICT (transfer only), toAmountMinor? (transfer only; = amount when same currency), categoryId? → categories SET NULL (null for transfers), date, description, paymentMethod (`CASH`/`CARD`/`BANK_TRANSFER`/`EWALLET`/`CHEQUE`/`OTHER`), goalId? → goals SET NULL, projectId? → projects SET NULL, assetId? → assets SET NULL, scheduledId? → scheduled_transactions SET NULL, createdAt, updatedAt. Index: date, accountId, toAccountId, categoryId, goalId, projectId, assetId, (type, date) |
| `scheduled_transactions` | id, title, type (`INCOME`/`EXPENSE`), amountMinor, currency, accountId → accounts CASCADE, categoryId? SET NULL, frequency (`WEEKLY`/`MONTHLY`/`YEARLY`/`DAILY`), interval, nextDueDate, endDate?, remindDaysBefore?, isBill, isActive, createdAt, updatedAt |
| `budgets` | id, name, period (`MONTHLY`/`ANNUAL`), categoryId? → categories CASCADE (null = all expenses), amountMinor, currency, alertPercent (1..100), isActive, createdAt, updatedAt |
| `debts` | id, direction (`OWED_TO_ME`/`I_OWE`), counterparty, title, principalMinor, currency, startDate, dueDate?, installmentAmountMinor?, installmentFrequency?, remindDaysBefore?, notes, isClosed, createdAt, updatedAt |
| `debt_payments` | id, debtId → debts CASCADE, amountMinor, date, transactionId? → transactions SET NULL, note, createdAt |

### Balance and aggregate formulas (implemented as SQL, verified by domain tests)
```
balance(a) = a.openingBalance
           + Σ amount   WHERE type=INCOME   AND accountId=a
           − Σ amount   WHERE type=EXPENSE  AND accountId=a
           − Σ amount   WHERE type=TRANSFER AND accountId=a
           + Σ toAmount WHERE type=TRANSFER AND toAccountId=a
income(period, cur)   = Σ amount WHERE type=INCOME  AND currency=cur AND date∈period
expense(period, cur)  = Σ amount WHERE type=EXPENSE AND currency=cur AND date∈period
savingsRate           = (income − expense) / income   (undefined when income = 0)
budgetActual(b)       = Σ amount WHERE type=EXPENSE AND currency=b.currency AND date∈period(b)
                          AND (b.categoryId IS NULL OR categoryId=b.categoryId)
outstanding(d)        = d.principal − Σ debt_payments.amount
```
Transfers appear in no income/expense formula.

## Goals, tasks, habits
| Table | Columns |
|-------|---------|
| `goals` | id, title, description, category (`PERSONAL`/`FINANCIAL`/`PROFESSIONAL`/`EDUCATIONAL`/`FAMILY`/`HEALTH`/`CUSTOM`), customCategory?, startDate, targetDate?, priority (`LOW`/`MEDIUM`/`HIGH`/`URGENT`), status (`NOT_STARTED`/`ACTIVE`/`ON_HOLD`/`COMPLETED`/`CANCELLED`), progressMode (`MANUAL`/`TARGET_VALUE`/`FINANCIAL`/`MILESTONES`/`TASKS`), manualProgress (0..100), targetValue? (Long; minor units when financial), currentValue, unit?, currency?, linkedAccountId? → accounts SET NULL, completedAt?, createdAt, updatedAt |
| `milestones` | id, ownerType (`GOAL`/`PROJECT`), ownerId, title, dueDate?, isDone, doneAt?, sortOrder. Index (ownerType, ownerId) |
| `tasks` | id, title, notes, priority, category?, isDone, doneAt?, dueDate?, dueTime? (minutes), reminderAt? (TEXT local), parentId? → tasks CASCADE, goalId? → goals SET NULL, projectId? → projects SET NULL, repeatFreq (`NONE`/`DAILY`/`WEEKLY`/`MONTHLY`/`YEARLY`), repeatInterval, repeatWeekdays (bitmask Mon=1…Sun=64), repeatUntil?, seriesId? (first task id of a recurring series), postponeCount, sortOrder, createdAt, updatedAt. Index: dueDate, isDone, parentId, goalId, projectId |
| `habits` | id, title, description, frequency (`DAILY`/`WEEKLY`/`MONTHLY`), targetPerPeriod, reminderTime? (minutes), color, startDate, isArchived, createdAt, updatedAt |
| `habit_logs` | habitId → habits CASCADE, date, count. PK(habitId, date) |

## Calendar & reminders
| Table | Columns |
|-------|---------|
| `events` | id, title, description, location, kind (`APPOINTMENT`/`EVENT`), startAt (TEXT local), endAt (TEXT local), allDay, repeatFreq, repeatInterval, repeatWeekdays, repeatUntil?, reminderMinutesBefore?, color?, createdAt, updatedAt. Index startAt |
| `reminders` | id, title, message, triggerAt (TEXT local), repeatFreq, repeatInterval, repeatWeekdays, repeatUntil?, isActive, createdAt, updatedAt |
| `snoozes` | reminderKey (PK TEXT), untilEpochMs, title, text, deepLink |
| `scheduled_alarms` | reminderKey (PK TEXT), triggerEpochMs, requestCode — bookkeeping so stale alarms can be cancelled |

## Projects, documents, assets
| Table | Columns |
|-------|---------|
| `projects` | id, name, description, startDate?, expectedEndDate?, budgetMinor?, currency?, priority, status (`PLANNING`/`ACTIVE`/`ON_HOLD`/`COMPLETED`/`CANCELLED`), progressMode (`AUTO`/`MANUAL`), manualProgress, goalId? → goals SET NULL, completedAt?, createdAt, updatedAt |
| `project_risks` | id, projectId → projects CASCADE, title, description, probability (`LOW`/`MEDIUM`/`HIGH`), impact (`LOW`/`MEDIUM`/`HIGH`), mitigation, status (`OPEN`/`MITIGATED`/`CLOSED`), createdAt, updatedAt |
| `documents` | id, title, category (`PERSONAL_ID`/`CONTRACT`/`INVOICE`/`RECEIPT`/`VEHICLE`/`WARRANTY`/`INSURANCE`/`CERTIFICATE`/`OTHER`), customCategory?, issueDate?, expiryDate?, description, projectId? → projects SET NULL, assetId? → assets SET NULL, remindDaysBefore?, isSensitive, createdAt, updatedAt. Index expiryDate |
| `assets` | id, name, type (`CAR`/`ELECTRONICS`/`HOUSEHOLD`/`FURNITURE`/`REAL_ESTATE`/`OTHER`), purchaseDate?, purchaseValueMinor, currentValueMinor?, currency, serialNumber?, warrantyUntil?, notes, nextMaintenanceDate?, maintenanceIntervalMonths?, includeInNetWorth, isDisposed, createdAt, updatedAt |
| `maintenance_records` | id, assetId → assets CASCADE, date, title, description, costMinor, isRepair, transactionId? → transactions SET NULL, createdAt |

## Reviews
| Table | Columns |
|-------|---------|
| `reviews` | id, periodType (`DAILY`/`WEEKLY`/`MONTHLY`/`ANNUAL`), periodStart (epoch day), wins, challenges, lessons, plans, mood? (1..5), createdAt, updatedAt. UNIQUE(periodType, periodStart) |

## Entity relationships
```
accounts 1─* transactions *─1 categories          goals 1─* tasks *─1 projects
accounts 1─* transactions(toAccount)              goals 1─* transactions  projects 1─* transactions
accounts 1─* scheduled_transactions 1─* transactions   goals *─1 accounts (linkedAccount)
debts 1─* debt_payments *─1 transactions          goals/projects 1─* milestones (polymorphic)
projects 1─* project_risks   projects 1─* documents *─1 assets   assets 1─* maintenance_records
assets 1─* transactions      tasks 1─* tasks (subtasks)   habits 1─* habit_logs
notes *─* tags   folders 1─* notes   anything ─ attachments (polymorphic) ─ links (polymorphic)
projects *─1 goals
```

## Migration policy
Version 1 is the first released schema. Every later change increments the version and adds a `Migration(n, n+1)` in `data/db/migrations/`, verified with `MigrationTestHelper` against the exported schema JSON. `fallbackToDestructiveMigration` is **never** enabled. Restoring a backup from an older schema runs the same migrations.
