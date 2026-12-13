#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# P6-05: the maintainer signs the release on their own computer (A5 T-12, owner 12 Dec 2026: the key
# is never in the repository or in CI). Signs what scripts/build-release.sh put in dist/<version>/:
#   - each APK with the app signing key (GitHub Releases; F-Droid copies this signature onto its own,
#     byte-identical build, so one key covers every channel, ARCHITECTURE §15)
#   - the play bundle with the upload key (Play App Signing then signs for devices with the app key)
# Passwords are asked for by the tools, never passed on the command line or stored.
#
# Usage:
#   READLARK_KEYSTORE=<path to the app signing key store> READLARK_KEY_ALIAS=<alias> \
#   [READLARK_UPLOAD_KEYSTORE=<path> READLARK_UPLOAD_KEY_ALIAS=<alias>] \
#   scripts/sign-release.sh dist/<version>
# The upload key defaults to the app signing key when the two are not set apart.
set -euo pipefail

fail() { echo "sign-release: $*" >&2; exit 1; }

dir="${1:-}"
[ -n "$dir" ] && [ -d "$dir" ] || fail "usage: scripts/sign-release.sh dist/<version>"
ks="${READLARK_KEYSTORE:?set READLARK_KEYSTORE to your key store}"
alias="${READLARK_KEY_ALIAS:?set READLARK_KEY_ALIAS}"
upload_ks="${READLARK_UPLOAD_KEYSTORE:-$ks}"
upload_alias="${READLARK_UPLOAD_KEY_ALIAS:-$alias}"
[ -f "$ks" ] || fail "no key store at $ks"
[ -f "$upload_ks" ] || fail "no upload key store at $upload_ks"

SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
tools="$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
JARSIGNER="$JAVA_HOME/bin/jarsigner"

cd "$dir"
(shasum -a 256 -c SHA256SUMS >/dev/null) || fail "the unsigned files do not match SHA256SUMS: rebuild them"

for apk in *-unsigned.apk; do
  signed="${apk%-unsigned.apk}.apk"
  # Native libraries stay 16 KB aligned for Android 15 phones; signing keeps the alignment.
  "$tools/zipalign" -c -P 16 4 "$apk" || fail "$apk is not aligned"
  "$tools/apksigner" sign --ks "$ks" --ks-key-alias "$alias" --out "$signed" "$apk"
  "$tools/apksigner" verify --print-certs "$signed" | grep -m1 "SHA-256"
done

for aab in *-unsigned.aab; do
  signed="${aab%-unsigned.aab}.aab"
  cp "$aab" "$signed"
  "$JARSIGNER" -keystore "$upload_ks" "$signed" "$upload_alias"
  "$JARSIGNER" -verify "$signed" >/dev/null
done

shasum -a 256 -- *.apk *.aab | grep -v -- '-unsigned\.' > SHA256SUMS-signed
echo "Signed. Upload the .apk files and SHA256SUMS-signed to the GitHub release, and the .aab to Play."
echo "The certificate fingerprint above must match the README's (P0-04)."
