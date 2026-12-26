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

Use a matching APK and bridge from [GitHub Releases](https://github.com/VMadhav007/ZweiScreen/releases/latest). The filenames below are for a local 1.7.9 build. [Customize your clock, swipe through tracks and resize widgets](docs/editor.md#custom-widgets).

1. **Phone** — Install **ZweiScreen-1.7.9.apk** on Android 10 or later. In **Developer options**, enable **USB debugging**.
2. **PC** — Extract **ZweiScreen-Bridge-1.7.9.zip** to a folder you’ll keep. Follow the Windows or Linux instructions below.
3. **Pair once** — Connect the phone with a USB data cable, accept the debugging prompt and open ZweiScreen. Unplug to switch to Wi-Fi. Plug it back in to use USB.

### Windows 10 or 11

Install [Python 3.12 x64](https://www.python.org/downloads/windows/) with the Python launcher and [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools). Add the folder containing `adb.exe` to your PATH. Double-click **install-windows.cmd** in the extracted folder. The first run downloads dependencies.

The installer starts ZweiScreen now and adds a shortcut to your Windows Startup folder. It runs in your signed-in desktop session without a terminal. [Windows details](docs/windows.md)

### Linux (Ubuntu or Debian with systemd)

Open a terminal in the extracted folder containing `startup.py` and run the following commands.

```sh
sudo apt update
sudo apt install python3 adb python3-cryptography python3-gi python3-pil
sh install-linux.sh
```

The last command installs and starts a systemd user service. Run it as your regular desktop user. [Optional Linux integrations](docs/guide.md)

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
