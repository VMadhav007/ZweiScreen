# ZweiScreen

[![ZweiScreen on a desk beside a PC, showing the clock, music player, shortcuts and system controls. Download the launch film.](docs/showcase/launch.jpg)](https://github.com/VMadhav007/ZweiScreen/releases/download/v1.7.17/ZweiScreen-Launch-v3.mp4)

<p align="center">
  <a href="https://github.com/VMadhav007/ZweiScreen/releases/download/v1.7.17/ZweiScreen-Launch-v3.mp4"><strong>Download the launch film</strong> (47 seconds · 1080p)</a>
  &nbsp; · &nbsp; <a href="docs/windows.md">Windows setup</a>
  &nbsp; · &nbsp; <a href="docs/linux.md">Linux setup</a>
</p>

Turn an Android phone into a control panel for your Windows or Linux PC. Launch an app, skip a track, or check what's using your memory without leaving the window you're working in. Connect over USB or Wi-Fi.

## On your phone

| App dock | Live metrics |
| :--- | :--- |
| [![Desktop shortcuts for Terminal, VS Code, Spotify, screenshots and more](docs/showcase/dock.webp)](docs/showcase/dock.webp) | [![Live CPU, GPU, memory and network readings](docs/showcase/metrics.webp)](docs/showcase/metrics.webp) |
| Pin your apps and put mute, screen off and lock within reach. | Check system load, manage running processes or switch to the trackpad. |
| **Music** | **Desk clock** |
| [![Music player with playback, volume and lyrics controls](docs/showcase/player.webp)](docs/showcase/player.webp) | [![World map clock over a city street at night](docs/showcase/clock.webp)](docs/showcase/clock.webp) |
| Control playback and volume from your phone. | Swipe between world map, analog, flip and digital faces. |

### Seven ways to follow a song

![Animated preview of Constellation, Orbit, Aura, Space, Pop, Cover and Poster](docs/showcase/lyrics.webp)

Open **Lyrics** in the music player to follow synchronized words across the screen or put the album cover on display.

![ZweiScreen displaying a street scene on a phone beside a desktop monitor](docs/showcase/desk.jpg)

## Installation

You need Android 10 or later, a USB data cable, and a supported desktop. Choose the setup guide for your PC.

- [Windows 10 or 11](docs/windows.md)
- [Linux — Ubuntu, Debian, Fedora, Arch and openSUSE](docs/linux.md)

Both guides include quick setup and manual installation. The installers download the [latest published release](https://github.com/VMadhav007/ZweiScreen/releases/latest). To build the Android app from this branch, see [Android build instructions](mobile-native/README.md#build-and-sign).

## Automatic USB and Wi-Fi

1. Enable **USB debugging** on the phone and connect it to your PC. Unlock the phone and accept the debugging prompt.
2. Open ZweiScreen. Check **Metrics** to confirm that the phone is receiving live readings.
3. Keep both devices on the same trusted Wi-Fi network and unplug the cable for wireless control. Reconnect for USB priority.

## Customize your phone

![ZweiScreen's desktop layout editor with a custom grid of clocks, media, sliders and PC readings](docs/showcase/editor.webp)

Open the [local editor](http://127.0.0.1:8766/) on the PC while the bridge is running. Add or resize widgets, then click **Refresh phone** with the app open. **Save layout** saves changes on the PC only.

[Editor guide](docs/editor.md) · [Phone controls](docs/guide.md#phone-and-desktop-behavior) · [Connection help](docs/guide.md#connection-help)

## License

No project-wide license has been added. See the [bundled third-party notices](mobile-native/app/src/main/assets).
