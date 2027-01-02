#!/usr/bin/env bash
# Installs an APK on the running emulator, opens it and visits every tab.
# Use: .github/smoke-test.sh <apk> <expected version name> <picture folder>
set -euo pipefail
apk=$1 version=$2 pictures=$3
app=com.jodmdia.drumtuner
adb=$ANDROID_HOME/platform-tools/adb
mkdir -p "$pictures"

"$adb" uninstall "$app" > /dev/null 2>&1 || true
"$adb" install "$apk"
"$adb" shell dumpsys package "$app" | grep -m1 "versionName=$version"
"$adb" shell pm grant "$app" android.permission.RECORD_AUDIO
"$adb" logcat -c
"$adb" shell am start -W -n "$app/.MainActivity" | grep -E "Status|TotalTime"

# Prints the middle of the element with this text, waiting up to 30 seconds for it.
place() {
  for _ in $(seq 15); do
    "$adb" shell uiautomator dump /sdcard/window.xml > /dev/null 2>&1 || true
    "$adb" exec-out cat /sdcard/window.xml 2> /dev/null | python3 -c '
import re, sys
found = re.search(r"text=\"" + re.escape(sys.argv[1]) + r"\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", sys.stdin.read())
if not found: sys.exit(1)
a, b, c, d = map(int, found.groups())
print((a + c) // 2, (b + d) // 2)' "$1" && return 0
    sleep 2
  done
  echo "'$1' is not on the screen" >&2
  "$adb" exec-out screencap -p > "$pictures/missing.png"
  return 1
}

skip=$(place Skip)
process=$("$adb" shell pidof "$app" | tr -d '\r')
"$adb" shell input tap $skip
for tab in Kit Learn Click Lugs Tuner; do
  spot=$(place "$tab")
  "$adb" shell input tap $spot
  sleep 3
  "$adb" exec-out screencap -p > "$pictures/$tab.png"
  echo "opened $tab"
done
if "$adb" logcat -d -b crash | grep -A20 "$app"; then echo "The app crashed"; exit 1; fi
now=$("$adb" shell pidof "$app" | tr -d '\r')
[ "$process" = "$now" ] || { echo "The process changed from $process to $now"; exit 1; }
"$adb" shell dumpsys activity activities | grep -m1 -E "mResumedActivity|ResumedActivity:" | grep "$app"
echo "Smoke test passed on Android $("$adb" shell getprop ro.build.version.release | tr -d '\r')"
