#!/usr/bin/env bash
# Puts voice models from a folder on this computer onto a test device (ANDROID_SERIAL), for the
# natural-voice device tests (P5-01) and for trying a natural voice before the download exists.
# Each file's SHA-256 is checked against the bundled manifest first.
#
#   scripts/push-models.sh <folder> --stage              -> /data/local/tmp/readlark-models/<file>, where the
#                                                           device tests copy them from (:tts-mediapipe, e2e)
#   scripts/push-models.sh <folder> <package> --install  -> <package>'s no_backup/models/<sha>/<file>, the app's
#                                                           install layout (A3), to try a natural voice by hand
# Test devices only: the staged copies stay readable on the device until it is wiped.
set -euo pipefail
src="${1:?folder}"; target="${2:?package or --stage}"; mode="${3:-}"
manifest="$(dirname "$0")/../models/src/main/assets/models/manifest.json"
stage_dir="/data/local/tmp/readlark-models"
adb shell mkdir -p "$stage_dir"
for f in "$src"/*.litertlm; do
  name="$(basename "$f")"
  bytes="$(stat -L -f %z "$f")"
  want="$(python3 -I -c 'import json,sys; m=[x for x in json.load(open(sys.argv[1]))["models"] if x["fileName"]==sys.argv[2]]; print(m[0]["sha256"] if m else "")' "$manifest" "$name")"
  [ -n "$want" ] || { echo "skip $name: not in the manifest"; continue; }
  [ "$(shasum -a 256 "$f" | cut -d' ' -f1)" = "$want" ] || { echo "SHA-256 mismatch: $name" >&2; exit 1; }
  # adb push is the reliable transfer (a run-as stream gets cut off), so every mode stages first.
  staged="$stage_dir/$name"
  if [ "$(adb shell stat -c %s "$staged" 2>/dev/null | tr -d '\r' || true)" != "$bytes" ]; then
    adb push "$f" "$staged" >/dev/null
    adb shell chmod 644 "$staged"
  fi
  if [ "$target" = "--stage" ]; then echo "staged $name"; continue; fi
  [ "$mode" = "--install" ] || { echo "usage: $0 <folder> --stage | <folder> <package> --install" >&2; exit 2; }
  dir="no_backup/models/$want"
  # The app copies it into its own storage, so the app owns the file. One quoted string: the device
  # shell would otherwise split the command at each &&.
  adb shell "run-as $target sh -c 'umask 077 && mkdir -p $dir && cp $staged $dir/$name.tmp && mv $dir/$name.tmp $dir/$name'"
  [ "$(adb shell run-as "$target" stat -c %s "$dir/$name" | tr -d '\r')" = "$bytes" ] || { echo "copy failed: $name" >&2; exit 1; }
  echo "copied $name -> $target:$dir"
done
