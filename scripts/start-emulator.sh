#!/usr/bin/env bash
# Starts an emulator on a Linux machine with KVM, for example on GitHub's runners. Usage: start-emulator.sh [api] [device]
set -euo pipefail
export PATH="$ANDROID_HOME/platform-tools:$PATH"
api=${1:-36}; device=${2:-pixel_6}
image="system-images;android-$api;google_apis;x86_64"
tools="$ANDROID_HOME/cmdline-tools/latest/bin"
# avdmanager and the emulator do not look in the same place by themselves.
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
say() { echo "$(date -u +%T) $*"; }

# No licence is accepted here: without a terminal the install stops when one is missing.
"$tools/sdkmanager" --install "emulator" "platform-tools" "$image" < /dev/null > /tmp/sdkmanager.txt 2>&1 || { tail -30 /tmp/sdkmanager.txt; exit 1; }
say "installed"
missing=$(LD_LIBRARY_PATH="$ANDROID_HOME/emulator/lib64:$ANDROID_HOME/emulator/lib64/qt/lib" ldd "$ANDROID_HOME/emulator/qemu/linux-x86_64/qemu-system-x86_64-headless" | grep "not found" || true)
[ -z "$missing" ] || { echo "Libraries that this machine lacks:"; echo "$missing"; }
"$ANDROID_HOME/emulator/emulator" -accel-check || true
echo no | "$tools/avdmanager" create avd --force -n test -k "$image" -d "$device" > /dev/null
say "device made"
nohup "$ANDROID_HOME/emulator/emulator" -avd test -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu swiftshader_indirect -memory 4096 -cores 4 > /tmp/emulator.txt 2>&1 &
pid=$!
for _ in $(seq 1 100); do
  state=$(timeout 10 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)
  [ "$state" = 1 ] && break
  kill -0 $pid 2>/dev/null || { say "the emulator stopped"; tail -60 /tmp/emulator.txt; exit 1; }
  sleep 4
done
[ "${state:-}" = 1 ] || { say "not started in time"; adb devices; tail -60 /tmp/emulator.txt; exit 1; }
say "started"
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell input keyevent 82
adb shell getprop ro.build.fingerprint
