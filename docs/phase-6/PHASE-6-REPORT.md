# Phase 6 — Projects, Documents & Assets · Completion Report

**Acceptance decision: APPROVED** — AT-016 passes (JVM and emulator).

## Features
Projects (dates, budget, priority, status, automatic/manual progress, overdue tasks, budget vs linked expenses, milestones, tasks,
expenses, risks with probability/impact/mitigation/status, documents, notes, files, history). Document vault (9 categories + custom,
issue/expiry dates, expiry filter and reminders, related project/asset, encrypted files, sensitive flag → FLAG_SECURE while open and
PIN re-check). Assets (types, purchase/current value, serial, warranty status, maintenance interval and next date, maintenance and repair
history optionally posted as expenses, linked documents and expenses, cost of ownership counting each expense once, disposal).

## Tests
`ProjectsTest` (4, domain), `VaultRepositoryTest` (3: project progress/budget/risks/deletion; documents filters, attachment round-trip,
validation; asset maintenance, ownership cost, deletion), `SensitiveDocumentUiTest` (1), `NotesOnDeviceTest` (Keystore attachments on device).

## Issues
Lint `ContextCastToActivity` (3 errors) — resolved with `LocalActivity`. No open defects.
