import copy
import http.client
import json
import tempfile
import threading
import unittest
from pathlib import Path
from unittest.mock import patch

import deck_layout as layout
from editor import Editor
from zweiscreen import Panel, ThreadingHTTPServer


def example():
    data = copy.deepcopy(layout.DEFAULT)
    data["pages"].insert(0, {"name": "Desk", "type": "Grid", "visible": True, "tiles": [
        dict(x=0, y=0, w=2, h=2, action="Time", label="", color="Blue")
    ]})
    return data


class LayoutTests(unittest.TestCase):
    def test_switch_desktops_and_preserve_pending_edits(self):
        phone = example()
        phone["pages"][0]["tiles"][0]["action"] = "Windows app"
        phone["shortcutIcons"] = {"Windows app": "Star"}
        with tempfile.TemporaryDirectory() as tmp, patch.object(layout, "FILE", Path(tmp)/"layout.json"):
            self.assertTrue(layout.receive_phone(json.dumps(phone), {}))
            self.assertEqual(phone, layout.read({}))
            edited = copy.deepcopy(phone)
            edited["pages"][0]["name"] = "Linux"
            layout.save(edited, {})
            self.assertFalse(layout.receive_phone(json.dumps(phone), {}))
            self.assertEqual(edited, layout.read({}))
            state = layout.phone_state()
            state["served"] = layout.revision(edited)
            layout.write_json(layout.FILE.with_name("phone-layout.json"), state)
            newer = copy.deepcopy(edited)
            newer["pages"][0]["name"] = "Pending"
            layout.save(newer, {})
            self.assertFalse(layout.receive_phone(json.dumps(edited), {}))
            self.assertEqual(newer, layout.read({}))

    def test_phone_handshake_and_stale_editor(self):
        from urllib.parse import urlencode
        with tempfile.TemporaryDirectory() as tmp, patch.object(layout, "FILE", Path(tmp)/"layout.json"):
            with ThreadingHTTPServer(("127.0.0.1", 0), Editor) as editor, ThreadingHTTPServer(("127.0.0.1", 0), Panel) as bridge:
                bridge.token = "test-token"
                for server in (editor, bridge):
                    threading.Thread(target=server.serve_forever, daemon=True).start()
                def call(server, path, headers, body=None):
                    conn = http.client.HTTPConnection("127.0.0.1", server.server_port, timeout=3)
                    try:
                        conn.request("GET" if body is None else "POST", path, body, headers)
                        response = conn.getresponse()
                        return response.status, response.getheader("X-Layout-Revision"), json.loads(response.read())
                    finally:
                        conn.close()
                try:
                    phone = example()
                    headers = {"X-PhoneDeck": "app", "X-Phone-Layout": "unknown"}
                    web = {"X-Zwei-Editor": "1", "Origin": f"http://127.0.0.1:{editor.server_port}"}
                    _, stale, _ = call(editor, "/layout", web)
                    self.assertTrue(call(bridge, "/refresh?since=", headers)[2]["syncLayout"])
                    self.assertEqual(409, call(bridge, "/layout", headers)[0])
                    with patch("wallpaper_sync.notify_editor"):
                        status, _, _ = call(bridge, "/phone-layout", headers,
                                            urlencode({"layout": json.dumps(phone), "token": bridge.token}))
                    self.assertEqual(200, status)
                    self.assertEqual(phone, call(editor, "/phone-layout", web)[2]["layout"])
                    self.assertEqual(409, call(editor, "/layout", {**web, "X-Layout-Revision": stale},
                                               json.dumps(layout.DEFAULT))[0])
                    self.assertEqual(phone, layout.read({}))
                finally:
                    bridge.shutdown()
                    editor.shutdown()

    def test_validation(self):
        for change in (dict(x=-1), dict(w=9), dict(h=5), dict(rotation=True), dict(rotation=45), dict(h=0), dict(y=True),
                       dict(action="arbitrary command"), dict(color="invalid")):
            data = example()
            data["pages"][0]["tiles"][0].update(change)
            with self.assertRaises(ValueError):
                layout.validate(data, {})
        data = example()
        tiles = data["pages"][0]["tiles"]
        tiles.append(dict(tiles[0], x=1))
        with self.assertRaises(ValueError):
            layout.validate(data, {})
        with self.assertRaises(ValueError):
            layout.validate({"version": 1, "pages": []}, {})

    def test_widget_backgrounds(self):
        data = example()
        tile = data["pages"][0]["tiles"][0]
        tile.update(w=2, h=1)
        for name in ("default", "gingham", *layout.WIDGET_WALLPAPERS):
            for action in ("CPU", "PC brightness", "PC volume", "Playback slider", "Bluetooth", "Wi-Fi"):
                tile.update(action=action, widgetBackground=name)
                layout.validate(data, {"Bluetooth": True, "Wi-Fi": True})
        for action in layout.FIXED_BACKGROUNDS:
            tile.update(action=action)
            with self.assertRaises(ValueError):
                layout.validate(data, {})
        for invalid in ("../file", "unknown", 0, None, {}):
            tile.update(action="CPU", widgetBackground=invalid)
            with self.assertRaises(ValueError):
                layout.validate(data, {})

    def test_retired_wallpaper_preserves_widget(self):
        data = example()
        tile = data["pages"][0]["tiles"][0]
        tile.update(action="Playback slider", w=3, h=1, widgetBackground="navy_stars")
        layout.validate(data, {})
        self.assertNotIn("widgetBackground", tile)
        self.assertEqual("Playback slider", tile["action"])
        tile["w"] = 1
        with self.assertRaises(ValueError):
            layout.validate(data, {})

    def test_wallpaper_brightness(self):
        for level in [0, 42, 100]:
            layout.validate(dict(example(), wallpaperBrightness=level), {})
        for level in [-1, 101, True, "42", 0.5]:
            with self.assertRaises(ValueError):
                layout.validate(dict(example(), wallpaperBrightness=level), {})

    def test_media_crops(self):
        key = "a"*64
        crop = dict(x=0, y=.7, zoom=2.5, revision="f"*32)
        layout.validate(dict(example(), mediaCrops={key: crop}), {})
        layout.validate(dict(example(), mediaCrops={key: dict(reset=True, revision="a"*32)}), {})
        for change in [dict(x=-1), dict(y=1.2), dict(zoom=0), dict(zoom=6),
                       dict(zoom=True), dict(revision=""), dict(reset=True)]:
            with self.assertRaises(ValueError):
                layout.validate(dict(example(), mediaCrops={key: {**crop, **change}}), {})

    def test_free_frames(self):
        data = example()
        tiles = data["pages"][0]["tiles"]
        tiles[0].update(x=.1, y=.05, w=1.7, h=3.95)
        tiles.append(dict(tiles[0], x=1.8, w=6.2, action=""))
        layout.validate(data, {})
        for change in (dict(x=1.79), dict(w=6.21), dict(y=.001), dict(h=.49), dict(x=False)):
            with self.subTest(change=change), self.assertRaises(ValueError):
                layout.validate(dict(data,pages=[dict(data["pages"][0],tiles=[tiles[0],dict(tiles[1],**change)])]), {})

    def test_rotated_full_grid(self):
        data = example()
        tiles = data["pages"][0]["tiles"]
        tiles[:] = [dict(tiles[0], x=i%8, y=i//8, w=1, h=1, rotation=i%4*90) for i in range(32)]
        layout.validate(data, {})

    def test_dock_widgets_and_monitor_presets(self):
        data = example()
        item = data["pages"][0]["tiles"][0]
        item.update(color="Dock", w=6, h=3)
        for action in layout.WIDGETS:
            item["action"] = action
            layout.validate(data, {})
        self.assertEqual(len(layout.PRESETS), 8)
        self.assertIn("Media", layout.WIDGETS)
        self.assertIn("Media library", layout.WIDGETS)
        for action in ["Monitor: Unknown", "Monitor: ", "Open arbitrary"]:
            item["action"] = action
            with self.assertRaises(ValueError):
                layout.validate(data, {})

    def test_dock_backgrounds_match_slots(self):
        data = example()
        dock = data["pages"][1]
        dock.update(dock=["Browser", "", "Browser"], dockBackgrounds=["flight", "default", "gingham"])
        layout.validate(data, {"Browser": True})
        for invalid in (["flight"], ["default", "default", "../file"], [None]*3, "abc"):
            dock["dockBackgrounds"] = invalid
            with self.assertRaises(ValueError):
                layout.validate(data, {"Browser": True})

    def test_custom_dock_only_accepts_known_actions(self):
        data = example()
        dock = data["pages"][1]
        dock["dock"] = ["Browser", "", "Play / Pause", "Open Clock", "Browser"]
        layout.validate(data, {"Browser": True})
        for invalid in [[], [""], ["unknown"], [None], "Browser", ["Browser"]*257]:
            dock["dock"] = invalid
            with self.assertRaises(ValueError):
                layout.validate(data, {"Browser": True})
        del dock["dock"]
        data["pages"][0]["dock"] = ["Browser"]
        with self.assertRaises(ValueError):
            layout.validate(data, {"Browser": True})

    def test_clock_and_hex_colors(self):
        data = example()
        item = data["pages"][0]["tiles"][0]
        item.update(action="Now playing", color="#C03a6F")
        for face in layout.FACES:
            data["clock"] = dict(face=face, color="#1aacff", brightness=0, military=True, seconds=False)
            layout.validate(data, {})
        for change in [dict(brightness=-1), dict(brightness=101), dict(brightness=True),
                       dict(face="unknown"), dict(seconds=1), dict(military="yes"),
                       dict(color="red"), dict(color="#ffffff00"), dict(invalid=True)]:
            with self.assertRaises(ValueError):
                layout.validate(dict(data, clock={**data["clock"], **change}), {})
        for color in ["#123", "#12345g", "#ffffff;", None, 4]:
            item["color"] = color
            with self.assertRaises(ValueError):
                layout.validate(data, {})

    def test_color_only_clock(self):
        data = example()
        data["clock"] = {"color": "#5cd1a2"}
        layout.validate(data, {})
        for clock in [{}, {"color": "blue"}, {"face": "Flip", "color": "#123456"}]:
            with self.assertRaises(ValueError):
                layout.validate(dict(data, clock=clock), {})

    def test_editor_to_usb(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(layout, "FILE", Path(tmp)/"layout.json"):
            with ThreadingHTTPServer(("127.0.0.1", 0), Editor) as editor, ThreadingHTTPServer(("127.0.0.1", 0), Panel) as bridge:
                for server in (editor, bridge):
                    threading.Thread(target=server.serve_forever, daemon=True).start()
                def call(server, headers, data=None, path="/layout"):
                    conn = http.client.HTTPConnection("127.0.0.1", server.server_port, timeout=3)
                    conn.request("GET" if data is None else "POST", path,
                                 None if data is None else json.dumps(data), headers)
                    result = conn.getresponse()
                    return result.status, json.loads(result.read())
                try:
                    headers = {"X-Zwei-Editor": "1", "Origin": f"http://127.0.0.1:{editor.server_port}"}
                    self.assertEqual(call(editor, dict(headers, Origin="https://example.org"), example())[0], 403)
                    self.assertEqual(call(editor, {**headers, "X-Validate":"1"}, example())[0], 200)
                    self.assertFalse(layout.FILE.exists())
                    self.assertEqual(call(editor, {}, {}, "/refresh")[0], 403)
                    status, signal = call(editor, headers, {}, "/refresh")
                    self.assertEqual(status, 200)
                    self.assertTrue(signal["id"])
                    self.assertEqual(call(bridge, {"X-PhoneDeck":"app"}, path="/refresh?since="), (200, signal))
                    data = example()
                    data["clock"] = dict(face="Flip", color="#ffd01c", brightness=80, military=True, seconds=True)
                    data["pages"][0]["tiles"][0].update(action="Open Music", color="#013C8A",
                                                          x=1.81, y=.68, w=2.23, h=1.67)
                    self.assertEqual(call(editor, headers, data)[0], 200)
                    self.assertEqual(call(editor, headers, {})[0], 400)
                    self.assertEqual(call(bridge, headers)[0], 403)
                    self.assertEqual(call(bridge, {"X-PhoneDeck":"app"}), (200, data))
                    data["pages"][0]["tiles"][0].update(action="CPU", widgetBackground="ripple")
                    for name in layout.WIDGET_WALLPAPERS:
                        conn = http.client.HTTPConnection("127.0.0.1", editor.server_port, timeout=3)
                        conn.request("GET", "/widget-background/" + name)
                        response = conn.getresponse()
                        self.assertEqual(response.status, 200)
                        self.assertEqual(response.read()[8:12], b"WEBP")
                        conn.close()
                    self.assertEqual(call(editor, headers, path="/widget-background/../editor.py")[0], 404)
                    data["pages"][1]["dock"] = ["Open Clock", "", "Next"]
                    data["clock"] = {"color": "#1ab4ef"}
                    self.assertEqual(call(editor, headers, data)[0], 200)
                    self.assertEqual(call(bridge, {"X-PhoneDeck":"app"}), (200, data))
                finally:
                    editor.shutdown()
                    bridge.shutdown()
