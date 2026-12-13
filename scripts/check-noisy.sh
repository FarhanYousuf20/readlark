#!/usr/bin/env bash
# UF7 / F03-AT07 on a running google_apis emulator: headphones out pause playback within 200 ms.
# Only the system or root can send ACTION_AUDIO_BECOMING_NOISY, so this script sends it as root
# while PlaybackE2eTest#uf7HeadphonesOutPauseWithin200ms plays the sample and times the pause.
set -euo pipefail
cd "$(dirname "$0")/.."
ADB="${ADB:-adb}"
# One device only: never a phone that happens to be plugged in. Defaults to the first emulator.
export ANDROID_SERIAL="${ANDROID_SERIAL:-$("$ADB" devices | awk '/^emulator-/{print $1; exit}')}"
[ -n "$ANDROID_SERIAL" ] || { echo "no emulator running; set ANDROID_SERIAL"; exit 1; }
./gradlew -q :app:installDebug :e2e:installDebug
"$ADB" root >/dev/null; "$ADB" wait-for-device
"$ADB" logcat -c
"$ADB" shell am instrument -w -e noisy true \
  -e class com.publicshare.readlark.e2e.PlaybackE2eTest#uf7HeadphonesOutPauseWithin200ms \
  com.publicshare.readlark.e2e/androidx.test.runner.AndroidJUnitRunner > build/uf7.txt 2>&1 &
RUN=$!
for _ in $(seq 1 120); do
  if "$ADB" logcat -d -s UF7 | grep -q ready; then break; fi
  sleep 1
done
"$ADB" shell am broadcast -a android.media.AUDIO_BECOMING_NOISY >/dev/null
wait $RUN || true
"$ADB" logcat -d -s UF7 | grep 'paused' || true
"$ADB" unroot >/dev/null 2>&1 || true
if grep -q 'OK (1 test)' build/uf7.txt; then echo "UF7 passed"; else cat build/uf7.txt; echo "UF7 FAILED"; exit 1; fi
