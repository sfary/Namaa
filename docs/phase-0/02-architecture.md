# 02 — Architecture

## 1. Style
Clean Architecture + MVVM, unidirectional data flow.

```
 ┌──────────────── :app (Android) ────────────────────────────────┐
 │ presentation  ui/<feature>/  Screen (Compose) ← ViewModel       │
 │                    │ StateFlow<UiState>   ▲ events               │
 │ data          data/  Repositories → Room DAOs → SQLCipher DB     │
 │                      SettingsRepository → DataStore              │
 │ security      security/  Keystore, PIN hashing, app lock         │
 │ platform      reminders/ backup/ attachments/ (Android APIs)     │
 └───────────────────────────│────────────────────────────────────┘
                             ▼ depends on
 ┌──────────────── :core:domain (pure Kotlin/JVM) ────────────────┐
 │ Money & currency math, finance calculators (balances, budgets,  │
 │ savings rate, net worth), goal progress, recurrence engine,      │
 │ habit streaks, reminder planning rules, backup container crypto  │
 │ (chunked AES-256-GCM + PBKDF2), CSV writer, Markdown parser       │
 └─────────────────────────────────────────────────────────────────┘
```

* `:core:domain` has **no Android dependency**, so the business rules that must be correct (money, budgets, progress, recurrence, streaks, backup encryption) are unit-tested on the JVM in milliseconds and independently of the UI.
* `:app` holds Room entities/DAOs (Room needs Android), repositories, ViewModels and Compose UI.
* Dependency rule: `ui → data/repository → dao`, `ui/data → domain`. Domain never imports app code.

## 2. Technology stack
Kotlin, Jetpack Compose + Material 3, Navigation Compose, Room (KSP) on SQLCipher (`net.zetetic:sqlcipher-android`), DataStore Preferences, Coroutines + Flow, WorkManager, AlarmManager + NotificationCompat, AndroidX Biometric, AppCompat (per-app language API), Android Keystore. Tests: JUnit4, kotlinx-coroutines-test, Robolectric (JVM Room/Compose tests), AndroidX Test + Compose UI Test (instrumented on emulator).

Dependency injection: a hand-written `AppContainer` created in `NamaaApp.onCreate()` (lazy singletons) and a `viewModelFactory {}` helper. This avoids annotation-processor coupling, keeps the object graph explicit, and is trivial to replace in tests.

## 3. Package layout (`com.sfary.namaa`)
```
NamaaApp, MainActivity, AppContainer
core/        formatting (money, dates, digits), result types, time provider
data/db/     NamaaDatabase, converters, entities/, dao/, migrations/
data/repo/   one repository per aggregate (NotesRepository, FinanceRepository, …)
data/settings SettingsRepository (DataStore), AppSettings model
security/    KeyManager (Keystore), DatabaseKeyProvider, PinHasher, AppLockManager
attachments/ AttachmentStore (encrypted files, FileProvider export)
reminders/   ReminderPlanner, AlarmScheduler, receivers, NotificationHelper, RescheduleWorker
backup/      BackupManager, RestoreManager, Exporter
ui/theme     colors, typography, shapes, NamaaTheme
ui/components shared Compose components
ui/navigation routes, NavHost, bottom bar
ui/<feature> dashboard, notes, finance, goals, tasks, habits, calendar, projects, documents, assets, reports, settings, about, lock
```

## 4. Data flow
DAO queries return `Flow`; repositories combine/map them; ViewModels expose `StateFlow<UiState>` via `stateIn(WhileSubscribed(5000))`; screens collect with `collectAsStateWithLifecycle`. Writes are `suspend` functions executed in `viewModelScope`; multi-table writes run in `withTransaction {}`. Because Room invalidates flows on commit, every screen (including the dashboard) recomputes from the database after any change.

## 5. Money
`Money(minor: Long, currency: String)`. Fraction digits from `java.util.Currency` (e.g. KWD/BHD/OMR 3, JPY 0, default 2). Parsing user input goes through `BigDecimal` with `RoundingMode.HALF_EVEN`, rejecting more decimals than the currency allows. Sums use `Math.addExact` (overflow → error, never silent wrap). Aggregates are always grouped by currency.

## 6. Security
* **Database**: SQLCipher. On first launch a 32-byte random passphrase is generated (`SecureRandom`), encrypted with an AES-256-GCM key held in the Android Keystore (`namaa_db_key_wrap`, non-exportable), and the wrapped blob is written to `noBackupFilesDir/keys/db.key`. Room opens the DB through `SupportOpenHelperFactory(passphrase)`.
* **Attachments**: each file encrypted with AES-256-GCM (chunked stream format shared with backups) under a separate Keystore key; stored in `filesDir/attachments/<uuid>.bin`. Opening a file decrypts into `cacheDir/open/` and shares via `FileProvider` with a read grant; the cache directory is cleared on app start and when the app goes to background.
* **App lock**: PIN (4–8 digits) stored as PBKDF2-HMAC-SHA256 (120 000 iterations, 16-byte salt). Optional biometric unlock (BiometricPrompt, `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` fallback disabled to keep PIN as the app factor). Lock on cold start and after the configured background timeout. Five wrong PINs → 30 s delay, doubling.
* `FLAG_SECURE` optional (on by default when a PIN is set).
* `allowBackup="false"`, `dataExtractionRules` exclude everything, no `INTERNET` permission.

## 7. Reminders and notifications
Sources: task reminders, event reminders (start − offset), recurring bill/income due (due − N days at default reminder time), debt due, document expiry (expiry − N days), maintenance due, habit daily time, custom reminders, snoozed reminders.

`ReminderPlanner` (pure logic in domain + DAO queries in app) produces the list of upcoming `PlannedReminder(key, triggerLocal, title, text, deepLink)` within a horizon (next 14 days, capped at 200). `AlarmScheduler` converts local times to epoch using the **current** system zone, cancels alarms no longer planned and sets new ones (`setExactAndAllowWhileIdle` if `canScheduleExactAlarms()`, else `setAndAllowWhileIdle`). Scheduled keys are persisted so they can be cancelled after process death.

Re-plan triggers: any write to a reminder-bearing table (repository calls `reminderSync.request()`, debounced), `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED` (not used — DB requires unlock), `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`, and a daily periodic `RescheduleWorker`.

`ReminderReceiver` posts the notification on the matching channel (tasks, calendar, finance, documents, habits, general). Actions: **Done** (completes a task / logs a habit / dismisses) and **Snooze** (10 min, persisted in `snoozes`). Exact delivery is not promised: Doze, battery optimisation, revoked exact-alarm or notification permission can delay or block; Settings → Notifications shows the live permission state with buttons to fix it.

## 8. Backup container format (`.namaabak`)
```
magic "NAMAABK1" (8) | header length (4) | header JSON (UTF-8) | encrypted stream
header: {format:1, kdf:"PBKDF2WithHmacSHA256", iterations:210000, salt:b64(16),
         noncePrefix:b64(7), chunkSize:65536, verifier:b64(32), createdAt, appVersion, schemaVersion}
key material = PBKDF2(password, salt, iterations, 512 bits) → encKey(256) ‖ macKey(256)
verifier = HMAC-SHA256(macKey, "NAMAA-BACKUP-VERIFY")  → wrong password detected before decryption
stream = sequence of chunks; each chunk = AES-256-GCM(encKey, nonce = noncePrefix ‖ counter(4) ‖ lastFlag(1),
         AAD = SHA-256(header bytes)) ; ciphertext length = plaintext + 16-byte tag
```
Truncation is detected because the final chunk must carry `lastFlag=1`; reordering is detected through the counter in the nonce; header tampering through the AAD; corruption through the GCM tag. The plaintext is a ZIP: `manifest.json`, `database/namaa.db`, `attachments/<file>`. The manifest lists SHA-256 and size of every entry and table row counts.

Create: checkpoint WAL → `sqlcipher_export` into a plaintext temp DB in `cacheDir` → build ZIP → encrypt into temp file → **verify** (re-read, decrypt, check every hash, `PRAGMA integrity_check` on extracted DB) → copy to the SAF URI → re-read the URI and compare SHA-256 → only then report success and store `lastBackupAt`. Temp plaintext files are deleted in `finally`.

Restore: copy URI to cache → parse header → verify password → decrypt to temp dir → verify manifest hashes → open extracted DB read-only, `integrity_check`, read `user_version` (must be ≤ current schema) → show summary (date, app version, counts) → user confirms → close Room → move current DB + attachments to `restore-safety/` → import (plaintext → SQLCipher via `sqlcipher_export`) and install attachments re-encrypted with the device key → open Room (runs migrations) → on any failure restore the safety copy → restart the app process.

## 9. Localization
`values/strings.xml` (English) and `values-ar/strings.xml` (Arabic) with identical keys (a unit test checks key parity). Language switch uses `AppCompatDelegate.setApplicationLocales()` (persisted by AppCompat's `autoStoreLocales` service, native per-app language on Android 13+). Compose layout direction follows the locale automatically; icons that imply direction use `AutoMirrored` variants. Numbers and dates are formatted with the active locale plus the user's digit preference (`-u-nu-latn` / `-u-nu-arab`).

## 10. Error handling
Repositories validate input and throw `ValidationException(messageRes)`; ViewModels catch and expose a one-shot message. Unexpected exceptions are caught at the ViewModel boundary and shown as a generic error; nothing is sent anywhere.
