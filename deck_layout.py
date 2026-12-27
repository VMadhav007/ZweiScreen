"""Shared, versioned desktop layout. No command strings or executable content."""
import hashlib
import json
import os
import re
import tempfile
import threading
import secrets
import time
from pathlib import Path

layout_lock = threading.Lock()
_refresh = threading.Condition()
_request_id = ""
_expires = 0.0


def request_refresh():
    global _request_id, _expires
    with _refresh:
        _request_id = secrets.token_hex(12)
        _expires = time.monotonic() + 60
        _refresh.notify_all()
        return _request_id


def wait_refresh(previous):
    with _refresh:
        def pending():
            return _request_id != previous and time.monotonic() < _expires
        return _request_id if _refresh.wait_for(pending, timeout=15) else ""



FILE = Path.home() / ".zweiscreen" / "layout.json"
NATIVE = ["Dock", "Music", "Clock", "Media", "Monitor", "Metrics"]
FACES = ["World map", "Analog", "Flip", "Seconds Ring", "Kubeon"]
RGB = re.compile(r"#[0-9a-fA-F]{6}")
PRESETS = ["Standard", "FPS1", "FPS2", "Racing", "RTS", "Game 1", "Game 2", "Custom FPS2"]
GROUPS = {
    "PC controls": ["PC volume", "PC brightness"],
    "Music": ["Open Music", "Playback slider", "Lyrics", "Now playing", "Previous", "Play / Pause", "Next"],
    "Clock": ["Open Clock", "Time", "Date"],
    "Timers": ["Stopwatch", "Alarm", "Pomodoro"],
    "Media": ["Media", "Media library", "Open Media"],
    "Monitor": ["Open Monitor"] + ["Monitor: " + name for name in PRESETS],
    "Metrics": ["CPU", "RAM"],
}
DOCK_ACTIONS = ["Previous", "Play / Pause", "Next", "Open Music", "Open Clock",
                "Stopwatch", "Alarm", "Pomodoro", "Open Media", "Media library", "Open Monitor"]
WIDGETS = [action for group in GROUPS.values() for action in group]
FIXED_BACKGROUNDS = ["", *GROUPS["Clock"], *GROUPS["Media"], "Now playing", "Open Music"]
CASSETTES = tuple(f"cassette_{i}" for i in range(4, 8))
WIDGET_WALLPAPERS = {
    "bg3": "Denim stars",
    "bg4": "Glass blocks",
    "bg5": "Pastel mosaic",
    "bg6": "Daisy paws",
    "bg7": "Sky checks",
    "gingham_stars": "Stitched stars", "haze": "Haze glow", "starlight": "Starlight",
    "blue_flame": "Pixel flames", "ripple": "Ripple", "clouds": "Cloud hearts",
    "cherries": "Cherries",
    "plaid_stars": "Plaid stars",
    "star_spiral": "Star spiral",
    "flight": "Flight",
    "daisy_check": "Daisy checks",
    "pink_cherries": "Pink cherries",
    "citrus_berry": "Lemon & berry",
    "argyle_stars": "Argyle stars",
}
# Older layouts can still reference retired collage backgrounds.
RETIRED_BACKGROUNDS = frozenset("""frost ocean_silk navy_stars navy_check cherry_bows lemon_berry citrus blueberries rose_check cherry_stripe strawberry_ribbon lemon_stripe rose_garden""".split())
DEFAULT = {"version": 1, "pages": [
    {"type": name, "name": name, "visible": True, "tiles": []} for name in NATIVE
]}


def require(condition):
    if not condition:
        raise ValueError("Invalid layout. Check page names, widget sizes and overlaps.")


NAV_ICONS = json.loads((Path(__file__).parent / "mobile-native/app/src/main/assets/navigation.json").read_text(encoding="utf-8"))


def validate_crops(crops):
    require(type(crops) is dict)
    for key, crop in crops.items():
        require(type(key) is str and re.fullmatch("[0-9a-f]{64}", key))
        require(type(crop) is dict and type(crop.get("revision")) is str and
                re.fullmatch("[0-9a-f]{32}", crop["revision"]))
        if crop.get("reset") is True:
            require(set(crop) == {"revision", "reset"})
        else:
            require(set(crop) == {"x", "y", "zoom", "revision"})
            require(all(type(crop[k]) in (int, float) and 0 <= crop[k] <= 1 for k in ("x", "y")))
            require(type(crop["zoom"]) in (int, float) and 1 <= crop["zoom"] <= 5)


def validate(data, shortcuts):
    require(type(data) is dict and set(data) - {"wallpaperBrightness", "mediaCrops", "shortcutIcons"} in ({"version", "pages"}, {"version", "pages", "clock"}) and type(data["version"]) is int and data["version"] == 1)
    if "shortcutIcons" in data:
        icons = data["shortcutIcons"]
        require(isinstance(icons, dict) and all(name.isprintable() and len(name) <= 32 and
                isinstance(icon, str) and icon in NAV_ICONS for name, icon in icons.items()))
    if "mediaCrops" in data:
        validate_crops(data["mediaCrops"])
    if "wallpaperBrightness" in data:
        value = data["wallpaperBrightness"]
        require(type(value) is int and 0 <= value <= 100)
    if "clock" in data:
        clock = data["clock"]
        require(type(clock) is dict and set(clock) in (
            {"color"}, {"face", "color", "brightness", "military", "seconds"}))
        require(type(clock["color"]) is str and RGB.fullmatch(clock["color"]))
        if "face" in clock:
            require(clock["face"] in FACES)
            require(type(clock["brightness"]) is int and 0 <= clock["brightness"] <= 100)
            require(type(clock["military"]) is bool and type(clock["seconds"]) is bool)
    pages = data["pages"]
    require(type(pages) is list and 1 <= len(pages) <= 16)
    permitted = set(shortcuts).union(WIDGETS, {""})
    native = set()
    visible = 0
    ids = set()
    for page in pages:
        require(type(page) is dict)
        fields = {"type", "name", "visible", "tiles"}
        if "navIcon" in page:
            fields.add("navIcon")
            require(type(page["navIcon"]) is str and page["navIcon"] in NAV_ICONS)
        if "dock" in page:
            fields.add("dock")
            slots = page["dock"]
            require(page.get("type") == "Dock" and type(slots) is list and 1 <= len(slots) <= 256)
            allowed = set(shortcuts).union(DOCK_ACTIONS, {""})
            require(all(type(slot) is str and slot in allowed for slot in slots) and any(slots))
        if "dockBackgrounds" in page:
            fields.add("dockBackgrounds")
            backgrounds = page["dockBackgrounds"]
            require("dock" in page and type(backgrounds) is list and len(backgrounds) == len(page["dock"]))
            require(all(type(key) is str and (key in ("default", "gingham") or key in WIDGET_WALLPAPERS)
                        for key in backgrounds))
        require(set(page) == fields)
        kind, name, tiles = page["type"], page["name"], page["tiles"]
        require(type(name) is str and name.strip() and name.isprintable() and len(name) <= 12)
        require(type(page["visible"]) is bool and type(tiles) is list and len(tiles) <= 32)
        visible += page["visible"]
        if kind != "Grid":
            require(kind in NATIVE and kind not in native and not tiles)
            native.add(kind)
        occupied = []
        for tile in tiles:
            require(type(tile) is dict and set(tile) - {"rotation", "widgetId", "crops", "radius", "border", "borderColor", "musicFace", "calendarFace", "widgetBackground"} == {"x", "y", "w", "h", "action", "label", "color"})
            if isinstance(tile.get("widgetBackground"), str) and tile["widgetBackground"] in RETIRED_BACKGROUNDS:
                del tile["widgetBackground"]
            if "widgetBackground" in tile:
                require(tile["action"] not in FIXED_BACKGROUNDS and
                        tile["widgetBackground"] in ("default", "gingham", *WIDGET_WALLPAPERS))
            if tile.get("musicFace") in ("cassette_1", "cassette_2", "cassette_3"):
                tile["musicFace"] = "cassette_7"
            if "musicFace" in tile:
                require(tile["action"] in ("Open Music", "Now playing") and
                        tile["musicFace"] in ("case", "spin", "cover", "vinyl", *CASSETTES))
            if "calendarFace" in tile:
                require(tile["action"] in ("Time", "Date") and tile["calendarFace"] in
                        ("classic", "blocks", "circuit", "blue", "orbit", "coral", "weekday"))
            if "widgetId" in tile:
                key = tile["widgetId"]
                require(type(key) is str and re.fullmatch(r"(?:[0-9a-f]{32}|legacy_[0-9]{1,2}_[0-9]{1,2})", key) and key not in ids)
                ids.add(key)
            if "crops" in tile:
                require(tile["action"] == "Media" and "widgetId" in tile)
                validate_crops(tile["crops"])
            for key, maximum in (("radius", 50), ("border", 12)):
                if key in tile:
                    require(type(tile[key]) in (int, float) and 0 <= tile[key] <= maximum)
            if "borderColor" in tile:
                require(type(tile["borderColor"]) is str and RGB.fullmatch(tile["borderColor"]))
            rotation = tile.get("rotation", 0)
            require(type(rotation) is int and rotation in (0, 90, 180, 270))
            require(type(tile["action"]) is str and tile["action"] in permitted)
            require(type(tile["label"]) is str and tile["label"].isprintable() and len(tile["label"]) <= 24)
            require(type(tile["color"]) is str and (RGB.fullmatch(tile["color"]) or
                    tile["color"] in ["Dock", "Mint", "Blue", "Coral", "Gold"]))
            # Compare rectangles in hundredths of a cell so shared edges are exact.
            require(all(type(tile[k]) in (int, float) and 0 <= tile[k] <= 8
                        and round(tile[k], 2) == tile[k] for k in "xywh"))
            x, y, w, h = (round(tile[k] * 100) for k in "xywh")
            if tile["action"] in GROUPS["PC controls"] or tile["action"] == "Playback slider":
                require(max(w, h) >= 2 * min(w, h))
            require(w >= 50 and h >= 50 and x+w <= 800 and y+h <= 400)
            require(all(x+w <= left or y+h <= top or x >= right or y >= bottom
                        for left, top, right, bottom in occupied))
            occupied.append((x, y, x+w, y+h))
    if not 1 <= visible <= 8:
        raise ValueError("Show between 1 and 8 pages in the phone navigation.")
    return data


def revision(data):
    return hashlib.sha256(json.dumps(data, sort_keys=True, separators=(",", ":")).encode()).hexdigest()


def phone_state():
    try:
        return json.loads(FILE.with_name("phone-layout.json").read_text("utf-8"))
    except FileNotFoundError:
        return {}


def receive_phone(raw, shortcuts):
    digest = hashlib.sha256(raw.encode()).hexdigest()
    state = phone_state()
    if digest == state.get("digest"):
        return False
    data = json.loads(raw)
    labels = set()
    for page in data["pages"]:
        labels.update(page.get("dock", []))
        labels.update(tile["action"] for tile in page["tiles"])
    require(all(isinstance(label, str) and len(label) <= 32 and
                (not label or label.isprintable()) for label in labels))
    validate(data, set(shortcuts) | labels)
    changed = revision(data) != state.get("served")
    if changed:
        write_json(FILE, data)
    write_json(FILE.with_name("phone-layout.json"), {"digest": digest, "actions": sorted(labels)})
    return changed


def read(shortcuts):
    try:
        return validate(json.loads(FILE.read_text("utf-8")), set(shortcuts) | set(phone_state().get("actions", [])))
    except FileNotFoundError:
        return DEFAULT


def save(data, shortcuts):
    validate(data, set(shortcuts) | set(phone_state().get("actions", [])))
    write_json(FILE, data)


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False, mode="w", encoding="utf-8") as out:
        json.dump(data, out, ensure_ascii=False)
    try:
        os.replace(out.name, path)
    finally:
        Path(out.name).unlink(missing_ok=True)
