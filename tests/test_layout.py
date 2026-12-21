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
    def test_validation(self):
        for change in (dict(x=-1), dict(w=7), dict(h=0), dict(y=True),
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
            data["clock"] = dict(face=face, color="#1aacff", brightness=25, military=True, seconds=False)
            layout.validate(data, {})
        for change in [dict(brightness=24), dict(brightness=101), dict(brightness=True),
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
                def call(server, headers, data=None):
                    conn = http.client.HTTPConnection("127.0.0.1", server.server_port, timeout=3)
                    conn.request("GET" if data is None else "POST", "/layout",
                                 None if data is None else json.dumps(data), headers)
                    result = conn.getresponse()
                    return result.status, json.loads(result.read())
                try:
                    headers = {"X-Zwei-Editor": "1", "Origin": f"http://127.0.0.1:{editor.server_port}"}
                    self.assertEqual(call(editor, dict(headers, Origin="https://example.org"), example())[0], 403)
                    self.assertEqual(call(editor, {**headers, "X-Validate":"1"}, example())[0], 200)
                    self.assertFalse(layout.FILE.exists())
                    data = example()
                    data["clock"] = dict(face="Flip", color="#ffd01c", brightness=80, military=True, seconds=True)
                    data["pages"][0]["tiles"][0].update(action="Open Music", color="#013C8A")
                    self.assertEqual(call(editor, headers, data)[0], 200)
                    self.assertEqual(call(editor, headers, {})[0], 400)
                    self.assertEqual(call(bridge, headers)[0], 403)
                    self.assertEqual(call(bridge, {"X-PhoneDeck":"app"}), (200, data))
                    data["pages"][1]["dock"] = ["Open Clock", "", "Next"]
                    data["clock"] = {"color": "#1ab4ef"}
                    self.assertEqual(call(editor, headers, data)[0], 200)
                    self.assertEqual(call(bridge, {"X-PhoneDeck":"app"}), (200, data))
                finally:
                    editor.shutdown()
                    bridge.shutdown()
