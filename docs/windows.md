# ZweiScreen on Windows

The bridge targets Windows 10 22H2 and Windows 11 on x64. Windows hardware validation is pending. Run it as your normal signed-in desktop user. Linux keeps its existing commands and dependencies.

## First run

Follow the [installation guide](../README.md#installation). Double-click **install-windows.cmd** as your regular user. It creates a local Python environment and adds **ZweiScreen.lnk** to your per-user Startup folder. The bridge and [editor](http://127.0.0.1:8766/) start together. The interactive session gives the bridge access to your mouse, audio and desktop apps.

To check startup, press **Win + R**, enter `shell:startup` and look for **ZweiScreen**. If you move the folder, remove startup from the old folder first, then rerun the installer from the new location. For diagnostics, run `.\install-windows.cmd --remove` followed by `.\start-windows.cmd` in PowerShell. Keep that terminal open for manual use.

## What Windows provides

- **Dock** uses installed apps, Windows settings and browser shortcuts. VS Code needs a standard installation or Code.exe on PATH. Spotify and Discord have web fallbacks. Long-press Mute to choose the default multimedia and console audio output.
- **Music** uses Windows system media controls and Core Audio. The player determines seek, artwork, timeline accuracy and playback availability. Lyrics use the existing LRCLIB lookup and local cache.
- **Wi-Fi and Bluetooth** need enabled adapters and Windows permissions. Allow location access for desktop apps if scanning is denied. Windows may require local confirmation, enterprise credentials, or connecting a paired Bluetooth audio or HID device in Settings. The picker attempts service discovery and reports when Windows needs to finish the connection.
- **Metrics** uses Windows counters for CPU, memory, network and supported GPU engines. For CPU/GPU temperature, power and GPU clock, run [Libre Hardware Monitor](https://github.com/LibreHardwareMonitor/LibreHardwareMonitor) with WMI sensors available. Missing readings stay blank. The bridge does not start a hardware monitor.
- **Processes** reports working-set RAM. Ending an eligible process on Windows forces termination and can lose unsaved data. ZweiScreen rechecks ownership, name, creation time, and critical status before terminating.
- **Mouse** uses Windows SendInput. Elevated apps, the lock screen and UAC prompts can block input.
- **Monitor** requires one Lenovo Legion R24e (LEN67CC), DDC/CI enabled, a compatible display driver and a direct HDMI or DisplayPort connection. Use extended mode for multiple displays. Standard and Custom FPS2 use the same picture logic as Linux. Profiles are stored under `%LOCALAPPDATA%\PhoneDeck\monitor`.

## Verify on a Windows PC

After first launch, run the following in PowerShell from the same directory. These checks read counters and radio inventory without changing the desktop.

```powershell
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
```

Check the Dock, start and pause music, seek, view lyrics and artwork, adjust audio, and compare Metrics with Task Manager. Test pointer motion, both buttons, and scrolling. Check device lists before switching devices. For termination tests, use a new empty Notepad window only. Test monitor controls only on the supported display. Finally unplug and reconnect USB to verify automatic recovery.
