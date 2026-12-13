#!/usr/bin/env bash
# Sign outside GitHub. Creating the annotated tag starts the release workflow.
set -euo pipefail
cd "$(dirname "$0")/.."
repo=kushs5497/open-in-stremio
export RELEASE_TAG=${1:-}
if [[ ! $RELEASE_TAG =~ ^v[0-9]+\.[0-9]+(\.[0-9]+)?(-beta\.[0-9]+)?$ ]]; then
  echo "Usage: scripts/publish.sh vX.Y [release-notes-file]" >&2
  exit 2
fi
if [[ -n $(git status --porcelain) ]]; then
  echo "Commit changes first. Publish only from a clean checkout." >&2
  exit 1
fi
commit=$(git rev-parse HEAD)
if [[ $(gh api "repos/$repo/commits/main" --jq .sha) != "$commit" ]]; then
  echo "The checkout must match the published main branch." >&2
  exit 1
fi
bash scripts/check.sh
bash scripts/build.sh
bash scripts/sign.sh
unset KEYSTORE_PASSWORD KEYSTORE_PATH

# Stage only the signed public APK as a Git blob. No executable goes into the source tree.
apk=build/apk/OpenInStremio.apk
blob=$(base64 < "$apk" | tr -d '\n' | gh api "repos/$repo/git/blobs" -f encoding=base64 -F content=@- --jq .sha)
[[ $blob == "$(git hash-object "$apk")" ]]
digest=$(awk '{print $1}' "$apk.sha256")
notes="Open in Stremio $RELEASE_TAG"
if [[ $# -gt 1 ]]; then notes=$(cat "$2"); fi
message=$(printf 'APK-Blob: %s\nAPK-SHA256: %s\n\n%s' "$blob" "$digest" "$notes")
tag=$(gh api "repos/$repo/git/tags" -f tag="$RELEASE_TAG" -f message="$message" \
  -f object="$commit" -f type=commit --jq .sha)
gh api "repos/$repo/git/refs" -f ref="refs/tags/$RELEASE_TAG" -f sha="$tag" --jq .ref
echo "Follow the release at https://github.com/$repo/actions"
