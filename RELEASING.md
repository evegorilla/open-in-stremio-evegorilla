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
java -cp build/checks tv.bridge.RowTest /path/to/window.xml /path/to/baahubali.xml
java -cp build/checks tv.bridge.FocusReplay /path/to/spiderman-watchlist.xml /path/to/spiderman-like.xml
java -cp build/checks tv.bridge.NoOffersReplay /path/to/3-idiots.xml /path/to/3-idiots-2.xml
```

## Maintainer releases

Increment both `versionCode` and `versionName`, review the changes and push to main. A version name of `0.12` uses the tag `v0.12`. Keep the original signing keystore backed up privately. The signing script verifies the expected certificate fingerprint so existing installations can update in place.

### Local signing

Use a clean checkout of the published main branch with the GitHub CLI authenticated. Set `KEYSTORE_PATH` to the absolute path of the private signing keystore outside the repository. Set `KEYSTORE_PASSWORD` through a secure prompt or local secret manager. Do not put either the keystore or password in Git.

Run `bash scripts/publish.sh v0.12` for that version. Optionally pass a release notes file as the second argument. The script checks the source, builds, signs, verifies the certificate and creates a GitHub release with a stable APK name and SHA-256 checksum. Use the next unused version for corrections. Never replace an existing tag.

### GitHub Actions

The Android workflow checks pull requests and pushes to main and version tags. Signing in Actions is optional and disabled by default. Local signing works without any repository secrets.

For automated signing, restrict tag creation and workflow changes to trusted maintainers. Configure the repository secrets `KEYSTORE_BASE64` (the original single-key PKCS12 file encoded as Base64) and `KEYSTORE_PASSWORD`, then set the Actions variable `SIGN_RELEASES` to `true`. Keep the keystore and key passwords identical. Push a matching version tag on a reviewed commit to trigger publication. Choose one publishing method per release.
