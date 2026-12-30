#!/usr/bin/env bash
# Captures the Google Play screenshots on the running emulator (store-screenshots workflow).
# For each language: clear the app, run StoreScreenshotsTest with sample data, pull the PNGs.
set -euo pipefail
PKG=io.github.sfary.tadbeer.debug
RUNNER=$PKG.test/androidx.test.runner.AndroidJUnitRunner
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# CI emulators often show "System UI / Launcher isn't responding" right after boot: hide such
# dialogs, let the system settle, and close anything already open.
adb shell settings put global hide_error_dialogs 1
adb shell input keyevent KEYCODE_HOME
sleep 45
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null

# Clean, consistent status bar (System UI demo mode).
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter
demo clock -e hhmm 0930
demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4
demo network -e mobile show -e datatype none -e level 4
demo notifications -e visible false

for loc in ar en; do
  adb shell pm clear "$PKG" >/dev/null
  # AppCompat syncs the app language once, on the first start after install/clear, and that sync
  # resets a language set before it. Start the app once so the language set below is kept.
  adb shell am start -W -n "$PKG/com.sfary.namaa.MainActivity" >/dev/null
  sleep 6
  adb shell am force-stop "$PKG"
  # Per-app language, as the language setting in the app sets it (Android 13+).
  adb shell cmd locale set-app-locales "$PKG" --locales "$loc" || true
  sleep 8
  echo "app locales: $(adb shell cmd locale get-app-locales "$PKG" | tr -d '\r')"
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null
  out=$(adb shell am instrument -w -e class com.sfary.namaa.StoreScreenshotsTest -e storeLocale "$loc" "$RUNNER")
  echo "$out"
  echo "$out" | grep -q "OK (1 test)" || { echo "Screenshot run failed for $loc"; exit 1; }
  mkdir -p "store/screenshots/$loc"
  for f in $(adb shell run-as "$PKG" ls "files/store/$loc" | tr -d '\r'); do
    adb exec-out run-as "$PKG" cat "files/store/$loc/$f" > "store/screenshots/$loc/$f"
  done
  ls -la "store/screenshots/$loc"
done
demo exit
