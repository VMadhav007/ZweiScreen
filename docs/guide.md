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

## Desktop compatibility

The bridge detects Windows or Linux at startup and supplies the phone with the available controls. See the [Windows installation and hardware notes](windows.md) for the Windows launcher, permissions, and testing steps. The Linux instructions below still apply to GNOME and DDC/CI. Clock and local media run on Android.

## Phone and desktop behavior

ZweiScreen opens fullscreen in landscape and keeps the phone screen awake while the app is in the foreground. Swipe left or right to change views. Swipe down on the navigation dock to hide it. Swipe up from the bottom of the app or tap the handle to bring it back. Swipe from the Android system navigation edge to reveal the system buttons temporarily.

ZweiScreen starts in OLED dark mode. Open the three-dot menu in the navigation dock to switch themes or open **Background settings**. The app remembers your theme. To see the Block theme’s built-in Haze Glow wallpaper, choose **Plain** in **Background settings**. A custom image or video overrides it. Tap **Add art**, select one or more JPG, PNG, GIF, WebP, or MP4 files, then tap a preview to choose your background. Clock opens fullscreen. Tap the face to show or hide navigation.

Swipe vertically to switch clock faces. Long-press the face to change its color, brightness, time format or seconds display. Choose **Pick color**, drag on the hue strip and color area, then tap **Apply** to save and sync the color with the PC. **Cancel** keeps the previous color. Tap **Done** to return to the fullscreen clock. Stopwatch, Alarm and Pomodoro are available as separate shortcuts in the editor. Enable device notifications for alarm and Pomodoro reminders while ZweiScreen is in the background.

Open **Media** in the navigation dock and tap the folder icon to choose from your saved files. Use **Add media** to import one or more files, or **Remove** to delete a file from the library. The compact panel shows a still preview while your wallpaper keeps playing. Tap the fullscreen icon to play animated images or videos, then tap the media or press Android Back to return to the compact panel. Swipe up or down on the preview or fullscreen media to cycle through your library. ZweiScreen remembers the selection.

In **Metrics**, swipe up or down in the panel to switch between PC Metrics, Processes, and Mouse. Use the buttons on the right to switch without scrolling the process list or moving the mouse. Monitor has its own tab after Media.

The App Dock shows three rows at a time. Swipe vertically to reach additional rows. Tap Wi-Fi or Bluetooth to toggle the desktop radio. Long-press Wi-Fi to choose a network, Bluetooth to choose a device, or Mute to choose the desktop’s audio output. You can enter a Wi-Fi password on the phone. Networks with enterprise settings and Bluetooth devices that require pairing confirmation may need a step on the PC. The Wi-Fi and Bluetooth pickers also have a Desktop settings button. Crunchyroll and JioHotstar open in the desktop’s default browser.

Music uses the Linux desktop's MPRIS session through `busctl`. Start playback in a desktop app that exposes MPRIS. Playback stays on the PC. The volume slider controls the default desktop audio output via WirePlumber or PulseAudio when available.

Tap **Lyrics** in Recorder to open the fullscreen view. Swipe up or down to change lyric styles. The app remembers your last choice. Android’s Reduce Motion setting displays synchronized static text. Press Android Back to return to Recorder for playback controls.

Spotify playback is detected through the Linux desktop session without Spotify OAuth. The bridge looks up synchronized lyrics through [LRCLIB](https://lrclib.net/) and stores up to 128 successful lookups in `~/.cache/phonedeck/lyrics-v1` (or the equivalent under `XDG_CACHE_HOME`). Previously matched tracks can use this cache offline. The Linux package `python3-gi` enables immediate MPRIS events. `python3-yaml` enables LRCLIB's native word timings. The optional Linux package `python3-pil` enables palette extraction from Spotify covers.

Processes uses the same RAM calculation as GNOME System Monitor's Memory column on Linux. Compare individual readings by PID in the group details. The group total adds the readings for its members. A dash means a reading is unavailable, and ≥ marks a group with some unavailable readings.

## Monitor control

The Monitor panel uses `ddcutil` on Linux to control a Lenovo Legion R24e over HDMI or DisplayPort. Enable DDC/CI in the monitor’s Port Settings. The desktop user needs read and write access to the corresponding `/dev/i2c-*` device. If the device is missing, load the kernel module with `sudo modprobe i2c-dev`. Run `ddcutil detect` as your desktop user to confirm the display is reachable.

Brightness is available in Standard and Custom FPS2. The other hardware game modes lock the slider. Custom FPS2 samples the picture settings the R24e exposes over DDC/CI, then applies them in Standard with your Standard brightness. The monitor briefly shows FPS2 during the copy. Selecting Standard restores the picture settings saved before applying Custom FPS2 and keeps the current brightness. Use the monitor’s menu for controls its firmware only exposes there.

## Mouse

Open Mouse on the phone and drag inside the outlined trackpad to move the desktop pointer. Tap to click, tap the lower-right corner or use two fingers to right-click, and slide with two fingers to scroll.

Mouse control uses the local GNOME desktop session through Mutter and needs Python’s PyGObject bindings (`python3-gi` on Ubuntu). Start the bridge as your desktop user, then connect the phone over USB or Wi-Fi.
