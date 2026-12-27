"""Per-user installer and lifecycle controller. Only requires the base Python stdlib."""
import argparse
import contextlib
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.request
import webbrowser

from distribution import digest, files, validate

WIN = sys.platform == 'win32'
SYSTEM = 'windows' if WIN else 'linux'
HOME = Path.home()
DATA = Path(os.environ['LOCALAPPDATA']) if WIN else Path(os.getenv('XDG_DATA_HOME') or HOME / '.local/share')
CONFIG = Path(os.getenv('XDG_CONFIG_HOME') or HOME / '.config')
ROOT = DATA / 'ZweiScreen'
if not WIN and not ROOT.exists() and any((HOME / '.local/share/ZweiScreen' / name).exists() for name in ('zweiscreen.py', 'app/manifest.json', '.transaction')):
    ROOT = HOME / '.local/share/ZweiScreen'
APP = ROOT / 'app'
UNIT = CONFIG / 'systemd/user/zweiscreen.service'
REPO = 'VMadhav007/ZweiScreen'
EDITOR = 'http://127.0.0.1:8766/'
ARCH = platform.machine().lower()
BASE = Path(sys._base_executable)
RUN = ROOT / 'running'
JOURNAL = ROOT / '.transaction'
PREVIOUS = ROOT / '.previous'
STAGE = ROOT / '.stage'


def ask(message):
    return input(message + ' [y/N] ').strip().lower() in ('y', 'yes')


def read(path):
    return json.loads(path.read_text('utf-8')) if path.exists() else {}


def write(path, value):
    tmp = path.with_name(path.name + '.tmp')
    tmp.write_text(json.dumps(value, indent=2), encoding='utf-8')
    tmp.replace(path)


@contextlib.contextmanager
def exclusive():
    ROOT.mkdir(parents=True, exist_ok=True)
    with (ROOT / '.lock').open('a+b') as lock:
        try:
            if WIN:
                import msvcrt
                msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                import fcntl
                fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError:
            raise RuntimeError('Another ZweiScreen operation is running.') from None
        yield


def fetch(url, path, maximum):
    headers = {'User-Agent': 'ZweiScreen-setup'}
    if url.startswith('https://api.github.com/') and os.getenv('ZWEISCREEN_RELEASE_TOKEN'):
        headers['Authorization'] = 'Bearer ' + os.environ['ZWEISCREEN_RELEASE_TOKEN']
    request = urllib.request.Request(url, headers=headers)
    with urllib.request.urlopen(request, timeout=30) as response, path.open('wb') as output:
        if not response.url.startswith('https://'):
            raise ValueError('Insecure redirect')
        while chunk := response.read(256 * 1024):
            if output.tell() + len(chunk) > maximum:
                raise ValueError('Download exceeds size limit')
            output.write(chunk)


def latest(tmp, installed=None):
    index = tmp / 'releases'
    api = f'https://api.github.com/repos/{REPO}/releases'

    def releases():
        fetch(api + '/latest', index, 2 << 20)
        yield read(index)
        fetch(api + '?per_page=100', index, 10 << 20)
        yield from read(index)

    for item in releases():
        if item['draft'] or item['prerelease'] or not re.fullmatch(r'v\d+\.\d+\.\d+', item['tag_name']):
            continue
        version = item['tag_name'][1:]
        names = {x['name'] for x in item['assets']}
        if installed == version and f'ZweiScreen-Bridge-{version}.zip' in names:
            return version
        if {'SHA256SUMS', archive(version)} <= names:
            return version
    raise RuntimeError('No compatible platform release published yet. Existing installation unchanged.')


def archive(version):
    return f'ZweiScreen-Bridge-{SYSTEM}-{version}.zip'


def verified(tmp, version, name):
    base = f'https://github.com/{REPO}/releases/download/v{version}'
    sums = tmp / ('sums-' + version)
    if not sums.exists():
        fetch(base + '/SHA256SUMS', sums, 1 << 20)
    hashes = re.findall(r'^([a-fA-F0-9]{64})[ \t]+\*?' + re.escape(name) + '$', sums.read_text(), re.M)
    if len(hashes) != 1:
        raise ValueError('Missing or ambiguous checksum for ' + name)
    target = tmp / name
    fetch(base + '/' + name, target, 256 << 20)
    if digest(target) != hashes[0].lower():
        raise ValueError('Checksum failed for ' + name)
    return target


def android(tmp, meta):
    if not ask('Install or update Android over USB? Connect one authorized phone first.'):
        return
    adb = ['adb', '-d']
    # ADB may start a persistent server even for a package query.
    options = {'cwd': HOME} if WIN and Path.cwd().is_relative_to(ROOT) else {}
    try:
        info = subprocess.check_output(adb + ['shell', 'dumpsys', 'package',
            'com.vmadhav007.phonedeck.nativeapp'], text=True, timeout=15, **options)
        match = re.search(r'\bversionCode=(\d+)', info)
        if match and int(match[1]) >= meta['android']:
            print('Android is current or newer. Skipping APK.')
            return
        version = meta['version']
        apk = verified(tmp, version, f'ZweiScreen-{version}.apk')
        subprocess.run(adb + ['install', '-r', apk], check=True, timeout=180, **options)
    except (OSError, subprocess.SubprocessError, ValueError) as exc:
        print('Android update skipped:', exc)


# Keep the Debian identifiers in existing release ZIPs as the common vocabulary.
# Values are tuples because a feature can require multiple native packages.
def linux_packages(requirements):
    release = platform.freedesktop_os_release()
    ids = {release.get('ID'), *release.get('ID_LIKE', '').split()}
    mapping = {}
    if ids & {'debian', 'ubuntu'}:
        install = ['apt-get', 'install', '--no-install-recommends', '-y']
        query = ['dpkg-query', '-W', '-f=${db:Status-Status}']
        mapping['adb'] = ('adb', 'android-sdk-platform-tools-common')
        requirements.add('python3-venv')
    elif 'arch' in ids:
        install = ['pacman', '-S', '--needed']
        query = ['pacman', '-Q']
        mapping = {
            'python3-cryptography': ('python-cryptography',),
            'python3-gi': ('python-gobject',),
            'python3-pil': ('python-pillow',),
            'python3-yaml': ('python-yaml',),
            'gir1.2-nm-1.0': ('libnm',),
            'pulseaudio-utils': ('libpulse',),
            'bluez': ('bluez', 'bluez-utils'),
            'adb': ('android-tools', 'android-udev'),
        }
    elif 'fedora' in ids:
        install = ['dnf', 'install', '--setopt=install_weak_deps=False', '-y']
        query = ['rpm', '-q']
        mapping = {
            'python3-gi': ('python3-gobject',),
            'python3-pil': ('python3-pillow',),
            'python3-yaml': ('python3-pyyaml',),
            'gir1.2-nm-1.0': ('NetworkManager-libnm',),
            'adb': ('android-tools',),
        }
    elif ids & {'suse', 'opensuse', 'opensuse-leap', 'opensuse-tumbleweed'}:
        install = ['zypper', '--non-interactive', 'install', '--no-recommends']
        query = ['rpm', '-q']
        flavor = f'python{sys.version_info.major}{sys.version_info.minor}'
        mapping = {
            'python3-cryptography': (flavor + '-cryptography',),
            'python3-gi': (flavor + '-gobject',),
            'python3-pil': (flavor + '-Pillow',),
            'python3-yaml': (flavor + '-PyYAML',),
            'gir1.2-nm-1.0': ('typelib-1_0-NM-1_0',),
            'adb': ('android-tools',),
        }
    else:
        raise RuntimeError('Unsupported Linux package manager. See the manual Linux guide.')

    if not shutil.which('adb'):
        requirements.add('adb')
    packages = {package for name in requirements for package in mapping.get(name, (name,))}
    missing = []
    for package in sorted(packages):
        result = subprocess.run([*query, package], capture_output=True, text=True)
        if result.returncode or (query[0] == 'dpkg-query' and result.stdout != 'installed'):
            missing.append(package)
    if missing:
        if not ask(f"Install missing packages with {install[0]}: {' '.join(missing)}?"):
            raise RuntimeError('Missing desktop dependencies')
        subprocess.run(['sudo', *install, *missing], check=True)


def dependencies(stage, old):
    req = stage / f'requirements-{SYSTEM}.txt'
    def normalized(path):
        return [line.strip() for line in path.read_text().splitlines()
                if line.strip() and not line.lstrip().startswith('#')]

    fingerprint = hashlib.sha256('\n'.join(normalized(req)).encode()).hexdigest()
    abi = sys.implementation.cache_tag
    key = f'env-{abi}-{fingerprint[:16]}'
    legacy_req = ROOT / '.venv/installed-windows.txt'
    if WIN and legacy_req.exists() and (old.get('legacy') or old.get('environment') == '.venv'):
        if normalized(legacy_req) == normalized(req):
            candidate = interpreter(ROOT / '.venv')
            if candidate.exists() and subprocess.run([candidate, '-I', '-c',
                    'import sys, win32api, psutil, pycaw, cryptography, yaml, PIL; '
                    'assert sys.version_info[:2] == (3, 12) and sys.maxsize > 2**32'],
                    capture_output=True).returncode == 0:
                return '.venv'
    env = ROOT / key
    exe = interpreter(env)
    if old.get('environment') == key and exe.exists():
        probe = subprocess.run([exe, '-c', 'import sys; print(sys.implementation.cache_tag)'],
                               capture_output=True, text=True)
        if probe.stdout.strip() == abi:
            return key
        key += '-repair'
        env = ROOT / key
        exe = interpreter(env)
    if env.exists():
        raise RuntimeError(f'Unexpected environment directory: {env}')
    if not WIN:
        packages = set(normalized(req))
        if all(shutil.which(name) for name in ('wpctl', 'pw-dump')):
            packages.discard('pulseaudio-utils')
        if not shutil.which('nmcli'):
            packages.discard('gir1.2-nm-1.0')
        if not Path('/sys/class/bluetooth').exists() and not shutil.which('bluetoothctl'):
            packages.discard('bluez')
        for edid in Path('/sys/class/drm').glob('card*-*/edid'):
            try:
                if edid.read_bytes()[8:12] == bytes.fromhex('30aecc67'):
                    break
            except OSError:
                continue
        else:
            packages.discard('ddcutil')
        linux_packages(packages)
    elif not shutil.which('adb'):
        if not ask('Install Android Platform Tools with winget?'):
            raise RuntimeError('ADB is required for automatic USB support')
        subprocess.run(['winget.exe', 'install', '--exact', '--id', 'Google.PlatformTools',
                        '--source', 'winget'], check=True)
        os.environ['PATH'] += os.pathsep + str(DATA / 'Microsoft/WinGet/Links')
    subprocess.run(['adb', 'version'], check=True, timeout=10)
    write(ROOT / '.building', {'environment': key})
    subprocess.run([BASE, '-I', '-m', 'venv', *([] if WIN else ['--system-site-packages', '--without-pip']), env], check=True)
    if WIN:
        subprocess.run([exe, '-m', 'pip', 'install', '--disable-pip-version-check', '-r', req], check=True)
        subprocess.run([exe, '-m', 'pip', 'check'], check=True)
    return key


def interpreter(env, hidden=False):
    return env / ('Scripts/pythonw.exe' if hidden else 'Scripts/python.exe') if WIN else env / 'bin/python'


def python(meta, hidden=False):
    key = meta['environment']
    if not (WIN and key == '.venv') and not re.fullmatch(r'env-[a-z0-9-]+-[a-f0-9]{16}(-repair)?', key):
        raise ValueError('Invalid environment path')
    return interpreter(ROOT / key, hidden)


def systemctl(*args):
    subprocess.run(['systemctl', '--user', *args], check=True)


def running():
    if not RUN.exists():
        return False
    try:
        pid = int(RUN.read_text())
        if WIN:
            import ctypes
            handle = ctypes.windll.kernel32.OpenProcess(0x1000, False, pid)
            if handle:
                ctypes.windll.kernel32.CloseHandle(handle)
            return bool(handle)
        command = Path(f'/proc/{pid}/cmdline').read_bytes().split(b'\0')
        return os.fsencode(APP / 'zweiscreen.py') in command
    except (ValueError, ProcessLookupError, FileNotFoundError):
        return False


def stop():
    if running():
        (ROOT / 'stop').touch()
        for _ in range(150):
            if not running():
                break
            time.sleep(.1)
        else:
            raise RuntimeError('Bridge did not exit. Close it and retry.')
    if not WIN and UNIT.exists() and str(APP).replace('%', '%%') in UNIT.read_text():
        systemctl('stop', UNIT.name)
    RUN.unlink(missing_ok=True)
    (ROOT / 'stop').unlink(missing_ok=True)


def start(meta):
    if running():
        return
    (ROOT / 'stop').unlink(missing_ok=True)
    process = None
    if not WIN and meta['startup'] and UNIT.exists():
        systemctl('start', UNIT.name)
    else:
        process = subprocess.Popen([python(meta, WIN), APP / 'zweiscreen.py'], cwd=APP,
            stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
            start_new_session=not WIN)
    for _ in range(100):
        if running():
            return
        if process and process.poll() is not None:
            break
        time.sleep(.1)
    raise RuntimeError('Bridge failed to start. Check ADB and ports 8765 and 8766.')


def integrate(meta, remove=False):
    if WIN:
        subprocess.run([python(meta), APP / 'shell_windows.py', 'remove' if remove else 'install'], check=True)
        return
    icon = DATA / 'icons/hicolor/256x256/apps/zweiscreen.png'
    desktop = DATA / 'applications/zweiscreen.desktop'
    if UNIT.exists():
        if str(APP).replace('%', '%%') not in UNIT.read_text():
            raise RuntimeError('Another installation owns the systemd service.')
        if remove or not meta['startup']:
            systemctl('disable', '--now', UNIT.name)
            UNIT.unlink()
            systemctl('daemon-reload')
    if remove:
        icon.unlink(missing_ok=True)
        desktop.unlink(missing_ok=True)
        return
    icon.parent.mkdir(parents=True, exist_ok=True)
    desktop.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(APP / 'zweiscreen.png', icon)
    command = subprocess.list2cmdline([str(BASE), str(APP / 'manage.py'), 'editor']).replace('%', '%%')
    desktop.write_text('[Desktop Entry]\nType=Application\nName=ZweiScreen\nIcon=zweiscreen\n'
                       f'Exec={command}\nTerminal=false\nCategories=Utility;\n')
    if meta['startup']:
        sys.path.insert(0, str(APP))
        from startup import linux_unit
        UNIT.parent.mkdir(parents=True, exist_ok=True)
        UNIT.write_text(linux_unit(python(meta), APP, shutil.which('adb')))
        systemctl('daemon-reload')
        systemctl('enable', UNIT.name)


def legacy(tmp):
    if not (ROOT / 'zweiscreen.py').exists():
        return {}, []
    catalog = tmp / 'legacy.json'
    fetch(f'https://raw.githubusercontent.com/{REPO}/main/legacy.json', catalog, 1 << 20)
    matches = []
    versions = None
    for name, hashes in read(catalog).items():
        path = ROOT / name
        if not path.is_file() or not path.resolve().is_relative_to(ROOT.resolve()) or path.is_symlink():
            continue
        known = hashes.get(digest(path))
        if known:
            matches.append(path)
            if name in ('editor.js', 'zweiscreen.py', 'deck_layout.py', 'editor.html', 'editor.css', 'usb.py', 'wifi.py'):
                versions = set(known) if versions is None else versions.intersection(known)
    if ROOT / 'zweiscreen.py' not in matches:
        raise RuntimeError('Unrecognized installation. Move it aside before setup.')
    auto = False
    if WIN:
        auto = (Path(os.environ['APPDATA']) / 'Microsoft/Windows/Start Menu/Programs/Startup/ZweiScreen.lnk').exists()
    elif UNIT.exists():
        if 'WorkingDirectory=' + str(ROOT).replace('%', '%%') + '\n' not in UNIT.read_text():
            raise RuntimeError('Another installation owns the systemd service.')
        auto = True
    version = f'1.7.{next(iter(versions))}' if versions and len(versions) == 1 else 'legacy'
    meta = dict(version=version, startup=auto, legacy=True)
    if version == '1.7.19':
        meta['android'] = 51
    return meta, matches


def legacy_service(remove):
    exe = interpreter(ROOT / '.venv') if WIN else BASE
    subprocess.run([exe, ROOT / 'startup.py', *(['--remove'] if remove else [])], cwd=ROOT, check=True)


def discard(path):
    if path.exists():
        shutil.rmtree(path)


def retire(path):
    # Keep unrecognized files even if someone stored them inside the runtime.
    if not path.exists():
        return
    manifest = read(path / 'manifest.json')
    managed = set(manifest['files'])
    for item in sorted(path.rglob('*'), reverse=True):
        if item.is_dir() and not item.is_symlink():
            with contextlib.suppress(OSError):
                item.rmdir()
        elif item.relative_to(path).as_posix() in managed or (
                item.parent.name == '__pycache__' and item.suffix == '.pyc'):
            item.unlink()
    if any(path.iterdir()):
        backup = ROOT / f'preserved-{time.time_ns()}'
        path.rename(backup)
        print('Kept unrecognized files in', backup)
    else:
        path.rmdir()


def recover():
    tx = read(JOURNAL)
    if not tx:
        return
    old = tx['old']
    if PREVIOUS.exists() or not tx['managed']:
        if (APP / 'manifest.json').exists():
            stop()
            # Managed upgrades overwrite the same shell entries on restore.
            if not tx['managed']:
                try:
                    integrate(read(APP / 'manifest.json'), True)
                except (OSError, subprocess.SubprocessError, RuntimeError) as exc:
                    print('Could not remove all new shell entries:', exc)
            discard(APP)
        if PREVIOUS.exists():
            PREVIOUS.rename(APP)
    if old.get('legacy'):
        if old['startup']:
            legacy_service(False)
    elif old:
        integrate(old)
        start(old)
    JOURNAL.unlink()


def deploy(stage, old, meta):
    write(stage / 'manifest.json', meta)
    write(JOURNAL, dict(old=old, managed=APP.exists()))
    try:
        if old.get('legacy'):
            if old['startup']:
                legacy_service(True)
        elif old:
            stop()
            APP.rename(PREVIOUS)
        stage.rename(APP)
        integrate(meta)
        start(meta)
        JOURNAL.unlink()
    except BaseException:
        recover()
        raise
    retire(PREVIOUS)
    if old.get('environment') and old['environment'] != meta['environment']:
        discard(python(old).parent.parent)


def install(tmp, verify=False):
    old = read(APP / 'manifest.json')
    obsolete = []
    if not WIN and not verify and (CONFIG / 'autostart/zweiscreen.desktop').exists():
        raise RuntimeError('Remove the previous autostart entry before migrating.')
    if not old and not verify:
        if APP.exists():
            raise RuntimeError('Unmanaged app directory. Move it aside first.')
        old, obsolete = legacy(tmp)
    if not WIN and not verify and UNIT.exists() and not old.get('legacy'):
        if 'WorkingDirectory=' + str(APP).replace('%', '%%') + '\n' not in UNIT.read_text():
            raise RuntimeError('Another installation owns the service.')
    version = latest(tmp, old.get('version'))
    if old and not verify:
        print('Installed:', old['version'], 'Available:', version)
        if old['version'] == version or (old['version'] != 'legacy' and
                tuple(map(int, old['version'].split('.'))) > tuple(map(int, version.split('.')))):
            print('ZweiScreen is already up to date.')
            if ask('Start or restart ZweiScreen?'):
                if old.get('legacy'):
                    if old['startup']:
                        legacy_service(False)
                    else:
                        subprocess.Popen([interpreter(ROOT / '.venv', True) if WIN else BASE, ROOT / 'zweiscreen.py'], cwd=ROOT)
                else:
                    stop()
                    start(old)
            if 'android' in old:
                android(tmp, old)
            return
    if shutil.disk_usage(tmp).free < 32 << 20:
        raise RuntimeError('Insufficient free space for update')
    path = verified(tmp, version, archive(version))
    if verify:
        validate(path, SYSTEM, version)
        print(f"Verified {archive(version)}")
        return
    if shutil.disk_usage(ROOT).free < 32 << 20:
        raise RuntimeError('Insufficient space to stage the update')
    meta = validate(path, SYSTEM, version, STAGE)
    if old and not old.get('legacy'):
        if WIN:
            startup_link = Path(os.environ['APPDATA']) / 'Microsoft/Windows/Start Menu/Programs/Startup/ZweiScreen.lnk'
            old['startup'] = startup_link.is_file()
        elif UNIT.exists():
            old['startup'] = subprocess.run(['systemctl', '--user', 'is-enabled', '--quiet', UNIT.name]).returncode == 0
    auto = old['startup'] if old else ask('Start at sign-in?')
    desktop = old.get('desktop', False) if old else WIN and ask('Create a desktop shortcut?')
    key = dependencies(STAGE, old)
    req = STAGE / f'requirements-{SYSTEM}.txt'
    meta.update(environment=key, startup=auto, desktop=desktop, architecture=ARCH,
                requirements=req.read_text().splitlines(), requirements_sha256=digest(req),
                files=sorted(files(SYSTEM) | {'release.json', 'manifest.json'}))
    subprocess.run([python(meta), '-E', '-s', '-c',
        'import zweiscreen, editor, wifi, cryptography, PIL, yaml, wallpaper_sync, playback_core'],
        cwd=STAGE, check=True, timeout=60)
    deploy(STAGE, old, meta)
    for file in obsolete:
        file.unlink(missing_ok=True)
        for directory in file.parents:
            if directory == ROOT:
                break
            with contextlib.suppress(OSError):
                directory.rmdir()
    if old.get('legacy') and WIN and key != '.venv' and (ROOT / '.venv/installed-windows.txt').exists():
        discard(ROOT / '.venv')
    print('Installed ZweiScreen', version, 'in', ROOT)
    if not old:
        webbrowser.open(EDITOR)
    android(tmp, meta)


def uninstall(meta, purge):
    if not WIN and UNIT.exists():
        directory = 'WorkingDirectory=' + str(APP).replace('%', '%%')
        if directory not in UNIT.read_text().splitlines():
            raise RuntimeError('Another installation owns the systemd service.')
    stop()
    runtime = APP
    if WIN:
        # The bridge can remove its running marker before Windows releases
        # its working directory. Claim the folder before deleting anything.
        if Path.cwd().is_relative_to(APP):
            os.chdir(ROOT)
        runtime = ROOT / f'.uninstall-{time.time_ns()}'
        deadline = time.monotonic() + 10
        while True:
            try:
                APP.rename(runtime)
                break
            except OSError as exc:
                if getattr(exc, 'winerror', None) not in (5, 32, 33):
                    raise
                if time.monotonic() >= deadline:
                    raise RuntimeError(
                        f'Windows still has {APP} open. Close apps or terminals using '
                        'that folder and retry uninstall. No files were removed.') from exc
                time.sleep(.1)
        try:
            subprocess.run([python(meta), runtime / 'shell_windows.py', 'remove'], check=True)
        except BaseException:
            runtime.rename(APP)
            raise
    else:
        integrate(meta, True)
    discard(python(meta).parent.parent)
    retire(runtime)
    if purge:
        discard(HOME / '.zweiscreen')
        discard(Path(os.getenv('XDG_CACHE_HOME') or HOME / '.cache') / 'phonedeck/lyrics-v1')
        discard(DATA / 'PhoneDeck/monitor' if WIN else
                Path(os.getenv('XDG_STATE_HOME') or HOME / '.local/state') / 'phonedeck/monitor')


def clean_pending():
    if JOURNAL.exists():
        return
    pending = ROOT / '.building'
    if pending.exists():
        candidate = read(pending)
        if candidate['environment'] != read(APP / 'manifest.json').get('environment'):
            discard(python(candidate).parent.parent)
        pending.unlink()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('action', nargs='?', default='install',
                        choices=['install', 'start', 'stop', 'status', 'restart', 'editor', 'uninstall', 'check'])
    parser.add_argument('--purge', action='store_true')
    parser.add_argument('--verify-only', action='store_true')
    args = parser.parse_args()
    if sys.version_info < (3, 11) or sys.platform not in ('win32', 'linux') or (WIN and (ARCH != 'amd64' or sys.version_info[:2] != (3, 12))):
        raise RuntimeError('Requires Windows x64 Python 3.12 or Linux Python 3.11+')
    if args.purge and args.action != 'uninstall':
        parser.error('--purge requires uninstall')
    if args.verify_only or args.action == 'check':
        with tempfile.TemporaryDirectory() as tmp:
            if args.verify_only:
                install(Path(tmp), True)
            else:
                print('Installed:', read(APP / 'manifest.json').get('version'), 'Available:', latest(Path(tmp)))
        return
    with exclusive():
        recover()
        clean_pending()
        if PREVIOUS.exists() and not (PREVIOUS / 'manifest.json').is_file():
            raise RuntimeError('Unexpected backup directory')
        retire(PREVIOUS)
        if (ROOT / '.staging').exists():
            discard(STAGE)
            discard(ROOT / '.download')
            (ROOT / '.staging').unlink()
        meta = read(APP / 'manifest.json')
        if args.action == 'install':
            tmp = ROOT / '.download'
            if tmp.exists() or STAGE.exists():
                raise RuntimeError('Unexpected staging directory')
            (ROOT / '.staging').touch()
            try:
                tmp.mkdir()
                install(tmp)
            finally:
                discard(STAGE)
                discard(tmp)
                (ROOT / '.staging').unlink()
                clean_pending()
        elif not meta:
            raise RuntimeError('No managed installation found')
        elif args.action == 'uninstall':
            uninstall(meta, args.purge)
        elif args.action == 'status':
            print('ZweiScreen', meta['version'], 'running' if running() else 'stopped')
        else:
            if args.action in ('stop', 'restart'):
                stop()
            if args.action != 'stop':
                start(meta)
            if args.action == 'editor':
                webbrowser.open(EDITOR)


if __name__ == '__main__':
    try:
        main()
    except (OSError, ValueError, RuntimeError, subprocess.SubprocessError, EOFError) as exc:
        sys.exit(f'ZweiScreen: {exc}')
