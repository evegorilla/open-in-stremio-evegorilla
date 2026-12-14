# Open in Stremio

An Android TV companion that adds a Stremio button directly alongside streaming providers on Google TV movie and TV show pages. Features automatic title matching, direct deep linking, native-style navigation, and customizable appearance. No root required.

**[Download the latest APK](https://github.com/kushs5497/open-in-stremio/releases/latest/download/OpenInStremio.apk)** · [All releases](https://github.com/kushs5497/open-in-stremio/releases) · [Build and release guide](RELEASING.md)

Open in Stremio is an independent accessibility overlay. Google TV still draws and controls its own provider buttons. The app works with English Google TV title pages and Stremio for Android TV. Layout and remote behavior can vary with launcher and firmware versions.

## Install or update

**Moving from v0.16 or earlier requires a manual install.** Version 1.0 uses the Android package `open.in.stremio`. The old app (`tv.bridge`) may offer 1.0 in its updater, but its package check will reject it. Turn off the old accessibility service before installing 1.0. The two apps have the same display name. Only enable the new service. Settings and accessibility access stay with their respective installations.

The [title-cache branch](https://github.com/kushs5497/open-in-stremio/tree/title-cache) preserves v0.16 with its optional saved matches.

Install Stremio for Android TV and sign in. With ADB connected, download the APK and run `adb install -r OpenInStremio.apk` from the download folder.

On macOS, this command downloads the latest release, verifies its checksum, installs it and removes the temporary files.

```bash
(
  set -e
  dir=$(mktemp -d)
  trap 'rm -rf -- "$dir"' EXIT
  cd "$dir"
  url="https://github.com/kushs5497/open-in-stremio/releases/latest/download"
  curl -fLsS "$url/OpenInStremio.apk" -o OpenInStremio.apk
  curl -fLsS "$url/OpenInStremio.apk.sha256" -o OpenInStremio.apk.sha256
  shasum -a 256 -c OpenInStremio.apk.sha256
  adb install -r OpenInStremio.apk
)
```

Enable **Open in Stremio** under Settings → Accessibility on the TV. The app settings show whether the accessibility service is running, off, or enabled but disconnected. The status updates while the screen is open.

```bash
# Open Android accessibility settings
adb shell am start -a android.settings.ACCESSIBILITY_SETTINGS

# Open the app settings
adb shell am start -n open.in.stremio/.Main
```

## Update from the TV

After manually installing 1.0, use the TV remote to install later releases of the same package.

1. Open **Open in Stremio** on the TV. The settings screen checks GitHub and displays your installed version. Select **Check for updates** to refresh.
2. When a new version appears, select **Update to …** to read the release notes, then choose **Download update**.
3. If Android asks, allow **Install unknown apps** for **Open in Stremio** and return to the app. If your TV restarts the app, select the update again.
4. Wait for verification and confirm **Install** in the Android installer. If the TV blocks sideloading, use the ADB command above.

The app uses Android’s PackageInstaller session API. The settings screen shows the installed version and reports the outcome if an update is canceled or fails. Android controls accessibility access and may restrict it after an update. The health check reports the connection state without changing permissions.

**Check daily for updates** is optional. It asks Android to check for new releases roughly once a day when connected to the network. Enable notifications to receive an alert. Your TV controls the exact timing and visibility of notifications. Background checks never download or install an APK.

**Include beta releases** also considers GitHub prereleases. Turning this off keeps the installed version until a newer stable release is available. Both update switches start off.

## Remote controls

| Remote | What happens |
| --- | --- |
| Left from the first Google TV button | Selects Stremio |
| Tap OK on Stremio | Opens an exact match or falls back to Stremio search |
| Hold OK on Stremio | Release when the ring fills to search for the displayed title, even if a match is ready |
| Right from Stremio | Returns to the first Google TV action |
| Up or Down | Hides the icon when you leave the row. It returns compact when the row regains focus. |
| Back | Returns control to Google TV and requests Back |

With a provider first, the selected Stremio pill covers that provider, including rental and purchase offers. Check which option is selected before pressing OK. When Watchlist is first, Stremio gets its own circle and blends out the Watchlist caption and focus ring while selected.

On Android 13 and later, the app can forward Up and Down from the selected overlay to the same Google TV window. On older versions or when the TV rejects that action, press the direction again. The app never forwards OK.

## Settings

* **Animate the button** controls the short opening animation. Returning to a native button always releases focus immediately.
* **Match the Watchlist background** is available on Android 14 and later. Turn it off to use the dark gradient without requesting a window capture.

### Advanced Options

At the bottom of settings, press **OK** on **Advanced Options** and then **Down** to reach the switches. Press **Back** to collapse the section. Only **Look up titles before OK** starts off for new installations. Updates within the same package keep your existing choices.

* **Select Stremio on new titles** controls initial selection. Turn it off to start with the native Google TV selection.
* **Open exact matches** checks Cinemeta when the title and release year are available. Turn it off to go directly to Stremio search.
* **Look up titles before OK** starts the movie and series searches after the button has been visible for 300 ms with the same title and year. This can send a title to Cinemeta even when you never press OK. It requires **Open exact matches**.

## Privacy and limitations

Update checks contact the public GitHub Releases API without sending TV titles or account credentials. The updater downloads the APK and checksum from the same version tag. It checks SHA-256, file size, package ID, the release version, an increasing Android version code and the installed signing certificate. The app copies the verified APK into a private Android installation session, deletes its temporary download and requests user confirmation.

Install permission lets the app open the Android installation prompt. Network state and boot permissions let Android schedule the optional daily job across restarts. Notification permission is requested only when enabling daily checks on Android 13 or later.

The accessibility service reads visible titles, metadata, control positions and focus on supported Google TV windows. It skips editable and password nodes. The overlay owns input while selected. When the first native action has focus, Android can send all keys to the accessibility key filter. The filter handles only Left after checking focus. The app does not record or transmit keys. Other services can interfere with key filtering.

With background matching on, the service requests a temporary Google TV window capture when Stremio is selected beside Watchlist. It samples two strips around the Watchlist caption and discards the window image. Images are never written to disk or transmitted. A failed capture uses a dark gradient. Turning off sampling leaves the capability declared in Android settings.

For each lookup, the app sends the title to Cinemeta over HTTPS and compares the results with the year locally. With background lookup off, this only happens after you press OK. The current lookup stays in memory while the button is visible. The app does not save titles or matches to disk. Returning to a title starts a fresh lookup when needed.

Hold OK to choose a different version of a movie or show. The ring uses the TV’s long-press timing. Releasing after it fills opens Stremio search without waiting for a match. Moving away cancels the hold.

If a lookup is still running, tapping OK uses that same request. A small progress arc appears on the button while you wait. Leaving the button cancels the pending launch. A unique match opens the detail page in com.stremio.one. A missing year, an uncertain match, a lookup failure or a 4.5-second timeout sends the title to Stremio search. Stremio can accept a route without showing the requested page. Playback stays in Stremio.

## Attribution

The [Stremio symbol](https://github.com/Stremio/stremio-web/blob/development/assets/images/stremio_symbol.png) and [logo](https://github.com/Stremio/stremio-web/blob/development/assets/images/logo.png) by Smart Code OOD are included unmodified. The expanded button displays the lettering from the logo in a dark color beside the symbol. See the [upstream GPL v2 license](STREMIO-LICENSE.md). This project is independent of Stremio and Google.
