# How Open in Stremio works

[← Quick start and remote controls](../README.md)

## Button behavior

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

## Updates

**Check daily for updates** checks GitHub when the TV is online and can notify you about a release. It never installs an update automatically.

**Include beta releases** also checks prereleases. Turning it off keeps the installed version until a newer stable release appears.

Update checks contact the public GitHub Releases API without sending TV titles or account credentials. The updater downloads the APK and checksum from the same version tag. It checks SHA-256, file size, package ID, the release version, an increasing Android version code and the installed signing certificate. The app copies the verified APK into a private Android installation session, deletes its temporary download and requests user confirmation.

Install permission lets the app open the Android installation prompt. Network state and boot permissions let Android schedule the optional daily job across restarts. Notification permission is requested only when enabling daily checks on Android 13 or later.

## Privacy

The accessibility service reads visible titles, metadata, control positions and focus on supported Google TV windows. It skips editable and password nodes. The overlay owns input while selected. When the first native action has focus, Android can send all keys to the accessibility key filter. The filter handles only Left after checking focus. The app does not record or transmit keys. Other services can interfere with key filtering.

With background matching on, the service requests a temporary Google TV window capture when Stremio is selected beside Watchlist. It samples two strips around the Watchlist caption and discards the window image. Images are never written to disk or transmitted. A failed capture uses a dark gradient. Turning off sampling leaves the capability declared in Android settings.

For a lookup without a saved match, the app sends the title to Cinemeta over HTTPS and compares the year locally. With background lookup off, it waits for a tap on OK. When caching is enabled, the app saves a hash of the normalized title and year, the media type, IMDb ID and timestamp in private storage. It never saves ambiguous matches, failures or timeouts.

## Title matching

Hold OK to choose a different version of a movie or show. The ring uses the TV’s long-press timing. Releasing after it fills opens Stremio search without waiting for a match. Moving away cancels the hold.

If a lookup is still running, tapping OK uses that same request. A small progress arc appears on the button while you wait. Leaving the button cancels the pending launch. A unique match opens the detail page in com.stremio.one. A missing year, an uncertain match, a lookup failure or a 4.5-second timeout sends the title to Stremio search. Stremio can accept a route without showing the requested page. Playback stays in Stremio.
