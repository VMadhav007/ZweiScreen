import base64
import json
import tempfile
import unittest
from contextlib import ExitStack
from http.client import HTTPConnection
from pathlib import Path
from threading import Thread
from unittest.mock import patch
from urllib.parse import urlencode

import deck_layout
import editor
import pc_art
import wallpaper_sync as sync
from zweiscreen import Panel, ThreadingHTTPServer


class WallpaperEvents(unittest.TestCase):
    def setUp(self):
        stack = ExitStack()
        self.addCleanup(stack.close)
        root = Path(stack.enter_context(tempfile.TemporaryDirectory()))
        stack.enter_context(patch.object(deck_layout, "FILE", root / "layout.json"))
        stack.enter_context(patch.object(sync, "STATE", root / "state.json"))
        stack.enter_context(patch.object(pc_art, "ROOT", root))
        def start(handler):
            server = stack.enter_context(ThreadingHTTPServer(("127.0.0.1", 0), handler))
            server.token = "test"
            Thread(target=server.serve_forever, daemon=True).start()
            stack.callback(server.shutdown)
            return server
        self.usb = start(Panel)
        self.web = start(editor.Editor)
        stack.enter_context(patch.object(sync, "EDITOR_PORT", self.web.server_port))

    def call(self, path, body=None, web=False, code=200):
        server = self.web if web else self.usb
        headers = {"Sec-Fetch-Site":"same-origin"} if web else {"X-PhoneDeck":"app"}
        c = HTTPConnection(*server.server_address, timeout=4)
        try:
            c.request("GET" if body is None else "POST", path, urlencode(body) if body else None, headers)
            response = c.getresponse()
            data = response.read()
            self.assertEqual(response.status,code,data[:100])
            return data if response.getheader("Content-Type").startswith("image/") else json.loads(data)
        finally:
            c.close()

    def test_phone_clock_color(self):
        data = dict(deck_layout.DEFAULT, clock=dict(color="#ffaabb", face="Flip",
                    brightness=70, seconds=False, military=True))
        deck_layout.save(data, {})
        self.call("/clock-color", dict(token="bad", color="#ffffff"), code=403)
        self.call("/clock-color", dict(token="test", color="#abc"), code=400)
        self.assertEqual(deck_layout.read({}), data)
        self.call("/clock-color", dict(token="test", color="#AABBCC"))
        data["clock"]["color"] = "#aabbcc"
        self.assertEqual(deck_layout.read({}), data)

    def test_change_notifications_and_reuse(self):
        c = HTTPConnection(*self.web.server_address, timeout=4)
        self.addCleanup(c.close)
        c.request("GET","/wallpaper/events",headers={"Sec-Fetch-Site":"same-origin"})
        events = c.getresponse()
        self.addCleanup(events.close)
        def receive():
            line = events.readline()
            self.assertEqual(events.readline(),b"\n")
            return json.loads(line.removeprefix(b"data: "))
        self.assertEqual(receive(),{})
        key = "b"*64
        self.assertTrue(self.call("/wallpaper/"+key)["needsStill"])
        image = b"\xff\xd8\xfftest\xff\xd9"
        self.call("/wallpaper",dict(token="test",id=key,still=base64.b64encode(image).decode()))
        event = receive()
        self.assertNotIn("jpeg",event)
        self.assertTrue(self.call("/wallpaper/"+key)["current"])
        url = "/wallpaper/"+event["revision"]
        self.assertEqual(self.call(url,web=True),image)
        desktop = "c"*64
        (pc_art.ROOT/desktop).write_bytes(image)
        self.assertFalse(self.call("/wallpaper/"+desktop)["needsStill"])
        self.call("/wallpaper",dict(token="test",id=desktop))
        self.assertEqual(receive()["mime"],"image/jpeg")
        self.call(url,web=True,code=404)
        self.call("/wallpaper",dict(token="test",id="plain"))
        self.assertEqual(receive()["source"],"plain")
        self.assertNotIn("jpeg",sync.read())

    def test_rejected_messages(self):
        self.call("/wallpaper",dict(token="wrong",id="plain"),code=403)
        self.call("/wallpaper",dict(token="test",id="../abc"),code=400)
        self.call("/wallpaper",dict(token="test",id="c"*64,still="bad"),code=400)
        self.assertEqual(sync.read(),{})
