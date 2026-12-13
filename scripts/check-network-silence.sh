#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# A5 AT-06 and F10-AT03 (P5-06): normal use for 30 minutes on an emulator while the system's own
# per-app network counters (netstats, counted in the kernel) watch Readlark. Pass: zero bytes sent or
# received by Readlark. Normal use is the e2e flows looped (import, play, Reader, Settings, Storage,
# Diagnostics and its share, About and its links, the donation card, media commands, process death);
# the model download tests are left out, since a download is the one allowed exception and goes
# through the system's downloader. Links open in the browser, which counts against the browser.
# Usage: scripts/check-network-silence.sh [minutes]   (one emulator running; default 30)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
PKG=com.appsforlife.readlark
CODE=com.publicshare.readlark # the e2e package and class names keep the code's package
RUNNER="$CODE.e2e/androidx.test.runner.AndroidJUnitRunner"
MINUTES="${1:-30}"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"

FLOWS=(
  LibraryE2eTest PlaybackE2eTest SettingsE2eTest StorageE2eTest DiagnosticsE2eTest AboutE2eTest
  DonationE2eTest ShareE2eTest MediaCommandsE2eTest MediaSurfacesE2eTest ProcessDeathE2eTest
  ScanE2eTest FirstRunE2eTest F10AccessibilityE2eTest
)
# The natural voice reads only if a model was staged: scripts/push-models.sh <dir> --stage
if [ -n "$("$ADB" shell ls /data/local/tmp/readlark-models/phonon_int8.litertlm 2>/dev/null | tr -d '\r')" ]; then
  FLOWS+=(VoiceLadderE2eTest BenchmarkE2eTest)
fi

(cd "$ROOT" && ./gradlew -q :app:assembleDebug :e2e:assembleDebug)
"$ADB" install -r -t "$ROOT/app/build/outputs/apk/foss/debug/app-foss-universal-debug.apk" >/dev/null
"$ADB" install -r -t "$ROOT/e2e/build/outputs/apk/debug/e2e-debug.apk" >/dev/null

uid_of() { "$ADB" shell pm list packages -U "$PKG" | tr -d '\r' | sed -n "s/^package:$PKG uid:\([0-9]*\)$/\1/p"; }
UID_APP="$(uid_of)"
[ -n "$UID_APP" ] || { echo "AT-06: $PKG is not installed" >&2; exit 2; }

# Bytes received plus sent by $UID_APP on every network, from the kernel's counters.
app_bytes() {
  "$ADB" shell dumpsys netstats --poll >/dev/null
  "$ADB" shell dumpsys netstats detail | tr -d '\r' | awk -v u="uid=$UID_APP " '
    /^UID stats:/ { on = 1; next }
    /^UID tag stats:/ { on = 0 }
    on && /ident=/ { take = index($0, u) > 0; next }
    on && take && /st=/ {
      for (i = 1; i <= NF; i++) {
        if ($i ~ /^rb=/) sum += substr($i, 4)
        if ($i ~ /^tb=/) sum += substr($i, 4)
      }
    }
    END { print sum + 0 }'
}

before="$(app_bytes)"
echo "AT-06: uid $UID_APP, $before bytes before; $MINUTES min of normal use"
end=$(( $(date +%s) + MINUTES * 60 ))
runs=0; failed=()
while [ "$(date +%s)" -lt "$end" ]; do
  for flow in "${FLOWS[@]}"; do
    [ "$(date +%s)" -lt "$end" ] || break
    out="$("$ADB" shell am instrument -w -e class "$CODE.e2e.$flow" "$RUNNER" | tr -d '\r')"
    runs=$((runs + 1))
    grep -q '^OK (' <<<"$out" || failed+=("$flow")
  done
done
[ "$(uid_of)" = "$UID_APP" ] || { echo "AT-06: the app was reinstalled during the run" >&2; exit 2; }
after="$(app_bytes)"

echo "AT-06: $runs flow runs; flows that failed (not AT-06's concern, reported): ${failed[*]:-none}"
if [ "$after" -eq "$before" ]; then
  echo "AT-06 PASS: Readlark sent and received 0 bytes in $MINUTES min"
else
  echo "AT-06 FAIL: Readlark moved $((after - before)) bytes (see: adb shell dumpsys netstats detail)" >&2
  exit 1
fi
