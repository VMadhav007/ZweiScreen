"""One ADB event subscription, one active desktop transport."""
import socket
import subprocess
from contextlib import contextmanager, ExitStack, suppress
from threading import Event, Thread

import wifi


def devices(stream):
    while True:
        length = stream.read(4)
        if len(length) != 4:
            raise EOFError
        size = int(length, 16)
        data = stream.read(size)
        if len(data) != size:
            raise EOFError
        rows = [row.split() for row in data.decode().splitlines()]
        phones = [row[0] for row in rows if len(row) >= 2 and row[1] == "device"
                  and ":" not in row[0] and not row[0].startswith("emulator-")
                  and not row[0].endswith("._adb-tls-connect._tcp")]
        yield phones[0] if len(phones) == 1 else None


def switch(stack, bridge, serial, automatic):
    stack.close()
    if serial:
        adb = ["adb", "-d"]
        endpoint = f"tcp:{bridge.server_port}"
        subprocess.run([*adb, "reverse", endpoint, endpoint], cwd=wifi.ADB_CWD, capture_output=True, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
                       check=True, timeout=4)
        print("ZweiScreen USB connected.", flush=True)
        if automatic:
            try:
                wifi.pair(adb, serial)
            except (ImportError, OSError, subprocess.SubprocessError, ValueError, IndexError) as exc:
                print(f"Wi-Fi pairing unavailable: {type(exc).__name__}", flush=True)
    elif automatic:
        try:
            stack.enter_context(wifi.listen(bridge))
        except (OSError, ValueError, IndexError) as exc:
            print(f"Wi-Fi listener unavailable: {exc}", flush=True)


@contextmanager
def maintain_connection(bridge, automatic=True):
    stopped = Event()
    sockets = set()

    def watch():
        with ExitStack() as active:
            current = object()
            delay = 1
            while not stopped.is_set():
                try:
                    subprocess.run(["adb", "start-server"], cwd=wifi.ADB_CWD, capture_output=True, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0), check=True, timeout=8)
                    with socket.create_connection(("127.0.0.1", 5037), timeout=4) as sock:
                        sockets.add(sock)
                        try:
                            if stopped.is_set():
                                return
                            query = b"host:track-devices-l"
                            sock.sendall(b"%04x" % len(query) + query)
                            with sock.makefile("rb") as stream:
                                if stream.read(4) != b"OKAY":
                                    raise OSError("ADB device notifications unavailable")
                                sock.settimeout(None)
                                for serial in devices(stream):
                                    if stopped.is_set():
                                        return
                                    if current != serial:
                                        switch(active, bridge, serial, automatic)
                                        current = serial
                                    delay = 1
                        finally:
                            sockets.discard(sock)
                except (EOFError, ValueError, OSError, subprocess.SubprocessError, IndexError):
                    # Keep a paired phone usable during ADB restarts.
                    current = object()
                    if automatic and not stopped.is_set():
                        with suppress(OSError, ValueError, IndexError):
                            switch(active, bridge, None, True)
                    stopped.wait(delay)
                    delay = min(delay * 2, 60)

    worker = Thread(target=watch, daemon=True)
    worker.start()
    try:
        yield
    finally:
        stopped.set()
        for sock in sockets.copy():
            with suppress(OSError):
                sock.shutdown(socket.SHUT_RDWR)
        worker.join()
