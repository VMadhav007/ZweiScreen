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
                    self.assertEqual(call(editor, headers, example())[0], 200)
                    self.assertEqual(call(editor, headers, {})[0], 400)
                    self.assertEqual(call(bridge, headers)[0], 403)
                    self.assertEqual(call(bridge, {"X-PhoneDeck":"app"}), (200, example()))
                finally:
                    editor.shutdown()
                    bridge.shutdown()
