"""PC-owned application shortcuts. USB clients can only select registered labels."""
from functools import lru_cache
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
from urllib.parse import urlsplit

import deck_layout

FILE = Path.home() / ".zweiscreen" / "applications.json"


SITE_ICONS = json.loads(Path(__file__).with_name("website_icons.json").read_text("utf-8"))


def default_icon(target):
    if not website(target):
        return ""
    host = urlsplit(target).hostname.rstrip(".")
    while "." in host:
        if host in SITE_ICONS:
            return SITE_ICONS[host]
        host = host.split(".", 1)[1]
    return ""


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


@lru_cache(maxsize=2)
def _registered(path, inode, modified, size):
    data = json.loads(path.read_text("utf-8"))
    if not isinstance(data, dict):
        raise ValueError("Invalid applications file.")
    targets, icons = {}, {}
    for name, item in data.items():
        # Legacy entries store just a path or URL. Only overrides need a record.
        if isinstance(item, dict):
            icon = item.get("icon")
            if isinstance(icon, str) and icon in deck_layout.NAV_ICONS:
                icons[name] = icon
            item = item.get("target")
        if not isinstance(item, str):
            raise ValueError("Invalid application target.")
        targets[name] = item
    return targets, icons


def registry():
    # Polling clients share the parsed registry. Updates modify a private copy.
    try:
        stat = FILE.stat()
        targets, icons = _registered(FILE, stat.st_ino, stat.st_mtime_ns, stat.st_size)
        return targets.copy(), icons.copy()
    except FileNotFoundError:
        return {}, {}


def read():
    return registry()[0]


def website(target):
    if not target.lower().startswith(("https://", "http://")):
        return False
    if len(target) > 4096 or not target.isprintable() or "\\" in target or any(c.isspace() for c in target):
        return False
    try:
        parsed = urlsplit(target)
        return bool(parsed.hostname and parsed.username is None and parsed.port != 0)
    except ValueError:
        return False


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
    saved, icons = registry()
    icon = data.get("icon", "")
    if not isinstance(icon, str) or (icon and icon not in deck_layout.NAV_ICONS):
        raise ValueError("Choose an icon from the collection.")
    if data.get("op") == "icon":
        if name not in saved:
            raise ValueError("Shortcut no longer registered.")
    elif data.get("op") == "remove":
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
        target = target.strip()
        if data.get("kind") == "website":
            if not website(target):
                raise ValueError("Enter an HTTP or HTTPS website address without spaces or login details.")
            saved[name] = target
        else:
            path = Path(target).expanduser()
            if not valid_target(path):
                raise ValueError("Choose an installed app or a valid absolute executable path without arguments.")
            saved[name] = str(path)
    else:
        raise ValueError("Unknown application operation.")
    if icon:
        icons[name] = icon
    else:
        icons.pop(name, None)
    deck_layout.write_json(FILE, {
        key: {"target": target, "icon": icons[key]} if key in icons else target
        for key, target in saved.items()
    })
    return saved


def launch(target):
    if website(target):
        if sys.platform == "win32":
            os.startfile(target)
        else:
            opener = ["open"] if sys.platform == "darwin" else (
                ["gio", "open"] if shutil.which("gio") else ["xdg-open"])
            subprocess.run([*opener, target], check=True, timeout=6, stdin=subprocess.DEVNULL)
        return
    path = Path(target)
    if not valid_target(path):
        raise OSError("Application moved or no longer installed.")
    if sys.platform == "win32":
        os.startfile(str(path))
    else:
        args = ["gio", "launch", str(path)] if path.suffix == ".desktop" else [str(path)]
        subprocess.Popen(args, stdin=subprocess.DEVNULL, start_new_session=True)


def commands(saved=None):
    if saved is None:
        try:
            saved = read()
        except (OSError, ValueError):
            return {}
    return {name: (lambda target=target: launch(target)) if website(target) or valid_target(Path(target)) else None
            for name, target in saved.items()}
