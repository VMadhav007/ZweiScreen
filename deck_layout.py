"""Shared, versioned desktop layout. No command strings or executable content."""
import json
import os
import tempfile
from pathlib import Path

FILE = Path.home() / ".zweiscreen" / "layout.json"
NATIVE = ["Dock", "Music", "Clock", "Media", "Monitor", "Metrics"]
WIDGETS = ["Time", "Date", "CPU", "RAM", "Now playing", "Previous", "Play / Pause", "Next"]
DEFAULT = {"version": 1, "pages": [
    {"type": name, "name": name, "visible": True, "tiles": []} for name in NATIVE
]}


def require(condition):
    if not condition:
        raise ValueError("Invalid layout. Check page names, widget sizes and overlaps.")


def validate(data, shortcuts):
    require(type(data) is dict and set(data) == {"version", "pages"} and type(data["version"]) is int and data["version"] == 1)
    pages = data["pages"]
    require(type(pages) is list and 1 <= len(pages) <= 16)
    native = set()
    visible = 0
    for page in pages:
        require(type(page) is dict and set(page) == {"type", "name", "visible", "tiles"})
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
            require(tile["color"] in ["Mint", "Blue", "Coral", "Gold"])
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
