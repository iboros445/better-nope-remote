# Better Nope Remote

> **This is a fork of [Nope Remote](https://github.com/monuk7735/nope-remote) by [monuk7735](https://github.com/monuk7735)**,
> modified by [iboros445](https://github.com/iboros445) starting 2026-11-28. It is distributed under the same
> [GPLv3 licence](LICENCE); all credit for the original app goes to the Nope Remote authors.

### What's different from Nope Remote

| Change | Date |
|---|---|
| **Pairing fix** for newer Android TV / Google TV devices. With Android TV Remote Service 7.x the TV closes an unpaired connection *after* the TLS handshake; Nope Remote showed "Connection Lost" and never offered pairing. | 2026-11-28 |
| **Long-press**: hold OK / Back / Home, any custom-layout button, or the touchpad to send a real held key (START_LONG ... END_LONG). | 2026-11-28 |
| **Auto-reconnect**: reconnects automatically when the app is opened or brought back to the foreground, and keeps retrying while the remote is on screen. | 2026-11-28 |
| Separate app ID (`io.github.iboros445.betternoperemote`) and name, so it installs next to the original. | 2026-11-28 |
| **Keyboard fix + auto keyboard**: upstream encoded keyboard text with the wrong protocol field layout; fixed (unit-tested against the layout used by androidtvremote2 / Home Assistant). The phone keyboard now opens by itself when the TV focuses a text field, prefilled, and mirrors typing to the TV live (only the changes are sent — the TV inserts what it receives, so sending the whole field made text repeat; fixed in 2.7-better.6). | 2026-11-28 |
| **Now-playing bar**: the TV's current app, standby state, volume slider and mute. | 2026-11-28 |
| **App launcher**: open TV apps with one tap; learns the apps installed on each TV from what it reports; editable favourites. | 2026-11-28 |
| **Open last TV on launch**, and a **smarter touchpad** (acceleration, rest-to-repeat, two-finger tap = Back). | 2026-11-28 |
| **Live status-bar remote**: pin from the remote or the "TV Remote" Quick Settings tile; on Android 16 it is a Live Update (status-bar chip with the TV's current app; Vol-/Play-Pause/Vol+ card), on older Android an ongoing notification. One shared TV connection for the screen and the live remote. | 2026-11-28 |
| **Redesigned remote screen**: Power + status in the now-playing card, media row, touchpad / D-pad sized to the screen, two-pane landscape layout. | 2026-11-28 |
| **Collapsible top card**: tap the now-playing card (or its arrow) to fold it to one line and hide the app row, so the D-pad / touchpad can grow into the space (portrait). Remembered between sessions. | 2026-11-29 |
| **Nicer custom layouts**: a full D-pad (arrows around OK) is drawn as one round D-pad, neighbouring keys join into pills (Back \| Home \| Menu), Volume / Channel up+down into a rocker, and buttons grow to fill their grid cell. | 2026-11-29 |
| **Midnight redesign**: a new look for the whole app. Deep ink (or porcelain) palette with one accent, the Plus Jakarta Sans typeface, raised "pebble" keys that squish when pressed, a round D-pad with a glowing OK, a now-playing card tinted with the colour of the app on the TV, a thumb-friendly key order (Back · Home · 🎤 · Menu, media, numbers · volume · more), 6-box pairing-code entry, animated connecting / searching states, a new home screen with TV cards and live status, restyled settings, and a new app icon. Wallpaper colours are now opt-in (Settings → Appearance). | 2026-11-29 |
| **Cursor (air mouse)**: a cursor button on the remote, like the one on a G20S air-mouse remote. It plugs a virtual mouse ("Better Nope Cursor") into the TV over the network: over network ADB it starts Android's built-in `hid` tool. The TV then shows its own system pointer, with no Bluetooth and nothing installed on the TV. Point the phone to move the pointer; OK clicks and holding OK drags. With the touchpad shown, it works as a trackpad: drag to move, tap to click, two fingers to scroll, two-finger tap for Back. One-time setup on the TV: turn on Developer options → USB debugging + ADB over network (port 5555), then allow the phone when the TV asks (tick *Always allow*). Tested on an ODROID-N2+ running LineageOS 22.1 (Android TV 15). Wireless debugging with a pairing code isn't supported yet. Gyroscope optional; speed in Settings → Android TV. This replaces 2.7-better.10's focus-stepping "Air remote" (and the Bluetooth attempt in 2.7-better.11), and the touchpad / D-pad toggle is back in the top bar. | 2026-12-04 |
| **Voice search with the phone mic**: hold the 🎤 button (or tap to start / tap to send) to talk to the TV's Assistant. Audio is streamed over the remote protocol (16-bit mono 8 kHz); a setting switches the byte order for TVs that hear nothing. Verified on an ODROID-N2+ running Android TV Remote Service 7.x, which needs big-endian audio. | 2026-11-28 |

### Install

Download the APK from [Releases](https://github.com/iboros445/better-nope-remote/releases), or add this repository
to [Obtainium](https://github.com/ImranR98/Obtainium) / Discoverium to get updates automatically.

Release APKs are signed with this fork's own key, so they cannot be installed over Nope Remote from F-Droid
(they are a separate app anyway).

### Fonts

The app bundles [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans) under the SIL Open Font License 1.1
(see [licenses/PlusJakartaSans-OFL.txt](licenses/PlusJakartaSans-OFL.txt)).

### Note on the IR database

Like upstream, the app downloads IR codes from [irdb](https://github.com/probonopd/irdb) at runtime. Upstream uses irdb
"under permission"; that permission was granted to the original project and this fork makes no claim that it extends
here. irdb is not bundled in this repository or in the APK.

---

*The original Nope Remote README follows.*

<img src="fastlane/metadata/android/en-US/images/icon.png" width="160" alt="App icon" align="left" style="border: solid 1px #ddd;"/>

<div>
<h3 style="font-size: 2.2rem; letter-spacing: 1px;">Nope Remote</h3>
<p style="font-size: 1.15rem; font-weight: 500;">
    <strong>Universal Remote for Android (IR & Wi-Fi)</strong><br>
    Nope Remote is an open-source Android application that turns your smartphone into a powerful universal remote control for Infrared (IR) devices and Android TV / Google TV. Built with modern Android technologies, it offers a sleek Material You interface, automated network discovery, and advanced features like Custom Macros to automate your home entertainment system.
  </p>

<div align="center">

[![GitHub License](https://img.shields.io/github/license/monuk7735/nope-remote)](LICENSE)
  [![Issues](https://img.shields.io/github/issues/monuk7735/nope-remote.svg)](https://github.com/monuk7735/nope-remote/issues)
  [![Pull Requests](https://img.shields.io/github/issues-pr/monuk7735/nope-remote.svg)](https://github.com/monuk7735/nope-remote/pulls)
  [![Android Version](https://img.shields.io/badge/Android-6.0%2B-green.svg)](https://www.android.com)
  
  <a href="https://f-droid.org/packages/com.monuk7735.nope.remote/">
    <img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" alt="Get it on F-Droid" width="200">
  </a>
  <a href="https://apt.izzysoft.de/fdroid/index/apk/com.monuk7735.nope.remote">
    <img src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroid.png" alt="Get it on IzzyOnDroid" width="200">
  </a>
</div>

## Features

- **Android TV & Google TV Wi-Fi Remote** - Discover and control Android TV / Google TV devices over Wi-Fi with secure PIN pairing, navigation D-pad, media controls, app shortcuts, and text input.
- **Saved Wi-Fi Remotes & VLAN Support** - Keep paired and manually added Android TVs saved on your home screen for instant access. Easily connect by IP address or hostname to control TVs across separate VLANs or subnets without relying on mDNS.
- **Network Change Auto-Refresh** - Wi-Fi device discovery automatically refreshes upon network changes (connecting to Wi-Fi, switching networks, or roaming) and when returning to the app.
- **Universal IR Compatibility** - Control TVs, Set-Top Boxes, ACs, and more using your phone's built-in IR blaster.
- **Custom Remote Creation** - Build completely custom remotes from scratch tailored to your exact devices and layout preferences.
- **Custom Button Support** - Add and configure custom keys and buttons on your remotes with custom labels, icons, frequencies, and IR patterns.
- **Hardware Volume Keys Integration** - Conveniently control TV volume using your smartphone's physical volume buttons.
- **Custom Macros** - Create "Macros" to chain multiple commands together. Turn on your TV, Set-Top Box, and Soundbar with a single tap!
- **Offline Database** - Direct database downloads for seamless offline access without reliance on third-party CDNs.
- **Enhanced Repository Support** - Expanded support for multiple community IR repositories and improved setup process.
- **Expanded Protocol Support** - Added JVC, Denon, Mitsubishi, RC6, Nokia32, Samsung20/36, Pioneer, and Aiwa IR protocols for broader device compatibility.
- **Unsupported Protocol Errors** - Clear, friendly in-page error shown when a device's protocol is not yet supported instead of silently failing.
- **Performance** - Optimized internal architecture for smoother operation and better maintainability.
- **Material You Design** - A beautiful, modern UI that adapts to your wallpaper's colors (on supported devices).
- **Dark/Light Mode** - Fully supports system-wide dark and light themes.
- **Database Support** - Stores your remotes and macros locally using Room Database.
- **Haptic Feedback** - Get tactile confirmation for button presses with customizable vibration settings.
- **Toggle Icons** - Tap "Show/Hide Icons" in the remote preview to switch between icon and text label views.


## Supported IR Repositories

Nope Remote supports downloading and importing codes from the following community databases:

- **[IRDB by Probonopd](https://github.com/probonopd/irdb)** - Massive community-driven database.
- **[IRDB by IREXT](https://github.com/irext/database)** - Extensive commercial device database.
- **[Mi Remote Database](https://github.com/ysard/mi_remote_database)** - Extracted database from Xiaomi's Mi Remote app.
- **[Flipper-IRDB](https://github.com/Lucaslhm/Flipper-IRDB)** - A comprehensive database of infrared remote codes for Flipper Zero, converted for use.
- **[Flipper Devices IRDB](https://github.com/flipperdevices/IRDB)** - The official Flipper Devices repository of infrared remote codes.

## Tech Stack

- **Language** - [Kotlin](https://kotlinlang.org/)
- **UI Framework** - [Jetpack Compose](https://developer.android.com/jetpack/compose) (Material 3)
- **Architecture** - MVVM (Model-View-ViewModel)
- **Dependency Injection** - [Dagger Hilt](https://dagger.dev/hilt/)
- **Local Database** - [Room](https://developer.android.com/training/data-storage/room)
- **Networking** - [Retrofit](https://square.github.io/retrofit/) & NSD (Network Service Discovery)
- **Asynchronous Processing** - Coroutines & Flow

## Getting Started

### Prerequisites

- **For Android TV**: Connected to the local network as your Android TV / Google TV (supports automated mDNS discovery on the same Wi-Fi or manual IP connection across VLANs/subnets; no IR blaster required).
- **For Infrared**: An Android device with a built-in **IR Blaster**.
- Android SDK 36 installed.
- Minimum Android version: 6.0 (API Level 23).

## Installation

Download the latest APK from the [Releases](https://github.com/monuk7735/NopeRemote/releases) page.

## Build from Source

1. **Clone the repository:**
   ```bash
   git clone https://github.com/monuk7735/NopeRemote.git
   ```
2. **Open in Android Studio:**
   - Launch Android Studio.
   - Select "Open" and navigate to the cloned directory.
3. **Build and Run:**
   - Let Gradle sync the dependencies.
   - Connect your Android device or start an emulator (Note: Emulators do not support IR transmission).
   - Click the **Run** button (green arrow).

## Usage

1. Launch **Nope Remote**.
2. Tap the **"+"** button on the home screen to add a remote.
3. Select your device type and brand.
4. Test the buttons to find the working configuration and save.
5. Go to the **Macros** tab to create sequences like "Watch Movie" (TV On + Soundbar On + Dim Lights).

## Contributing

Contributions are welcome! Please see our **[Contributing Guidelines](CONTRIBUTING.md)** to set up your environment with `mise`, run checks, and submit pull requests.

## Security

Please review our **[Security Policy](SECURITY.md)** for supported versions and instructions on how to report vulnerabilities responsibly.


## License

This project is licensed under the [GPLv3 License](LICENSE).

## Acknowledgments

- **irdb** - Contains/accesses irdb by Simon Peter and contributors, used under permission. For licensing details and for information on how to contribute to the database, see https://github.com/probonopd/irdb
- **mildsunrise** - For IR protocol implementation insights.
- **pyIRDecoder** - For protocol reference patterns.
