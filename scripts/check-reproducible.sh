#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# P6-05: the foss release reproduces byte for byte, so anyone can check a GitHub release against its source. Copies the source into
# two folders at different paths, builds the unsigned foss APKs in each with no build cache, and
# compares every APK. On a difference it lists the zip entries that differ.
# Usage: scripts/check-reproducible.sh   (about two release builds' time)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
WORK="$(mktemp -d "${TMPDIR:-/tmp}/readlark-repro.XXXXXX")"
trap 'rm -rf "$WORK"' EXIT

# The release-links guard (P5-06) needs an owner; this build ships nothing, so a stand-in will do.
OWNER="$(grep -E '^readlark.githubOwner=' "$ROOT/gradle.properties" | cut -d= -f2 | tr -d '[:space:]')"

build() {
  local dir="$1"
  mkdir -p "$dir"
  rsync -a --exclude '/build/' --exclude '/*/build/' --exclude '/*/*/build/' --exclude .gradle/ --exclude .kotlin/ --exclude .idea/ --exclude spike/ \
    --exclude dist/ --exclude .git/ "$ROOT/" "$dir/"
  (cd "$dir" && ./gradlew -q --no-build-cache --no-configuration-cache :app:assembleFossRelease \
    "-Preadlark.githubOwner=${OWNER:-repro}")
}

build "$WORK/a/first"
build "$WORK/b/second-copy"

status=0
for apk in "$WORK/a/first/app/build/outputs/apk/foss/release/"*.apk; do
  name="$(basename "$apk")"
  other="$WORK/b/second-copy/app/build/outputs/apk/foss/release/$name"
  if cmp -s "$apk" "$other"; then
    echo "SAME  $name  $(shasum -a 256 "$apk" | cut -d' ' -f1)"
  else
    echo "DIFF  $name"; status=1
    mkdir -p "$WORK/x/1" "$WORK/x/2"
    (cd "$WORK/x/1" && unzip -qo "$apk") && (cd "$WORK/x/2" && unzip -qo "$other")
    diff -rq "$WORK/x/1" "$WORK/x/2" | sed 's/^/      /' || true
    rm -rf "$WORK/x"
  fi
done

[ "$status" -eq 0 ] && echo "Reproducible: PASS" || { echo "Reproducible: FAIL"; exit 1; }
