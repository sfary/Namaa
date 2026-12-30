# Database Documentation (schema version 7)

Room on SQLCipher (AES-256). File `namaa.db` in the app's private database folder; key: 32 random bytes,
wrapped by an Android Keystore AES-GCM key, stored in `no_backup/keys/db.key`. WAL journal mode.
Exported schemas: `app/schemas/com.sfary.namaa.data.db.NamaaDatabase/1.json` … `7.json`. Migration SQL for new tables is
printed from these files by `scripts/migration_sql.py`, so it matches what Room expects.

The full table/column reference is in [Phase 0 · 03-database-schema.md](../phase-0/03-database-schema.md). Changes since then:

| Version | Change | Migration |
|---------|--------|-----------|
| 1 | Initial schema: 30 tables incl. `notes_fts` (FTS4) | — |
| 2 | `scheduled_transactions.anchorDate INTEGER NULL`, `tasks.repeatAnchor INTEGER NULL` — fixed series anchors so monthly items on the 29th–31st do not drift | `MIGRATION_1_2`: add columns, backfill `anchorDate = nextDueDate` and `repeatAnchor = dueDate` for repeating tasks; verified by `MigrationTest` against the exported schemas |
| 3 | Adhkar: `dhikrs` (built-in by key, or custom text), `dhikr_counts` (dhikr × day), `dhikr_goals` (DAILY/MONTHLY/YEARLY, optional reminder), `dhikr_counter` (single row: current round), `adhkar_progress` (day × MORNING/EVENING × item) | `MIGRATION_2_3`: create tables, seed the 16 built-in dhikrs |
| 4 | `subscriptions` (amount, currency, cycle, `anchorDate`, `nextRenewal`, account, category, trial end, reminder days, status), `subscription_renewals` (linked expense) | `MIGRATION_3_4` |
| 5 | `medications` (dose, units per dose, times as minutes, weekday mask, dates, optional stock and low-stock days), `medication_doses` (TAKEN/SKIPPED, unique per medicine and time) | `MIGRATION_4_5` |
| 6 | `family_members` (relation, birth date), `occasions` (ANNIVERSARY/OCCASION, yearly, member, reminder days, budget), `gift_ideas` | `MIGRATION_5_6` |
| 7 | `shopping_lists`, `shopping_items` (quantity, price, ticked, favorite), `chores` (DAILY/WEEKLY/MONTHLY × interval, anchor, next due, rotation of member ids), `chore_logs` | `MIGRATION_6_7`; `fullUpgradeFromTheFirstReleaseKeepsData` runs 1 → 7 |

## Representation rules
- Money: `INTEGER` minor units + ISO-4217 code. Fraction digits from `java.util.Currency` (JPY 0, USD 2, KWD 3). No REAL columns (verified by `DatabaseSchemaTest`).
- Dates: epoch day `INTEGER`; local date-times: ISO-8601 `TEXT` (floating wall-clock time); instants: epoch ms.
- Enums: stored by name.
- Deletion: FKs use `CASCADE` for owned children (payments, logs, risks, maintenance, subtasks), `SET NULL` for references (goal/project/asset/category on transactions, tasks, documents), `RESTRICT` for accounts referenced by transactions (accounts with history are archived instead).

## Seeded data
Categories (localised by `systemKey`): income — salary, additional_income, bonus, business, other_income, debt_received; expense — food, transportation, housing, bills, education, healthcare, shopping, entertainment, debt_payment, maintenance, other_expense.

## Integrity
- `PRAGMA foreign_keys` enforced by Room; `PRAGMA integrity_check` run on every backup database before it is accepted.
- Balances and totals computed in SQL and cross-checked against the independent `:core:domain` implementation in tests.
