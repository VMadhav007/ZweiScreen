# Desktop installation and release audit

## Install or update

Use the same command for first install, updates and optional phone installation. These commands run the published scripts from GitHub. The new behavior requires the scripts, both Python bootstrap files, the legacy catalog and a matching platform release to be published. For the rollout, publish the new platform ZIPs alongside the old format before switching the bootstrap on main. Use a new version for changed code. An existing 1.7.19 installation correctly skips another 1.7.19 archive.

**Windows 10/11 x64** in PowerShell as your normal user

```powershell
irm https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/setup.ps1 | iex
```

**Ubuntu, Debian, Fedora, Arch Linux or openSUSE** in a graphical user session

```bash
curl -fsSL https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/setup.sh | bash
```

Setup checks the current stable GitHub release and falls back to compatible assets among the most recent 100 releases. Linux uses the distribution's Python 3.11+ and native packages for the host architecture. Windows uses CPython 3.12 x64. The manifest records the architecture, release, Android version code, environment, requirements, startup options and file inventory. A current installation prints “ZweiScreen is already up to date.” and offers a restart. It still fetches bootstrap scripts and release metadata.

When prompted, connect one authorized USB phone if desired. Setup compares the installed Android version code with the APK from the same release. It skips equal or newer versions and uses `adb -d install -r` for missing or older versions. Keep desktop and Android on the same release for full feature coverage. A newer phone is never downgraded. Cross-version feature compatibility is not guaranteed. A missing phone, refused authorization or APK failure leaves the desktop installation intact. Standalone phone operation is unchanged.

## Control and removal

Use the Start menu entries or Linux application launcher. To manage a quick installation from the terminal, set the path and run the desired command.

```powershell
$manager = "$env:LOCALAPPDATA\ZweiScreen\app\manage.py"
py -3.12 $manager start
py -3.12 $manager status
py -3.12 $manager restart
py -3.12 $manager stop
py -3.12 $manager check
py -3.12 $manager uninstall
```

If the Python launcher is absent, use the same 64-bit Python 3.12 executable that ran setup. Windows Installed Apps also provides uninstall.

```bash
manager="${XDG_DATA_HOME:-$HOME/.local/share}/ZweiScreen/app/manage.py"
/usr/bin/python3 "$manager" start
/usr/bin/python3 "$manager" status
/usr/bin/python3 "$manager" restart
/usr/bin/python3 "$manager" stop
/usr/bin/python3 "$manager" check
/usr/bin/python3 "$manager" uninstall
```

For a migrated Linux installation originally in `~/.local/share/ZweiScreen`, use that location even with a custom XDG data home. With sign-in enabled, `systemctl --user status zweiscreen.service` also supports start, stop and restart. Use the base interpreter for removal. Add **`--purge` after `uninstall`** only to delete desktop settings, pairing, artwork, lyrics and monitor profiles. This affects other copies sharing that user's data. Uninstall leaves Python, ADB, OS packages and the phone app alone. An empty lock file and any unrecognized files may remain.

## File locations

| Purpose | Windows | Linux |
|---|---|---|
| Install root | `%LOCALAPPDATA%\ZweiScreen` | `$XDG_DATA_HOME/ZweiScreen` |
| Runtime, branding, manifest | `app\` including `manifest.json` | `app/` including `manifest.json` |
| Private Python | `env-<ABI>-<hash>\Scripts` or reused `.venv\Scripts` | `env-<ABI>-<hash>/bin` |
| Launchers | User Programs, optional Desktop and Startup links | `$XDG_DATA_HOME/applications/zweiscreen.desktop` |
| Integration | HKCU Uninstall entry for ZweiScreen | `$XDG_DATA_HOME/icons/hicolor/256x256/apps/zweiscreen.png` and optional `$XDG_CONFIG_HOME/systemd/user/zweiscreen.service` |
| Pairing, layout, apps and media | `%USERPROFILE%\.zweiscreen` | `~/.zweiscreen` |
| Monitor profiles | `%LOCALAPPDATA%\PhoneDeck\monitor` | `$XDG_STATE_HOME/phonedeck/monitor` |
| Lyrics | `~/.cache/phonedeck/lyrics-v1` by default | `$XDG_CACHE_HOME/phonedeck/lyrics-v1` |

XDG defaults are `~/.local/share`, `~/.config`, `~/.local/state` and `~/.cache`. Existing data paths remain authoritative. The updater stages on the same filesystem, checks the archive and imports, prepares a separate environment for changed requirements, then stops the managed bridge and swaps directories. It keeps the previous generation until startup succeeds. Rerun setup after a hard interruption to process the recovery journal. System package changes are outside this rollback. Stop legacy foreground sessions manually before migration. The catalog covers local ZIPs for 1.7.9 and 1.7.13–19. Migration removes matching files and leaves unknown files in place. An unrecognized bridge needs manual review.

## Release procedure and measurements

Run `python3 tools/package-bridge.py` or `tools/package-bridge.sh` in a clean release checkout. The builder reads the working tree and Android Gradle version. Place the separately signed matching APK in `dist/` before running the builder to include its hash. Publish the two platform ZIPs, APK and generated `SHA256SUMS` under the matching v-prefixed tag. Check the APK package, version code and signing identity before publishing. CI validates exact membership, paths, sizes, metadata, CRCs and native imports. SHA-256 verifies integrity against GitHub-hosted sums. The bootstrap and sums still trust the repository and HTTPS.

Measured on the 1.7.19 checkout against the local combined ZIP. Sizes in bytes exclude the separate APK.

| Payload | ZIP download | Extracted runtime |
|---|---:|---:|
| Previous combined | 6,600,700 | 7,290,293 |
| Windows | 6,559,653 | 7,140,994 |
| Linux | 6,538,407 | 7,120,600 |
| Current install rerun | 0 archive bytes | No runtime replacement |

These comparable runtime totals exclude dependency environments and generated files. The isolated Linux installation used 7,386,195 regular-file bytes under the install root after launch including generated files and the private environment, excluding symlink targets and shared packages. Full prior and Windows installed footprints were not measured.

The old packager already excluded the APK and most Android source. Removed tests, guides, setup scripts, unused Android glyphs and notices for absent fonts, and the opposite OS backend and launchers. Retained navigation, world data, editor and widget art, Geist and Kubeon fonts, and applicable licenses. The common asset payload dominates the ZIP. No delta system was added.

Linux drops the unzip requirement and uses a dedicated no-pip environment with distro site packages for GI, cryptography, Pillow and YAML. NetworkManager bindings, Bluetooth tools, PulseAudio utilities and DDC tools depend on host capabilities. If hardware is added later, install the corresponding native tool as needed. The installer maps the Debian package identifiers in `requirements-linux.txt` to the distribution’s package names. Windows retains psutil, pywin32, pycaw, cryptography, Pillow, YAML and WinRT projections including GATT and RFCOMM return types. No unproven transitive dependency was pruned. PyInstaller onedir would ship another interpreter and require hooks for dynamic Windows providers. Inno Setup could supply a branded installer executable but adds a second deployment path. Neither was adopted or benchmarked. Task Manager can still show pythonw.exe.

## Verification and limits

The Linux run completed 96 tests with 94 passing and two Windows-only skips. Offline fixtures cover current and older versions, changed and unchanged dependencies, checksum and path rejection, Android decisions, locking, rollback, interrupted directory swaps, startup preference, uninstall, purge and preservation. The packaged Linux smoke run used a disposable home, local release assets, alternate loopback ports, simulated ADB and package checks, a real venv and actual bridge launches. It checked the editor response, no-op reinstall, restart, stop, recovery after termination and removal.

The Linux launcher was created and removed in a temporary data directory. Windows shortcut and registry calls were checked with mock COM and registry objects. The existing SVG supplied both the PNG and seven ICO sizes. Tests compare the 256px images and verify the favicon and title. Tray support uses pywin32 or existing GTK 3 and Ayatana AppIndicator bindings with a compatible desktop host. Connection status reflects recent authenticated requests. No tray dependencies are installed. Windows desktop execution, native tray rendering, GNOME/KDE launcher appearance, actual sign-in, live GitHub downloads, package installation, USB/Wi-Fi hardware and Android upgrades still need end-to-end validation. The Windows CI job is configured but was not run here.
