#!/usr/bin/env bash
# Starts an emulator on a Linux machine with KVM, for example on GitHub's runners. Usage: start-emulator.sh [api] [device]
set -euo pipefail
export PATH="$ANDROID_HOME/platform-tools:$PATH"
api=${1:-36}; device=${2:-pixel_6}
image="system-images;android-$api;google_apis;x86_64"
tools="$ANDROID_HOME/cmdline-tools/latest/bin"
# No licence is accepted here: without a terminal the install stops when one is missing.
"$tools/sdkmanager" --install "emulator" "platform-tools" "$image" < /dev/null > /tmp/sdkmanager.txt || { tail -30 /tmp/sdkmanager.txt; exit 1; }
echo no | "$tools/avdmanager" create avd --force -n test -k "$image" -d "$device" > /dev/null
nohup "$ANDROID_HOME/emulator/emulator" -avd test -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 4096 -cores 4 > /tmp/emulator.txt 2>&1 &
timeout 420 adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done' || { tail -40 /tmp/emulator.txt; exit 1; }
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell input keyevent 82
adb shell getprop ro.build.fingerprint
