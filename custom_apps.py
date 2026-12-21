"""PC-owned application shortcuts. USB clients can only select registered labels."""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys

import deck_layout

FILE = Path.home() / ".zweiscreen" / "applications.json"


def installed():
    entries = {}
    if sys.platform == "win32":
        for env in ("APPDATA", "PROGRAMDATA"):
            if not os.getenv(env):
                continue
            root = Path(os.environ[env]) / "Microsoft/Windows/Start Menu/Programs"
            for path in root.rglob("*.lnk"):
                entries[str(path)] = path.stem
    elif sys.platform == "linux":
        try:
            from gi.repository import Gio
        except ImportError:
            return entries
        for app in Gio.AppInfo.get_all():
            if isinstance(app, Gio.DesktopAppInfo) and app.should_show() and app.get_filename():
                entries[app.get_filename()] = app.get_display_name()
    return entries


def read():
    try:
        data = json.loads(FILE.read_text("utf-8"))
    except FileNotFoundError:
        return {}
    if not isinstance(data, dict) or not all(isinstance(k, str) and isinstance(v, str)
                                             for k, v in data.items()):
        raise ValueError("Invalid applications file.")
    return data


def valid_target(path):
    if not path.is_absolute() or not path.is_file():
        return False
    if sys.platform == "win32":
        return path.suffix.lower() in (".exe", ".lnk") and not path.drive.startswith("\\\\")
    if path.suffix == ".desktop":
        return bool(shutil.which("gio"))
    return os.access(path, os.X_OK)


def update(data, builtins):
    if not isinstance(data, dict) or not isinstance(data.get("name"), str):
        raise ValueError("Enter an application name.")
    name = data["name"].strip()
    saved = read()
    if data.get("op") == "remove":
        if name not in saved:
            raise ValueError("Application no longer registered.")
        deck = deck_layout.read({**builtins, **saved})
        if any(name in p.get("dock", []) or any(t["action"] == name for t in p["tiles"]) for p in deck["pages"]):
            raise ValueError("Remove this app’s tiles and save your layout first.")
        del saved[name]
    elif data.get("op") == "add":
        if not name or not name.isprintable() or len(name) > 32:
            raise ValueError("Use a name between 1 and 32 characters.")
        reserved = [*builtins, *deck_layout.WIDGETS, *saved]
        if name.casefold() in {key.casefold() for key in reserved}:
            raise ValueError("Name already used. Choose another shortcut name.")
        target = data.get("target")
        if not isinstance(target, str) or not target.strip() or "\0" in target:
            raise ValueError("Select an app or enter its executable path.")
        path = Path(target.strip()).expanduser()
        if not valid_target(path):
            raise ValueError("Choose an installed app or a valid absolute executable path without arguments.")
        saved[name] = str(path)
    else:
        raise ValueError("Unknown application operation.")
    deck_layout.write_json(FILE, saved)
    return saved


def launch(target):
    path = Path(target)
    if not valid_target(path):
        raise OSError("Application moved or no longer installed.")
    if sys.platform == "win32":
        os.startfile(str(path))
    else:
        args = ["gio", "launch", str(path)] if path.suffix == ".desktop" else [str(path)]
        subprocess.Popen(args, stdin=subprocess.DEVNULL, start_new_session=True)


def commands():
    try:
        saved = read()
    except (OSError, ValueError):
        return {}
    return {name: (lambda target=target: launch(target)) if valid_target(Path(target)) else None
            for name, target in saved.items()}
