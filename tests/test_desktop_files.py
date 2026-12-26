import io
import sys
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

import zweiscreen


@unittest.skipUnless(sys.platform == "linux", "Linux desktop opener")
class FilesShortcutTest(unittest.TestCase):
    def test_files_uses_the_default_directory_handler(self):
        body = b"token=test&app=Files&action=open"
        request = Mock(path="/launch", headers={"Content-Length": str(len(body))}, rfile=io.BytesIO(body))
        request.server.token = "test"
        request.valid_client.return_value = True
        command = zweiscreen.apps["Files"]
        if not command:
            self.skipTest("No desktop opener installed")
        with patch("zweiscreen.subprocess.run") as run, patch("zweiscreen.subprocess.Popen") as popen:
            zweiscreen.Panel.do_POST(request)
        request.respond.assert_called_once()
        self.assertEqual(request.respond.call_args.args[0], 200)
        popen.assert_not_called()
        run.assert_called_once()
        self.assertIn(run.call_args.args[0], [
            ["gio", "open", str(Path.home())], ["xdg-open", str(Path.home())]
        ])
