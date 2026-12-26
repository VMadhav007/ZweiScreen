import io
import json
import socket
import ssl
import tempfile
import unittest
from contextlib import ExitStack
from http.client import HTTPSConnection, HTTPConnection
from threading import Thread
from http.server import ThreadingHTTPServer
from editor import Editor
import deck_layout
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import Mock, patch

import usb
import wifi
from zweiscreen import Panel


class TransportTests(unittest.TestCase):
    def test_adb_events(self):
        def frame(lines):
            return b"%04x" % len(lines) + lines
        stream = io.BytesIO(frame(b"") + frame(b"phone unauthorized\n") +
                            frame(b"phone device usb:1-2\nemulator-5554 device\n") +
                            frame(b"10.0.0.3:5555 device\n") + frame(b"a device\nb device\n"))
        events = usb.devices(stream)
        self.assertEqual([next(events) for _ in range(5)], [None, None, "phone", None, None])
        with self.assertRaises(EOFError):
            next(events)

    def test_local_networks(self):
        for ip in ("10.26.1.8", "192.168.43.1", "172.31.0.5"):
            self.assertTrue(wifi.lan(ip))
        for ip in ("127.0.0.1", "198.51.100.1", "172.32.1.1"):
            self.assertFalse(wifi.lan(ip))

    def test_pair_once_per_phone(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(wifi, "ROOT", Path(tmp)), \
                patch("wifi.local_ip", return_value="10.0.0.3"), \
                patch("wifi.subprocess.run", return_value=Mock(stdout=b"Bundle[{paired=true}]")) as run:
            wifi.pair(["adb", "-d"], "first")
            saved = (Path(tmp) / "paired").read_text()
            wifi.pair(["adb", "-d"], "first")
            wifi.pair(["adb", "-d"], "other")
            self.assertEqual(run.call_count, 2)
            self.assertEqual(saved, (Path(tmp) / "paired").read_text())
            self.assertIn(saved.splitlines()[1].encode(), run.call_args.kwargs["input"])

    def test_usb_only(self):
        with ExitStack() as active, patch("wifi.listen") as listen, patch("wifi.pair") as pair, \
                patch("usb.subprocess.run") as run:
            bridge = SimpleNamespace(server_port=8765)
            usb.switch(active, bridge, "phone", False)
            usb.switch(active, bridge, None, False)
            self.assertEqual(run.call_args.args[0], ["adb", "-d", "reverse", "tcp:8765", "tcp:8765"])
            listen.assert_not_called()
            pair.assert_not_called()

    def test_tls_auth_discovery_and_usb_takeover(self):
        with tempfile.TemporaryDirectory() as tmp, ExitStack() as stack:
            stack.enter_context(patch.object(wifi, "ROOT", Path(tmp) / "wifi"))
            stack.enter_context(patch.object(wifi, "lan", return_value=True))
            with socket.socket() as free:
                free.bind(("127.0.0.1", 0))
                port = free.getsockname()[1]
            stack.enter_context(patch.object(wifi, "PORT", port))
            bridge = Mock(RequestHandlerClass=Panel, token="session", server_port=8765)
            bridge.metrics.sample.return_value = {"ok": True}
            active = stack.enter_context(ExitStack())
            usb.switch(active, bridge, None, True)
            path, der = wifi.identity()
            key = "1" * 64
            (wifi.ROOT / "paired").write_text("phone\n" + key)
            usb.switch(active, bridge, None, True)
            with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as udp:
                udp.settimeout(2)
                query = ("ZweiScreen/1/" + der[-24:]).encode()
                udp.sendto(query, ("127.0.0.1", port))
                self.assertEqual(udp.recv(128), query)
            stack.enter_context(patch.object(deck_layout, "FILE", Path(tmp) / "layout.json"))
            web = stack.enter_context(ThreadingHTTPServer(("127.0.0.1", 0), Editor))
            Thread(target=web.serve_forever, daemon=True).start()
            stack.callback(web.shutdown)
            layout = json.loads(json.dumps(deck_layout.DEFAULT))
            layout["clock"] = dict(face="Analog", color="#efac15", military=False, seconds=True, brightness=75)
            layout["pages"].insert(0, dict(type="Grid", name="From editor", visible=True, tiles=[
                dict(x=0, y=0, w=3, h=3, action="Media", label="", color="Dock"),
                dict(x=3, y=0, w=2, h=1, action="Monitor: Custom FPS2", label="", color="Dock"),
                dict(x=3, y=1, w=2, h=1, action="Stopwatch", label="", color="Dock"),
                dict(x=3, y=2, w=2, h=1, action="Open Music", label="", color="#F13266"),
            ]))
            editor = HTTPConnection(*web.server_address, timeout=3)
            editor.request("POST", "/layout", json.dumps(layout), {
                "Origin": f"http://127.0.0.1:{web.server_port}", "X-Zwei-Editor": "1"})
            self.assertEqual(editor.getresponse().status, 200)
            editor.close()
            ctx = ssl.create_default_context(cafile=str(path))
            with patch("socket.getaddrinfo", return_value=socket.getaddrinfo("127.0.0.1", port, type=socket.SOCK_STREAM)):
                client = HTTPSConnection("zweiscreen.invalid", port, context=ctx, timeout=3)
                self.addCleanup(client.close)
                headers = {"X-PhoneDeck": "app"}
                client.request("GET", "/metrics", headers=headers)
                response = client.getresponse()
                self.assertEqual(response.status, 403)
                response.read()
                headers["X-Zwei-Key"] = key
                client.request("GET", "/layout", headers=headers)
                self.assertEqual(json.loads(client.getresponse().read()), layout)
                for _ in range(2):
                    client.request("GET", "/metrics", headers=headers)
                    self.assertEqual(json.loads(client.getresponse().read()), {"ok": True})
                with patch("usb.subprocess.run"), patch("wifi.pair"):
                    usb.switch(active, bridge, "phone", True)
                self.assertEqual(client.sock.recv(1), b"")
            # Windows retries refused TCP connections before returning WSAECONNREFUSED.
            with self.assertRaises(ConnectionRefusedError):
                socket.create_connection(("127.0.0.1", port), 8)
