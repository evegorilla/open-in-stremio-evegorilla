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
  &nbsp; · &nbsp; <a href="#한국어">한국어</a>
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

---

## 한국어

Google TV 작품 페이지에서 바로 Stremio로 영화와 드라마를 여는 앱입니다. 루트는 필요 없습니다. 이 포크에는 한국어 번역이 포함되어 있습니다.

### 빠른 시작

**1. TV에 연결합니다.** 예시 IP를 TV 주소로 바꾸세요. TV에 표시된 포트가 `5555`와 다르면 그 포트를 사용하세요.

```sh
adb connect 192.168.1.50:5555
adb devices
```

TV에서 승인 프롬프트를 허용하세요.

**2. 최신 릴리스를 설치합니다.**

```sh
adb install -r open-in-stremio-v1.2.1-ko.apk
adb shell am start -a android.settings.ACCESSIBILITY_SETTINGS
```

**3. 접근성에서 Open in Stremio를 켜고**, Google TV에서 영화나 드라마를 여세요.

### 리모컨 조작

| 입력 | 동작 |
| --- | --- |
| 첫 번째 Google TV 버튼에서 <kbd>←</kbd> | Stremio 선택 |
| Stremio에서 <kbd>OK</kbd> | 정확히 일치하는 작품 열기. 확실한 매칭이 없으면 검색 결과 표시 |
| Stremio에서 <kbd>OK</kbd> 길게 누르기 | 링이 찰 때 놓으면 저장된 매칭이 있어도 검색 |
| Stremio에서 <kbd>→</kbd> | 첫 번째 Google TV 버튼으로 복귀 |
| <kbd>↓</kbd> 후 <kbd>↑</kbd> | 행을 벗어나 아이콘 숨기기. 돌아오면 선택 없이 다시 표시 |
| <kbd>뒤로가기</kbd> | Google TV에서 뒤로 이동 |

펼쳐진 버튼은 첫 번째 제공업체를 가리며, 대여나 구매 버튼일 수 있습니다. **OK**를 누르기 전에 선택된 라벨을 확인하세요. 관심 목록이 먼저 오면 Stremio는 별도 원형 버튼을 사용합니다.

### 업데이트와 문제 해결

**Open in Stremio → 업데이트 확인 → …로 업데이트 → 업데이트 다운로드**를 여세요. 프롬프트가 뜨면 **알 수 없는 앱 설치**를 허용하고 **설치**를 선택하세요.

접근성이 저절로 꺼지면 **설정 → 앱 → Open in Stremio**에서 **제한된 설정 허용**을 선택하세요. 옵션이 없으면 연결된 컴퓨터에서 확인하세요.

```sh
adb shell appops get open.in.stremio ACCESS_RESTRICTED_SETTINGS
```

결과가 `deny`이면 다음을 실행하세요.

```sh
adb shell appops set open.in.stremio ACCESS_RESTRICTED_SETTINGS allow
```

그다음 **접근성**에서 **Open in Stremio**를 다시 켜세요.
