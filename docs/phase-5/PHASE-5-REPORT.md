# Phase 5 — Calendar & Reminders · Completion Report

**Acceptance decision: APPROVED** — AT-012 and AT-013 pass on the CI emulator (API 34); planning logic verified on the JVM.

## Features
Calendar month grid / week / day agenda merging events and appointments (recurring, multi-day, all-day), custom reminders, task
deadlines, recurring bills and income, debt due dates, document expiry and maintenance. Event and reminder editors with repetition.
Reminder planner for every source (respecting per-type settings and habit targets already met), `AlarmManager` scheduling (exact when
the user allows it, inexact otherwise), bookkeeping for cancellation, notification channels, Done/Snooze actions (snoozes persisted),
re-planning after reboot, package update, time and time-zone change, daily WorkManager safety net, notification deep links, and a
Notifications settings screen with live permission state, battery guidance and a test notification.

## Tests
`RemindersTest` (8, JVM: every reminder source and time, settings toggles, exact/inexact and stale-alarm cancellation, Berlin DST and
Riyadh time-zone conversion keeping local clock time, notification with Done/Snooze actions, agenda merging, multi-day events, deep links);
`RemindersOnDeviceTest` (emulator: real notification delivered within 60 s; alarms rescheduled by the boot receiver after being cleared).

## Issues
| Issue | Status |
|-------|--------|
| `AlarmScheduler.isScheduled()` never matched (lookup intent lacked the action). Found by RemindersTest. | **Resolved** |
| Delivery on physical phones with aggressive OEM battery managers is not verified (emulator only). | Open — manual check recommended; documented to users. |
