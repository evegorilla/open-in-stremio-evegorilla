#!/usr/bin/env bash
# Fail closed if the signing certificate differs from the installed app.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME to your Android SDK}}
tools="$sdk/build-tools/35.0.0"
: "${KEYSTORE_PATH:?Set KEYSTORE_PATH to an absolute path outside the repository}"
: "${KEYSTORE_PASSWORD:?Set KEYSTORE_PASSWORD in your environment}"
out=build/apk
tmp=$(mktemp -d "$out/sign.XXXXXXXX")
trap 'rm -rf -- "$tmp"' EXIT
apk="$tmp/OpenInStremio.apk"
"$tools/apksigner" sign --ks "$KEYSTORE_PATH" --ks-pass env:KEYSTORE_PASSWORD \
  --v4-signing-enabled false --out "$apk" "$out/unsigned.apk"
certificate=08b72b5cacc825d9518b3a1093a349839e548f83c6efe0f2f616a2ad77e6e237
"$tools/apksigner" verify --print-certs "$apk" > "$tmp/certificate.txt"
grep -Fx "Signer #1 certificate SHA-256 digest: $certificate" "$tmp/certificate.txt" || {
  echo "Unexpected signing certificate. Refusing to release an incompatible update." >&2
  exit 1
}
"$tools/zipalign" -c 4 "$apk"
mv "$apk" "$out/"
(cd "$out" && shasum -a 256 OpenInStremio.apk > OpenInStremio.apk.sha256)
