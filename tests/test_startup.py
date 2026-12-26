import os
import sys
import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import Mock, patch
from subprocess import TimeoutExpired

import startup


class StartupTests(unittest.TestCase):
    def test_systemd_install_update_remove(self):
        with tempfile.TemporaryDirectory() as tmp, patch.dict(os.environ, XDG_CONFIG_HOME=tmp), \
                patch.object(os, "geteuid", return_value=1000, create=True), \
                patch("startup.shutil.which", return_value="/opt/android tools/adb"), \
                patch("startup.subprocess.run") as run:
            unit = Path(tmp) / "systemd/user/zweiscreen.service"
            startup.linux(False)
            original = unit.read_text()
            self.assertIn(startup.quote("PATH=" + str(Path("/opt/android tools")) + ":")[:-1], original)
            self.assertIn(startup.quote(startup.SCRIPT), original)
            self.assertIn("Restart=on-failure", original)
            startup.linux(False)
            self.assertEqual(unit.read_text(), original)
            run.assert_any_call(["systemctl", "--user", "restart", startup.UNIT], check=True)
            startup.linux(True)
            self.assertFalse(unit.exists())
            run.assert_any_call(["systemctl", "--user", "disable", "--now", startup.UNIT], check=True)

    def test_windows_startup_link_and_removal(self):
        shell = Mock()
        client = SimpleNamespace(Dispatch=Mock(return_value=shell))
        modules = {"win32com": SimpleNamespace(client=client), "win32com.client": client,
                   "psutil": SimpleNamespace(process_iter=lambda fields: [])}
        with tempfile.TemporaryDirectory() as tmp, patch.dict(sys.modules, modules), \
                patch.object(sys, "executable", str(Path(tmp) / "python.exe")), \
                patch("startup.subprocess.Popen") as launch:
            shell.SpecialFolders.return_value = tmp
            link = Path(tmp) / "ZweiScreen.lnk"
            pythonw = Path(tmp) / "pythonw.exe"
            pythonw.touch()
            launch.return_value.wait.side_effect = TimeoutExpired("pythonw", 2)
            startup.windows(False)
            shell.SpecialFolders.assert_called_once_with("Startup")
            shell.CreateShortcut.assert_called_once_with(str(link))
            shortcut = shell.CreateShortcut.return_value
            self.assertEqual(shortcut.TargetPath, str(pythonw))
            self.assertEqual(shortcut.Arguments, f'"{startup.SCRIPT}"')
            shortcut.Save.assert_called_once()
            launch.assert_called_once_with([str(pythonw), str(startup.SCRIPT)], cwd=startup.ROOT)
            link.touch()
            startup.windows(True)
            self.assertFalse(link.exists())
