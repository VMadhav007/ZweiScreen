# ZweiScreen

Turn an Android phone into a control panel for your Linux or Windows PC. Launch apps, control music, follow synchronized lyrics, check system performance, or use the phone as a trackpad. Customize the layout with clocks, photos, videos, and shortcuts.

## Installation

You need Android 10 or later, a USB data cable, and a supported desktop. Choose the setup guide for your PC.

- [Windows 10 or 11](docs/windows.md)
- [Ubuntu or Debian](docs/linux.md)

Both guides include quick setup and manual installation. The installers download the [latest published release](https://github.com/VMadhav007/ZweiScreen/releases/latest). To build the Android app from this branch, see [Android build instructions](mobile-native/README.md#build-and-sign).

## Automatic USB and Wi-Fi

1. Enable **USB debugging** on the phone and connect it to your PC. Unlock the phone and accept the debugging prompt.
2. Open ZweiScreen. Check **Metrics** to confirm that the phone is receiving live readings.
3. Keep both devices on the same trusted Wi-Fi network and unplug the cable for wireless control. Reconnect for USB priority.

## Customize your phone

Open the [local editor](http://127.0.0.1:8766/) on the PC while the bridge is running. Add or resize widgets, then click **Refresh phone** with the app open. **Save layout** saves changes on the PC only.

[Editor guide](docs/editor.md) · [Phone controls](docs/guide.md#phone-and-desktop-behavior) · [Connection help](docs/guide.md#connection-help)

## License

No project-wide license has been added. See the [bundled third-party notices](mobile-native/app/src/main/assets).
