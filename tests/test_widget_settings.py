import copy
import re
import unittest

import deck_layout as layout


class WidgetSettingsTest(unittest.TestCase):
    def test_compose_icon_commands(self):
        # Compose reads adjacent SVG arc flags as one number. Check every group,
        # including repeated arcs without a second command letter.
        arity = dict(M=2, L=2, H=1, V=1, C=6, S=4, Q=4, T=2, A=7, Z=1)
        for key, path in layout.NAV_ICONS.items():
            for command, args in re.findall(r"([a-zA-Z])([^a-zA-Z]*)", path):
                numbers = re.findall(r"[-+]?(?:\d*\.\d+|\d+\.?\d*)", args)
                self.assertEqual(len(numbers) % arity[command.upper()], 0, key)
                if command.upper() == "A":
                    for flag in numbers[3::7] + numbers[4::7]:
                        self.assertIn(flag, ("0", "1"), key)

    def setUp(self):
        tile = dict(x=0,y=0,w=2,h=2,action="Media",label="",color="Dock",radius=50,
                    border=3,borderColor="#faeeaa",widgetId="legacy_0_0",
                    crops={"a"*64:dict(x=.2,y=.3,zoom=2,revision="a"*32)})
        other = copy.deepcopy(tile)
        other.update(x=2,widgetId="f"*32)
        other["crops"]["a"*64]["zoom"] = 3
        self.page = dict(name="Grid",type="Grid",visible=True,navIcon="Bloom",tiles=[tile,other])
        self.data = dict(version=1,pages=[self.page])

    def test_independent_widget_crops(self):
        saved = layout.validate(self.data,{})
        self.assertEqual([t["crops"]["a"*64]["zoom"] for t in saved["pages"][0]["tiles"]],[2,3])
        self.assertNotIn("mediaCrops",saved)

    def test_precompiled_cassettes(self):
        from pathlib import Path
        from PIL import Image
        assets = Path(__file__).resolve().parents[1] / "mobile-native/app/src/main/res/drawable-nodpi"
        self.assertEqual({p.stem for p in assets.glob("cassette_*")}, set(layout.CASSETTES))
        for face in layout.CASSETTES:
            with self.subTest(face=face), Image.open(assets / (face + ".webp")) as shell:
                alpha = shell.getchannel("A")
                self.assertEqual(alpha.getpixel((0, 0)), 0)
                self.assertEqual(alpha.getpixel((shell.width // 2, shell.height // 6)), 0)
                self.assertEqual(alpha.getpixel((shell.width // 2, shell.height * 9 // 10)), 255)
                self.assertFalse((assets / (face + ".png")).exists())

    def test_music_faces(self):
        for tile in self.page["tiles"]:
            del tile["crops"]
        a,b = self.page["tiles"]
        a.update(action="Now playing", musicFace="case")
        b.update(action="Open Music", musicFace="vinyl")
        self.assertEqual(layout.validate(self.data, {}), self.data)
        for face in layout.CASSETTES:
            a.update(musicFace=face)
            self.assertEqual(layout.validate(self.data, {}), self.data)
        a.update(musicFace="cover")
        layout.validate(self.data, {})
        for change in (dict(action="Media"), dict(action="Open Music", musicFace="bogus")):
            a.update(change)
            with self.assertRaises(ValueError):
                layout.validate(self.data, {})

    def test_calendar_faces_and_spin(self):
        a,b = self.page["tiles"]
        for tile in (a,b):
            del tile["crops"]
        b.update(action="Now playing", musicFace="spin")
        for action in ("Date", "Time"):
            for face in ("classic", "blocks", "circuit", "blue", "orbit", "coral", "weekday"):
                a.update(action=action, calendarFace=face)
                layout.validate(self.data, {})
        a["calendarFace"]="bogus"
        with self.assertRaises(ValueError):
            layout.validate(self.data, {})

    def test_slider_steps(self):
        for percent in range(101):
            self.page["tiles"][0].update(radius=percent/2, border=percent*12/100)
            layout.validate(self.data, {})

    def test_invalid_settings(self):
        for field,value in [("radius",51),("border",True),("border",-1),("borderColor","red"),
                            ("widgetId","f"*32),("crops",{"bad":{}})]:
            with self.subTest(field=field):
                d=copy.deepcopy(self.data)
                d["pages"][0]["tiles"][0][field]=value
                with self.assertRaises(ValueError):
                    layout.validate(d,{})
        self.page["navIcon"]="unknown"
        with self.assertRaises(ValueError):
            layout.validate(self.data,{})
