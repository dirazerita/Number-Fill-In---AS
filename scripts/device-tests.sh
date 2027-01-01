#!/usr/bin/env bash
# Runs the :device tests against an installed build on the one connected device or emulator.
# Usage: device-tests.sh <app.apk> <device-tests.apk> <out dir> [am instrument arguments...]
set -euo pipefail
export PATH="$ANDROID_HOME/platform-tools:$PATH"
app=$1; tests=$2; out=$3; shift 3
package=com.jodmdia.numberfillin
runner=$package.device/androidx.test.runner.AndroidJUnitRunner
folder=/sdcard/Android/media/$package.device/out

adb uninstall $package >/dev/null 2>&1 || true
adb install -r "$app"
adb install -r "$tests"
adb logcat -c || true
timeout 600 adb shell am instrument -w -r \
  -e additionalTestOutputDir "$folder" \
  -e androidx.benchmark.suppressErrors EMULATOR,LOW-BATTERY \
  "$@" "$runner" | tee /tmp/instrument.txt | grep -Ev "^INSTRUMENTATION_STATUS: (id|numtests|current|test_)" || true
mkdir -p "$out"
adb pull "$folder/." "$out" || true
# The exit code of "am instrument" is always 0, so read its words.
if ! grep -q "^OK (" /tmp/instrument.txt; then
  echo "---- device log ----"
  adb logcat -d -v brief "*:W" | grep -iE "numberfillin|AndroidRuntime|FATAL" | tail -150 || true
  exit 1
fi
