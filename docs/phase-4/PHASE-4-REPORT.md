# Phase 4 — Goals, Tasks & Habits · Completion Report

**Acceptance decision: APPROVED** — AT-009, AT-010, AT-011 pass.

## Features
Goals (7 categories incl. custom, priority, status, start/target dates, five progress modes: manual, target value, savings amount with
optional linked savings account, milestones, tasks; milestones; related tasks, transactions, projects, notes, documents, files;
activity history; remaining amount and monthly savings needed). Tasks (notes, priority, category, due date/time, reminder, subtasks,
goal/project links, daily/weekly-on-days/monthly/yearly repetition with series anchor, postpone, reopen, Today/Upcoming/All/Done views,
quick add). Habits (daily/weekly/monthly with target count, check-in and undo, current/best streak, completion rate, 5-week grid,
optional reminder time, archive).

## Tests
`GoalProgressTest` (5), `HabitStatsTest` (4), `PlanningRepositoryTest` (9: goal–task relations and deletion, financial goal following
a linked account, target/manual/milestone progress, validation, recurring task next occurrence incl. month-end and reminder offset,
missed dates/weekdays/until, views/postpone/reopen, habits), `PlannerUiTest` (1).

## Issues
UI test timing (Room notification vs main looper) — resolved with the shared wait helper. No open defects.
