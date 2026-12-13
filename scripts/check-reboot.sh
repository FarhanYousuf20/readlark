#!/usr/bin/env bash
# F03-AT04 on a running emulator: pause the sample, reboot the phone, reopen: the same sentence.
set -euo pipefail
cd "$(dirname "$0")/.."
ADB="${ADB:-adb}"
# One device only: never a phone that happens to be plugged in. Defaults to the first emulator.
export ANDROID_SERIAL="${ANDROID_SERIAL:-$("$ADB" devices | awk '/^emulator-/{print $1; exit}')}"
[ -n "$ANDROID_SERIAL" ] || { echo "no emulator running; set ANDROID_SERIAL"; exit 1; }
RUNNER=com.publicshare.readlark.e2e/androidx.test.runner.AndroidJUnitRunner
TEST=com.publicshare.readlark.e2e.PlaybackE2eTest
./gradlew -q :app:installDebug :e2e:installDebug
"$ADB" logcat -c
"$ADB" shell am instrument -w -e reboot 1 -e class "$TEST#at04BeforeTheRebootPause" "$RUNNER" > build/at04-1.txt 2>&1
PAUSED=$("$ADB" logcat -d -s AT04 | sed -n 's/.*paused \([0-9]*\).*/\1/p' | tail -1)
[ -n "$PAUSED" ] || { cat build/at04-1.txt; echo "AT04 FAILED before the reboot"; exit 1; }
"$ADB" reboot; "$ADB" wait-for-device
until [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
sleep 5
"$ADB" shell input keyevent KEYCODE_WAKEUP; "$ADB" shell wm dismiss-keyguard
"$ADB" shell am instrument -w -e pausedAt "$PAUSED" -e class "$TEST#at04AfterTheRebootResume" "$RUNNER" > build/at04-2.txt 2>&1
if grep -q 'OK (1 test)' build/at04-2.txt; then echo "AT04 passed (paused at $PAUSED s)"; else cat build/at04-2.txt; echo "AT04 FAILED"; exit 1; fi
