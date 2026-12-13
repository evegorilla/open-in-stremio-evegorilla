#!/usr/bin/env bash
# Build and sign from a clean checkout, then create the tag and release on GitHub.
set -euo pipefail
cd "$(dirname "$0")/.."
repo=kushs5497/open-in-stremio
export RELEASE_TAG=${1:?Usage: scripts/publish.sh vX.Y [release-notes-file]}
[[ $RELEASE_TAG =~ ^v[0-9]+\.[0-9]+(\.[0-9]+)?$ ]] || exit 2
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
notes=(--generate-notes)
if [[ $# -gt 1 ]]; then notes=(--notes-file "$2"); fi
gh release create "$RELEASE_TAG" --repo "$repo" --target "$commit" \
  --title "Open in Stremio $RELEASE_TAG" "${notes[@]}" \
  build/apk/OpenInStremio.apk build/apk/OpenInStremio.apk.sha256
