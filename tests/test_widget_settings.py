import copy
import unittest

import deck_layout as layout


class WidgetSettingsTest(unittest.TestCase):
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

    def test_music_faces(self):
        for tile in self.page["tiles"]:
            del tile["crops"]
        a,b = self.page["tiles"]
        a.update(action="Now playing", musicFace="case")
        b.update(action="Open Music", musicFace="vinyl")
        self.assertEqual(layout.validate(self.data, {}), self.data)
        a.update(musicFace="cover")
        layout.validate(self.data, {})
        for change in (dict(action="Media"), dict(action="Open Music", musicFace="bogus")):
            a.update(change)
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
