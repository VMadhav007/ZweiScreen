import tempfile
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

import backlight
import deck_layout


class ControlTests(unittest.TestCase):
    def test_sliders_require_rectangles(self):
        for action in ("PC volume", "PC brightness", "Lyrics"):
            tile = dict(action=action, x=0, y=0, w=1, h=1, label="", color="Dock")
            data = dict(version=1, pages=[dict(type="Grid", visible=True, name="Home", tiles=[tile])])
            if action == "Lyrics":
                deck_layout.validate(data, {})
                continue
            with self.assertRaises(ValueError):
                deck_layout.validate(data, {})
            for w, h in [(1, 3), (2, 1), (.5, 1)]:
                tile.update(w=w, h=h)
                deck_layout.validate(data, {})

    def test_reject_invalid_levels(self):
        for value in [-.1, 1.1, float("nan"), float("inf")]:
            with self.assertRaises(ValueError):
                backlight.state(value)

    @patch("backlight.time.sleep")
    def test_windows_missing_result_requires_readback(self, sleep):
        client = Mock()
        wmi = client.GetObject.return_value
        panel = Mock(Active=True, InstanceName="panel", CurrentBrightness=79)
        control = Mock(InstanceName="panel")
        control.ExecMethod_.return_value = None
        updated = Mock(Active=True, InstanceName="panel", CurrentBrightness=80)
        with patch.dict("sys.modules", {"win32com": Mock(client=client), "win32com.client": client}):
            wmi.ExecQuery.side_effect = [[panel], [control], [panel], [updated]]
            self.assertEqual(backlight._windows_level(.8), .8)
            control.ExecMethod_.assert_called_once()
            sleep.assert_called_once()
            wmi.ExecQuery.side_effect = lambda query: [control] if "Methods" in query else [panel]
            with self.assertRaisesRegex(OSError, "could not be confirmed"):
                backlight._windows_level(.8)
            control.ExecMethod_.return_value = Mock()
            control.ExecMethod_.return_value.Properties_.Item.return_value.Value = 1
            with self.assertRaisesRegex(OSError, "WMI status 1"):
                backlight._windows_level(.8)

    @patch("backlight.subprocess.run")
    def test_linux_panel(self, run):
        with tempfile.TemporaryDirectory() as root:
            path = Path(root) / "intel_backlight"
            path.mkdir()
            (path / "max_brightness").write_text("500")
            (path / "brightness").write_text("125")
            self.assertEqual(.25, backlight.linux_level(root=Path(root)))
            run.assert_not_called()
            for level, expected in [(0, "1"), (.5, "250"), (1, "500")]:
                backlight.linux_level(level, Path(root))
                self.assertEqual(["backlight", "intel_backlight", expected], run.call_args.args[0][-3:])
