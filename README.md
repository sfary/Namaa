# Tadbeer Life | تدبير حياتي — Personal Life Center

Native Android app by **Mohammed Ali Hamad** (independent developer) · first release 2026 · version 1.0.0

Package (applicationId) `io.github.sfary.tadbeer`. The app was developed under the working name *Namaa*; the Kotlin
namespace `com.sfary.namaa` and some internal identifiers keep that name, which users never see.

Tadbeer Life brings notes, money, goals, tasks and habits, calendar and reminders, projects, a document vault,
assets, reports and personal reviews into one private, offline app. Arabic (RTL) and English (LTR).

- **Offline and private:** no internet permission, no account, no cloud, no analytics, no AI.
- **Encrypted on the device:** SQLCipher database (AES-256), AES-256-GCM attachments, keys in the Android Keystore.
- **Exact money:** amounts are stored as integer minor units per currency; currencies are never mixed.
- **Encrypted, verified backups** that you store wherever you want.

## Project layout
```
namaa/
  core/domain/   pure Kotlin business rules (money, finance, recurrence, goals, habits, crypto, backup format)
  app/           Android app (Compose UI, Room/SQLCipher data layer, reminders, security, backup)
  app/schemas/   exported Room schemas (v1, v2) used by migration tests
  docs/          phase-0 architecture, phase reports, release documents
  scripts/       CI helpers (test summary, release smoke test)
```

## Build
Requirements: JDK 17+ (21 used), Android SDK with platform `android-37.2` and build-tools 37.

```bash
git clone https://github.com/sfary/Namaa.git namaa
cd namaa
./gradlew :core:domain:test :app:testDebugUnitTest   # unit + Robolectric tests
./gradlew :app:assembleDebug                          # debug APK
./gradlew :app:assembleRelease :app:bundleRelease     # minified release APK + AAB
./gradlew :app:connectedDebugAndroidTest              # instrumented tests (device/emulator)
```

Release signing: put a `release-signing.properties` file next to `settings.gradle.kts` (never commit it):
```
storeFile=/path/to/namaa.jks
storePassword=…
keyAlias=namaa
keyPassword=…
```
or set `NAMAA_STOREFILE`, `NAMAA_STOREPASSWORD`, `NAMAA_KEYALIAS`, `NAMAA_KEYPASSWORD`. Without them the release
build is signed with the debug key — fine for testing and sideloading, **not** for Google Play.

## Documentation
- [Release notes](docs/release/RELEASE-NOTES-1.0.0.md)
- [User guide (English)](docs/release/USER-GUIDE-EN.md) · [دليل المستخدم (العربية)](docs/release/USER-GUIDE-AR.md)
- [Build & installation](docs/release/BUILD-AND-INSTALL.md)
- [Technical architecture](docs/release/ARCHITECTURE.md) · [Database](docs/release/DATABASE.md)
- [Test report](docs/release/TEST-REPORT.md) · phase reports in `docs/phase-*`
