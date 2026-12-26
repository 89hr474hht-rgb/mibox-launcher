#!/usr/bin/env bash
# Installs a light build on the emulator adb is connected to, makes it Home, walks through its pages with the
# remote's keys and fails on any crash of the launcher. usage: test-android9.sh <apk> <folder for screenshots>
set -euo pipefail
apk=$1; shots=$2; pkg=com.gathin.tvhome
mkdir -p "$shots"
keys() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.4; done; }
shot() { sleep "${2:-2}"; adb exec-out screencap -p > "$shots/$1.png"; }
crashes() { adb logcat -d -b crash | grep -A25 "Process: $pkg" || true; }

adb install -r "$apk"
adb logcat -c || true
adb shell cmd package set-home-activity "$pkg/.MainActivity"
# As on the box itself, where Google's home is off: it would answer the Home key first.
if [ "${STOCK_HOME_OFF:-}" = 1 ]; then adb shell pm disable-user --user 0 com.google.android.tvlauncher; fi
keys 3
shot 1-home 8
keys 22 22 20 22 19 19 21
shot 2-home-moved
keys 3 19 19 19 22 22 22 22 22 23
shot 3-settings 3
for i in 1 2 3 4 5 6 7 8 9; do keys 20; shot "4-settings-$i" 1; done
keys 4 4 3
# Three hundred keys, the same ones every time.
RANDOM=7; some=(19 20 20 21 22 22 23 4)
adb shell "for k in $(for _ in $(seq 300); do printf '%s ' "${some[RANDOM % 8]}"; done); do input keyevent \$k; done"
keys 3
shot 5-after 4
adb shell dumpsys activity activities > "$shots/activities.txt"
grep -m1 -i resumedactivity "$shots/activities.txt"
adb logcat -d -s LaunchOS > "$shots/launchos.txt"
crashes | tee "$shots/crash.txt"
test ! -s "$shots/crash.txt" || { echo "the launcher crashed"; exit 1; }
grep -m1 -i resumedactivity "$shots/activities.txt" | grep -q "$pkg/" || { echo "LaunchOS is not the home"; exit 1; }
