"""USB-provisioned local TLS transport. No LAN sockets until pairing succeeds."""
import base64
import datetime
import ipaddress
import os
from pathlib import Path
import secrets
import selectors
import socket
import ssl
import subprocess
import tempfile
import threading
from contextlib import contextmanager, ExitStack
from http.server import ThreadingHTTPServer

# ADB can outlive the bridge. Never let its server pin the Windows app directory.
ADB_CWD = Path.home() if os.name == "nt" else None
PORT = 8767
ROOT = Path.home() / ".zweiscreen" / "wifi"
NETWORKS = tuple(map(ipaddress.ip_network, ("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16")))


def lan(ip):
    address = ipaddress.ip_address(ip)
    return any(address in network for network in NETWORKS)


def local_ip():
    # UDP connect selects a route without transmitting a packet.
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
            sock.connect(("192.0.2.1", 9))
            ip = sock.getsockname()[0]
            if lan(ip):
                return ip
    except OSError:
        pass
    return ""


def identity():
    path = ROOT / "desktop.pem"
    if not path.exists():
        from cryptography import x509
        from cryptography.hazmat.primitives import hashes, serialization as fmt
        from cryptography.hazmat.primitives.asymmetric import ec

        key = ec.generate_private_key(ec.SECP256R1())
        name = x509.Name([x509.NameAttribute(x509.NameOID.COMMON_NAME, "ZweiScreen")])
        now = datetime.datetime.now(datetime.timezone.utc)
        cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name)
                .public_key(key.public_key()).serial_number(x509.random_serial_number())
                .not_valid_before(now - datetime.timedelta(days=1))
                .not_valid_after(now + datetime.timedelta(days=3650))
                .add_extension(x509.SubjectAlternativeName([x509.DNSName("zweiscreen.invalid")]), False)
                .sign(key, hashes.SHA256()))
        ROOT.mkdir(mode=0o700, parents=True, exist_ok=True)
        with tempfile.NamedTemporaryFile(dir=ROOT, delete=False) as tmp:
            tmp.write(cert.public_bytes(fmt.Encoding.PEM))
            tmp.write(key.private_bytes(fmt.Encoding.PEM, fmt.PrivateFormat.PKCS8, fmt.NoEncryption()))
        os.replace(tmp.name, path)
    pem = path.read_text().partition("-----END CERTIFICATE-----")[0] + "-----END CERTIFICATE-----"
    der = base64.b64encode(ssl.PEM_cert_to_DER_cert(pem)).decode("ascii")
    return path, der


def pair(adb, serial):
    paired = ROOT / "paired"
    if paired.exists() and paired.read_text().splitlines()[0] != serial:
        return  # Never silently transfer an existing pairing to a different phone.
    _, der = identity()
    key = paired.read_text().splitlines()[1] if paired.exists() else secrets.token_hex(32)
    # Keep credentials off the PC command line. All fields use shell-safe alphabets.
    command = ("content call --uri content://com.vmadhav007.phonedeck.nativeapp.pair "
               f"--method pair --arg '{key},{der},{local_ip()}'\n")
    result = subprocess.run([*adb, "shell", "-T", "sh"], cwd=ADB_CWD, input=command.encode("ascii"),
                            capture_output=True, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0), timeout=10)
    if b"paired=true" not in result.stdout:
        print("Wi-Fi pairing unavailable. Install ZweiScreen 1.3 or newer.", flush=True)
        return
    if not paired.exists():
        with open(paired, "x", opener=lambda name, flags: os.open(name, flags, 0o600)) as out:
            out.write(f"{serial}\n{key}\n")
    print("ZweiScreen Wi-Fi paired over USB.", flush=True)


class Wireless(ThreadingHTTPServer):
    # Handshake in a worker so a slow client cannot block transport changes.
    def verify_request(self, request, address):
        return lan(address[0]) and self.slots.acquire(blocking=False)

    def process_request_thread(self, request, address):
        try:
            request.settimeout(5)
            with self.tls.wrap_socket(request, server_side=True, do_handshake_on_connect=False) as secure:
                with self.lock:
                    if not self.active:
                        return
                    self.connections.add(secure)
                try:
                    secure.do_handshake()
                    secure.settimeout(30)
                    self.finish_request(secure, address)
                finally:
                    with self.lock:
                        self.connections.discard(secure)
        except OSError:
            pass
        finally:
            self.slots.release()

    def stop(self):
        with self.lock:
            self.active = False
            for conn in self.connections:
                try:
                    conn.shutdown(socket.SHUT_RDWR)
                except OSError:
                    pass


@contextmanager
def listen(bridge):
    paired = ROOT / "paired"
    if not paired.exists():
        yield
        return
    path, der = identity()
    query = ("ZweiScreen/1/" + der[-24:]).encode()
    with ExitStack() as stack:
        server = stack.enter_context(Wireless(("", PORT), bridge.RequestHandlerClass))
        server.tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        server.tls.load_cert_chain(path)
        server.wifi_key = paired.read_text().splitlines()[1]
        server.active = True
        server.lock = threading.Lock()
        server.connections = set()
        server.slots = threading.BoundedSemaphore(16)
        for attr in ("processes", "metrics", "monitor", "mouse", "playback", "token"):
            setattr(server, attr, getattr(bridge, attr))
        udp = stack.enter_context(socket.socket(socket.AF_INET, socket.SOCK_DGRAM))
        udp.bind(("", PORT))
        wake, signal = map(stack.enter_context, socket.socketpair())
        selector = stack.enter_context(selectors.DefaultSelector())
        for source in (server, udp, wake):
            selector.register(source, selectors.EVENT_READ)

        def serve():
            while server.active:
                for event, _ in selector.select():
                    if event.fileobj is wake:
                        return
                    if event.fileobj is server:
                        server.timeout = 0
                        server.handle_request()
                    else:
                        try:
                            data, peer = udp.recvfrom(128)
                            if data == query and lan(peer[0]):
                                udp.sendto(query, peer)
                        except OSError:
                            pass

        worker = threading.Thread(target=serve, daemon=True)
        worker.start()
        try:
            yield
        finally:
            server.stop()
            signal.sendall(b"x")
            worker.join()
