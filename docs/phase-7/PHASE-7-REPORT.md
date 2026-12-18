# Phase 7 — Dashboard, Reports & Review · Completion Report

**Acceptance decision: APPROVED** — AT-021 passes.

## Features
Customisable dashboard (show/hide, reorder; persisted), quick actions, financial summary per currency, goals, today's/overdue tasks,
appointments (7 days), bills and debts due (14 days), projects, expiring documents (30 days), habits. Reports & Review module with
weekly/monthly/annual periods for finance, tasks, goals, habits, projects, assets, obligations and achievements. Daily/weekly/monthly/
annual personal reviews (one per period) with period statistics, wins, challenges, lessons, plans and mood.

## Tests
`DashboardTest` (4: every dashboard figure equals an independent SQL query — balances, month income/expense excluding transfers and
other months, goals, tasks, bills, documents — plus on-screen values, hidden cards, period summary and review upsert).

## Issues
Dashboard UI tests needed the same settings provider as `MainActivity` (test harness) — resolved with `TestRoot`.
