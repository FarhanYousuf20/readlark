#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Renders the token swatch reference (P1-09) with headless Chrome at 360 x 760 dp, 2x, like the
# design images: refs/dev-tokens/light.png and dark.png. Offline: a local file, no network.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
chrome="${CHROME:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
[ -x "$chrome" ] || { echo "Chrome not found; set CHROME to its binary" >&2; exit 1; }

python3 -I "$here/make_token_swatch.py"
out="$here/refs/dev-tokens"
mkdir -p "$out"
profile="$(mktemp -d)"
trap 'rm -rf "$profile"' EXIT
for theme in light dark; do
  "$chrome" --headless=new --disable-gpu --hide-scrollbars --no-first-run --no-default-browser-check \
    --disable-background-networking --disable-component-update --disable-sync --disable-extensions \
    --user-data-dir="$profile" --window-size=360,760 --force-device-scale-factor=2 \
    --allow-file-access-from-files --virtual-time-budget=2000 \
    --screenshot="$out/$theme.png" "file://$here/token-swatch.html?theme=$theme" 2>/dev/null
  echo "wrote $out/$theme.png"
done
