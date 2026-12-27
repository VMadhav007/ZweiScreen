# Install ZweiScreen on Linux

**Supported desktops** · Ubuntu, Debian, Fedora, Arch Linux and openSUSE with systemd and system Python 3.11 or newer.

You’ll need internet access, a phone running Android 8.0 or later and a USB data cable.

**Choose one method** · [Automatic setup](#automatic-setup) · [Manual ZIP installation](#manual-installation)

## What to keep after installation

| Component | Where it lives and what to keep |
|---|---|
| Automatic setup | Keep `~/.local/share/ZweiScreen` (default, or `$XDG_DATA_HOME/ZweiScreen` if configured). It contains the bridge, editor and Python environment. You can remove a separate installer download once setup succeeds. |
| Manual ZIP | Keep the extracted folder in your home directory in place. The bridge and editor run from it. Keep the system packages installed in step 2, including Python and ADB. |
| Settings, media and pairing | Keep `~/.zweiscreen` across updates. |
| Android app | Android stores the installed app and its data on the phone. You can delete the downloaded APK after installation. |

Once you see live readings on the phone, you can delete downloaded ZIP archives. Use the uninstall steps for your method before removing an active installation. [See startup entries, caches and monitor profiles](desktop-installation.md#file-locations).

## Automatic setup

**Recommended for most users.** This installs the bridge, the program that connects your PC to your phone. You can skip the entire manual section.

### 1. Run the installer

Open **Terminal** as your regular desktop user. On Ubuntu, press **Ctrl+Alt+T**. Paste this command and press **Enter**.

```bash
curl -fsSL https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/setup.sh | bash
```

[Review the installer](../setup.sh) · [Installation locations](desktop-installation.md)

### 2. Follow the prompts

If **Developer options** is hidden, go to **Settings → About phone** and tap **Build number** seven times. On Samsung, look under **Software information**.

Approve any missing tools and choose whether ZweiScreen should start when you sign in. When asked about Android, choose one option.

- **Install over USB** — Enable **USB debugging** in Android **Developer options**. Connect one unlocked phone, accept the debugging prompt and say yes to the installer.
- **Install the APK yourself** — Skip the USB installation prompt. On your phone, open the [latest release](https://github.com/VMadhav007/ZweiScreen/releases/latest), expand **Assets** and tap **ZweiScreen-…apk**. Open the download and tap **Install**. If prompted, temporarily allow installs from your browser, then turn that permission off again.

**Android 8 or 9** requires ZweiScreen **v1.7.21 or later**. If setup offers an older APK, skip that step and use the [Android APK button](../README.md#manual-downloads).

### 3. Check the connection

Enable **USB debugging** in **Developer options**, connect the unlocked phone and allow debugging for this PC. Open ZweiScreen → **Metrics** and check that the readings change. The [editor](http://127.0.0.1:8766/) opens on your PC after the first installation. [USB and Wi-Fi help](guide.md#connection-help)

**To update**, run the same setup command again. If you’re switching from a manual ZIP, remove its startup entry first using the [manual removal command](#uninstall-the-manual-zip).

### Uninstall automatic setup

Open Terminal in any folder and run this command.

```bash
/usr/bin/python3 "${XDG_DATA_HOME:-$HOME/.local/share}/ZweiScreen/app/manage.py" uninstall
```

If setup migrated an older copy in `~/.local/share/ZweiScreen`, use that location even if you changed `XDG_DATA_HOME`. Your settings and pairing data are kept by default. [Removal and purge options](desktop-installation.md)

Uninstall the Android app separately. Turn off USB debugging if you no longer need it.

---

## Manual installation

> **If v1.7.22 gives you trouble**, try [v1.7.20](https://github.com/VMadhav007/ZweiScreen/releases/tag/v1.7.20) using the manual steps below. Use that release’s assets instead of the latest ones. The v1.7.20 APK requires Android 10 or later. On Android 8 or 9, use [v1.7.21](https://github.com/VMadhav007/ZweiScreen/releases/tag/v1.7.21). Android may require uninstalling the newer app first, which deletes local settings and media. Save anything you need before downgrading.

**Only follow these steps if you skipped automatic setup.** These commands are for Debian and Ubuntu. For Fedora, Arch and openSUSE, use [automatic setup](#automatic-setup).

### 1. Get the app and bridge

1. On your computer, open [GitHub Releases](https://github.com/VMadhav007/ZweiScreen/releases/latest). Expand **Assets**, download **ZweiScreen-Bridge-linux-…zip** and skip the **Source code** archives.
2. In Files, open **Downloads**, right-click the ZIP and choose **Extract Here**. Move the extracted folder into your Home folder so it stays in place. Open it until you see **install-linux.sh** and **startup.py**.
3. On your phone, visit the same release. Download **ZweiScreen-…apk** and tap it to install. If prompted, temporarily allow your browser to install unknown apps. Turn this permission off again after installation. Open ZweiScreen.

### 2. Install the PC tools

Right-click inside the extracted bridge folder and choose **Open in Terminal**. Run each line below. When prompted, enter your login password and press **Y** to approve the packages.

```sh
sudo apt update
sudo apt install python3 adb android-sdk-platform-tools-common python3-cryptography python3-gi python3-pil python3-yaml
adb version
ls install-linux.sh startup.py
```

You should see Android Debug Bridge version information and both filenames. If either file is missing, open the terminal in the folder containing the scripts.

### 3. Authorize the phone

1. Open Android **Settings → About phone**. On Samsung, open **Software information**. Tap **Build number** seven times and enter your PIN if asked.
2. Search Settings for **Developer options** and enable **USB debugging**. Wireless debugging can stay off.
3. Connect your unlocked phone and run `adb devices`. Accept the debugging prompt only for a PC you trust. Run `adb devices` again. One serial number should have `device` beside it.
4. For `unauthorized`, unlock and reconnect. For an empty list, try another data cable, another port or **File transfer** mode. For `no permissions`, check `groups` for **plugdev**. If missing, run `sudo usermod -aG plugdev "$USER"`, sign out and back in, then reconnect and retry. Run adb as your regular user.

### 4. Start and verify

Run both lines in the bridge folder as your regular desktop user, without sudo.

```sh
sh install-linux.sh
systemctl --user is-active zweiscreen
```

Expect **active**. The service starts again at desktop sign-in. You can close the terminal. Keep the extracted folder where it is.

Open [the editor](http://127.0.0.1:8766/) on the PC. Open **Metrics** on the phone and look for changing PC readings. In the editor click **Refresh phone** while the app is open. To test Wi-Fi, join the same trusted home network on both devices, then unplug USB. If readings stop, reconnect USB and check [connection help](guide.md#connection-help). Avoid guest networks. If a firewall blocks discovery, allow TCP and UDP 8767 only on your private network.

### Uninstall the manual ZIP

Open **Terminal** in the original extracted folder containing **startup.py**. Run this as your regular user without sudo.

```bash
python3 startup.py --remove
```

After the command succeeds, close the terminal and delete the extracted bridge folder. Uninstall the Android app separately and turn off USB debugging if you no longer need it.

**To update instead**, run the removal command in the old folder, extract the new ZIP, install the matching phone APK and repeat step 4.

---

## Optional desktop features

- Start a desktop music player that supports MPRIS for playback controls. For audio output selection, use WirePlumber with PipeWire tools or install `pulseaudio-utils` for the pactl command.
- Wi-Fi controls use NetworkManager and `nmcli`. For the picker on a NetworkManager desktop install `gir1.2-nm-1.0`. Bluetooth uses BlueZ and `bluetoothctl`. Install missing packages with `sudo apt install` followed by the package names, then restart the service.
- The brightness slider needs a compatible built-in panel. The separate [Monitor controls](guide.md#monitor-control) require a Lenovo Legion R24e, DDC/CI and `ddcutil`. [Trackpad instructions](guide.md#mouse)

## Troubleshooting

If the editor stays blank or the service fails, check the last 30 log lines and restart after fixing the reported issue.

```sh
journalctl --user -u zweiscreen -n 30 --no-pager
systemctl --user restart zweiscreen
```

If you see “address already in use”, stop any older manually launched copy with **Ctrl+C**. To run manually, first use `systemctl --user stop zweiscreen`, then run `python3 zweiscreen.py` in the bridge folder. Add `--usb` for USB only. Keep the terminal open and press **Ctrl+C** to stop.


GNOME supports the trackpad. Other desktops may offer fewer controls. Immutable distributions such as Fedora Silverblue and openSUSE Aeon need separate setup. On Arch, update the system before installing new packages.
