#!/usr/bin/env bash
# SDK-only build for release automation. Android Studio can also open the Gradle project.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [[ -z "$sdk" ]]; then
  echo "Set ANDROID_HOME to your Android SDK." >&2
  exit 1
fi
tools="$sdk/build-tools/35.0.0"
jar="$sdk/platforms/android-35/android.jar"
if [[ ! -f "$jar" || ! -x "$tools/aapt2" ]]; then
  echo "Install Android SDK Platform 35 and Build Tools 35.0.0." >&2
  exit 1
fi

src=app/src/main
out=build/apk
mkdir -p "$out"
tmp=$(mktemp -d "$out/build.XXXXXXXX")
trap 'rm -rf -- "$tmp"' EXIT
mkdir -p "$tmp"/{generated,classes}
version=$(sed -nE 's/.*versionName[[:space:]]+"([0-9.]+(-beta\.[0-9]+)?)".*/\1/p' app/build.gradle)
code=$(sed -nE 's/.*versionCode[[:space:]]+([0-9]+).*/\1/p' app/build.gradle)
[[ $version =~ ^[0-9]+\.[0-9]+(\.[0-9]+)?(-beta\.[0-9]+)?$ && $code =~ ^[1-9][0-9]*$ ]] || {
  echo "Check versionName and versionCode in app/build.gradle." >&2
  exit 1
}
if [[ -n ${RELEASE_TAG:-} && $RELEASE_TAG != "v$version" ]]; then
  echo "The release tag must be v$version." >&2
  exit 1
fi

sed "s/<manifest /<manifest package=\"open.in.stremio\" android:versionCode=\"$code\" android:versionName=\"$version\" /" \
  "$src/AndroidManifest.xml" > "$tmp/AndroidManifest.xml"
"$tools/aapt2" compile --dir "$src/res" -o "$tmp/resources.zip"
"$tools/aapt2" link --java "$tmp/generated" -I "$jar" -o "$tmp/raw.apk" \
  --manifest "$tmp/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35 "$tmp/resources.zip"
javac --release 8 -cp "$jar" -d "$tmp/classes" "$tmp/generated/open/in/stremio/R.java" "$src"/java/open/in/stremio/*.java
"$tools/d8" --lib "$jar" --min-api 26 --output "$tmp" "$tmp"/classes/open/in/stremio/*.class
(cd "$tmp" && zip -q raw.apk classes.dex)
"$tools/zipalign" -f 4 "$tmp/raw.apk" "$out/unsigned.apk"
echo "Built Open in Stremio $version ($code)"
