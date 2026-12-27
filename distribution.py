"""Desktop archive contract. Shared with the standalone bootstrap."""
from pathlib import Path
import hashlib
import json
import zipfile
import stat

COMMON = """backlight.py custom_apps.py deck_layout.py desktop_lyrics.py editor.py
monitor_core.py mouse_protocol.py pc_art.py playback_core.py startup.py usb.py
wallpaper_events.py wallpaper_sync.py wifi.py zweiscreen.py distribution.py manage.py tray.py
editor-geist.ttf editor-icon.svg editor.css editor.html editor.js website_icons.json Geist-OFL.txt"""
LINUX = """desktop_devices.py desktop_media.py desktop_monitor.py desktop_mouse.py
desktop_playback.py desktop_radios.py linux_shortcuts.py pc_metrics.py pc_processes.py
snip.js install-linux.sh requirements-linux.txt zweiscreen.png"""
WINDOWS = """shell_windows.py install-windows.cmd start-editor.cmd start-windows.cmd requirements-windows.txt zweiscreen.ico"""
BACKEND = "__init__ audio counters devices media monitor mouse radios runtime shortcuts"
ASSETS = "navigation.json world Kubeon-License.txt Simple-Icons-DISCLAIMER.md Simple-Icons-LICENSE.md"
WIDGETS = """argyle_stars bg3 bg4 bg5 bg6 bg7 blue_flame cherries citrus_berry clouds
daisy_check flight gingham_stars haze pink_cherries plaid_stars ripple star_spiral starlight"""


def files(system):
    names = set(COMMON.split())
    names.update({'linux': LINUX, 'windows': WINDOWS}[system].split())
    if system == 'windows':
        names.update(f'windows_backend/{x}.py' for x in BACKEND.split())
    main = 'mobile-native/app/src/main/'
    names.update(main + 'assets/' + x for x in ASSETS.split())
    names.add(main + 'res/font/kubeon.otf')
    art = main + 'res/drawable-nodpi/'
    names.add(art + 'jewel_case.webp')
    names.update(art + f'calendar_{x}.png' for x in 'blocks circuit orbit weekday'.split())
    names.update(art + f'cassette_{x}.webp' for x in range(4, 8))
    names.update(art + f'widget_{x}.webp' for x in WIDGETS.split())
    return names


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def validate(path, system, version, target=None):
    expected = files(system) | {'release.json'}
    with zipfile.ZipFile(path) as archive:
        entries = archive.infolist()
        if len(entries) != len(expected) or {e.orig_filename for e in entries} != expected:
            raise ValueError('Unexpected or missing archive files')
        for entry in entries:
            if not 0 < entry.file_size <= 32 * 1024**2 or stat.S_ISLNK(entry.external_attr >> 16):
                raise ValueError('Invalid archive entry')
        meta = json.loads(archive.read('release.json'))
        if meta['version'] != version or meta['platform'] != system or type(meta['android']) != int:
            raise ValueError('Wrong platform or release')
        if archive.testzip():
            raise ValueError('Damaged archive')
        if target:
            archive.extractall(target)
        return meta
