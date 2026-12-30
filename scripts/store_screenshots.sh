#!/usr/bin/env bash
# Captures the Google Play screenshots on the running emulator (store-screenshots workflow).
# For each language: clear the app, run StoreScreenshotsTest with sample data, pull the PNGs.
set -euo pipefail
PKG=io.github.sfary.tadbeer.debug
RUNNER=$PKG.test/androidx.test.runner.AndroidJUnitRunner
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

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
