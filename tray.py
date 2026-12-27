"""Optional desktop indicators, using only bindings already on the machine."""
from pathlib import Path
import os
import subprocess
import sys
import threading
import time
import webbrowser

APP = Path(__file__).resolve().parent
ACTIONS = ('Open Editor', 'Connection Status', 'Restart Bridge', 'Check for Updates', 'Quit ZweiScreen')
last_request = 0


def received():
    global last_request
    last_request = time.monotonic()


def action(index, notify):
    if index == 0:
        webbrowser.open('http://127.0.0.1:8766/')
    elif index == 1:
        notify('Phone activity in the last 30 seconds.' if last_request and time.monotonic() - last_request < 30
               else 'Bridge running. No recent phone requests.')
    elif index == 3:
        def check():
            import tempfile
            from manage import latest, read
            try:
                with tempfile.TemporaryDirectory() as tmp:
                    available = latest(Path(tmp))
                notify(f"Installed {read(APP / 'manifest.json')['version']} · Available {available}")
            except Exception as error:
                notify(str(error))
        threading.Thread(target=check, daemon=True).start()
    else:
        if sys.platform == 'linux' and os.getenv('INVOCATION_ID'):
            subprocess.Popen(['systemctl', '--user', '--no-block',
                              'restart' if index == 2 else 'stop', 'zweiscreen.service'])
            return
        exe = Path(sys._base_executable)
        if sys.platform == 'win32':
            exe = exe.with_name('pythonw.exe')
        subprocess.Popen([exe, APP / 'manage.py', 'restart' if index == 2 else 'stop'],
                         cwd=APP.parent, start_new_session=sys.platform != 'win32')


def windows():
    import win32api
    import win32con as c
    import win32gui as gui

    def message(hwnd, msg, wparam, lparam):
        if msg == c.WM_USER + 1 and lparam in (c.WM_RBUTTONUP, c.WM_LBUTTONUP):
            menu = gui.CreatePopupMenu()
            try:
                for i, label in enumerate(ACTIONS, 1):
                    gui.AppendMenu(menu, c.MF_STRING, i, label)
                gui.SetForegroundWindow(hwnd)
                gui.TrackPopupMenu(menu, c.TPM_RIGHTBUTTON, *gui.GetCursorPos(), 0, hwnd, None)
                gui.PostMessage(hwnd, c.WM_NULL, 0, 0)
            finally:
                gui.DestroyMenu(menu)
        elif msg == c.WM_COMMAND and 1 <= wparam <= len(ACTIONS):
            action(wparam - 1, lambda text: gui.MessageBox(hwnd, text, 'ZweiScreen', c.MB_OK))
        return gui.DefWindowProc(hwnd, msg, wparam, lparam)

    cls = gui.WNDCLASS()
    cls.hInstance = win32api.GetModuleHandle(None)
    cls.lpszClassName = 'ZweiScreen'
    cls.lpfnWndProc = message
    atom = gui.RegisterClass(cls)
    hwnd = gui.CreateWindow(atom, 'ZweiScreen', 0, 0, 0, 0, 0, 0, 0, cls.hInstance, None)
    icon = gui.LoadImage(0, str(APP / 'zweiscreen.ico'), c.IMAGE_ICON, 0, 0,
                         c.LR_LOADFROMFILE | c.LR_DEFAULTSIZE)
    flags = gui.NIF_ICON | gui.NIF_MESSAGE | gui.NIF_TIP
    gui.Shell_NotifyIcon(gui.NIM_ADD, (hwnd, 1, flags, c.WM_USER + 1, icon, 'ZweiScreen'))
    import atexit
    atexit.register(gui.Shell_NotifyIcon, gui.NIM_DELETE, (hwnd, 1))
    gui.PumpMessages()


def linux():
    if not (os.getenv('DISPLAY') or os.getenv('WAYLAND_DISPLAY')):
        return
    import gi
    gi.require_version('AyatanaAppIndicator3', '0.1')
    gi.require_version('Gtk', '3.0')
    from gi.repository import AyatanaAppIndicator3 as ai, Gtk, GLib
    if not Gtk.init_check()[0]:
        return
    indicator = ai.Indicator.new('ZweiScreen', 'zweiscreen', ai.IndicatorCategory.APPLICATION_STATUS)
    menu = Gtk.Menu()

    def notify(text):
        def show():
            dialog = Gtk.MessageDialog(text='ZweiScreen', buttons=Gtk.ButtonsType.OK)
            dialog.format_secondary_text(text)
            dialog.connect('response', lambda window, _: window.destroy())
            dialog.show_all()
        GLib.idle_add(show)

    for i, label in enumerate(ACTIONS):
        item = Gtk.MenuItem.new_with_label(label)
        item.connect('activate', lambda _, index=i: action(index, notify))
        menu.append(item)
    menu.show_all()
    indicator.set_menu(menu)
    indicator.set_status(ai.IndicatorStatus.ACTIVE)
    GLib.MainLoop().run()


def start():
    def worker():
        try:
            windows() if sys.platform == 'win32' else linux()
        except (ImportError, ValueError, OSError):
            pass
    threading.Thread(target=worker, daemon=True).start()
