"""Control only the computer's integrated panel, independently of DDC/CI."""
import subprocess
import sys
import time
from pathlib import Path


def linux_level(value=None, root=Path("/sys/class/backlight")):
    devices = sorted(root.iterdir())
    panel = next((d for d in devices if d.name in ("intel_backlight", "amdgpu_bl0")),
                 devices[0] if devices else None)
    if panel is None:
        raise OSError("No backlight")
    maximum = int((panel / "max_brightness").read_text())
    if maximum <= 0:
        raise OSError("Invalid backlight range")
    if value is not None:
        level = max(1, round(maximum * value))
        subprocess.run(["busctl", "--system", "call", "org.freedesktop.login1",
                        "/org/freedesktop/login1/session/auto", "org.freedesktop.login1.Session",
                        "SetBrightness", "ssu", "backlight", panel.name, str(level)],
                       timeout=3, check=True, capture_output=True)
    return int((panel / "brightness").read_text()) / maximum


def windows_level(value=None):
    import pythoncom
    pythoncom.CoInitialize()
    try:
        return _windows_level(value)
    finally:
        pythoncom.CoUninitialize()


def _windows_level(value):
    import win32com.client
    wmi = win32com.client.GetObject(r"winmgmts:\\.\root\WMI")
    panel = next(p for p in wmi.ExecQuery("SELECT * FROM WmiMonitorBrightness") if p.Active)
    if value is None:
        return panel.CurrentBrightness / 100
    control = next(p for p in wmi.ExecQuery("SELECT * FROM WmiMonitorBrightnessMethods")
                   if p.InstanceName == panel.InstanceName)
    level = max(1, round(value * 100))
    # Bind by WMI property name rather than relying on COM argument order.
    method = control.Methods_.Item("WmiSetBrightness")
    inputs = method.InParameters.SpawnInstance_()
    inputs.Properties_.Item("Timeout").Value = 0
    inputs.Properties_.Item("Brightness").Value = level
    result = control.ExecMethod_("WmiSetBrightness", inputs)
    if result is None:
        # Some Windows drivers apply the change without returning an output object.
        for _ in range(10):
            if round(_windows_level(None) * 100) == level:
                return level / 100
            time.sleep(0.05)
        raise OSError("Brightness change could not be confirmed")
    status = result.Properties_.Item("ReturnValue").Value
    if status != 0:
        raise OSError(f"Brightness change failed (WMI status {status})")
    return level / 100


def state(value=None):
    if value is not None and not 0 <= value <= 1:
        raise ValueError
    try:
        if sys.platform.startswith("linux"):
            return {"brightness": linux_level(value)}
        if sys.platform == "win32":
            return {"brightness": windows_level(value)}
    except Exception as exc:
        raise OSError("PC backlight unavailable. Check built-in display permissions.") from exc
    raise OSError("Built-in display brightness is unsupported on this PC.")
