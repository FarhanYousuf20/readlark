#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# AT-07 / F09-AT05 (I9): runs a real backup on a rooted emulator and lists what it holds.
#   switch off: only library.db (+ -wal, -shm) and DataStore
#   switch on:  only DataStore (library.db moved to no_backup/db/ by the real move at the next start)
# Never extract.db, segindex.db, PDFs, segments or models.
# Usage: scripts/check-backup.sh   (one emulator running: a Google APIs image, which allows adb root)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
PKG=com.appsforlife.readlark
CODE=com.publicshare.readlark # class names keep the code's package
RUNNER="$PKG.test/androidx.test.runner.AndroidJUnitRunner"
# Where the local transport keeps full backups: /data/cache/backup on older Android, its own files after.
ARCHIVES="/data/cache/backup/*/_full/$PKG /data/data/com.android.localtransport/files/*/_full/$PKG"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"

"$ADB" root >/dev/null && "$ADB" wait-for-device
SDK="$("$ADB" shell getprop ro.build.version.sdk | tr -d '\r')"
echo "AT-07 on API $SDK"

# The foss flavor's own paths: an old pre-flavor APK may still sit at the plain debug path (audit BS-13).
(cd "$ROOT" && ./gradlew -q :app:assembleFossDebug :app:assembleFossDebugAndroidTest)
"$ADB" install -r -t "$ROOT/app/build/outputs/apk/foss/debug/app-foss-universal-debug.apk" >/dev/null
"$ADB" install -r -t "$ROOT/app/build/outputs/apk/androidTest/foss/debug/app-foss-debug-androidTest.apk" >/dev/null
"$ADB" shell pm clear "$PKG" >/dev/null

# Seed with the I9 test, keeping its files: real Room databases and DataStore, one PDF, segment, model.
out="$("$ADB" shell am instrument -w -e keep true -e class "$CODE.data.StorageLayoutTest" "$RUNNER")"
echo "$out" | grep -q '^OK (1 test)' || { echo "$out"; echo "FAIL: seeding test did not pass"; exit 1; }

"$ADB" shell bmgr enable true >/dev/null
# The local transport is com.android.localtransport/.LocalTransport on newer Android and
# android/com.android.internal.backup.LocalTransport on API 28.
TRANSPORT="$("$ADB" shell bmgr list transports | tr -d '\r *' | grep 'LocalTransport$' | head -1)"
[ -n "$TRANSPORT" ] || { echo "FAIL: no local backup transport on this image"; exit 1; }
"$ADB" shell bmgr transport "$TRANSPORT" >/dev/null

# Prints the archive's files, one per line, as <domain token>/<path>, without the manifest.
backup_list() {
    "$ADB" shell bmgr wipe "$TRANSPORT" "$PKG" >/dev/null 2>&1 || true
    "$ADB" shell "rm -rf $ARCHIVES"
    "$ADB" shell bmgr backupnow "$PKG" | grep -q 'Success' || { echo "FAIL: bmgr backupnow did not succeed" >&2; exit 1; }
    local archive
    archive="$("$ADB" shell "ls -d $ARCHIVES 2>/dev/null" | tr -d '\r' | head -1)"
    [ -n "$archive" ] || { echo "FAIL: no full-backup archive for $PKG" >&2; exit 1; }
    "$ADB" exec-out cat "$archive" > "$WORK/backup.tar"
    # Files only: Android's tar writer lists folders without a trailing slash, so filter on the type.
    tar -tvf "$WORK/backup.tar" | awk '$1 !~ /^d/ {print $NF}' | sed "s#^apps/$PKG/##" \
        | grep -v -E '^_manifest$|^_meta$' | sort
}

check() { # name, expected (newline separated), actual
    if [ "$2" == "$3" ]; then echo "PASS: $1"; else
        echo "FAIL: $1"; echo "expected:"; echo "$2"; echo "got:"; echo "$3"; exit 1; fi
}

# Switch off. The database may or may not have its WAL files at backup time; both are allowed.
got="$(backup_list | grep -v -E '^db/library\.db-(wal|shm)$')"
check "switch off: library.db and settings only" $'db/library.db\nf/datastore/settings.preferences_pb' "$got"

# Sets "Keep library out of backups" (debug hook), then starts the app afresh: the move runs at start.
# Never left force-stopped: Android does not back up a package in the stopped state.
switch_and_restart() {
    "$ADB" shell am start -W -n "$PKG/$CODE.debug.menu.DebugMenuActivity" --ez noBackup "$1" >/dev/null
    sleep 2
    "$ADB" shell am force-stop "$PKG"
    "$ADB" shell am start -W -n "$PKG/$CODE.MainActivity" >/dev/null
    sleep 2
    "$ADB" shell input keyevent KEYCODE_HOME
}
where() { "$ADB" shell "run-as $PKG sh -c 'ls databases/library.db no_backup/db/library.db 2>/dev/null'" | tr -d '\r'; }

# Switch on (F09-AT05): the real move, at the next start, to no_backup/db/; then only settings.
switch_and_restart true
check "switch on: the library moved out of backups" 'no_backup/db/library.db' "$(where)"
got="$(backup_list)"
check "switch on: settings only" 'f/datastore/settings.preferences_pb' "$got"

# Switch off again: it moves back and is backed up again.
switch_and_restart false
check "switch off: the library moved back" 'databases/library.db' "$(where)"
got="$(backup_list | grep -v -E '^db/library\.db-(wal|shm)$')"
check "switch off again: library.db and settings" $'db/library.db\nf/datastore/settings.preferences_pb' "$got"

"$ADB" shell pm clear "$PKG" >/dev/null
echo "AT-07 passed on API $SDK"
