#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Stage 1 design match (TEST_STRATEGY §4, P1-09). Renders a screen at 360 x 760 dp, 2x, in light and
# dark, compares each with design/screens/<code>/{light,dark}.webp (or a developer screen's reference
# in scripts/design-compare/refs/<code>/), and writes for each theme:
#   app/build/design-compare/<code>/<theme>-side-by-side.png   design | app | difference, 8 dp grid
#   app/build/design-compare/<code>/<theme>-render.png         the app render alone
#   app/build/design-compare/<code>/<theme>.txt                the SSIM score
# Exits 1 if a score is below the threshold in DesignCompare.SSIM_THRESHOLD.
#
# Usage: scripts/compare-to-design.sh <code>        e.g. RD1-preparing, or dev-tokens for the token swatch
set -euo pipefail

code="${1:-}"
if [[ ! "$code" =~ ^[A-Za-z0-9-]+$ ]]; then
  echo "usage: $0 <screen code>   (for example RD1-preparing, or dev-tokens)" >&2
  exit 2
fi
root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"
studio_jbr="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
if [[ -z "${JAVA_HOME:-}" && -d "$studio_jbr" ]]; then export JAVA_HOME="$studio_jbr"; fi

out="app/build/design-compare/$code"
rm -rf "$out"
if ! ./gradlew -q :app:testFossDebugUnitTest --rerun \
    --tests 'com.publicshare.readlark.design.DesignCompareTest' "-Preadlark.compareCode=$code"; then
  echo "The render failed; see app/build/reports/tests/testFossDebugUnitTest/index.html" >&2
  exit 2
fi

threshold="$(sed -n 's/.*const val SSIM_THRESHOLD = \([0-9.]*\).*/\1/p' \
  app/src/testDebug/java/com/publicshare/readlark/design/DesignCompare.kt)"
status=0
for theme in light dark; do
  score="$(awk '{print $2}' "$out/$theme.txt")"
  if awk -v s="$score" -v t="$threshold" 'BEGIN { exit !(s >= t) }'; then verdict="meets"; else verdict="BELOW"; status=1; fi
  printf '%-5s SSIM %s (%s %s)  %s\n' "$theme" "$score" "$verdict" "$threshold" "$out/$theme-side-by-side.png"
done
exit "$status"
