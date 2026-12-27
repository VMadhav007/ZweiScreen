# Install ZweiScreen on Linux

These steps use Ubuntu 24.04 or Debian 12 with a graphical desktop and systemd. GNOME supports the trackpad. Other desktops may have fewer controls. You'll need an Android 10 or newer phone, internet access for setup and a USB data cable. The **bridge** runs on your PC and sends readings to the phone.

### Linux quick setup

On **Ubuntu 24.04 or Debian 12** with a systemd desktop, open Terminal (**Ctrl+Alt+T** on Ubuntu). [Review the script](https://github.com/VMadhav007/ZweiScreen/blob/main/setup.sh), then paste this command as your regular user and press Enter.

```bash
curl -fsSL https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/setup.sh | bash
```

1. Type **Y** and press Enter to install missing packages, including ADB. Enter your Linux password if asked. Nothing appears as you type. Setup checks the SHA-256 checksum of each release file it downloads.
2. On Android 10 or newer, tap **Settings → About phone → Build number** seven times. Enable **USB debugging** in **Developer options**. Choose **Y** to install the app, connect one unlocked phone by USB and accept the debugging prompt.
3. Choose **Y** to start at sign-in or **N** to keep the bridge running in this terminal. Open ZweiScreen on your phone. The [editor](http://127.0.0.1:8766/) opens on your PC. Once the phone shows PC readings, unplug USB to try Wi-Fi on the same trusted network.

**Upgrading from 1.7.17 or later?** Run the quick setup command again. Choose **Y** for the USB update if the phone still needs the new APK, or **N** if you already updated it. Choose **Y** to keep automatic startup. Refresh any open editor tab with **Ctrl+Shift+R**.

Rerun the command to update or repair the installation in `~/.local/share/ZweiScreen`. Settings and pairing are kept. Stop any manual bridge first. If you installed in another folder, run `python3 startup.py --remove` there first. If Terminal says `curl: command not found`, run `sudo apt update && sudo apt install curl` and retry.

To uninstall the quick setup, run `cd ~/.local/share/ZweiScreen && python3 startup.py --remove` before deleting the installation folder. If using manual mode, press **Ctrl+C** first.

## Manual installation

## 1. Get the app and bridge

1. On your computer, open [GitHub Releases](https://github.com/VMadhav007/ZweiScreen/releases/latest). Expand **Assets**, download **ZweiScreen-Bridge-…zip** and skip the **Source code** archives.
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
