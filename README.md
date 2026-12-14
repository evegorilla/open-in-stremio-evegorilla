# Open in Stremio

An Android TV companion that adds a Stremio button directly alongside streaming providers on Google TV movie and TV show pages. Features automatic title matching, direct deep linking, native-style navigation, and customizable appearance. No root required.

**[Download the latest APK](https://github.com/kushs5497/open-in-stremio/releases/latest/download/OpenInStremio.apk)** · [All releases](https://github.com/kushs5497/open-in-stremio/releases) · [Build and release guide](RELEASING.md)

Open in Stremio is an independent accessibility overlay. Google TV still draws and controls its own provider buttons. The app works with English Google TV title pages and Stremio for Android TV. Layout and remote behavior can vary with launcher and firmware versions.

## Install

1. Install **Stremio for Android TV** and sign in.
2. [Download OpenInStremio.apk](https://github.com/kushs5497/open-in-stremio/releases/latest/download/OpenInStremio.apk) from this repository. With [ADB](https://developer.android.com/tools/adb) connected to your TV, open a terminal in the download folder and run `adb install -r OpenInStremio.apk`.
3. On the TV, open **Settings → Accessibility → Open in Stremio** and turn it on. Open the app to confirm **Accessibility service is running**.

**Coming from v0.16 or earlier?** Turn off the old service first. The new package (`open.in.stremio`) installs separately from `tv.bridge`. Both have the same display name.

## Update

Open **Open in Stremio → Check for updates → Update to … → Download update**. If prompted, allow **Install unknown apps** for Open in Stremio, then confirm **Install**.

### If the update fails

Check your connection and free space, then retry. If installation still fails, download the latest APK from this repository and run `adb install -r OpenInStremio.apk`. This keeps your settings on v1.0 and later. If Android reports a signature mismatch, stop and verify the download source.

### If accessibility switches itself off after an update

1. Try turning the service on again in **Settings → Accessibility**.
2. If the switch flips back off, open **Settings → Apps → Open in Stremio**. Choose **Allow restricted settings** if available and you trust the app.
3. If your TV has no such option, check the restriction from a connected computer.

```bash
adb shell appops get open.in.stremio ACCESS_RESTRICTED_SETTINGS
```

Only if it says `deny` and you trust the installed APK, allow restricted settings for this app on your own TV.

```bash
adb shell appops set open.in.stremio ACCESS_RESTRICTED_SETTINGS allow
```

Turn **Open in Stremio** on again in Accessibility. The command alone does not start the service. If it already says `allow`, restart the TV and check the service status again.

<details>
<summary>Optional update settings</summary>

**Check daily for updates** checks GitHub when the TV is online and can notify you about a release. It never installs an update automatically.

**Include beta releases** also checks prereleases. Turning it off keeps the installed version until a newer stable release appears.

</details>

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
* **Cache titles** reuses up to 128 exact matches on this TV for 30 days. Turn it off to clear saved matches and stop saving new ones.

## Privacy and limitations

Update checks contact the public GitHub Releases API without sending TV titles or account credentials. The updater downloads the APK and checksum from the same version tag. It checks SHA-256, file size, package ID, the release version, an increasing Android version code and the installed signing certificate. The app copies the verified APK into a private Android installation session, deletes its temporary download and requests user confirmation.

Install permission lets the app open the Android installation prompt. Network state and boot permissions let Android schedule the optional daily job across restarts. Notification permission is requested only when enabling daily checks on Android 13 or later.

The accessibility service reads visible titles, metadata, control positions and focus on supported Google TV windows. It skips editable and password nodes. The overlay owns input while selected. When the first native action has focus, Android can send all keys to the accessibility key filter. The filter handles only Left after checking focus. The app does not record or transmit keys. Other services can interfere with key filtering.

With background matching on, the service requests a temporary Google TV window capture when Stremio is selected beside Watchlist. It samples two strips around the Watchlist caption and discards the window image. Images are never written to disk or transmitted. A failed capture uses a dark gradient. Turning off sampling leaves the capability declared in Android settings.

For a lookup without a saved match, the app sends the title to Cinemeta over HTTPS and compares the year locally. With background lookup off, it waits for a tap on OK. When caching is enabled, the app saves a hash of the normalized title and year, the media type, IMDb ID and timestamp in private storage. It never saves ambiguous matches, failures or timeouts.

Hold OK to choose a different version of a movie or show. The ring uses the TV’s long-press timing. Releasing after it fills opens Stremio search without waiting for a match. Moving away cancels the hold.

If a lookup is still running, tapping OK uses that same request. A small progress arc appears on the button while you wait. Leaving the button cancels the pending launch. A unique match opens the detail page in com.stremio.one. A missing year, an uncertain match, a lookup failure or a 4.5-second timeout sends the title to Stremio search. Stremio can accept a route without showing the requested page. Playback stays in Stremio.

## Attribution

The [Stremio symbol](https://github.com/Stremio/stremio-web/blob/development/assets/images/stremio_symbol.png) and [logo](https://github.com/Stremio/stremio-web/blob/development/assets/images/logo.png) by Smart Code OOD are included unmodified. The expanded button displays the lettering from the logo in a dark color beside the symbol. See the [upstream GPL v2 license](STREMIO-LICENSE.md). This project is independent of Stremio and Google.
