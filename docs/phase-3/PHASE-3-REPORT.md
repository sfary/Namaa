# Phase 3 — Personal Finance · Completion Report

**Acceptance decision: APPROVED** — AT-005, AT-006, AT-007, AT-008 pass (CI; see TEST-REPORT for the final run).

## Features
Accounts (cash, bank, savings, e-wallet, custom; any currency; opening balance; archive; deletion blocked when history exists),
income/expense/transfer transactions (currency always from the account; cross-currency transfers record the received amount),
custom categories (fixed/variable), recurring income and bills (mark paid/received posts a real transaction; skip; end date;
month-end anchoring), monthly/annual budgets per category or all spending with alert notifications, debts and obligations with
partial payments (optionally recorded as transactions, automatic closing, deletion reopens), net worth per currency, financial reports
(daily/weekly/monthly/annual, category distribution, savings rate, 12-month trend, balances, budget performance, debts).

## Correctness approach
- Money stored as `Long` minor units; parsing rejects excess decimals; sums use `Math.addExact`.
- Balances and totals are computed in SQL **and** by an independent pure-Kotlin implementation in `:core:domain`.
- A hand-computed December scenario (4 accounts incl. SAR wallet, 10 transactions incl. a USD→SAR transfer and a previous-month
  expense) is asserted against paper values in `FinanceTest` (domain) and `FinanceRepositoryTest` (SQL), plus SQL-vs-domain agreement.

## Tests
`FinanceTest` (7), `RecurrenceTest` (7), `FinanceRepositoryTest` (10: balances, SQL vs domain, totals excluding transfers, budgets,
validation, edits/deletes, recurring bills with anchoring, debts, net worth, categories), `MigrationTest` (2), `FinanceUiTest` (3).

## Issues
| Issue | Status |
|-------|--------|
| Advancing a monthly bill from its current due date drifts (31 → 28 → 28). | **Resolved** with schema v2 anchor dates and a tested migration 1→2. |
| Migration schemas not visible to Robolectric under AGP 9. | **Resolved** (schemas packaged as debug assets). |
| UI tests raced Room's background notifications. | **Resolved** (shared wait helper). |
