# Build and Installation

## Install the APK on a phone
1. Copy `namaa-1.0.0-release.apk` to the phone (USB, cable transfer, or a file app).
2. Open it. Android asks to allow installs from that source the first time — allow it for the file app you used.
3. Tap **Install**, then **Open**.

Requirements: Android 8.0 (API 26) or newer. Size about 10 MB (includes SQLCipher native libraries for all CPU types).

With a computer: `adb install namaa-1.0.0-release.apk`.

### First start checklist
- Settings → Language: العربية or English (or follow the system).
- Settings → Primary currency.
- Settings → Notifications: allow notifications; on Android 12+ also allow **Exact alarms** for on-time reminders.
- Settings → Security: set a PIN (and biometrics) if you want the app locked.
- Settings → Backup: make your first encrypted backup once you have data.

## Build from source
```bash
git clone https://github.com/sfary/Namaa.git namaa
cd namaa
./gradlew :app:assembleRelease          # app/build/outputs/apk/release/app-release.apk
./gradlew :app:bundleRelease            # app/build/outputs/bundle/release/app-release.aab
```
Toolchain verified: AGP 9.5.3, Gradle 9.9.4 (wrapper), Kotlin 2.3.21, KSP 2.3.16, JDK 21, compileSdk 37.2, targetSdk 36, minSdk 26.

### Signing for distribution
The repository contains **no private keys**. Create one once and keep it safe (losing it means you cannot update the app):
```bash
keytool -genkeypair -v -keystore namaa.jks -alias namaa -keyalg RSA -keysize 4096 -validity 10000
```
Then create `release-signing.properties` in the project root (ignored by git) as described in the README and rebuild.
For Google Play, upload the **AAB** and enrol in Play App Signing.

## Continuous integration
`.github/workflows/namaa-android.yml` runs on every push:
domain tests → Robolectric/unit tests → lint → debug/release APK + AAB → instrumented tests on an API 34 emulator
→ release APK installed and launched on the emulator (smoke test). Every test case and the totals are printed in the job log.

`.github/workflows/pages.yml` publishes the privacy policy to GitHub Pages whenever its text changes (see `PRIVACY-AND-PLAY-CONSOLE.md`).
