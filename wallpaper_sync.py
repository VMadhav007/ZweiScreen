"""A single latest wallpaper per PC. No file scans, timers, or background worker."""
import base64
import json
import re
import uuid
from pathlib import Path

import deck_layout
import pc_art

STATE = Path.home() / ".zweiscreen" / "phone-wallpaper.json"
EDITOR_PORT = 8766


def read():
    try:
        return json.loads(STATE.read_text("utf-8"))
    except FileNotFoundError:
        return {}


def source(key):
    if key == "plain":
        return "plain"
    if not isinstance(key, str) or not re.fullmatch("[a-f0-9]{64}", key):
        raise ValueError("Invalid wallpaper ID")
    return "pc" if (pc_art.ROOT / key).is_file() else "still"


def status(key):
    kind = source(key)
    data = read()
    return {"current": data.get("id") == key and data.get("source") == kind,
            "needsStill": kind == "still"}


def publish(key, encoded):
    kind = source(key)
    data = {"id": key, "source": kind, "revision": uuid.uuid4().hex}
    if kind == "still":
        raw = base64.b64decode(encoded, validate=True)
        if len(raw) > 768 * 1024 or not raw.startswith(b"\xff\xd8\xff") or not raw.endswith(b"\xff\xd9"):
            raise ValueError("Invalid wallpaper still")
        data["jpeg"] = encoded
    deck_layout.write_json(STATE, data)
    notify_editor()


def notify_editor():
    # The editor is optional. If closed, the next tab reads the saved state.
    from http.client import HTTPConnection, HTTPException
    conn = HTTPConnection("127.0.0.1", EDITOR_PORT, timeout=1)
    try:
        conn.request("POST", "/wallpaper/changed", headers={"X-Zwei-Wakeup": "1"})
        conn.getresponse().close()
    except (OSError, HTTPException):
        pass
    finally:
        conn.close()


def summary():
    data = read()
    data.pop("jpeg", None)
    if data.get("source") == "pc":
        try:
            with (pc_art.ROOT / data["id"]).open("rb") as image:
                data["mime"] = pc_art.media_type(image.read(24))
        except (OSError, ValueError):
            return {}
    return data


def serve_still(handler, revision):
    data = read()
    if data.get("revision") != revision or "jpeg" not in data:
        return handler.reply(404, "Preview replaced")
    handler.reply(200, base64.b64decode(data["jpeg"]), "image/jpeg")
