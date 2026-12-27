"""Run with the private Windows interpreter so COM stays out of the bootstrap."""
from pathlib import Path
import json
import sys
import winreg
from win32com.client import Dispatch

app = Path(__file__).resolve().parent
meta = json.loads((app / 'manifest.json').read_text('utf-8'))
remove = sys.argv[1] == 'remove'
shell = Dispatch('WScript.Shell')
icon = str(app / 'zweiscreen.ico')
base = Path(sys._base_executable)
script = app / 'manage.py'
key = r'Software\Microsoft\Windows\CurrentVersion\Uninstall\ZweiScreen'


def shortcut(folder, name, action, enabled=True):
    path = Path(shell.SpecialFolders(folder)) / (name + '.lnk')
    if remove or not enabled:
        path.unlink(missing_ok=True)
        return
    link = shell.CreateShortcut(str(path))
    link.TargetPath = str(base if action == 'uninstall' else base.with_name('pythonw.exe'))
    link.Arguments = f'"{script}" {action}'
    link.IconLocation = icon + ',0'
    link.WorkingDirectory = str(app.parent)
    link.Description = name
    link.Save()


shortcut('Programs', 'ZweiScreen', 'start')
shortcut('Programs', 'ZweiScreen Editor', 'editor')
shortcut('Programs', 'Uninstall ZweiScreen', 'uninstall')
shortcut('Startup', 'ZweiScreen', 'start', meta['startup'])
shortcut('Desktop', 'ZweiScreen', 'editor', meta['desktop'])
if remove:
    try:
        winreg.DeleteKey(winreg.HKEY_CURRENT_USER, key)
    except FileNotFoundError:
        pass
else:
    with winreg.CreateKey(winreg.HKEY_CURRENT_USER, key) as handle:
        for name, value in dict(DisplayName='ZweiScreen', DisplayVersion=meta['version'],
                Publisher='VMadhav007', DisplayIcon=icon, InstallLocation=str(app.parent),
                UninstallString=f'"{base}" "{script}" uninstall').items():
            winreg.SetValueEx(handle, name, 0, winreg.REG_SZ, value)
