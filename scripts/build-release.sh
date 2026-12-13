#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# P6-05: builds every release artifact from one tag, unsigned:
#   - the foss APKs, one per ABI plus a universal one (GitHub Releases; F-Droid rebuilds the same bytes)
#   - the play bundle (Google Play)
# into dist/<version>/ with a SHA256SUMS file. Sign them on the maintainer's own computer with
# scripts/sign-release.sh: the key is never in the repository or in CI (A5 T-12, owner 12 Dec 2026).
#
# Usage: scripts/build-release.sh <folder holding kokoro_int8_gpu_fp16.litertlm and phonon_int8.litertlm>
# HEAD must be the tag v<readlark.versionName> with no uncommitted changes.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"

fail() { echo "build-release: $*" >&2; exit 1; }

models="${1:-}"
[ -n "$models" ] && [ -d "$models" ] || fail "usage: scripts/build-release.sh <models folder> (the play bundle's voice packs)"

version="$(grep -E '^readlark.versionName=' gradle.properties | cut -d= -f2 | tr -d '[:space:]')"
tag="v$version"
git rev-parse --git-dir >/dev/null 2>&1 || fail "not a git repository: a release is built from a tag"
[ -z "$(git status --porcelain)" ] || fail "uncommitted changes: a release is built from the tag alone"
[ "$(git describe --exact-match --tags HEAD 2>/dev/null || true)" = "$tag" ] || fail "HEAD is not tagged $tag"

# No build cache: every byte comes from this source, as on F-Droid's server.
# Two runs: AGP builds no bundle while the APKs are split per ABI (app/build.gradle.kts).
./gradlew --no-build-cache clean :app:assembleFossRelease
./gradlew --no-build-cache :app:bundlePlayRelease "-Preadlark.modelsDir=$models"

out="dist/$version"
rm -rf "$out"
mkdir -p "$out"
for apk in app/build/outputs/apk/foss/release/app-foss-*-release-unsigned.apk; do
  abi="$(basename "$apk" | sed -E 's/^app-foss-(.+)-release-unsigned\.apk$/\1/')"
  cp "$apk" "$out/readlark-$version-$abi-unsigned.apk"
done
cp app/build/outputs/bundle/playRelease/app-play-release.aab "$out/readlark-$version-play-unsigned.aab"
(cd "$out" && shasum -a 256 -- * > SHA256SUMS)

echo "Built $tag into $out:"
cat "$out/SHA256SUMS"
echo "Next: scripts/sign-release.sh $out (on your own computer, with your key)"
