<p align="center">
  <img src="docs/icon.svg" width="84" height="84" alt="">
</p>
<h1 align="center">Open in Stremio</h1>
<p align="center">Open movies and shows in Stremio right from a Google TV title page.</p>
<p align="center">
  <strong><a href="https://github.com/kushs5497/open-in-stremio/releases/latest/download/OpenInStremio.apk">Download APK</a></strong>
  &nbsp; · &nbsp; <a href="#quick-start">Quick start</a>
  &nbsp; · &nbsp; <a href="#remote-controls">Remote controls</a>
  &nbsp; · &nbsp; <a href="#updates-and-fixes">Updates and fixes</a>
</p>

<p align="center">
  <img src="docs/remote-demo.gif" width="100%" alt="Illustrated remote demo. Right reveals Watch now, Down hides the icon, Up brings it back, Left selects Stremio, and holding OK fills the search ring.">
</p>

## Quick start

Works on English Google TV title pages with Stremio for Android TV. No root required.

<details>
<summary><strong>First time using ADB?</strong> Set up your computer and TV</summary>

1. Get [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools) and open a terminal with `adb` on your PATH. On macOS with Homebrew, run `brew install --cask android-platform-tools`.
2. On the TV, open **Settings → System → About** and press **Android TV OS build** seven times.
3. Open **System → Developer options** and enable ADB debugging. Enable network debugging if your TV lists it separately.
4. Connect both devices to the same network. Find the TV’s IP address under **Settings → Network & Internet**.

</details>

**1. Connect to the TV.** Replace the example IP with your TV’s address. Use the port shown on the TV if it differs from `5555`.

```sh
adb connect 192.168.1.50:5555
adb devices
```

Approve the prompt on the TV. Run `adb devices` again if needed and look for `device` next to the address.

**2. Install the latest release.** Run these commands on your computer.

```sh
curl -fL https://github.com/kushs5497/open-in-stremio/releases/latest/download/OpenInStremio.apk -o OpenInStremio.apk &&
adb install -r OpenInStremio.apk &&
adb shell am start -a android.settings.ACCESSIBILITY_SETTINGS
```

**3. Turn on Open in Stremio** in Accessibility, then open a movie or show on Google TV.

## Remote controls

| Press | What happens |
| --- | --- |
| <kbd>←</kbd> from the first Google TV button | Select Stremio. |
| <kbd>OK</kbd> on Stremio | Open the exact match. If there’s no clear match, see search results instead. |
| Hold <kbd>OK</kbd> on Stremio | Release when the ring fills to search, even if there’s a saved match. |
| <kbd>→</kbd> from Stremio | Return to the first Google TV button. |
| <kbd>↓</kbd> then <kbd>↑</kbd> | Leave the row to hide the icon. Return to bring it back without selecting it. |
| <kbd>Back</kbd> | Go back in Google TV. |

The expanded button covers the first provider, which can be a rental or purchase. Check the selected label before pressing **OK**. When Watchlist comes first, Stremio uses a separate circle.

## Updates and fixes

Open **Open in Stremio → Check for updates → Update to … → Download update**. Allow **Install unknown apps** if prompted, then select **Install**.

<details>
<summary><strong>Accessibility switches itself off</strong></summary>

Open **Settings → Apps → Open in Stremio** and choose **Allow restricted settings** if available. If the option is missing, check from your connected computer.

```sh
adb shell appops get open.in.stremio ACCESS_RESTRICTED_SETTINGS
```

If the result is `deny`, run

```sh
adb shell appops set open.in.stremio ACCESS_RESTRICTED_SETTINGS allow
```

Turn **Open in Stremio** on again in **Accessibility**. If the result was already `allow`, restart the TV and check the service status in the app.

</details>

<details>
<summary><strong>The update failed</strong></summary>

Check your connection and free space, then retry. You can also repeat the [quick start](#quick-start). The `-r` flag keeps your settings on v1.0 and later. If Android reports a signature mismatch, stop and verify the download source.

</details>

<details>
<summary><strong>Upgrading from v0.16 or earlier</strong></summary>

Turn off the old service first. The new package (`open.in.stremio`) installs separately from `tv.bridge`. Both have the same display name.

</details>

---

[Settings and privacy](docs/guide.md) · [Release notes](https://github.com/kushs5497/open-in-stremio/releases) · [Build and release guide](RELEASING.md)

Open in Stremio is an independent accessibility overlay. Google TV controls its own buttons, so behavior can vary by launcher and firmware.

<details>
<summary>Attribution</summary>

The [Stremio symbol](https://github.com/Stremio/stremio-web/blob/development/assets/images/stremio_symbol.png) and [logo](https://github.com/Stremio/stremio-web/blob/development/assets/images/logo.png) by Smart Code OOD are included unmodified. The expanded button displays the lettering from the logo in a dark color beside the symbol. See the [upstream GPL v2 license](STREMIO-LICENSE.md). This project is independent of Stremio and Google.

</details>
