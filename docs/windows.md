# Install ZweiScreen on Windows

You’ll need Windows 10 22H2 or Windows 11 (64-bit), internet access, a phone running Android 8.0 or later and a USB data cable.

**Choose one method** · [Automatic setup](#automatic-setup) · [Manual ZIP installation](#manual-installation)

## What to keep after installation

| Component | Where it lives and what to keep |
|---|---|
| Automatic setup | Keep `%LOCALAPPDATA%\ZweiScreen`. It contains the bridge, editor and Python environment. You can remove a separate installer download once setup succeeds. |
| Manual ZIP | Keep the extracted folder under Documents in place. The bridge and editor run from it. Keep its `.venv` and the separate `%USERPROFILE%\platform-tools` folder containing ADB. |
| Settings, media and pairing | Keep `%USERPROFILE%\.zweiscreen` across updates. |
| Android app | Android stores the installed app and its data on the phone. You can delete the downloaded APK after installation. |

Once you see live readings on the phone, you can delete downloaded ZIP archives. Use the uninstall steps for your method before removing an active installation. [See startup entries, caches and monitor profiles](desktop-installation.md#file-locations).

## Automatic setup

**Recommended for most users.** This installs the bridge, the program that connects your PC to your phone. You can skip the entire manual section.

### 1. Run the installer

Open **Start**, search for **PowerShell** and open it as a regular user. Paste this command and press **Enter**.

```powershell
irm https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/setup.ps1 | iex
```

[Review the installer](../setup.ps1) · [Installation locations](desktop-installation.md)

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

Open PowerShell in any folder and run this command.

```powershell
py -3.12 "$env:LOCALAPPDATA\ZweiScreen\app\manage.py" uninstall
```

You can also remove **ZweiScreen** in **Settings → Apps**. If the Python launcher is missing, use the 64-bit Python 3.12 executable that ran setup. Your settings and pairing data are kept by default. [Removal and purge options](desktop-installation.md)

Uninstall the Android app separately. Turn off USB debugging if you no longer need it.

---

## Manual installation

> **If v1.7.22 gives you trouble**, try [v1.7.20](https://github.com/VMadhav007/ZweiScreen/releases/tag/v1.7.20) using the manual steps below. Use that release’s assets instead of the latest ones. The v1.7.20 APK requires Android 10 or later. On Android 8 or 9, use [v1.7.21](https://github.com/VMadhav007/ZweiScreen/releases/tag/v1.7.21). Android may require uninstalling the newer app first, which deletes local settings and media. Save anything you need before downgrading.

**Only follow these steps if you skipped automatic setup.** Keep the extracted folder in place after installation.

### 1. Download both parts

1. On your PC, open [ZweiScreen Releases](https://github.com/VMadhav007/ZweiScreen/releases/latest). Expand **Assets** and download the file named **ZweiScreen-Bridge-windows-…zip**. Skip the two **Source code** downloads.
2. In File Explorer, open **Downloads**, right-click the ZIP and choose **Extract All**. Choose a permanent folder under Documents. Open the extracted folder until you see **install-windows.cmd**. If extensions are hidden, enable **View → Show → File name extensions**.
3. On your phone, open the same release and download **ZweiScreen-…apk**. Tap the download to install it. If Android asks, allow installation from your browser for this step, then turn that permission off again. Open ZweiScreen.

### 2. Install Python and the USB tools

1. Download the [Python 3.12.10 Windows installer (64-bit)](https://www.python.org/ftp/python/3.12.10/python-3.12.10-amd64.exe). Run it, keep the **py launcher** enabled, select **Add python.exe to PATH** and choose **Install Now**.
2. Download [SDK Platform-Tools for Windows](https://developer.android.com/tools/releases/platform-tools). Extract the ZIP. Move the inner **platform-tools** folder to your user folder. Check that opening it shows **adb.exe**, the tool Windows uses to talk to Android.
3. In File Explorer, open **platform-tools** and copy the folder path from the address bar.
4. Search Start for **Edit environment variables for your account**. Under **User variables**, select **Path → Edit → New**. Paste the path and click **OK** in each window.
5. Open the extracted **ZweiScreen bridge** folder. Type `powershell` in the address bar and press Enter. Check both tools.

```powershell
py -3.12 --version
adb version
```

Expect Python 3.12.x and Android Debug Bridge version information. If a command is missing, check the launcher or the Path entry above, then open a fresh PowerShell window.

### 3. Connect your phone

1. On Android, go to **Settings → About phone** and tap **Build number** seven times. On Samsung, look under **Software information**. Enter your phone PIN if prompted.
2. Search Settings for **Developer options**. Turn on **USB debugging**. Leave wireless debugging off.
3. Connect your unlocked phone to the PC. In PowerShell run `adb devices`. Accept **Allow USB debugging** on the phone only for a computer you trust. Run the command again. Look for a single serial number followed by `device`.
4. If you see `unauthorized`, unlock the phone and accept the prompt. If the list is empty, try **File transfer** in the phone’s USB menu, another data cable or port, then the [manufacturer’s USB driver](https://developer.android.com/studio/run/oem-usb).

### 4. Start the bridge and check it

Double-click **install-windows.cmd** in the extracted folder as your normal user. Wait while it downloads packages and creates a private Python folder called `.venv`. It starts the bridge and adds it to your sign-in programs. If Windows Firewall asks, allow access on trusted **Private** networks only.

Open [the editor](http://127.0.0.1:8766/) on this PC. Open **Metrics** on the phone and check that PC readings appear. Click **Refresh phone** in the editor with the app open. To try Wi-Fi, put both devices on the same home network, then unplug the cable. Reconnect USB if readings stop. Avoid guest Wi-Fi and keep port 8766 local.

### Uninstall the manual ZIP

In File Explorer, open the original folder containing **install-windows.cmd**. Type `powershell` in the address bar and press Enter.

```powershell
.\install-windows.cmd --remove
```

After the command succeeds, close the terminal and delete the extracted bridge folder. Uninstall the Android app separately and turn off USB debugging if you no longer need it.

**To update instead**, run the removal command in the old folder, extract the new ZIP, install the matching phone APK and repeat step 4.

---

## First run

Press **Win + R**, enter `shell:startup` and look for **ZweiScreen**. Keep the extracted folder in place. If the editor won't load, open PowerShell there and run the following lines to stop automatic startup and see errors in the terminal.

```powershell
.\install-windows.cmd --remove
.\start-windows.cmd
```

Keep the window open during manual use. Press **Ctrl+C** to stop, then double-click **install-windows.cmd** to restore automatic startup. For USB only, use `.\start-windows.cmd --usb` for the manual launch.

## What Windows provides

- **Dock** uses installed apps, Windows settings and browser shortcuts. VS Code needs a standard installation or Code.exe on PATH. Spotify and Discord have web fallbacks. Long-press Mute to choose the default multimedia and console audio output.
- **Music** uses Windows system media controls and Core Audio. The player determines seek, artwork, timeline accuracy and playback availability. Lyrics use the existing LRCLIB lookup and local cache.
- **Wi-Fi and Bluetooth** need enabled adapters and Windows permissions. Allow location access for desktop apps if scanning is denied. Windows may require local confirmation, enterprise credentials, or connecting a paired Bluetooth audio or HID device in Settings. The picker attempts service discovery and reports when Windows needs to finish the connection.
- **Metrics** uses Windows counters for CPU, memory, network and supported GPU engines. For CPU/GPU temperature, power and GPU clock, run [Libre Hardware Monitor](https://github.com/LibreHardwareMonitor/LibreHardwareMonitor) with WMI sensors available. Missing readings stay blank. The bridge does not start a hardware monitor.
- **Processes** reports working-set RAM. Ending an eligible process on Windows forces termination and can lose unsaved data. ZweiScreen rechecks ownership, name, creation time, and critical status before terminating.
- **Mouse** uses Windows SendInput. Elevated apps, the lock screen and UAC prompts can block input.
- **Monitor** requires one Lenovo Legion R24e (LEN67CC), DDC/CI enabled, a compatible display driver and a direct HDMI or DisplayPort connection. Use extended mode for multiple displays. Standard and Custom FPS2 use the same picture logic as Linux. Profiles are stored under `%LOCALAPPDATA%\PhoneDeck\monitor`.

## Verify on a Windows PC

For developers with a source checkout containing the tests folder, run the following in PowerShell after setup. The release ZIP may omit tests.

```powershell
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
```

Check the Dock, start and pause music, seek, view lyrics and artwork, adjust audio, and compare Metrics with Task Manager. Test pointer motion, both buttons, and scrolling. Check device lists before switching devices. For termination tests, use a new empty Notepad window only. Test monitor controls only on the supported display. Finally unplug and reconnect USB to verify automatic recovery.
