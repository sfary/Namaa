#!/usr/bin/env bash
# Installs the R8-minified release APK on the running emulator, launches it, and fails if the
# app crashes or is not running after start-up. Used by CI after the instrumented tests.
set -euo pipefail
APK=app/build/outputs/apk/release/app-release.apk
PKG=io.github.sfary.tadbeer
# The Kotlin namespace (activity class package) differs from the applicationId.
ACTIVITY=com.sfary.namaa.MainActivity
adb uninstall "$PKG" >/dev/null 2>&1 || true
adb install -r "$APK"
adb logcat -c
adb shell am start -W -n "$PKG/$ACTIVITY"
sleep 8
if adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime: Process: $PKG" ; then
  echo "Release build crashed on start-up"; adb logcat -d | tail -80; exit 1
fi
PID=$(adb shell pidof "$PKG" || true)
if [ -z "$PID" ]; then echo "Release build is not running after launch"; adb logcat -d | tail -80; exit 1; fi
echo "Release build launched and running (pid $PID)"
