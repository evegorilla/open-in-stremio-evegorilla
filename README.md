# Open in Stremio

An Android TV companion that adds a Stremio button directly alongside streaming providers on Google TV movie and TV show pages. Features automatic title matching, direct deep linking, native-style navigation, and customizable appearance. No root required.

**[Download the latest APK](https://github.com/kushs5497/open-in-stremio/releases/latest/download/OpenInStremio.apk)** · [All releases](https://github.com/kushs5497/open-in-stremio/releases) · [Build and release guide](RELEASING.md)

Open in Stremio is an independent accessibility overlay. Google TV still draws and controls its own provider buttons. The app works with English Google TV title pages and Stremio for Android TV. Layout and remote behavior can vary with launcher and firmware versions.

## Install or update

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

Enable **Open in Stremio** under Settings → Accessibility on the TV. If the button is missing after updating, toggle the service off and on. Existing Title Bridge installations keep the same package ID, signing certificate and Watchlist background preference.

```bash
# Open Android accessibility settings
adb shell am start -a android.settings.ACCESSIBILITY_SETTINGS

# Open the app settings
adb shell am start -n tv.bridge/.Main
```

## Remote controls

| Remote | What happens |
| --- | --- |
| Left from the first Google TV button | Selects Stremio |
| OK on Stremio | Opens a matching title or searches in Stremio |
| Right from Stremio | Returns to the first Google TV action |
| Up or Down | Hides the icon when you leave the row. It returns compact when the row regains focus. |
| Back | Returns control to Google TV and requests Back |

With a provider first, the selected Stremio pill covers that provider, including rental and purchase offers. Check which option is selected before pressing OK. When Watchlist is first, Stremio gets its own circle and blends out the Watchlist caption and focus ring while selected.

On Android 13 and later, the app can forward Up and Down from the selected overlay to the same Google TV window. On older versions or when the TV rejects that action, press the direction again. The app never forwards OK.

## Settings

All switches default to on for a new installation.

* **Select Stremio on new titles** controls initial selection. Turn it off to start with the native Google TV selection.
* **Open exact matches** checks Cinemeta when the title and release year are available. Turn it off to go directly to Stremio search.
* **Animate the button** controls the short opening animation. Returning to a native button always releases focus immediately.
* **Match the Watchlist background** is available on Android 14 and later. Turn it off to use the dark gradient without requesting a window capture.

## Privacy and limitations

The accessibility service reads visible titles, metadata, control positions and focus on supported Google TV windows. It skips editable and password nodes. The overlay owns input while selected. When the first native action has focus, Android can send all keys to the accessibility key filter. The filter handles only Left after checking focus. The app does not record or transmit keys. Other services can interfere with key filtering.

With background matching on, the service requests a temporary Google TV window capture when Stremio is selected beside Watchlist. It samples two strips around the Watchlist caption and discards the window image. Images are never written to disk or transmitted. A failed capture uses a dark gradient. Turning off sampling leaves the capability declared in Android settings.

On OK, exact matching sends the title to Cinemeta over HTTPS and compares results locally. A unique name and year match opens a detail link in com.stremio.one. Search sends the title to Stremio. Stremio can accept a route without showing the requested page. Playback stays in Stremio.

## Attribution

The [Stremio symbol](https://github.com/Stremio/stremio-web/blob/development/assets/images/stremio_symbol.png) by Smart Code OOD is included unmodified. See its [upstream GPL v2 license](STREMIO-LICENSE.md). This project is independent of Stremio and Google.
