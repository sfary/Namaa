# NAMAA | نماء — Phase 0: Requirements and Architecture

Personal Life Center · Native Android · Sfary Technology · First release 2026 · v1.0.0

| # | Document | Contents |
|---|----------|----------|
| 01 | [Requirements](01-requirements.md) | Final functional and non-functional requirements, scope boundaries, acceptance criteria AT-001..AT-024 mapped to phases |
| 02 | [Architecture](02-architecture.md) | Layers, Gradle modules, dependency injection, data flow, security, notifications, backup, localization |
| 03 | [Database schema](03-database-schema.md) | Every table, column, index and relationship; money and time representation; migration policy |
| 04 | [Navigation and screens](04-navigation-and-screens.md) | Navigation map, route list, screen inventory per module |
| 05 | [Design system](05-design-system.md) | Brand palette, typography, spacing, components, RTL rules |
| 06 | [Development plan](06-development-plan.md) | Phase plan, test strategy, environment constraints, risks |

## Consistency checks performed before implementation

1. Every module requirement in 01 has a table in 03 and at least one screen in 04.
2. Every cross-module link in the product vision (goal ↔ account, tasks, notes, documents, expenses) maps to a foreign key or the generic `links` table.
3. Money is stored only as `Long` minor units + ISO-4217 code; no column of type REAL holds money.
4. Transfers are a distinct transaction type and every income/expense aggregate filters on type, so a transfer can never be counted as income or expense (AT-007).
5. Every reminder source (task, event, bill, debt, document, maintenance, habit, custom) is enumerated in the reminder planner design (02 §7).
6. Backup covers the database **and** the attachment store, and restore is transactional with rollback (02 §8).
7. Nothing in the design requires network access; the manifest will not request `INTERNET`.
