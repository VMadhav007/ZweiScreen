import json
import sys
import tempfile
import unittest
from contextlib import ExitStack
from http.client import HTTPConnection
from pathlib import Path
from threading import Thread
from types import SimpleNamespace
from unittest.mock import patch
from urllib.parse import urlencode

import custom_apps
import deck_layout
from editor import Editor
from zweiscreen import Panel, ThreadingHTTPServer


class ApplicationTests(unittest.TestCase):
    def setUp(self):
        stack = ExitStack()
        self.addCleanup(stack.close)
        tmp = Path(stack.enter_context(tempfile.TemporaryDirectory()))
        stack.enter_context(patch.object(custom_apps, "FILE", tmp / "apps.json"))
        stack.enter_context(patch.object(deck_layout, "FILE", tmp / "layout.json"))
        self.add = dict(op="add", name="My application", target=sys.executable)

    def test_registry_reuses_reads_and_tracks_replacements(self):
        deck_layout.write_json(custom_apps.FILE, {"One": sys.executable})
        with patch.object(json, "loads", wraps=json.loads) as parse:
            custom_apps.read().clear()
            self.assertEqual(custom_apps.read(), {"One": sys.executable})
            self.assertEqual(parse.call_count, 1)
            deck_layout.write_json(custom_apps.FILE, {"Two": sys.executable})
            self.assertEqual(custom_apps.read(), {"Two": sys.executable})
            self.assertEqual(parse.call_count, 2)

    def test_invalid_targets_and_reserved_names(self):
        for data in (dict(target="relative/path"), dict(target=sys.executable+" --help"),
                     dict(name="time"), dict(name="LOCK"), dict(name="   ")):
            with self.assertRaises(ValueError):
                custom_apps.update({**self.add, **data}, {"Lock": True})
        self.assertEqual(custom_apps.read(), {})

    def test_shortcut_icon_overrides_and_reset(self):
        custom_apps.update(dict(self.add, icon="Star 100"), {})
        name = self.add["name"]
        self.assertEqual(custom_apps.registry(), ({name: sys.executable}, {name: "Star 100"}))
        for invalid in ("Unknown", 1, []):
            with self.assertRaises(ValueError):
                custom_apps.update(dict(op="icon", name=name, icon=invalid), {})
        custom_apps.update(dict(op="icon", name=name, icon=""), {})
        self.assertEqual(custom_apps.registry(), ({name: sys.executable}, {}))

    def test_automatic_logos(self):
        self.assertTrue(set(custom_apps.SITE_ICONS.values()) <= deck_layout.NAV_ICONS.keys())
        for url, logo in (("https://music.youtube.com/", "YouTube Music"),
                          ("https://WWW.GitHub.com/a", "GitHub"),
                          ("https://www.youtube.com", "YouTube")):
            self.assertEqual(custom_apps.default_icon(url), "Website · " + logo)
        self.assertEqual(custom_apps.default_icon("https://notgithub.com"), "")
        self.assertEqual(custom_apps.default_icon("https://youtube.com.example.org"), "")

    def test_website_validation(self):
        for url in ("file:///etc/passwd", "javascript:alert(1)", "https://", "http://a:b@host",
                    "https://x:bad", "https://x/ a", "https://[", "https://x\\path"):
            with self.assertRaises(ValueError):
                custom_apps.update(dict(self.add, kind="website", target=url), {})
        self.assertEqual(custom_apps.read(), {})

    def test_dock_reference_protects_registered_app(self):
        custom_apps.update(self.add, {})
        name = self.add["name"]
        deck_layout.save(dict(version=1, pages=[dict(type="Dock", name="Dock",
            visible=True, tiles=[], dock=[name])]), {name: True})
        with self.assertRaises(ValueError):
            custom_apps.update(dict(op="remove", name=name), {})

    def test_editor_registration_and_phone_launch(self):
        with ThreadingHTTPServer(("127.0.0.1", 0), Editor) as editor, ThreadingHTTPServer(("127.0.0.1", 0), Panel) as bridge:
            bridge.token = "test"
            bridge.mouse = SimpleNamespace(error=None)
            for server in (editor, bridge):
                Thread(target=server.serve_forever, daemon=True).start()

            def call(server, path, data=None, origin=None):
                headers = {"X-PhoneDeck": "app"}
                if server is editor:
                    headers = {"X-Zwei-Editor":"1", "Origin":origin or f"http://127.0.0.1:{editor.server_port}"}
                body = None if data is None else json.dumps(data) if server is editor else urlencode(data)
                conn = HTTPConnection(*server.server_address, timeout=5)
                try:
                    conn.request("GET" if body is None else "POST", path, body, headers)
                    response = conn.getresponse()
                    return response.status, json.loads(response.read())
                finally:
                    conn.close()

            try:
                self.assertEqual(call(editor, "/applications", self.add, "https://example.org")[0], 403)
                self.assertEqual(call(editor, "/applications", self.add)[0], 200)
                self.assertEqual(call(editor, "/applications", self.add)[0], 400)
                name = self.add["name"]
                shortcuts = call(bridge, "/connection")[1]["shortcuts"]
                self.assertIn(name, [s["label"] for s in shortcuts if s["available"]])
                self.assertNotIn(sys.executable, json.dumps(shortcuts))
                page = dict(type="Grid", name="Desk", visible=True, tiles=[
                    dict(x=0,y=0,w=1,h=1,color="Mint",label="",action=name)])
                data = dict(version=1, pages=[page])
                self.assertEqual(call(editor,"/layout",data)[0],200)
                self.assertEqual(call(bridge,"/layout"),(200,data))
                remove = dict(op="remove",name=name)
                self.assertEqual(call(editor,"/applications",remove)[0],400)
                with patch.object(custom_apps, "launch", return_value=None) as launch:
                    self.assertEqual(call(bridge,"/launch",dict(token="test",app=sys.executable))[0],400)
                    self.assertEqual(call(bridge,"/launch",dict(token="test",app=name))[0],200)
                    launch.assert_called_once_with(sys.executable)
                self.assertEqual(call(editor,"/layout",deck_layout.DEFAULT)[0],200)
                self.assertEqual(call(editor,"/applications",remove)[0],200)
                self.assertNotIn(name,custom_apps.commands())
                url = "https://example.org/path?q=1&other=2#section"
                site = dict(op="add", kind="website", name="Site", target=url)
                self.assertEqual(call(editor, "/applications", site)[0], 200)
                connection = call(bridge, "/connection")[1]
                self.assertNotIn(url, json.dumps(connection))
                self.assertTrue(next(x for x in connection["shortcuts"] if x["label"]=="Site")["website"])
                change = dict(op="icon", name="Site", icon="Shape 66")
                self.assertEqual(call(editor, "/applications", change)[0], 200)
                self.assertEqual(call(editor, "/layout")[1]["shortcutIcons"]["Site"], "Shape 66")
                shortcuts = call(bridge, "/connection")[1]["shortcuts"]
                self.assertEqual(next(x for x in shortcuts if x["label"]=="Site")["icon"], "Shape 66")
                page["tiles"][0]["action"] = "Site"
                data["pages"].append(dict(type="Dock", name="Dock", visible=True, tiles=[], dock=["Site"]))
                self.assertEqual(call(editor, "/layout", data)[0], 200)
                self.assertEqual(call(bridge, "/layout"), (200, data))
                with patch.object(custom_apps, "launch", return_value=None) as launch:
                    self.assertEqual(call(bridge,"/launch",dict(token="test",app=url))[0],400)
                    self.assertEqual(call(bridge,"/launch",dict(token="test",app="Site"))[0],200)
                    launch.assert_called_once_with(url)
            finally:
                editor.shutdown()
                bridge.shutdown()

    @unittest.skipUnless(sys.platform == "linux", "Linux launchers")
    def test_desktop_file_with_spaces(self):
        path = custom_apps.FILE.with_name("My app.desktop")
        path.touch()
        with patch("custom_apps.shutil.which", return_value="/usr/bin/gio"), patch("custom_apps.subprocess.Popen") as run:
            custom_apps.launch(str(path))
            self.assertEqual(run.call_args.args[0], ["gio", "launch", str(path)])
