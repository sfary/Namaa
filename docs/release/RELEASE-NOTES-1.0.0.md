# Tadbeer Life 1.0.0 — Release Notes

**Tadbeer Life | تدبير حياتي — Personal Life Center** · Developed by Mohammed Ali Hamad · First release 2026
Version name `1.0.0`, build number (versionCode) `1`, package `io.github.sfary.tadbeer`, Android 8.0+ (API 26), target API 36.

## What's in 1.0.0
| Module | Highlights |
|--------|-----------|
| Dashboard | Customisable cards (show/hide, reorder); per-currency balance and month income/expense/savings; goals, today's & overdue tasks, appointments, bills & debts due, projects, expiring documents, habits; quick actions |
| Notes & knowledge | Notes and daily journal, Markdown rich text with preview and checklists, autosave, folders, categories, tags, full-text search (Arabic & English), pin, archive, recycle bin, encrypted attachments, links to any record |
| Personal finance | Accounts in any currency, income/expense/transfer (transfers never count as income or expense; cross-currency transfers), custom categories, recurring income & bills, monthly/annual budgets with alerts, debts with partial payments, net worth, daily/weekly/monthly/annual reports |
| Goals | Seven categories, five progress modes (manual, target value, savings with linked account, milestones, tasks), milestones, related tasks/transactions/projects/notes/documents, history, monthly savings needed |
| Tasks & habits | Subtasks, priorities, due date/time, reminders, recurrence (daily/weekly days/monthly/yearly), postpone; habits with targets per period, streaks, completion rate |
| Calendar & reminders | Month/week/day; events, appointments, custom reminders and every module's dates; notifications with Done/Snooze; exact alarms when allowed; re-planned after reboot, update, time and time-zone changes |
| Projects | Automatic/manual progress, budget vs expenses, overdue tasks, milestones, risks, documents, files, history |
| Document vault | Categories, issue/expiry dates, expiry reminders, related project/asset, encrypted files, sensitive documents (no screenshots, PIN re-check) |
| Assets & maintenance | Warranty, maintenance history (optionally as expenses), next maintenance from interval, cost of ownership |
| Reports & review | Period reports for every module, achievements, daily/weekly/monthly/annual reviews with reflections and plans |
| Settings | Arabic/English (RTL/LTR), theme, primary currency, date format, Western/Arabic-Indic digits, week start, notifications, security, backup, restore, export, storage, About |

## Security and privacy
- No `INTERNET` permission (also `ACCESS_NETWORK_STATE` removed); no accounts, cloud, analytics or AI.
- SQLCipher (AES-256) database with a random key wrapped by the Android Keystore; AES-256-GCM attachments with per-file keys.
- Android cloud backup and device-transfer extraction disabled.
- PIN (PBKDF2-HMAC-SHA256, 120,000 iterations, random salt) with biometric option, auto-lock, escalating lockout, screenshot blocking.
- Privacy policy in Arabic and English, available offline in the app (Settings and About) and published at https://sfary.github.io/Namaa/privacy-policy/ from the same text.
- Encrypted backups (PBKDF2 210,000 iterations → AES-256-GCM chunked stream, authenticated header), verified after writing; restore with full verification and automatic rollback.

## Database
Schema version 2 (v1 → v2 migration adds anchor dates for recurring bills and tasks). See [DATABASE.md](DATABASE.md).

## Known limitations
- Reminder timing depends on Android: Doze, battery optimisation, or turned-off notification / exact-alarm permissions can delay or block reminders. Tadbeer Life shows the permission state but cannot guarantee delivery.
- Currencies are not converted (no exchange rates offline); totals are shown per currency.
- Rich text is a Markdown subset, not a WYSIWYG editor.
- No home-screen widgets, cloud sync or tablet-specific layouts in 1.0.0.
- No PIN recovery by design; a forgotten PIN requires reinstalling and restoring a backup.
- The supplied APK is signed with a development (debug) key; sign with your own release key before publishing (see BUILD-AND-INSTALL.md).
- Verified on the Android emulator (API 34) in CI and on the JVM; testing on physical phones from different manufacturers is recommended before wide distribution.
