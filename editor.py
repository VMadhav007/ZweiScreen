"""Desktop-only visual editor. This port is never forwarded by the USB bridge."""
import json
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import custom_apps
import deck_layout as layout
import sys
from urllib.parse import unquote

if sys.platform == "win32":
    from windows_backend.shortcuts import apps, radio_settings
elif sys.platform == "darwin":
    from zweiscreen import apps, radio_settings
else:
    from linux_shortcuts import apps, radio_settings


class Editor(BaseHTTPRequestHandler):
    lock = layout.layout_lock
    art_lock = threading.Lock()

    def reply(self, status, data, mime="application/json"):
        body = data if isinstance(data, bytes) else json.dumps(data).encode()
        self.send_response(status)
        if status == 200 and self.path in ("/layout", "/phone-layout"):
            self.send_header("X-Layout-Revision", layout.revision(data.get("layout", data)))
        self.send_header("Content-Type", mime + "; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        # Only the bundled artwork is reusable. Layouts and private media stay uncached.
        bundled = status == 200 and self.path.startswith(("/widget-background/", "/widget-face/"))
        self.send_header("Cache-Control", "private, max-age=86400" if bundled else "no-store")
        self.send_header("Content-Security-Policy", "default-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.end_headers()
        self.wfile.write(body)

    def handle_request(self):
        host = f"127.0.0.1:{self.server.server_port}"
        if self.headers.get("Host") != host:
            return self.reply(403, "Invalid host")
        if self.path == "/wallpaper/changed" and self.command == "POST":
            if self.headers.get("Origin") or self.headers.get("X-Zwei-Wakeup") != "1":
                return self.reply(403, "Local notification required")
            import wallpaper_events
            wallpaper_events.wake()
            return self.reply(200, {})
        if self.command == "GET" and self.path.startswith("/wallpaper/"):
            if self.headers.get("Sec-Fetch-Site") != "same-origin":
                return self.reply(403, "Editor access required")
            if self.path == "/wallpaper/events":
                import wallpaper_events
                return wallpaper_events.listen(self)
            import wallpaper_sync
            return wallpaper_sync.serve_still(self, self.path[11:])
        if self.command == "GET" and self.path.startswith("/widget-background/"):
            name = self.path.removeprefix("/widget-background/")
            if name not in layout.WIDGET_WALLPAPERS:
                return self.reply(404, "Unknown background")
            assets = Path(__file__).parent / "mobile-native/app/src/main/res/drawable-nodpi"
            return self.reply(200, (assets / f"widget_{name}.webp").read_bytes(), "image/webp")
        if self.command == "GET" and self.path.startswith("/widget-face/"):
            name = self.path.removeprefix("/widget-face/")
            if name.removesuffix(".webp") in layout.CASSETTES:
                name = name.removesuffix(".webp")
                assets = Path(__file__).parent / "mobile-native/app/src/main/res/drawable-nodpi"
                return self.reply(200, (assets / f"{name}.webp").read_bytes(), "image/webp")
            if name not in ("blocks","circuit","blue","orbit","coral","weekday","case"):
                return self.reply(404, "Unknown face")
            assets = Path(__file__).parent / "mobile-native/app/src/main/res/drawable-nodpi"
            if name == "case":
                return self.reply(200, (assets / "jewel_case.webp").read_bytes(), "image/webp")
            image = f"calendar_{name}.png"
            return self.reply(200, (assets / image).read_bytes(), "image/png")
        if self.command == "GET" and self.path in ("/clock-world", "/clock-kubeon.otf"):
            assets = Path(__file__).parent / "mobile-native/app/src/main"
            path, mime = ((assets / "assets/world", "text/plain") if self.path == "/clock-world"
                          else (assets / "res/font/kubeon.otf", "font/otf"))
            return self.reply(200, path.read_bytes(), mime)
        if self.command == "GET" and self.path == "/editor-icon.svg":
            return self.reply(200, Path(__file__).with_name("editor-icon.svg").read_bytes(), "image/svg+xml")
        if self.command == "GET" and self.path in ("/", "/editor.js", "/editor.css", "/editor-geist.ttf"):
            name, mime = {"/editor-geist.ttf": ("editor-geist.ttf", "font/ttf"), "/": ("editor.html", "text/html"), "/editor.css": ("editor.css", "text/css"),
                          "/editor.js": ("editor.js", "text/javascript")}[self.path]
            return self.reply(200, Path(__file__).with_name(name).read_bytes(), mime)
        if self.command == "GET" and self.path.startswith("/preview/"):
            if self.headers.get("Sec-Fetch-Site") != "same-origin":
                return self.reply(403, "Editor access required")
            import pc_art
            return pc_art.serve(self, self.path[9:], preview=True)
        if self.path == "/art" and self.headers.get("X-Zwei-Editor") == "1":
            if self.command == "POST" and self.headers.get("Origin") != "http://" + host:
                return self.reply(403, "Invalid origin")
            return self.art()
        if self.path not in ("/layout", "/applications", "/refresh", "/phone-layout") or self.headers.get("X-Zwei-Editor") != "1":
            return self.reply(403, "Editor access required")
        try:
            with self.lock:
                if self.path == "/phone-layout":
                    if self.command != "GET":
                        return self.reply(405, "GET required")
                    return self.reply(200, {"layout": layout.read({**apps, **custom_apps.read()})})
                if self.command == "POST":
                    if self.headers.get("Origin") != "http://" + host:
                        return self.reply(403, "Invalid origin")
                    size = int(self.headers.get("Content-Length", 0))
                    if not 0 < size <= 131072:
                        return self.reply(400, "Invalid file size")
                    data = json.loads(self.rfile.read(size))
                    base = self.headers.get("X-Layout-Revision")
                    if base and base != layout.revision(layout.read({**apps, **custom_apps.read()})):
                        return self.reply(409, "Layout changed. Download your draft or reload the editor before saving.")
                    if self.path == "/refresh":
                        return self.reply(200, {"id": layout.request_refresh()})
                    if self.path == "/applications":
                        return self.reply(200, custom_apps.update(data, apps))
                    choices = {**apps, **custom_apps.read()}
                    if self.headers.get("X-Validate") == "1":
                        layout.validate(data, set(choices) | set(layout.phone_state().get("actions", [])))
                    else:
                        layout.save(data, choices)
                    return self.reply(200, data)
                if self.path == "/applications":
                    return self.reply(200, custom_apps.installed())
                if self.path == "/refresh":
                    return self.reply(405, "POST required")
                added, shortcut_icons = custom_apps.registry()
                return self.reply(200, dict(layout=layout.read({**apps, **added}), defaults=layout.DEFAULT, navIcons=layout.NAV_ICONS,
                                            added=added, shortcutIcons=shortcut_icons, siteIcons=custom_apps.SITE_ICONS,
                                            clockColorOnly=True, dockActions=layout.DOCK_ACTIONS,
                                            widgetWallpapers=layout.WIDGET_WALLPAPERS,
                                            fixedBackgrounds=layout.FIXED_BACKGROUNDS,
                                            dockShortcuts=list(apps),
                                            faces=layout.FACES, widgets=layout.WIDGETS, groups=layout.GROUPS, shortcuts=[k for k,v in apps.items() if v or k in radio_settings]))
        except (ValueError, RecursionError) as error:
            self.reply(400, str(error))
        except OSError:
            self.reply(500, "Cannot access the desktop settings file.")

    def art(self):
        import pc_art
        try:
            if self.command == "GET":
                return self.reply(200, pc_art.manifest())
            size = int(self.headers.get("Content-Length", "0"))
            if self.headers.get("X-Art-Name"):
                kind = self.headers.get("X-Art-Kind")
                if kind not in (*pc_art.KINDS, "both"):
                    raise ValueError("Choose a destination.")
                self.connection.settimeout(60)
                item = pc_art.upload(self.rfile, size, unquote(self.headers["X-Art-Name"]))
                with self.art_lock:
                    data = pc_art.update("select" if self.headers.get("X-Art-Select") == "1" else "add",
                                         item["id"], kind, item)
            else:
                if not 0 < size <= 2048:
                    raise ValueError("Invalid media request.")
                body = json.loads(self.rfile.read(size))
                if not isinstance(body, dict):
                    raise ValueError("Invalid media request.")
                with self.art_lock:
                    data = pc_art.update(body.get("op"), body.get("id"), body.get("kind"))
            return self.reply(200, data)
        except (ValueError, RecursionError) as error:
            return self.reply(400, str(error))
        except OSError:
            return self.reply(503, "Cannot access the media folder. Check free space.")

    do_GET = do_POST = handle_request


if __name__ == "__main__":
    with ThreadingHTTPServer(("127.0.0.1", 8766), Editor) as server:
        print("ZweiScreen editor at http://127.0.0.1:8766/", flush=True)
        server.serve_forever()
