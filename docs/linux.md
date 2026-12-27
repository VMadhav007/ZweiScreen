# Install ZweiScreen on Linux

Quick setup targets Ubuntu, Debian, Fedora, Arch Linux and openSUSE with a graphical desktop, systemd and system Python 3.11 or newer. GNOME supports the trackpad. Other desktops may have fewer controls. You'll need an Android 10 or newer phone, internet access for setup and a USB data cable. The **bridge** runs on your PC and sends readings to the phone.

### Linux quick setup

Open Terminal (**Ctrl+Alt+T** on Ubuntu). [Review the script](https://github.com/VMadhav007/ZweiScreen/blob/main/setup.sh), then paste this command as your regular user and press Enter.

```bash
curl -fsSL https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/setup.sh | bash
```

Setup reads `/etc/os-release` and checks installed packages before requesting sudo. It uses APT on Ubuntu and Debian, DNF on Fedora, Pacman on Arch and Zypper on openSUSE. Use a current, package-managed desktop installation. Immutable variants such as Fedora Silverblue and openSUSE Aeon need separate setup. On Arch, keep the system fully updated before installing new packages. On openSUSE, the default system Python must be 3.11 or newer.

Approve missing dependencies when prompted. Choose whether to start at sign-in. The bridge runs in the background and the [editor](http://127.0.0.1:8766/) opens on first install.

Android is optional. To install or update it, enable USB debugging and connect one unlocked, authorized phone before accepting the USB prompt. You can rerun setup later with the phone connected.

**Updates** use the same command. Close any old manually launched bridge before the first migration. Setup preserves sign-in preferences and checks the installed version before downloading a bridge archive. For a manual installation outside the standard location, remove its startup entry first.

See [management commands, paths and uninstall options](desktop-installation.md). The instructions below are for manual ZIP installations only.

## Manual installation

The manual package commands below are for Debian and Ubuntu. On Fedora, Arch and openSUSE, use quick setup above for distribution-specific dependencies.

## 1. Get the app and bridge

1. On your computer, open [GitHub Releases](https://github.com/VMadhav007/ZweiScreen/releases/latest). Expand **Assets**, download **ZweiScreen-Bridge-linux-…zip** and skip the **Source code** archives.
2. In Files, open **Downloads**, right-click the ZIP and choose **Extract Here**. Move the extracted folder into your Home folder so it stays in place. Open it until you see **install-linux.sh** and **startup.py**.
3. On your phone, visit the same release. Download **ZweiScreen-…apk** and tap it to install. If prompted, temporarily allow your browser to install unknown apps. Turn this permission off again after installation. Open ZweiScreen.

## 2. Install the PC tools

Right-click empty space inside the extracted bridge folder and choose **Open in Terminal**. Alternatively, open Terminal, type `cd ` with a space, drag the folder into the terminal and press Enter. Run each line below. Use **Ctrl+Shift+V** to paste. When sudo asks for your login password, type it and press Enter even though no characters appear. Press **Y** if asked to continue.

```sh
sudo apt update
sudo apt install python3 adb android-sdk-platform-tools-common python3-cryptography python3-gi python3-pil python3-yaml
adb version
ls install-linux.sh startup.py
```

You should see Android Debug Bridge version information and both filenames. If either file is missing, open the terminal in the folder containing the scripts.

## 3. Authorize the phone

1. Open Android **Settings → About phone**. On Samsung, open **Software information**. Tap **Build number** seven times and enter your PIN if asked.
2. Search Settings for **Developer options** and enable **USB debugging**. Wireless debugging can stay off.
3. Connect your unlocked phone and run `adb devices`. Accept the debugging prompt only for a PC you trust. Run `adb devices` again. One serial number should have `device` beside it.
4. For `unauthorized`, unlock and reconnect. For an empty list, try another data cable, another port or **File transfer** mode. For `no permissions`, check `groups` for **plugdev**. If missing, run `sudo usermod -aG plugdev "$USER"`, sign out and back in, then reconnect and retry. Run adb as your regular user.

## 4. Start and verify

Run both lines in the bridge folder as your regular desktop user, without sudo.

```sh
sh install-linux.sh
systemctl --user is-active zweiscreen
```

Expect **active**. The service starts again at desktop sign-in. You can close the terminal. Keep the extracted folder where it is.

Open [the editor](http://127.0.0.1:8766/) on the PC. Open **Metrics** on the phone and look for changing PC readings. In the editor click **Refresh phone** while the app is open. To test Wi-Fi, join the same trusted home network on both devices, then unplug USB. If readings stop, reconnect USB and check [connection help](guide.md#connection-help). Avoid guest networks. If a firewall blocks discovery, allow TCP and UDP 8767 only on your private network.

## 5. Optional desktop features

- Start a desktop music player that supports MPRIS for playback controls. For audio output selection, use WirePlumber with PipeWire tools or install `pulseaudio-utils` for the pactl command.
- Wi-Fi controls use NetworkManager and `nmcli`. For the picker on a NetworkManager desktop install `gir1.2-nm-1.0`. Bluetooth uses BlueZ and `bluetoothctl`. Install missing packages with `sudo apt install` followed by the package names, then restart the service.
- The brightness slider needs a compatible built-in panel. The separate [Monitor controls](guide.md#monitor-control) require a Lenovo Legion R24e, DDC/CI and `ddcutil`. [Trackpad instructions](guide.md#mouse)

## Troubleshooting, updates and removal

If the editor stays blank or the service fails, check the last 30 log lines and restart after fixing the reported issue.

```sh
journalctl --user -u zweiscreen -n 30 --no-pager
systemctl --user restart zweiscreen
```

If you see “address already in use”, stop any older manually launched copy with **Ctrl+C**. To run manually, first use `systemctl --user stop zweiscreen`, then run `python3 zweiscreen.py` in the bridge folder. Add `--usb` for USB only. Keep the terminal open and press **Ctrl+C** to stop.

**Update** by running `python3 startup.py --remove` in the old folder, extracting the new bridge, installing the matching phone APK and repeating step 4 with USB connected.

**Uninstall** by running `python3 startup.py --remove` before deleting the extracted folder. Uninstall the Android app and turn off USB debugging if no longer needed. [How to forget a paired phone](guide.md#connection-help)
