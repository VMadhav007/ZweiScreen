# ZweiScreen setup and usage

Start with the [installation guide](../README.md#installation). The bridge and [local editor](http://127.0.0.1:8766/) run together in your desktop session.

## Connection help

- Check `adb devices` for one phone marked `device`. If unauthorized, unlock it and accept the USB debugging prompt. Reconnect after installing the signed release. The debug APK uses a different package.
- Pairing sends a desktop certificate and random key through authorized USB. The bridge remembers one phone. To forget it, stop the bridge, remove only the `.zweiscreen/wifi` directory under your user home and restart. Keep the directory private.
- Wi-Fi uses private IPv4 networks. If broadcast discovery is blocked after a PC address change, reconnect USB once. Keep the editor on PC loopback port 8766. The app uses port 8765 over USB or encrypted port 8767 over Wi-Fi.
- If the editor does not open, check `systemctl --user status zweiscreen` on Linux or follow [Windows diagnostics](windows.md#first-run). Stop any older copy using the same ports and rerun the installer.
- On Linux, remove a previous manual `~/.config/autostart/zweiscreen.desktop` entry before using the systemd installer. For a temporary stop or restart, use `systemctl --user stop zweiscreen` or `systemctl --user restart zweiscreen`.

## Optional Linux integrations

For GNOME mouse control, media events, Wi-Fi selection, album colors, word timings and monitor controls, run the following command on Ubuntu or Debian.

```sh
sudo apt install python3-gi gir1.2-nm-1.0 python3-pil python3-yaml ddcutil
systemctl --user restart zweiscreen
```

## Phone and desktop behavior

Swipe horizontally between pages. Drag the dock down to hide it, then swipe up from the bottom or tap the grip to bring it back. Open **⋯** to change the theme, city, or wallpaper.

| Page | Controls |
| --- | --- |
| Dock | Tap a shortcut to run it. Hold Wi-Fi, Bluetooth, or Mute to choose a network, device, or audio output. |
| Music | Start playback on your PC. Drag the progress slider to seek. Audio stays on the PC. |
| Lyrics | Swipe left for next or right for previous. Tap the center to play or pause. Swipe vertically for styles. Use Android Back to exit. Edge swipes are reserved for system navigation. |
| Clock | Swipe vertically for faces, hold for settings, and tap to toggle the dock. Swiping to Clock keeps an open dock visible. |
| Media | Tap the folder to import files. Swipe vertically to browse, hold to crop, and expand for playback with sound. Deleting a library copy leaves the original file intact. |
| Metrics | Use the right-hand buttons to switch between readings, processes, and the trackpad. |

Use the [editor](editor.md) to add Stopwatch, Alarm, and Pomodoro shortcuts. Allow notifications for background reminders.

### Music on Linux

Playback controls use MPRIS through `busctl`. Volume uses WirePlumber or PulseAudio. The bridge looks up synchronized lyrics on [LRCLIB](https://lrclib.net/) and caches up to 128 matches in `~/.cache/phonedeck/lyrics-v1` or the equivalent under `XDG_CACHE_HOME`.

## Monitor control

The Monitor panel uses `ddcutil` on Linux to control a Lenovo Legion R24e over HDMI or DisplayPort. Enable DDC/CI in the monitor’s Port Settings. The desktop user needs read and write access to the corresponding `/dev/i2c-*` device. If the device is missing, load the kernel module with `sudo modprobe i2c-dev`. Run `ddcutil detect` as your desktop user to confirm the display is reachable.

Brightness is available in Standard and Custom FPS2. The other hardware game modes lock the slider. Custom FPS2 samples the picture settings the R24e exposes over DDC/CI, then applies them in Standard with your Standard brightness. The monitor briefly shows FPS2 during the copy. Selecting Standard restores the picture settings saved before applying Custom FPS2 and keeps the current brightness. Use the monitor’s menu for controls its firmware only exposes there.

## Mouse

Open Mouse on the phone and drag inside the outlined trackpad to move the desktop pointer. Tap to click, tap the lower-right corner or use two fingers to right-click, and slide with two fingers to scroll.

Mouse control uses the local GNOME desktop session through Mutter and needs Python’s PyGObject bindings (`python3-gi` on Ubuntu). Start the bridge as your desktop user, then connect the phone over USB or Wi-Fi.
