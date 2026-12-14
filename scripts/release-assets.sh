#!/usr/bin/env bash
# Run on a trusted version tag. The private signing key never enters Actions.
set -euo pipefail
[[ $RELEASE_TAG =~ ^v[0-9]+\.[0-9]+(\.[0-9]+)?(-beta\.[0-9]+)?$ ]]
tools="$ANDROID_HOME/build-tools/35.0.0"
api="repos/$GITHUB_REPOSITORY/git"
tag=$(gh api "$api/ref/tags/$RELEASE_TAG" --jq 'select(.object.type=="tag") | .object.sha')
[[ $tag =~ ^[0-9a-f]{40}$ ]]
mkdir -p build/release
cd build/release
gh api "$api/tags/$tag" > tag.json
[[ $(jq -r .object.sha tag.json) == "$(git rev-parse HEAD)" ]]
jq -r .message tag.json > message.txt
blob=$(sed -n '1s/^APK-Blob: //p' message.txt)
digest=$(sed -n '2s/^APK-SHA256: //p' message.txt)
[[ $blob =~ ^[0-9a-f]{40}$ && $digest =~ ^[0-9a-f]{64}$ ]]
# Publish one Markdown bullet per change, even for plain-text tag notes.
awk 'NR > 3 {
  sub(/^[[:space:]]+/, "")
  sub(/[[:space:]]+$/, "")
  sub(/^([-*+]|•)[[:space:]]+/, "")
  if (length) print "- " $0
}' message.txt > notes.md
apk=OpenInStremio.apk
gh api "$api/blobs/$blob" --jq .content | base64 --decode > "$apk"
printf '%s  %s\n' "$digest" "$apk" > "$apk.sha256"
sha256sum -c "$apk.sha256"
"$tools/apksigner" verify --print-certs "$apk" > signer.txt
grep -Fx 'Signer #1 certificate SHA-256 digest: 08b72b5cacc825d9518b3a1093a349839e548f83c6efe0f2f616a2ad77e6e237' signer.txt
"$tools/aapt" dump badging "$apk" > badging.txt
head -1 badging.txt | grep -F "package: name='open.in.stremio'" | grep -F "versionName='${RELEASE_TAG#v}'"
extra=()
if [[ $RELEASE_TAG == *-beta.* ]]; then extra=(--prerelease --latest=false); fi
gh release create "$RELEASE_TAG" "${extra[@]}" --verify-tag --title "Open in Stremio $RELEASE_TAG" \
  --notes-file notes.md "$apk" "$apk.sha256"
