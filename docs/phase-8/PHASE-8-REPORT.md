# Phase 8 — Security & Backup · Completion Report

**Acceptance decision: APPROVED** — AT-017, AT-018, AT-019 pass (JVM; SQLCipher path on the emulator).

## Features
PIN lock (PBKDF2-HMAC-SHA256, salted, constant-time), biometric unlock (BIOMETRIC_STRONG), lock on start and after a chosen delay,
escalating lockout, screenshot blocking, sensitive-document re-check. Encrypted `.namaabak` backups (database snapshot via
`sqlcipher_export`, decrypted attachments, manifest with per-entry SHA-256 and counts; PBKDF2 210k → AES-256-GCM chunked stream with
authenticated header and separate wrong-password verifier), verified after writing and after copying to the user's chosen location.
Restore with full verification, summary and warning, safety copy and automatic rollback, attachments re-encrypted for the device,
migrations for older backups. CSV/Markdown export, storage information, erase all data, unreadable-database recovery screen.

## Tests
Domain `SecurityAndBackupTest` (7: PIN hashing, lockout, streaming AEAD compatibility, backup round trip, wrong password / bit flip /
truncation / header tampering / foreign file / newer format, password strength, CSV quoting & formula injection);
`BackupRestoreTest` (4: round trip incl. attachment bytes and no plaintext in the file, verified copy at the chosen location and temp
cleanup, damaged/foreign backups rejected with data untouched, failed restore rolls back); `AppLockTest` (2), `LockScreenUiTest` (1);
`BackupOnDeviceTest` (emulator: SQLCipher export/import, Keystore attachments, database still encrypted after restore).

## Issues
Robolectric tests shared one DataStore across tests (harness) — resolved with per-container settings files.
