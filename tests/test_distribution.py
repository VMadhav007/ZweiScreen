"""Offline release and installation tests run on both desktop CI hosts."""
import contextlib
import io
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import distribution as dist
import manage as m

SOURCE = Path(__file__).resolve().parents[1]


class ArchiveTests(unittest.TestCase):
    def test_platforms_and_imports(self):
        with tempfile.TemporaryDirectory() as directory:
            tmp = Path(directory)
            subprocess.run([sys.executable, SOURCE / 'tools/package-bridge.py', tmp], check=True)
            for system in ('windows', 'linux'):
                path, = tmp.glob(f'*{system}*.zip')
                target = tmp / system
                meta = dist.validate(path, system, path.stem.split('-')[-1], target)
                self.assertEqual((target / 'windows_backend').exists(), system == 'windows')
                self.assertEqual((target / 'linux_shortcuts.py').exists(), system == 'linux')
                self.assertFalse(any(target.rglob('*.apk')))
                if system == m.SYSTEM:
                    subprocess.run([sys.executable, '-E', '-c',
                        'import zweiscreen, editor, wifi, wallpaper_sync, tray, manage, playback_core'],
                        cwd=target, check=True)
                with zipfile.ZipFile(path, 'a') as unsafe:
                    unsafe.writestr('../unexpected', 'bad')
                with self.assertRaises(ValueError):
                    dist.validate(path, system, meta['version'], tmp / 'bad')
                self.assertFalse((tmp / 'unexpected').exists())

    def test_logo_assets(self):
        from PIL import Image
        with Image.open(SOURCE / 'zweiscreen.ico') as ico:
            self.assertEqual(ico.ico.sizes(), {(n, n) for n in (16, 24, 32, 48, 64, 128, 256)})
            with Image.open(SOURCE / 'zweiscreen.png') as png:
                self.assertEqual(png.size, (256, 256))
                self.assertEqual(ico.convert('RGBA').tobytes(), png.convert('RGBA').tobytes())
        html = (SOURCE / 'editor.html').read_text('utf-8')
        self.assertIn('<title>ZweiScreen</title>', html)
        self.assertIn('href="/editor-icon.svg"', html)

    def test_release_selection(self):
        def fetch(url, target, maximum):
            item = dict(draft=False, prerelease=False, tag_name='v1.0.1', assets=[])
            if url.endswith('/latest'):
                m.write(target, item)
            else:
                m.write(target, [item, dict(item, tag_name='v1.0.0', assets=[
                    dict(name=m.archive('1.0.0')), dict(name='SHA256SUMS')])])
        with tempfile.TemporaryDirectory() as tmp, patch.object(m, 'fetch', fetch):
            self.assertEqual(m.latest(Path(tmp)), '1.0.0')

    def test_checksum_failure(self):
        with tempfile.TemporaryDirectory() as tmp:
            def corrupt(url, path, limit):
                path.write_bytes(b'0' * 64 + b'  file\n' if url.endswith('SUMS') else b'bad')
            with patch.object(m, 'fetch', corrupt), self.assertRaises(ValueError):
                m.verified(Path(tmp), '1.2.3', 'file')

    def test_android(self):
        with patch.object(m, 'ask', return_value=True), patch.object(m, 'verified') as get, \
                patch.object(subprocess, 'check_output') as adb, patch.object(subprocess, 'run') as run:
            meta = dict(version='1.7.19', android=51)
            adb.return_value = 'versionCode=51 minSdk=29'
            m.android(None, meta)
            adb.return_value = 'versionCode=52'
            m.android(None, meta)
            adb.side_effect = subprocess.CalledProcessError(1, 'adb')
            m.android(None, meta)
            get.assert_not_called()
            adb.side_effect = None
            for result in ('', 'versionCode=50'):
                adb.return_value = result
                m.android(None, meta)
                run.assert_called_with(['adb', '-d', 'install', '-r', get.return_value], check=True, timeout=180)


class Lifecycle(unittest.TestCase):
    def setUp(self):
        stack = contextlib.ExitStack()
        self.addCleanup(stack.close)
        self.home = Path(stack.enter_context(tempfile.TemporaryDirectory()))
        root = self.home / 'ZweiScreen'
        root.mkdir()
        stack.enter_context(patch.multiple(m, HOME=self.home, ROOT=root, DATA=self.home,
            CONFIG=self.home, UNIT=self.home / 'unit', APP=root / 'app', STAGE=root / '.stage',
            PREVIOUS=root / '.previous', RUN=root / 'running', JOURNAL=root / '.transaction'))
        self.pair = self.home / '.zweiscreen/wifi/pair'
        self.pair.parent.mkdir(parents=True)
        self.pair.write_text('secret')
        self.layout = self.home / '.zweiscreen/layout.json'
        self.layout.write_text('custom')
        self.version = '1.0.0'
        self.req = 'same'
        self.downloads = []
        self.started = []
        self.installs = []
        self.tmp = self.home / 'download'
        self.tmp.mkdir()
        for key, replacement in dict(latest=lambda *_: self.version, verified=self.download,
                ask=lambda *_: False, integrate=lambda *_: None, stop=lambda: None,
                start=self.started.append, android=lambda *_: None).items():
            stack.enter_context(patch.object(m, key, replacement))
        stack.enter_context(patch.object(m.webbrowser, 'open'))
        stack.enter_context(patch.object(subprocess, 'run', side_effect=self.command))
        stack.enter_context(patch.object(shutil, 'which', return_value='adb'))

    def command(self, argv, **kwargs):
        if 'venv' in argv:
            self.installs.append(argv)
            exe = m.interpreter(Path(argv[-1]))
            exe.parent.mkdir(parents=True)
            exe.touch()
        output = 'installed' if argv[0] == 'dpkg-query' else sys.implementation.cache_tag
        return subprocess.CompletedProcess(argv, 0, output)

    def download(self, tmp, version, name):
        self.downloads.append(name)
        path = tmp / name
        with zipfile.ZipFile(path, 'w') as z:
            for item in dist.files(m.SYSTEM):
                z.writestr(item, self.req if item.startswith('requirements') else 'runtime')
            z.writestr('release.json', json.dumps(dict(version=version, platform=m.SYSTEM, android=51)))
        return path

    def install(self):
        m.install(self.tmp)
        m.clean_pending()
        return m.read(m.APP / 'manifest.json')

    def test_fresh_and_current(self):
        first = self.install()
        self.assertEqual(first['version'], self.version)
        with contextlib.redirect_stdout(io.StringIO()) as output:
            self.install()
        self.assertIn('ZweiScreen is already up to date.', output.getvalue())
        self.assertEqual(len(self.downloads), 1)
        self.assertEqual(len(self.installs), 1)
        self.assertEqual(len(self.started), 1)

    def test_update_without_phone_or_dependency_change(self):
        old = self.install()
        self.version = '1.0.1'
        with patch.object(m, 'android', m.android):
            new = self.install()
        self.assertEqual(new['environment'], old['environment'])
        self.assertEqual(len(self.installs), 1)
        self.assertEqual(len(self.started), 2)
        self.assertEqual(self.pair.read_text(), 'secret')

    def test_changed_requirements(self):
        old = self.install()
        self.version = '1.0.2'
        self.req = 'changed'
        new = self.install()
        self.assertNotEqual(new['environment'], old['environment'])
        self.assertFalse(m.python(old).exists())
        self.assertEqual(len(self.installs), 2)

    def test_failure_restores_old_runtime(self):
        old = self.install()
        self.version = '1.0.3'
        self.req = 'changed'
        with patch.object(m, 'start', side_effect=[RuntimeError('failed'), None]) as start:
            with self.assertRaises(RuntimeError):
                self.install()
            start.assert_called_with(old)
        m.clean_pending()
        self.assertEqual(m.read(m.APP / 'manifest.json'), old)
        self.assertTrue(m.python(old).exists())
        self.assertFalse(m.JOURNAL.exists())

    def test_interrupted_rename(self):
        old = self.install()
        m.write(m.JOURNAL, dict(old=old, managed=True))
        m.APP.rename(m.PREVIOUS)
        m.recover()
        self.assertEqual(m.read(m.APP / 'manifest.json'), old)

    def test_uninstall(self):
        meta = self.install()
        m.uninstall(meta, False)
        self.assertFalse(m.APP.exists())
        self.assertFalse(m.python(meta).exists())
        self.assertEqual(self.pair.read_text(), 'secret')
        self.assertEqual(self.layout.read_text(), 'custom')

    def test_startup_preference(self):
        with patch.object(m, 'ask', return_value=True):
            self.install()
        if m.WIN:
            link = self.home / 'Microsoft/Windows/Start Menu/Programs/Startup/ZweiScreen.lnk'
            link.parent.mkdir(parents=True)
            link.touch()
            env = patch.dict(os.environ, APPDATA=str(self.home))
            env.start()
            self.addCleanup(env.stop)
        self.version = '1.0.4'
        self.assertTrue(self.install()['startup'])

    def test_preserve_unknown_runtime_files(self):
        self.install()
        (m.APP / 'custom.png').write_bytes(b'wallpaper')
        self.version = '1.0.5'
        self.install()
        path, = m.ROOT.glob('preserved-*/custom.png')
        self.assertEqual(path.read_bytes(), b'wallpaper')

    def test_purge_only_with_explicit_option(self):
        meta = self.install()
        with patch.dict(os.environ, XDG_CACHE_HOME=str(self.home), XDG_STATE_HOME=str(self.home)):
            m.uninstall(meta, True)
        self.assertFalse(self.pair.exists())

    def test_lock(self):
        with m.exclusive(), self.assertRaises(RuntimeError), m.exclusive():
            self.fail('concurrent installer')


class ShellTests(unittest.TestCase):
    def test_windows_shell_contract(self):
        import runpy
        from types import SimpleNamespace
        from unittest.mock import MagicMock
        with tempfile.TemporaryDirectory() as tmp:
            app = Path(tmp) / 'app'
            app.mkdir()
            script = app / 'shell_windows.py'
            shutil.copyfile(SOURCE / script.name, script)
            m.write(app / 'manifest.json', dict(version='1.2.3', startup=True, desktop=True))
            registry = MagicMock()
            shell = MagicMock()
            shell.SpecialFolders.side_effect = lambda name: str(Path(tmp) / name)
            modules = {'winreg': registry, 'win32com': MagicMock(),
                       'win32com.client': SimpleNamespace(Dispatch=lambda name: shell)}
            with patch.dict(sys.modules, modules), patch.object(sys, 'argv', [str(script), 'install']):
                runpy.run_path(str(script))
                self.assertEqual(shell.CreateShortcut.call_count, 5)
                icon = str(app.resolve() / 'zweiscreen.ico')
                self.assertEqual(shell.CreateShortcut.return_value.IconLocation, icon + ',0')
                values = {call.args[1]: call.args[4] for call in registry.SetValueEx.call_args_list}
                self.assertEqual(values['DisplayIcon'], icon)
                self.assertEqual(values['DisplayVersion'], '1.2.3')
                self.assertIn('manage.py" uninstall', values['UninstallString'])
                for call in shell.CreateShortcut.call_args_list:
                    link = Path(call.args[0])
                    link.parent.mkdir(exist_ok=True)
                    link.touch()
                sys.argv[1] = 'remove'
                runpy.run_path(str(script))
                registry.DeleteKey.assert_called_once()
                self.assertFalse(list(Path(tmp).rglob('*.lnk')))

    def test_linux_launcher(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            app = folder / 'app'
            app.mkdir()
            shutil.copyfile(SOURCE / 'zweiscreen.png', app / 'zweiscreen.png')
            with patch.multiple(m, WIN=False, DATA=folder, APP=app, UNIT=folder / 'unit'):
                m.integrate(dict(startup=False))
                desktop = folder / 'applications/zweiscreen.desktop'
                icon = folder / 'icons/hicolor/256x256/apps/zweiscreen.png'
                self.assertEqual(icon.read_bytes(), (SOURCE / 'zweiscreen.png').read_bytes())
                self.assertIn('Icon=zweiscreen', desktop.read_text())
                self.assertIn('manage.py', desktop.read_text())
                m.integrate(dict(startup=False), True)
                self.assertFalse(icon.exists())
                self.assertFalse(desktop.exists())
