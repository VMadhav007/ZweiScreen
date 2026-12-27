"""Install or remove the bridge in the current user's interactive desktop session."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parent
SCRIPT = ROOT / "zweiscreen.py"
UNIT = "zweiscreen.service"


def quote(value):
    return '"' + str(value).replace("\\", "\\\\").replace('"', '\\"').replace("%", "%%") + '"'


def linux_unit(python, root, adb):
    # Explicit paths work even when the login manager has a different PATH.
    path = str(Path(adb).parent) + ":/usr/local/bin:/usr/bin:/bin:/snap/bin"
    return f"""[Unit]
Description=ZweiScreen desktop bridge (automatic USB and Wi-Fi)
PartOf=graphical-session.target
After=graphical-session-pre.target

[Service]
Type=simple
WorkingDirectory={str(root).replace('%', '%%')}
Environment={quote('PATH=' + path)}
ExecStart={quote(":" + str(python))} {quote(root / 'zweiscreen.py')}
Restart=on-failure
RestartSec=5
UMask=0077
StandardOutput=null

[Install]
WantedBy=graphical-session.target
"""


def linux(remove):
    config = Path(os.environ.get("XDG_CONFIG_HOME") or Path.home() / ".config")
    unit = config / "systemd" / "user" / UNIT

    def control(*args):
        subprocess.run(["systemctl", "--user", *args], check=True)

    if remove:
        if unit.exists():
            directory = "WorkingDirectory=" + str(ROOT).replace("%", "%%")
            if directory not in unit.read_text(encoding="utf-8").splitlines():
                raise SystemExit("Another installation owns the systemd service.")
            control("disable", "--now", UNIT)
            unit.unlink()
            control("daemon-reload")
        return
    if os.geteuid() == 0:
        raise SystemExit("Run as your desktop user without sudo.")
    if (config / "autostart/zweiscreen.desktop").exists():
        raise SystemExit("Remove the previous zweiscreen.desktop autostart entry first.")
    unit.parent.mkdir(parents=True, exist_ok=True)
    if unit.exists() and "WantedBy=default.target" in unit.read_text():
        control("disable", UNIT)
    unit.write_text(linux_unit(sys.executable, ROOT, shutil.which("adb")), encoding="utf-8")
    control("daemon-reload")
    control("enable", UNIT)
    control("restart", UNIT)
    control("is-active", "--quiet", UNIT)


def windows(remove):
    import psutil
    from win32com.client import Dispatch

    shell = Dispatch("WScript.Shell")
    link = Path(shell.SpecialFolders("Startup")) / "ZweiScreen.lnk"
    pythonw = Path(sys.executable).with_name("pythonw.exe")
    if not remove and not pythonw.is_file():
        raise SystemExit("The Windows Python installation is missing pythonw.exe.")
    # Restrict stop/restart to our background launcher in this installation.
    for proc in psutil.process_iter(["name", "cmdline"]):
        args = proc.info["cmdline"] or []
        if (proc.info["name"] or "").lower() != "pythonw.exe" or len(args) != 2:
            continue
        if Path(args[1]) == SCRIPT:
            try:
                proc.terminate()
                proc.wait(5)
            except psutil.NoSuchProcess:
                pass
    if remove:
        link.unlink(missing_ok=True)
        return
    shortcut = shell.CreateShortcut(str(link))
    shortcut.TargetPath = str(pythonw)
    shortcut.Arguments = f'"{SCRIPT}"'
    shortcut.WorkingDirectory = str(ROOT)
    shortcut.IconLocation = str(ROOT / "zweiscreen.ico") + ",0"
    shortcut.Description = "ZweiScreen desktop bridge (USB and Wi-Fi)"
    shortcut.Save()
    process = subprocess.Popen([str(pythonw), str(SCRIPT)], cwd=ROOT)
    try:
        process.wait(timeout=2)
    except subprocess.TimeoutExpired:
        return
    raise SystemExit("Bridge exited. Close any existing copy and run start-windows.cmd for details.")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--remove", action="store_true")
    args = parser.parse_args()
    if not args.remove:
        if not shutil.which("adb"):
            raise SystemExit("Install Android Platform Tools and add adb to PATH first.")
        try:
            import cryptography
        except ImportError:
            raise SystemExit("Install python3-cryptography for Wi-Fi support.") from None
    if sys.platform == "win32":
        windows(args.remove)
    elif sys.platform == "linux":
        linux(args.remove)
    else:
        raise SystemExit("Automatic startup supports Linux and Windows.")
    print("ZweiScreen startup removed." if args.remove else "ZweiScreen started. It will run at sign-in.")


if __name__ == "__main__":
    main()
