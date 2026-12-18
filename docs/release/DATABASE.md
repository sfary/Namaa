# Database Documentation (schema version 2)

Room on SQLCipher (AES-256). File `namaa.db` in the app's private database folder; key: 32 random bytes,
wrapped by an Android Keystore AES-GCM key, stored in `no_backup/keys/db.key`. WAL journal mode.
Exported schemas: `app/schemas/com.sfary.namaa.data.db.NamaaDatabase/1.json`, `2.json`.

The full table/column reference is in [Phase 0 · 03-database-schema.md](../phase-0/03-database-schema.md). Changes since then:

| Version | Change | Migration |
|---------|--------|-----------|
| 1 | Initial schema: 30 tables incl. `notes_fts` (FTS4) | — |
| 2 | `scheduled_transactions.anchorDate INTEGER NULL`, `tasks.repeatAnchor INTEGER NULL` — fixed series anchors so monthly items on the 29th–31st do not drift | `MIGRATION_1_2`: add columns, backfill `anchorDate = nextDueDate` and `repeatAnchor = dueDate` for repeating tasks; verified by `MigrationTest` against the exported schemas |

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
