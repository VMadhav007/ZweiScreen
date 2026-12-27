# Install ZweiScreen on Windows
### Windows quick setup

On Windows 10 or 11 x64, open **PowerShell** from Start as a normal user. [Review the script](https://github.com/VMadhav007/ZweiScreen/blob/main/setup.ps1), then paste this line and press Enter.

```powershell
irm https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/setup.ps1 | iex
```

1. Type **Y** when asked to install missing tools. Setup downloads the latest published bridge and checks its SHA-256 checksum.
2. On Android 10+, tap **Settings → About phone → Build number** seven times. Enable **USB debugging** in **Developer options**. Connect one unlocked phone by USB and accept the debugging prompt. Choose **Y** to install the phone app.
3. Choose **Y** for automatic startup and the [editor](http://127.0.0.1:8766/) will open. Choose **N** to run manually, keep PowerShell open and open the editor yourself. Open ZweiScreen on the phone. After USB pairing, unplug to use the same trusted Wi-Fi network.

**Upgrading from 1.7.17 or later?** Run the quick setup command again. Choose **Y** for the USB update if the phone still needs the new APK, or **N** if you already updated it. Choose **Y** to keep automatic startup. Refresh any open editor tab with **Ctrl+Shift+R**.

Close any manual bridge first. If you installed elsewhere, [remove its startup entry](https://github.com/VMadhav007/ZweiScreen/blob/main/docs/windows.md#first-run) before switching. Setup uses `%LOCALAPPDATA%\ZweiScreen` and keeps your settings and pairing. If winget is unavailable, use the manual steps below.


Use a 64-bit Windows 11 PC or Windows 10 22H2, an Android 10 or newer phone, and a USB cable that carries data. You need internet access during installation. Allow about 15 minutes. The **bridge** is the program that connects your phone to your PC.

## 1. Download both parts

1. On your PC, open [ZweiScreen Releases](https://github.com/VMadhav007/ZweiScreen/releases/latest). Expand **Assets** and download the file named **ZweiScreen-Bridge-…zip**. Skip the two **Source code** downloads.
2. In File Explorer, open **Downloads**, right-click the ZIP and choose **Extract All**. Choose a permanent folder under Documents. Open the extracted folder until you see **install-windows.cmd**. If extensions are hidden, enable **View → Show → File name extensions**.
3. On your phone, open the same release and download **ZweiScreen-…apk**. Tap the download to install it. If Android asks, allow installation from your browser for this step, then turn that permission off again. Open ZweiScreen.

## 2. Install Python and the USB tools

1. Download the [Python 3.12.10 Windows installer (64-bit)](https://www.python.org/ftp/python/3.12.10/python-3.12.10-amd64.exe). Run it, keep the **py launcher** enabled, select **Add python.exe to PATH** and choose **Install Now**.
2. Download [SDK Platform-Tools for Windows](https://developer.android.com/tools/releases/platform-tools). Extract the ZIP. Move the inner **platform-tools** folder to your user folder. Check that opening it shows **adb.exe**, the tool Windows uses to talk to Android.
3. Click the File Explorer address bar while inside that folder and copy the full path. Search Start for **Edit environment variables for your account**. Under **User variables**, select **Path → Edit → New**. Paste the folder path and click **OK** in each window.
4. Close any old terminals. Open the extracted ZweiScreen bridge folder, type `powershell` in its address bar and press Enter. Run each line separately.

```powershell
py -3.12 --version
adb version
```

Expect Python 3.12.x and Android Debug Bridge version information. If a command is missing, check the launcher or the Path entry above, then open a fresh PowerShell window.

## 3. Connect your phone

1. On Android, go to **Settings → About phone** and tap **Build number** seven times. On Samsung, look under **Software information**. Enter your phone PIN if prompted.
2. Search Settings for **Developer options**. Turn on **USB debugging**. Leave wireless debugging off.
3. Connect your unlocked phone to the PC. In PowerShell run `adb devices`. Accept **Allow USB debugging** on the phone only for a computer you trust. Run the command again. Look for a single serial number followed by `device`.
4. If you see `unauthorized`, unlock the phone and accept the prompt. If the list is empty, try **File transfer** in the phone’s USB menu, another data cable or port, then the [manufacturer’s USB driver](https://developer.android.com/studio/run/oem-usb).

## 4. Start the bridge and check it

Double-click **install-windows.cmd** in the extracted folder as your normal user. Wait while it downloads packages and creates a private Python folder called `.venv`. It starts the bridge and adds it to your sign-in programs. If Windows Firewall asks, allow access on trusted **Private** networks only.

Open [the editor](http://127.0.0.1:8766/) on this PC. Open **Metrics** on the phone and check that PC readings appear. Click **Refresh phone** in the editor with the app open. To try Wi-Fi, put both devices on the same home network, then unplug the cable. Reconnect USB if readings stop. Avoid guest Wi-Fi and keep port 8766 local.

## First run

Press **Win + R**, enter `shell:startup` and look for **ZweiScreen**. Keep the extracted folder in place. If the editor won't load, open PowerShell there and run the following lines to stop automatic startup and see errors in the terminal.

```powershell
.\install-windows.cmd --remove
.\start-windows.cmd
```

Keep the window open during manual use. Press **Ctrl+C** to stop, then double-click **install-windows.cmd** to restore automatic startup. For USB only, use `.\start-windows.cmd --usb` for the manual launch.

**Update or uninstall.** Run `.\install-windows.cmd --remove` from the original folder first. To update, extract the new bridge, install the APK from the same release, run the installer again and reconnect USB. To uninstall, delete the extracted bridge folder after removal and uninstall the Android app. Turn off USB debugging if you no longer use it. [Pairing and connection help](guide.md#connection-help)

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
