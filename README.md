# ZweiScreen

Turn a spare Android phone into a control deck for Linux and Windows. The Android client is built with **Kotlin and Jetpack Compose**. A Python bridge runs in your desktop session and automatically switches between USB and encrypted local Wi-Fi.

## What you can do

| On your phone | At your desk |
| --- | --- |
| **App Dock** | Launch desktop apps and switch Wi-Fi, Bluetooth, and audio devices. |
| **Music & lyrics** | Control desktop music and volume, and watch live animated kinetic lyrics in fullscreen on supported tracks. |
| **Metrics & processes** | Watch live system readings, inspect resource usage, and end eligible processes. |
| **Trackpad & monitor** | Move the pointer from your phone on GNOME or Windows and adjust brightness on a compatible Lenovo Legion R24e. |
| **Clock & media** | Leave a fullscreen clock on your desk, start a Pomodoro, or display your own photos, GIFs, and videos. |

## Clock and PC controls

Clock opens fullscreen. Swipe up or down to change faces, hold the face to open settings, and tap to show or hide navigation.

In the [local editor](http://127.0.0.1:8766/), add **PC volume** or **PC brightness** under **PC controls**. Select the checked pill and choose **Horizontal** or **Vertical** to turn the entire widget. Brightness requires a supported built-in display.

## Music widgets

Open the [local editor](http://127.0.0.1:8766/), select **Now playing** or **Open Music** on a grid, then choose **Music face** and **Refresh phone**. Each widget remembers its own face.

Swipe up or down inside a music, Date or Time widget to change its face. A **2 × 2** square shows the full artwork. [Date, time and city settings](docs/editor.md#switching-faces-on-the-phone)

- **Jewel case** puts the current cover on a disc in a clear tray.
- **Spinning case** rotates just the printed disc during playback.
- **Album cover** keeps the original full-bleed artwork.
- **Vinyl** shows a cropped disc, artist, track and elapsed / total time. Wide tiles place the text beside the disc.

Tap to play or pause. Swipe left for next or right for previous. Hold **Open Music** to enter the player. Use **Widget frame** to set the border and roundness. At 100%, squares become circles and rectangles have straight sides and semicircular ends.

## Installation

### Windows quick setup

On Windows 10 or 11 x64, open **PowerShell** from Start as a normal user. [Review the script](https://github.com/VMadhav007/ZweiScreen/blob/main/setup.ps1), then paste this line and press Enter.

```powershell
irm https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/setup.ps1 | iex
```

1. Type **Y** when asked to install missing tools. Setup downloads the latest published bridge and checks its SHA-256 checksum.
2. On Android 10+, tap **Settings → About phone → Build number** seven times. Enable **USB debugging** in **Developer options**. Connect one unlocked phone by USB and accept the debugging prompt. Choose **Y** to install the phone app.
3. Choose **Y** for automatic startup and the [editor](http://127.0.0.1:8766/) will open. Choose **N** to run manually, keep PowerShell open and open the editor yourself. Open ZweiScreen on the phone. After USB pairing, unplug to use the same trusted Wi-Fi network.

Rerun to update this installation. Close any manual bridge first. If you installed elsewhere, [remove its startup entry](https://github.com/VMadhav007/ZweiScreen/blob/main/docs/windows.md#first-run) before switching. Setup uses `%LOCALAPPDATA%\ZweiScreen` and keeps your settings and pairing. If winget is unavailable, use the [manual setup guide](docs/windows.md#1-download-both-parts).

### Linux quick setup

On **Ubuntu 24.04 or Debian 12** with a systemd desktop, open Terminal (**Ctrl+Alt+T** on Ubuntu). [Review the script](https://github.com/VMadhav007/ZweiScreen/blob/main/setup.sh), then paste this command as your regular user and press Enter.

```bash
curl -fsSL https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/setup.sh | bash
```

1. Type **Y** and press Enter to install missing packages, including ADB. Enter your Linux password if asked. Nothing appears as you type. Setup checks the SHA-256 checksum of each release file it downloads.
2. On Android 10 or newer, tap **Settings → About phone → Build number** seven times. Enable **USB debugging** in **Developer options**. Choose **Y** to install the app, connect one unlocked phone by USB and accept the debugging prompt.
3. Choose **Y** to start at sign-in or **N** to keep the bridge running in this terminal. Open ZweiScreen on your phone. The [editor](http://127.0.0.1:8766/) opens on your PC. Once the phone shows PC readings, unplug USB to try Wi-Fi on the same trusted network.

Rerun the command to update or repair the installation in `~/.local/share/ZweiScreen`. Settings and pairing are kept. Stop any manual bridge first. If you installed in another folder, run `python3 startup.py --remove` there first. If Terminal says `curl: command not found`, run `sudo apt update && sudo apt install curl` and retry.

### Manual installation

Choose the guide for your computer. Each starts with the downloads and walks through phone setup, USB pairing, Wi-Fi, troubleshooting and removal.

- **[Install on Windows 10 or 11](docs/windows.md)** — 64-bit Windows, Python 3.12 and Android Platform Tools.
- **[Install on Linux](docs/linux.md)** — Ubuntu or Debian with a systemd desktop session.

Use an Android 10 or newer phone and a USB data cable for the first connection. Download the **APK** for your phone and the **Bridge ZIP** for your PC from the same [published release](https://github.com/VMadhav007/ZweiScreen/releases/latest). The source on main includes Android 1.7.10 and editor changes that may be ahead of the published downloads. [Build Android from source](mobile-native/README.md) · [Customize widgets](docs/editor.md#custom-widgets)

### Automatic USB and Wi-Fi

Both installers start the bridge **and the [page editor](http://127.0.0.1:8766/)** at sign-in. Keep both devices on the same trusted Wi-Fi network. USB takes priority and closes the wireless listener. No IP address or wireless debugging setup is needed.

Open ZweiScreen on your phone over USB or paired Wi-Fi. Click **Refresh phone** in the PC editor to save changes and apply the layout and media. The request stays available for one minute. **Save layout** saves only on the PC. Older phone versions can still use **⋯ → Refresh**. The editor stays local to your PC.

Click an empty grid cell to add a widget or desktop shortcut. Drag or resize a widget to snap to grid lines and other widget edges. Hold a photo, GIF or video on the phone’s Media page or widget to frame it. Drag, pinch to zoom and save. In the PC editor, hold a media widget or choose **Adjust crop**, then **Apply crop** and **Refresh phone**. Crops apply per file and leave the original unchanged. **Wallpaper brightness** adjusts the background for all pages independently of the clock.

- **Updating?** Install the new APK, extract the bridge into the same folder and rerun the installer. Reconnect USB once. Close any old manually launched bridge or editor first.
- **No connection?** Check that `adb devices` shows one authorized phone. For Wi-Fi, avoid guest networks and allow TCP and UDP port 8767 only on your private network. [Connection help](docs/guide.md#connection-help)
- **Remove automatic startup** from the installation folder with `python3 startup.py --remove` on Linux or `.\install-windows.cmd --remove` in Windows PowerShell.
- **Prefer a manual launch?** Use `python3 zweiscreen.py` or `.\start-windows.cmd` instead of installing startup. Add `--usb` for USB only.

[Android controls and source builds](https://github.com/VMadhav007/ZweiScreen/blob/main/mobile-native/README.md) · [Page editor guide](docs/editor.md)

## License

A project-wide license has yet to be added. Third-party font notices are in [`mobile-native/app/src/main/assets`](https://github.com/VMadhav007/ZweiScreen/tree/main/mobile-native/app/src/main/assets).
