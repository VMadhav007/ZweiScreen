# ZweiScreen

Turn an Android phone into a control panel for your Windows or Linux PC. Launch an app, skip a track, or check what's using your memory without leaving the window you're working in. Connect over USB or Wi-Fi.

**[Install](#installation)** · [Connect](#connect-your-phone) · [Screenshots](#on-your-phone) · [Customize](#customize-your-phone) · [Resource use](#resource-use)

[![ZweiScreen on a desk beside a PC, showing the clock, music player, shortcuts and system controls. Download the launch film.](docs/showcase/launch.jpg)](https://github.com/VMadhav007/ZweiScreen/releases/download/v1.7.17/ZweiScreen-Launch-v3.mp4)

[Download the launch film (47 seconds · 1080p)](https://github.com/VMadhav007/ZweiScreen/releases/download/v1.7.17/ZweiScreen-Launch-v3.mp4)

## Installation

You’ll need Android 8.0 or later, a USB data cable and internet access. Choose **one** setup method.

### Automatic setup (recommended)

Automatic setup supports **Windows 10 22H2 or 11 (x64)** and **Ubuntu, Debian, Fedora, Arch Linux and openSUSE** with systemd and Python 3.11+ on Linux. Open your PC’s guide and paste one command. Setup can install the Android app over USB. If you prefer to install it yourself, skip the phone prompt and use the **Android APK** button below.

[![Windows setup](https://img.shields.io/badge/Windows%20setup-1265B0?style=for-the-badge)](docs/windows.md#automatic-setup) [![Linux setup](https://img.shields.io/badge/Linux%20setup-994016?style=for-the-badge)](docs/linux.md#automatic-setup)

---

### Manual downloads

[![Download Windows ZIP](https://img.shields.io/badge/Download%20Windows%20ZIP-1265B0?style=for-the-badge)](https://github.com/VMadhav007/ZweiScreen/releases/download/v1.7.20/ZweiScreen-Bridge-windows-1.7.20.zip) [![Download Linux ZIP](https://img.shields.io/badge/Download%20Linux%20ZIP-994016?style=for-the-badge)](https://github.com/VMadhav007/ZweiScreen/releases/download/v1.7.20/ZweiScreen-Bridge-linux-1.7.20.zip) [![Download Android APK](https://img.shields.io/badge/Download%20Android%20APK-147450?style=for-the-badge)](https://github.com/VMadhav007/ZweiScreen/releases/download/v1.7.22/ZweiScreen-1.7.22.apk)

The **Android v1.7.22** APK supports Android 8.0 and later. The Windows and Linux buttons download the **v1.7.20** desktop bridge. [All releases](https://github.com/VMadhav007/ZweiScreen/releases)

**Manual setup and uninstall instructions** · [Windows 10 22H2 or 11 (x64)](docs/windows.md#manual-installation) · [Linux (Debian or Ubuntu)](docs/linux.md#manual-installation)

**What can I delete?** After checking that the phone connects, you can delete downloaded ZIP and APK files. With automatic setup, keep the installed folder in `%LOCALAPPDATA%\ZweiScreen` on Windows or `~/.local/share/ZweiScreen` by default on Linux. With manual setup, **keep the extracted bridge folder**. The app runs from there.

[Desktop commands and install locations](docs/desktop-installation.md#file-locations) · [Build Android from source](mobile-native/README.md#build-and-sign)

## Connect your phone

1. Enable **USB debugging** on the phone and connect it to your PC. Unlock the phone and accept the debugging prompt.
2. Open ZweiScreen. Check **Metrics** to confirm that the phone is receiving live readings.
3. Keep both devices on the same trusted Wi-Fi network and unplug the cable for wireless control. Reconnect for USB priority.

## On your phone

| App dock | Live metrics |
| :--- | :--- |
| [![Desktop shortcuts for Terminal, VS Code, Spotify, screenshots and more](docs/showcase/dock.jpg)](docs/showcase/dock.jpg) | [![Live CPU, GPU, memory and network readings](docs/showcase/metrics.jpg)](docs/showcase/metrics.jpg) |
| Pin your apps and put mute, screen off and lock within reach. | Check system load, manage running processes or switch to the trackpad. |
| **Custom widgets** | **Desk clock** |
| [![Custom grid with a clock, album art, CPU load, volume and brightness sliders](docs/showcase/widgets.jpg)](docs/showcase/widgets.jpg) | [![World map clock over a city street at night](docs/showcase/clock.jpg)](docs/showcase/clock.jpg) |
| Arrange clocks, media controls and PC readings on one page. | Swipe between world map, analog, flip and digital faces. |

### Live wallpaper

Choose a video background from **⋯** on your phone. Here’s a still from a live wallpaper.

![Manga figure and blossoms against a bright blue sky](docs/showcase/live-wallpaper.jpg)

### Seven ways to follow a song

![Animated preview of Constellation, Orbit, Aura, Space, Pop, Cover and Poster](docs/showcase/lyrics.webp)

Open **Lyrics** in the music player to follow synchronized words across the screen or put the album cover on display.

## Customize your phone

![ZweiScreen's desktop layout editor with a custom grid of clocks, media, sliders and PC readings](docs/showcase/editor.webp)

Open the [local editor](http://127.0.0.1:8766/) on the PC while the bridge is running. Add or resize widgets, then click **Refresh phone** with the app open. **Save layout** saves changes on the PC only.

[Editor guide](docs/editor.md) · [Phone controls](docs/guide.md#phone-and-desktop-behavior) · [Connection help](docs/guide.md#connection-help)

## Resource use

ZweiScreen is designed to stay lightweight on **Linux and Windows**. The bridge transfers media files on manual refresh and loads editor previews on demand.

In a 15-second **Windows** sample, the two processes together used **93 MiB of RAM** and averaged **0.04% of total CPU**. The highest three-second interval was **0.07%**. Phone connectivity and playback were unverified during the sample. No comparable Linux measurement is available here.

## License

No project-wide license has been added. See the [bundled third-party notices](mobile-native/app/src/main/assets).
