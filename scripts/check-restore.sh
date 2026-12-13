#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# F09-AT07 / M7: play the sample to a point, back it up, clear the app (a clean phone for it),
# restore, then check the book is listed with "File not found" and that sharing the same PDF again
# opens it at the same sentence. One emulator running (a Google APIs image).
# Usage: scripts/check-restore.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
PKG=com.appsforlife.readlark
CODE=com.publicshare.readlark # the e2e package and class names keep the code's package
E2E="$CODE.e2e/androidx.test.runner.AndroidJUnitRunner"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"

(cd "$ROOT" && ./gradlew -q :app:installDebug :e2e:installDebug)
step() {
    local out
    out="$("$ADB" shell am instrument -w -e restoreStep "$1" -e class "$CODE.e2e.BackupRestoreE2eTest" "$E2E")"
    echo "$out" | grep -q '^OK (2 tests)' || { echo "$out"; echo "FAIL: restore step $1"; exit 1; }
}

step 1
"$ADB" shell bmgr enable true >/dev/null
TRANSPORT="$("$ADB" shell bmgr list transports | tr -d '\r *' | grep 'LocalTransport$' | head -1)"
[ -n "$TRANSPORT" ] || { echo "FAIL: no local backup transport on this image"; exit 1; }
"$ADB" shell bmgr transport "$TRANSPORT" >/dev/null
"$ADB" shell bmgr init "$TRANSPORT" >/dev/null # start from an empty set: older package metadata there can break a restore
out="$("$ADB" shell bmgr backupnow "$PKG" | tr -d '\r')"
echo "$out" | grep -q "$PKG with result: Success" || { echo "$out"; echo "FAIL: the app was not backed up"; exit 1; }

"$ADB" shell pm clear "$PKG" >/dev/null
TOKEN="$("$ADB" shell bmgr list sets | tr -d '\r' | awk -F: 'NF > 1 {gsub(/ /, "", $1); print $1; exit}')"
[ -n "$TOKEN" ] || { echo "FAIL: no restore set"; exit 1; }
"$ADB" shell bmgr restore "$TOKEN" "$PKG" | tr -d '\r' | grep -q 'restoreFinished: 0' \
    || { echo "FAIL: bmgr restore did not finish"; exit 1; }
"$ADB" shell run-as "$PKG" ls databases/library.db >/dev/null || { echo "FAIL: nothing was restored"; exit 1; }

step 2
"$ADB" shell pm clear "$PKG" >/dev/null
echo "F09-AT07 passed"
