"""Notify open editor tabs only when the phone changes its wallpaper."""
from contextlib import contextmanager
import json
import select
import socket
import threading

import wallpaper_sync

_lock = threading.Lock()
_listeners = set()


def wake():
    with _lock:
        for signal in _listeners:
            try:
                signal.send(b"1")
            except OSError:
                # A pending signal already wakes the reader to fetch the latest state.
                pass


def listen(handler):
    handler.send_response(200)
    handler.send_header("Content-Type", "text/event-stream")
    handler.send_header("Cache-Control", "no-store")
    handler.end_headers()
    with _subscription() as reader:
        try:
            while True:
                data = json.dumps(wallpaper_sync.summary())
                handler.wfile.write(f"data: {data}\n\n".encode())
                handler.wfile.flush()
                # Sleep until a real change or the browser closes the connection.
                ready, _, _ = select.select([reader, handler.connection], [], [])
                if handler.connection in ready or not reader.recv(4096):
                    return
        except OSError:
            return




@contextmanager
def _subscription():
    reader, signal = socket.socketpair()
    with reader, signal:
        signal.setblocking(False)
        with _lock:
            _listeners.add(signal)
        try:
            yield reader
        finally:
            with _lock:
                _listeners.remove(signal)
