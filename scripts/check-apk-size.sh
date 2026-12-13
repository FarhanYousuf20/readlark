#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# TEST_STRATEGY §9, NFR-SIZE-01 (P6-01a): Readlark's release download is 30 MB or less per ABI, no
# model file is ever inside an APK, and the download grows by no more than 5% over the last release.
# Every per-ABI foss APK (P6-05: GitHub and F-Droid ship one per ABI) must be within the budget; the
# growth check follows the arm64-v8a APK, the largest (MediaPipe ships arm64 only). The universal APK
# is reported too. Every APK of both flavors is checked for models (play's models are asset packs).
# Usage: scripts/check-apk-size.sh   (after a release, record its size in config/apk-size-baseline)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
APKANALYZER="$SDK/cmdline-tools/latest/bin/apkanalyzer"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
LIMIT=30000000           # [A] 30 MB per ABI download (NFR-SIZE-01)
GROWTH_PERCENT=5         # fails on a jump of more than 5% over the last release
BASELINE="$ROOT/config/apk-size-baseline"
MODELS='\.(litertlm|tflite|task|onnx)$'

cd "$ROOT"
# The release-links guard (P5-06) needs an owner; a size check ships nothing, so a stand-in will do.
OWNER="$(grep -E '^readlark.githubOwner=' gradle.properties | cut -d= -f2)"
./gradlew -q :app:assembleFossRelease :app:assemblePlayRelease "-Preadlark.githubOwner=${OWNER:-sizecheck}"

fail=0
for apk in app/build/outputs/apk/foss/release/*.apk app/build/outputs/apk/play/release/*.apk; do
  if unzip -Z1 "$apk" | grep -Eq "$MODELS"; then
    echo "FAIL: a model file is inside $(basename "$apk"):"; unzip -Z1 "$apk" | grep -E "$MODELS"; fail=1
  fi
done

for apk in app/build/outputs/apk/foss/release/*.apk; do
  bytes="$("$APKANALYZER" apk download-size "$apk")"
  echo "Download size, $(basename "$apk"): $bytes bytes; limit $LIMIT"
  case "$apk" in
    *universal*) ;; # all ABIs in one file: reported, not a download any phone gets from Play
    *) [ "$bytes" -le "$LIMIT" ] || { echo "FAIL: over the 30 MB budget"; fail=1; } ;;
  esac
done
size="$("$APKANALYZER" apk download-size "$(ls app/build/outputs/apk/foss/release/*arm64-v8a*.apk)")"

if [ -f "$BASELINE" ]; then
  last="$(tr -dc '0-9' < "$BASELINE")"
  max=$(( last + last * GROWTH_PERCENT / 100 ))
  echo "Last release: $last bytes; allowed now: $max"
  [ "$size" -le "$max" ] || { echo "FAIL: grew more than ${GROWTH_PERCENT}% over the last release"; fail=1; }
else
  echo "No config/apk-size-baseline yet (written at the first release, P6-08): growth not checked"
fi

[ "$fail" -eq 0 ] && echo "APK size PASS" || { echo "APK size FAIL"; exit 1; }
