"""On-demand file staging shared by the editor and USB bridge on both platforms."""
import hashlib
import json
import os
from pathlib import Path
import re
import tempfile
import uuid

from deck_layout import write_json

ROOT = Path.home() / ".zweiscreen" / "art"
KINDS = ("background", "media")
LIMIT = 1024 ** 3
BLOCK = 256 * 1024


def manifest():
    try:
        return json.loads((ROOT / "index.json").read_text("utf-8"))
    except FileNotFoundError:
        return {"items": [], "active": {}}


def media_type(head):
    if head.startswith(b"\xff\xd8\xff"):
        return "image/jpeg"
    if head.startswith(b"\x89PNG\r\n\x1a\n"):
        return "image/png"
    if head.startswith((b"GIF87a", b"GIF89a")):
        return "image/gif"
    if head.startswith(b"RIFF") and head[8:12] == b"WEBP":
        return "image/webp"
    if head[4:8] == b"ftyp" and head[8:12] in (b"isom", b"mp41", b"mp42", b"avc1", b"M4V ", b"MSNV", b"dash", b"mp71", b"iso2", b"iso3", b"iso4", b"iso5", b"iso6", b"iso7", b"iso8", b"iso9"):
        return "video/mp4"
    raise ValueError("Choose a JPEG, PNG, GIF, WebP or MP4 file.")


def upload(stream, length, name):
    if not 0 < length <= LIMIT:
        raise ValueError("Select a non-empty file up to 1 GiB.")
    ROOT.mkdir(parents=True, exist_ok=True)
    digest = hashlib.sha256()
    remaining = length
    with tempfile.NamedTemporaryFile(dir=ROOT, delete=False) as out:
        tmp = Path(out.name)
        try:
            while remaining:
                block = stream.read(min(BLOCK, remaining))
                if not block:
                    raise ValueError("Upload interrupted.")
                if remaining == length:
                    mime = media_type(block[:24])
                digest.update(block)
                out.write(block)
                remaining -= len(block)
            out.close()
            key = digest.hexdigest()
            dest = ROOT / key
            if not dest.exists() or dest.stat().st_size != length:
                os.replace(tmp, dest)
        finally:
            out.close()
            tmp.unlink(missing_ok=True)
    title = re.sub(r"[^\w. ()-]", "-", name)[:44].strip() or "Artwork"
    return dict(id=key, name=title, size=length, mime=mime, targets={})


def update(op, key, kind, uploaded=None):
    data = manifest()
    item = next((x for x in data["items"] if x["id"] == key), None)
    if op == "remove":
        if item is None or not re.fullmatch("[0-9a-f]{64}", key):
            raise ValueError("Unknown file.")
        data["items"].remove(item)
        for target in KINDS:
            if data["active"].get(target, {}).get("id") == key:
                del data["active"][target]
        write_json(ROOT / "index.json", data)
        (ROOT / key).unlink(missing_ok=True)
        return data
    if op == "plain":
        kind, key = "background", ""
    elif kind not in (*KINDS, "both") or op not in ("add", "select"):
        raise ValueError("Invalid destination or action.")
    elif item is None:
        if uploaded is None:
            raise ValueError("Unknown file.")
        item = uploaded
        data["items"].append(item)
    for dest in (KINDS if kind == "both" else [kind]):
        if op == "add" and dest in item["targets"]:
            continue
        revision = uuid.uuid4().hex
        if key:
            item["targets"][dest] = revision
        if op != "add":
            data["active"][dest] = dict(id=key, revision=revision)
    write_json(ROOT / "index.json", data)
    return data


def serve(handler, key, preview=False):
    error = handler.reply if preview else handler.respond
    if not re.fullmatch("[0-9a-f]{64}", key):
        return error(404, {"error": "Unknown file."})
    try:
        stream = (ROOT / key).open("rb")
    except OSError:
        return error(404, {"error": "File unavailable."})
    with stream:
        handler.send_response(200)
        if preview:
            mime = media_type(stream.read(24))
            stream.seek(0)
            handler.send_header("X-Content-Type-Options", "nosniff")
        else:
            mime = "application/octet-stream"
        handler.send_header("Content-Type", mime)
        handler.send_header("Content-Length", str(os.fstat(stream.fileno()).st_size))
        handler.send_header("Cache-Control", "no-store")
        handler.end_headers()
        try:
            while chunk := stream.read(BLOCK):
                handler.wfile.write(chunk)
        except (BrokenPipeError, ConnectionResetError):
            pass
