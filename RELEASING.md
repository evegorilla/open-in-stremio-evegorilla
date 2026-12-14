# Building Open in Stremio

Open the repository in Android Studio with JDK 17, SDK 35 and Gradle 8.9. With Gradle installed, run `gradle :app:assembleDebug`. Android Studio signs local builds with a different certificate, so use a separate test device if you have the release installed.

The release scripts use Bash, JDK 17, zip and the standard Android SDK tools. They do not need a Gradle installation. Set `ANDROID_HOME` to the SDK root and put Java 17 on your PATH.

```bash
sdkmanager "platforms;android-35" "build-tools;35.0.0"
bash scripts/check.sh
bash scripts/build.sh
```

The build produces `build/apk/unsigned.apk`. Android requires a signature before installation. The app version and version code come from `app/build.gradle`.

## Optional layout checks

With your own UI Automator captures matching the test cases, run these after the standalone checks. Keep device dumps outside the repository.

```bash
java -cp build/checks open.in.stremio.RowTest /path/to/window.xml /path/to/baahubali.xml
java -cp build/checks open.in.stremio.FocusReplay /path/to/spiderman-watchlist.xml /path/to/spiderman-like.xml
java -cp build/checks open.in.stremio.NoOffersReplay /path/to/3-idiots.xml /path/to/3-idiots-2.xml
```

## Maintainer releases

Increment both `versionCode` and `versionName`, review the changes and push to main. A version name of `0.12` uses the tag `v0.12`. Keep the original signing keystore backed up privately. The signing script verifies the expected certificate fingerprint so existing installations can update in place.

Stable tags use `vMAJOR.MINOR` or `vMAJOR.MINOR.PATCH`. For a beta, use a version such as `0.13-beta.1` and a matching tag `v0.13-beta.1`. The release workflow marks beta tags as prereleases and leaves the latest stable APK URL unchanged. Increase the Android version code for **every** build, including the stable release after a beta.

### Release notes

Write 3–5 short bullets for TV viewers, one change per line. Lead with what the viewer can do. Put commands in backticks. The release workflow adds a bullet to each nonempty line and the TV dialog aligns wrapped text under each item.

### Local signing

Use a clean checkout of the published main branch with the GitHub CLI authenticated. Set `KEYSTORE_PATH` to the absolute path of the private signing keystore outside the repository. Set `KEYSTORE_PASSWORD` through a secure prompt or local secret manager. Do not put either the keystore or password in Git.

Run `bash scripts/publish.sh v0.12` for that version. Optionally pass a release notes file as the second argument. The script checks the source, builds and signs the APK, verifies its certificate, stages only the signed public APK as a Git blob, then creates an annotated tag on the reviewed commit. The first two lines of the tag message identify the blob and its SHA-256 checksum.

### GitHub Actions

The Android workflow runs tests and compiles the project on main, pull requests and version tags. When the publication script creates a version tag, the release job checks the tag target, APK checksum, signing certificate, package and version. It publishes the APK and checksum with stable filenames. No private signing material or repository secrets are needed in Actions.

Use the script to create release tags so that the expected APK metadata is present. Keep a local copy of the signed artifact until the release succeeds. The staging blob is temporary and can eventually be garbage collected. GitHub Releases holds the published files. Use the next unused version for corrections.
