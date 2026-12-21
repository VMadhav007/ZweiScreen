import hashlib
import io
import json
import subprocess
import sys
import tempfile
import unittest
from contextlib import ExitStack
from http.client import HTTPConnection
from pathlib import Path
from threading import Thread
from unittest.mock import patch

import deck_layout
import pc_art
from editor import Editor
from zweiscreen import Panel, ThreadingHTTPServer

# Tiny GIF, so the transfer tests also run from a standalone bridge zip.
GIF = bytes.fromhex("47494638396101000100800000000000ffffff2c000000000100010000020144003b")


class ArtTests(unittest.TestCase):
    def setUp(self):
        stack = ExitStack()
        self.addCleanup(stack.close)
        tmp = Path(stack.enter_context(tempfile.TemporaryDirectory()))
        stack.enter_context(patch.object(pc_art, "ROOT", tmp / "art"))
        stack.enter_context(patch.object(deck_layout, "FILE", tmp / "layout.json"))

    def test_format_and_interrupted_upload(self):
        for buf, mime in [(b"\xff\xd8\xff","image/jpeg"), (b"\x89PNG\r\n\x1a\n","image/png"),
                          (GIF,"image/gif"), (b"RIFF0000WEBP","image/webp"),
                          (b"0000ftypisom","video/mp4")]:
            self.assertEqual(pc_art.media_type(buf), mime)
        for buf, length in [(GIF,len(GIF)+1),(GIF,pc_art.LIMIT+1),(b"bad",3),(b"",0)]:
            with self.assertRaises(ValueError):
                pc_art.upload(io.BytesIO(buf),length,"bad")
        self.assertEqual(list(pc_art.ROOT.iterdir()),[])

    def test_large_upload_uses_bounded_reads(self):
        class Reader(io.BytesIO):
            def read(self,n=-1):
                assert 0 < n <= pc_art.BLOCK
                return super().read(n)
        body = b"0000ftypmp42" + bytes(pc_art.BLOCK*4)
        item = pc_art.upload(Reader(body),len(body),"../video|bad.mp4")
        self.assertNotIn("/",item["name"])
        self.assertNotIn("|",item["name"])
        self.assertEqual(item["id"],hashlib.sha256(body).hexdigest())

    def test_editor_to_phone(self):
        with ExitStack() as stack:
            def server(cls):
                s = stack.enter_context(ThreadingHTTPServer(("127.0.0.1",0),cls))
                Thread(target=s.serve_forever,daemon=True).start()
                stack.callback(s.shutdown)
                return s
            editor, bridge = server(Editor),server(Panel)
            def call(s,path,headers,body=None,status=200):
                c = HTTPConnection(*s.server_address,timeout=5)
                try:
                    c.request("POST" if body is not None else "GET",path,body,headers)
                    r = c.getresponse()
                    data = r.read()
                    self.assertEqual(r.status,status,data[:100])
                    return json.loads(data) if r.getheader("Content-Type").startswith("application/json") else data
                finally:
                    c.close()
            web = {"X-Zwei-Editor":"1","Origin":f"http://127.0.0.1:{editor.server_port}"}
            upload = {**web,"X-Art-Name":"My%20File.gif","X-Art-Kind":"both","X-Art-Select":"1"}
            call(editor,"/art",{**upload,"Origin":"https://example.org"},GIF,403)
            data = call(editor,"/art",upload,GIF)
            item = data["items"][0]
            self.assertEqual(item["name"],"My File.gif")
            self.assertEqual(set(item["targets"]),{"background","media"})
            self.assertEqual(call(editor,"/art",{**upload,"X-Art-Select":"0"},GIF),data)
            self.assertEqual(len(list(pc_art.ROOT.iterdir())),2)
            phone = {"X-PhoneDeck":"app","X-Zwei-Art":"1"}
            self.assertNotIn("art",call(bridge,"/layout",{"X-PhoneDeck":"app"}))
            self.assertEqual(call(bridge,"/layout",phone)["art"],data)
            key = item["id"]
            call(bridge,"/art/"+key,web,status=403)
            call(bridge,"/art/../index.json",phone,status=404)
            self.assertEqual(call(bridge,"/art/"+key,phone),GIF)
            self.assertEqual(call(editor,"/preview/"+key,{"Sec-Fetch-Site":"same-origin"}),GIF)
            plain = call(editor,"/art",web,b'{"op":"plain"}')
            self.assertEqual(plain["active"]["background"]["id"],"")
            self.assertEqual(plain["active"]["media"]["id"],key)
            selected = call(editor,"/art",web,json.dumps(dict(op="select",id=key,kind="background")))
            self.assertNotEqual(selected["active"]["background"],data["active"]["background"])
            removed = call(editor,"/art",web,json.dumps(dict(op="remove",id=key)))
            self.assertEqual(removed,{"items":[],"active":{}})
            call(bridge,"/art/"+key,phone,status=404)

    def test_lazy_platform_imports(self):
        subprocess.run([sys.executable,"-c","""
import sys, editor
assert 'pc_art' not in sys.modules
assert 'zweiscreen' not in sys.modules
import pc_art
if sys.platform == 'win32':
    assert 'linux_shortcuts' not in sys.modules and 'gi' not in sys.modules
else:
    assert 'windows_backend' not in sys.modules
"""],check=True)

    @unittest.skipUnless(sys.platform == "linux", "Simulated Windows branch")
    def test_windows_editor_isolation(self):
        subprocess.run([sys.executable,"-c","""
import asyncio, ctypes, http.server, shutil, sys
shutil.which = lambda name: None
sys.platform = 'win32'
import editor, pc_art
assert 'linux_shortcuts' not in sys.modules
assert 'gi' not in sys.modules and 'winrt' not in sys.modules
assert 'zweiscreen' not in sys.modules
"""],check=True)
