import os
import tray
import backlight
import custom_apps
import deck_layout
import argparse
import json
from contextlib import ExitStack, closing

import secrets
import selectors
import socket
import subprocess
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

from usb import maintain_connection

# Select once, before importing anything that talks to the desktop.
if sys.platform == "win32":
    from windows_backend import runtime
    from windows_backend import devices as desktop_devices, radios as desktop_radios
    from windows_backend import media as desktop_media, counters as pc_metrics
    from windows_backend.counters import Processes
    from windows_backend.monitor import Monitor
    from windows_backend.mouse import Mouse
    from windows_backend.shortcuts import apps, radio_settings
    from windows_backend.media import PlaybackFeed
else:
    import desktop_devices
    import desktop_media
    import desktop_radios
    import pc_metrics
    from pc_processes import Processes
    from desktop_monitor import Monitor
    from desktop_mouse import Mouse
    from desktop_playback import PlaybackFeed

    if sys.platform == "darwin":
        radio_settings = {}
        apps = {
            "Files": ["open", str(Path.home())],
            "TextEdit": ["open", "-a", "TextEdit"],
            "Calculator": ["open", "-a", "Calculator"],
        }
    else:
        from linux_shortcuts import apps, radio_settings

from monitor_core import MonitorError, MonitorConflict
from mouse_protocol import MouseError


def shortcuts_for_pc():
    return {**custom_apps.commands(), **apps}


class Panel(BaseHTTPRequestHandler):
    def log_request(self, code="-", size="-"):
        if code != 200 or (self.command != "GET" and self.path not in ("/mouse", "/wallpaper")):
            super().log_request(code, size)

    def respond(self, status, payload):
        data = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(data)

    def respond_mouse(self):
        # Reuse the connection for successive motion batches and send small replies promptly.
        if self.request_version == "HTTP/1.1" and self.headers.get("Connection", "").lower() != "close":
            self.protocol_version = "HTTP/1.1"
            self.close_connection = False
            self.connection.settimeout(5)
            self.connection.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
        try:
            return self.respond(200, {})
        finally:
            self.protocol_version = type(self).protocol_version

    def valid_client(self):
        if hasattr(self.server, "wifi_key"):
            key = self.headers.get("X-Zwei-Key", "")
            valid = (
                self.server.active and self.headers.get("X-PhoneDeck") == "app"
                and not self.headers.get("Origin") and key.isascii()
                and secrets.compare_digest(key, self.server.wifi_key)
            )
            if valid and self.request_version == "HTTP/1.1":
                self.protocol_version = "HTTP/1.1"
                self.close_connection = self.headers.get("Connection", "").lower() == "close"
            return valid
        # ADB reverse on loopback. Reject browser-originated requests.
        return (
            self.client_address[0] == "127.0.0.1"
            and self.headers.get("Host") == f"127.0.0.1:{self.server.server_port}"
            and self.headers.get("X-PhoneDeck") == "app"
            and not self.headers.get("Origin")
        )

    def do_GET(self):
        if not self.valid_client():
            return self.respond(403, {"error": "ZweiScreen authentication required."})
        tray.received()
        if self.path.startswith("/wallpaper/"):
            import wallpaper_sync
            try:
                state = wallpaper_sync.status(self.path[11:])
                return self.respond(200, dict(state, token=self.server.token))
            except (ValueError, OSError):
                return self.respond(400, {"error": "Wallpaper state unavailable."})
        if self.path.startswith("/art/"):
            import pc_art
            return pc_art.serve(self, self.path[5:])
        if self.path.startswith("/refresh?since="):
            params = parse_qs(self.path.partition("?")[2])
            previous = params.get("since", [""])[0]
            digest = self.headers.get("X-Phone-Layout", "")
            if digest and digest != deck_layout.phone_state().get("digest"):
                return self.respond(200, {"syncLayout": True})
            return self.respond(200, {"id": deck_layout.wait_refresh(previous)})
        if self.path == "/layout":
            try:
                with deck_layout.layout_lock:
                    digest = self.headers.get("X-Phone-Layout", "")
                    if digest and digest != deck_layout.phone_state().get("digest"):
                        return self.respond(409, {"error": "Phone layout needed."})
                    data = deck_layout.read(shortcuts_for_pc())
                    if self.headers.get("X-Layout-Sync") == "1":
                        state = deck_layout.phone_state()
                        registered, overrides = custom_apps.registry()
                        icons = dict(data.get("shortcutIcons", {}))
                        for label, target in registered.items():
                            icon = overrides.get(label) or custom_apps.default_icon(target)
                            if icon:
                                icons[label] = icon
                            else:
                                icons.pop(label, None)
                        if icons or "shortcutIcons" in data:
                            data = dict(data, shortcutIcons=icons)
                        served = deck_layout.revision(data)
                        if state.get("served") != served:
                            state["served"] = served
                            deck_layout.write_json(deck_layout.FILE.with_name("phone-layout.json"), state)
                if self.headers.get("X-Zwei-Art") == "1":
                    import pc_art
                    data = dict(data, art=pc_art.manifest())
                return self.respond(200, data)
            except (OSError, ValueError, RecursionError):
                return self.respond(503, {"error": "Cannot read deck layout."})
        if self.path in ("/connection", "/connection?radios=1"):
            shortcuts = []
            try:
                registered, overrides = custom_apps.registry()
            except (OSError, ValueError):
                registered, overrides = {}, {}
            for label, command in {**custom_apps.commands(registered), **apps}.items():
                shortcut = {
                    "label": label,
                    "website": custom_apps.website(registered.get(label, "")),
                    "icon": overrides.get(label) or custom_apps.default_icon(registered.get(label, "")),
                    "available": bool(command) or desktop_radios.available(label),
                    "picker": desktop_devices.picker(label),
                    "settingsAvailable": bool(radio_settings.get(label)),
                }
                if self.path == "/connection?radios=1" and label in radio_settings:
                    shortcut["enabled"] = desktop_radios.read_state(label)
                shortcuts.append(shortcut)
            return self.respond(200, {
                "token": self.server.token,
                "platform": sys.platform,
                "mouse": self.server.mouse.error,
                "shortcuts": shortcuts,
            })
        if self.path == "/processes":
            try:
                return self.respond(200, self.server.processes.sample())
            except OSError:
                return self.respond(503, {"error": "Process readings unavailable."})
        if self.path == "/metrics":
            try:
                return self.respond(200, self.server.metrics.sample())
            except OSError:
                return self.respond(503, {"error": "System readings unavailable."})
        if self.path == "/brightness":
            try:
                return self.respond(200, backlight.state())
            except OSError as error:
                return self.respond(503, {"error": str(error)})
        if self.path == "/monitor":
            try:
                return self.respond(200, self.server.monitor.state())
            except MonitorError as error:
                return self.respond(503, {"error": str(error)})
        if self.path == "/media":
            try:
                return self.respond(200, desktop_media.state())
            except desktop_media.MediaError as error:
                return self.respond(503, {"error": str(error)})
        if self.path.startswith("/media/"):
            path = urlsplit(self.path)
            query = parse_qs(path.query)
            if path.path == "/media/events":
                try:
                    return self.respond(200, self.server.playback.wait(query.get("since", [""])[0]))
                except desktop_media.MediaError as error:
                    return self.respond(503, {"error": str(error)})
                except (BrokenPipeError, ConnectionResetError):
                    return  # The phone may leave Music while the request waits for an event.
            if path.path in ("/media/lyrics", "/media/lyrics/palette"):
                track = query.get("track", [""])[0]
                try:
                    return self.respond(200, self.server.playback.track_lyrics(track, palette=path.path.endswith("/palette")))
                except (BrokenPipeError, ConnectionResetError):
                    return
        self.respond(404, {"error": "Unknown endpoint."})

    def do_POST(self):
        if not self.valid_client():
            return self.respond(403, {"error": "ZweiScreen authentication required."})
        if self.path not in ("/phone-layout", "/clock-color", "/wallpaper", "/launch", "/media", "/brightness", "/monitor", "/mouse", "/processes/end", "/processes/kill", "/devices"):
            return self.respond(404, {"error": "Unknown endpoint."})
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= (1024 * 1024 if self.path in ("/processes/end", "/wallpaper", "/phone-layout") else 2048):
                raise ValueError
            fields = parse_qs(self.rfile.read(length).decode("ascii"))
        except ValueError:
            return self.respond(400, {"error": "Invalid form."})
        if fields.get("token") != [self.server.token]:
            return self.respond(403, {"error": "The desktop bridge restarted. Try again."})
        if self.path == "/brightness":
            try:
                [value] = fields.get("value", [])
                return self.respond(200, backlight.state(float(value)))
            except ValueError:
                return self.respond(400, {"error": "Invalid PC brightness."})
            except OSError as error:
                return self.respond(503, {"error": str(error)})
        if self.path == "/phone-layout":
            import wallpaper_sync
            try:
                [raw] = fields.get("layout", [])
                with deck_layout.layout_lock:
                    changed = deck_layout.receive_phone(raw, shortcuts_for_pc())
                if changed:
                    wallpaper_sync.notify_editor()
                return self.respond(200, {})
            except (ValueError, TypeError, KeyError, AttributeError, RecursionError, OSError):
                return self.respond(400, {"error": "Cannot import phone layout."})
        if self.path == "/clock-color":
            import wallpaper_sync
            try:
                [color] = fields.get("color", [])
                if not deck_layout.RGB.fullmatch(color):
                    raise ValueError
                with deck_layout.layout_lock:
                    choices = shortcuts_for_pc()
                    data = dict(deck_layout.read(choices))
                    data["clock"] = {**data.get("clock", {}), "color": color.lower()}
                    deck_layout.save(data, choices)
                wallpaper_sync.notify_editor()
                return self.respond(200, {})
            except (ValueError, OSError):
                return self.respond(400, {"error": "Cannot save clock color."})
        if self.path == "/wallpaper":
            import wallpaper_sync
            try:
                wallpaper_sync.publish(fields.get("id", [""])[0], fields.get("still", [""])[0])
                return self.respond(200, {})
            except (ValueError, OSError):
                return self.respond(400, {"error": "Cannot save wallpaper preview."})
        if self.path == "/devices":
            try:
                return self.respond(200, desktop_devices.command(fields))
            except ValueError:
                return self.respond(400, {"error": "Invalid device request or Wi-Fi password."})
            except desktop_devices.DeviceError as error:
                return self.respond(503, {"error": str(error)})
        if self.path == "/mouse":
            try:
                self.server.mouse.command(fields)
            except ValueError:
                return self.respond(400, {"error": "Invalid mouse input."})
            except MouseError as error:
                return self.respond(503, {"error": str(error)})
            return self.respond_mouse()
        if self.path == "/monitor":
            try:
                [action] = fields.get("action", [])
                [value] = fields.get("value", [])
                return self.respond(200, self.server.monitor.command(action, value))
            except ValueError:
                return self.respond(400, {"error": "Invalid monitor command."})
            except MonitorConflict as error:
                return self.respond(409, {"error": str(error)})
            except MonitorError as error:
                return self.respond(503, {"error": str(error)})
        if self.path in ("/processes/end", "/processes/kill"):
            try:
                targets = fields.get("target", [])
                force = self.path == "/processes/kill"
                if force and len(targets) != 1:
                    raise ValueError
                result = self.server.processes.end(fields.get("group", [""])[0], targets, force=force)
            except ValueError:
                return self.respond(400, {"error": "Invalid process selection."})
            return self.respond(200, result)
        if self.path == "/media":
            try:
                desktop_media.command(fields)
            except ValueError:
                return self.respond(400, {"error": "Invalid media command."})
            except desktop_media.MediaError as error:
                return self.respond(503, {"error": str(error)})
            self.server.playback.invalidate()
            return self.respond(200, {})

        label = fields.get("app", [""])[0]
        action = fields.get("action", ["open"])
        if action == ["settings"]:
            command = radio_settings.get(label)
            if not command:
                return self.respond(400, {"error": "Settings shortcut unavailable."})
        elif action != ["open"]:
            return self.respond(400, {"error": "Invalid shortcut action."})
        elif label in radio_settings:
            try:
                enabled = desktop_radios.toggle(label)
            except desktop_radios.RadioError as error:
                return self.respond(503, {"error": str(error)})
            return self.respond(200, {
                "message": f"{label} turned {'on' if enabled else 'off'}.",
                "enabled": enabled,
            })
        else:
            command = shortcuts_for_pc().get(label)
        if not command:
            return self.respond(400, {"error": "Shortcut unavailable."})
        try:
            if callable(command):
                message = command() or f"Launch requested for {label}."
            elif label == "Files" and sys.platform == "linux":
                # Confirm handoff to the desktop directory handler before reporting success.
                subprocess.run(command, stdin=subprocess.DEVNULL, check=True, timeout=6)
                message = "Opened the default file manager."
            elif label == "Screen Off":
                subprocess.run(command, stdin=subprocess.DEVNULL, check=True, timeout=5)
                message = "Screen blanking requested. Press Shift on the PC to wake it."
            else:
                subprocess.Popen(command, stdin=subprocess.DEVNULL)
                message = f"Opening {label} settings." if action == ["settings"] else f"Launch requested for {label}."
        except (OSError, subprocess.SubprocessError) as error:
            print(error, file=sys.stderr)
            return self.respond(503, {"error": f"Could not launch {label}. Check the desktop terminal."})
        return self.respond(200, {"message": message})


def serve_desktop(bridge, editor_port=8766):
    """Wait for either loopback endpoint without a polling loop or second process."""
    from editor import Editor
    with ExitStack() as stack:
        selector = stack.enter_context(selectors.DefaultSelector())
        selector.register(bridge, selectors.EVENT_READ)
        try:
            web = stack.enter_context(ThreadingHTTPServer(("127.0.0.1", editor_port), Editor))
        except OSError as error:
            print(f"Editor unavailable on port {editor_port}: {error}", file=sys.stderr)
        else:
            selector.register(web, selectors.EVENT_READ)
            print(f"ZweiScreen editor at http://127.0.0.1:{web.server_port}/", flush=True)
        app = Path(__file__).resolve().parent
        managed = (app / "manifest.json").is_file()
        if managed:
            running = app.parent / "running"
            running.write_text(str(os.getpid()))
            bridge.lifecycle.callback(running.unlink, missing_ok=True)
            tray.start()
        while not managed or not (app.parent / "stop").exists():
            for ready, _ in selector.select(1 if managed else None):
                server = ready.fileobj
                server.timeout = 0
                server.handle_request()


def main():
    if sys.platform == "win32" and sys.stderr is None:
        # pythonw has no console. HTTPServer writes request diagnostics to stderr.
        sys.stderr = sys.stdout = open(os.devnull, "w")
    if sys.platform == "linux":
        # Linux process monitors read the main thread's comm name.
        from ctypes import CDLL
        import signal
        signal.signal(signal.SIGTERM, signal.default_int_handler)
        pr_set_name = 15
        CDLL(None).prctl(pr_set_name, b"ZweiScreen", 0, 0, 0)

    parser = argparse.ArgumentParser()
    parser.add_argument("--usb", action="store_true", help="Use USB only and disable Wi-Fi.")
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()

    with ExitStack() as stack:
        if sys.platform == "win32":
            stack.callback(runtime.close)
        lifecycle = stack.enter_context(ExitStack())
        server = stack.enter_context(ThreadingHTTPServer(("127.0.0.1", args.port), Panel))
        server.lifecycle = lifecycle
        mouse = stack.enter_context(closing(Mouse()))
        server.processes = Processes()
        server.metrics = pc_metrics.Metrics()
        server.monitor = Monitor()
        server.mouse = mouse
        server.playback = stack.enter_context(closing(PlaybackFeed()))
        server.token = secrets.token_hex(32)
        print(f"ZweiScreen USB listening on 127.0.0.1:{server.server_port}.", flush=True)
        stack.enter_context(maintain_connection(server, automatic=not args.usb))
        serve_desktop(server)


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        pass
    except (OSError, subprocess.CalledProcessError) as error:
        sys.exit(str(error))
