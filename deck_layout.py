"""Shared, versioned desktop layout. No command strings or executable content."""
import json
import os
import re
import tempfile
from pathlib import Path

FILE = Path.home() / ".zweiscreen" / "layout.json"
NATIVE = ["Dock", "Music", "Clock", "Media", "Monitor", "Metrics"]
FACES = ["World map", "Analog", "Flip", "Seconds Ring", "Kubeon"]
RGB = re.compile(r"#[0-9a-fA-F]{6}")
PRESETS = ["Standard", "FPS1", "FPS2", "Racing", "RTS", "Game 1", "Game 2", "Custom FPS2"]
GROUPS = {
    "Music": ["Open Music", "Now playing", "Previous", "Play / Pause", "Next"],
    "Clock": ["Open Clock", "Time", "Date", "Stopwatch", "Alarm", "Pomodoro"],
    "Media": ["Media", "Media library", "Open Media"],
    "Monitor": ["Open Monitor"] + ["Monitor: " + name for name in PRESETS],
    "Metrics": ["CPU", "RAM"],
}
DOCK_ACTIONS = ["Previous", "Play / Pause", "Next", "Open Music", "Open Clock",
                "Stopwatch", "Alarm", "Pomodoro", "Open Media", "Media library", "Open Monitor"]
WIDGETS = [action for group in GROUPS.values() for action in group]
DEFAULT = {"version": 1, "pages": [
    {"type": name, "name": name, "visible": True, "tiles": []} for name in NATIVE
]}


def require(condition):
    if not condition:
        raise ValueError("Invalid layout. Check page names, widget sizes and overlaps.")


def validate(data, shortcuts):
    require(type(data) is dict and set(data) in ({"version", "pages"}, {"version", "pages", "clock"}) and type(data["version"]) is int and data["version"] == 1)
    if "clock" in data:
        clock = data["clock"]
        require(type(clock) is dict and set(clock) in (
            {"color"}, {"face", "color", "brightness", "military", "seconds"}))
        require(type(clock["color"]) is str and RGB.fullmatch(clock["color"]))
        if "face" in clock:
            require(clock["face"] in FACES)
            require(type(clock["brightness"]) is int and 25 <= clock["brightness"] <= 100)
            require(type(clock["military"]) is bool and type(clock["seconds"]) is bool)
    pages = data["pages"]
    require(type(pages) is list and 1 <= len(pages) <= 16)
    native = set()
    visible = 0
    for page in pages:
        require(type(page) is dict)
        fields = {"type", "name", "visible", "tiles"}
        if "dock" in page:
            fields.add("dock")
            slots = page["dock"]
            require(page.get("type") == "Dock" and type(slots) is list and 1 <= len(slots) <= 256)
            allowed = set(shortcuts).union(DOCK_ACTIONS, {""})
            require(all(type(slot) is str and slot in allowed for slot in slots) and any(slots))
        require(set(page) == fields)
        kind, name, tiles = page["type"], page["name"], page["tiles"]
        require(type(name) is str and name.strip() and name.isprintable() and len(name) <= 12)
        require(type(page["visible"]) is bool and type(tiles) is list and len(tiles) <= 18)
        visible += page["visible"]
        if kind != "Grid":
            require(kind in NATIVE and kind not in native and not tiles)
            native.add(kind)
        occupied = set()
        for tile in tiles:
            require(type(tile) is dict and set(tile) == {"x", "y", "w", "h", "action", "label", "color"})
            require(tile["action"] in WIDGETS + list(shortcuts))
            require(type(tile["label"]) is str and tile["label"].isprintable() and len(tile["label"]) <= 24)
            require(type(tile["color"]) is str and (RGB.fullmatch(tile["color"]) or
                    tile["color"] in ["Dock", "Mint", "Blue", "Coral", "Gold"]))
            require(all(type(tile[k]) is int for k in "xywh"))
            x, y, w, h = (tile[k] for k in "xywh")
            require(0 <= x < x+w <= 6 and 0 <= y < y+h <= 3)
            cells = {(i, j) for i in range(x, x+w) for j in range(y, y+h)}
            require(not occupied.intersection(cells))
            occupied.update(cells)
    if not 1 <= visible <= 8:
        raise ValueError("Show between 1 and 8 pages in the phone navigation.")
    return data


def read(shortcuts):
    try:
        return validate(json.loads(FILE.read_text("utf-8")), shortcuts)
    except FileNotFoundError:
        return DEFAULT


def save(data, shortcuts):
    validate(data, shortcuts)
    write_json(FILE, data)


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False, mode="w", encoding="utf-8") as out:
        json.dump(data, out, ensure_ascii=False)
    try:
        os.replace(out.name, path)
    finally:
        Path(out.name).unlink(missing_ok=True)
