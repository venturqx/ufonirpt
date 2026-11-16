#!/usr/bin/env python3
"""NewPipe "Watch on PC" companion: mirrors phone playback in a silent mpv window.

Listens for UDP JSON packets from the phone and drives mpv over its JSON IPC socket.
Standard library only.
"""

import argparse
import http.server
import ipaddress
import json
import os
import select
import signal
import socket
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.parse
import urllib.request

DEFAULT_PORT = 44555
DEFAULT_IPC_PATH = os.path.join(os.environ.get("XDG_RUNTIME_DIR", "/tmp"), "newpipe-mpv.sock")

# While playing, drift is corrected smoothly by nudging mpv's speed (there is no audio to
# distort); mpv only seeks when it is further off than SEEK_DRIFT_THRESHOLD.
SYNC_INTERVAL = 0.25
SPEED_DEADBAND = 0.015
SPEED_GAIN = 1.0
SPEED_FACTOR_MIN = 0.7
SPEED_FACTOR_MAX = 1.5
SEEK_DRIFT_THRESHOLD = 1.0
PAUSED_DRIFT_THRESHOLD = 0.085
SEEK_COOLDOWN = 1.5
LATE_PACKET_WINDOW = 0.3
LATE_PACKET_WEIGHT = 0.1
MAX_SEEK_LATENCY = 3.0
IPC_TIMEOUT = 1.0
MPV_START_TIMEOUT = 5.0
PROXY_CHUNK_SIZE = 10 * 1024 * 1024
PROXY_TIMEOUT = 15
DISPLAY_VARS = ("DISPLAY", "WAYLAND_DISPLAY", "XAUTHORITY", "XDG_RUNTIME_DIR")
ALLOWED_HOSTS = ("googlevideo.com", "youtube.com", "youtu.be")


def log(*args):
    print(*args, file=sys.stderr, flush=True)


def is_http_url(value):
    return isinstance(value, str) and value.startswith(("http://", "https://"))


def is_allowed_url(value):
    """Only YouTube urls, so that other devices on the network can't make mpv open anything else."""
    if not is_http_url(value):
        return False
    host = urllib.parse.urlsplit(value).hostname or ""
    return any(host == allowed or host.endswith("." + allowed) for allowed in ALLOWED_HOSTS)


def session_environment():
    """The daemon may start before the graphical session exported its display."""
    env = dict(os.environ)
    if env.get("DISPLAY") or env.get("WAYLAND_DISPLAY"):
        return env
    try:
        out = subprocess.run(
            ["systemctl", "--user", "show-environment"],
            capture_output=True, text=True, timeout=2, check=False).stdout
    except (OSError, subprocess.SubprocessError):
        return env
    for line in out.splitlines():
        key, sep, value = line.partition("=")
        if sep and key in DISPLAY_VARS:
            env.setdefault(key, value)
    return env


class StreamProxy:
    """Serves the current googlevideo stream to mpv on localhost.

    YouTube throttles plain GET downloads of these URLs to a crawl, so the data is fetched the
    way NewPipe does it: POST requests for chunks selected with the "range" query parameter.
    """

    def __init__(self):
        self.lock = threading.Lock()
        self.target = None  # (token, url, size, content_type, user_agent)
        self.token = 0
        self.request_number = 0
        proxy = self

        class Handler(http.server.BaseHTTPRequestHandler):
            protocol_version = "HTTP/1.1"

            def log_message(self, *_args):
                pass

            def do_HEAD(self):
                proxy.serve(self, False)

            def do_GET(self):
                proxy.serve(self, True)

        self.server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.server.daemon_threads = True
        threading.Thread(target=self.server.serve_forever, daemon=True).start()

    def publish(self, url, user_agent):
        """Returns the local url to play instead of url, or None if it can't be proxied."""
        parsed = urllib.parse.urlsplit(url)
        query = urllib.parse.parse_qs(parsed.query)
        host = parsed.hostname or ""
        try:
            size = int(query["clen"][0])
        except (KeyError, ValueError):
            return None
        if not host.endswith(".googlevideo.com") or parsed.path != "/videoplayback":
            return None
        with self.lock:
            self.token += 1
            self.target = (self.token, url, size, query.get("mime", ["video/mp4"])[0],
                           user_agent)
            return "http://127.0.0.1:%d/%d" % (self.server.server_address[1], self.token)

    def fetch(self, url, start, end, user_agent):
        with self.lock:
            self.request_number += 1
            number = self.request_number
        request = urllib.request.Request(
            "%s&rn=%d&range=%d-%d" % (url, number, start, end), data=b"x\x00", method="POST")
        if user_agent:
            request.add_header("User-Agent", user_agent)
        return urllib.request.urlopen(request, timeout=PROXY_TIMEOUT)

    def serve(self, handler, with_body):
        with self.lock:
            target = self.target
        if target is None or handler.path != "/%d" % target[0]:
            handler.send_error(404)
            return
        _, url, size, content_type, user_agent = target
        start, end = 0, size - 1
        requested = handler.headers.get("Range", "")
        if requested.startswith("bytes="):
            first, _, last = requested[6:].partition("-")
            try:
                start = int(first)
                if last:
                    end = min(int(last), size - 1)
            except ValueError:
                handler.send_error(400)
                return
            if start > end:
                handler.send_error(416)
                return
            handler.send_response(206)
            handler.send_header("Content-Range", "bytes %d-%d/%d" % (start, end, size))
        else:
            handler.send_response(200)
        handler.send_header("Accept-Ranges", "bytes")
        handler.send_header("Content-Type", content_type)
        handler.send_header("Content-Length", str(end - start + 1))
        handler.end_headers()
        if not with_body:
            return
        position = start
        try:
            while position <= end:
                chunk_end = min(position + PROXY_CHUNK_SIZE - 1, end)
                with self.fetch(url, position, chunk_end, user_agent) as response:
                    while True:
                        data = response.read(65536)
                        if not data:
                            break
                        handler.wfile.write(data)
                        position += len(data)
                if position <= chunk_end:
                    raise OSError("short read from upstream")
        except (OSError, urllib.error.URLError) as e:
            if not isinstance(e, (BrokenPipeError, ConnectionResetError)):
                log("proxy:", e)
            handler.close_connection = True


class Mpv:
    def __init__(self, ipc_path, mpv_bin):
        self.ipc_path = ipc_path
        self.mpv_bin = mpv_bin
        self.proc = None
        self.sock = None
        self.buf = b""
        self.events = []
        self.request_id = 0

    def alive(self):
        return self.proc is not None and self.proc.poll() is None and self.sock is not None

    def fileno(self):
        return self.sock.fileno()

    def start(self):
        self.close()
        try:
            os.unlink(self.ipc_path)
        except FileNotFoundError:
            pass
        self.proc = subprocess.Popen([
            self.mpv_bin,
            "--no-audio",
            "--input-ipc-server=" + self.ipc_path,
            "--idle=yes",
            "--force-window=immediate",
            "--fullscreen",
            "--cache=yes",
            "--demuxer-max-bytes=150MiB",
            "--ytdl-format=bestvideo[height<=?1080]/best",
        ], stdin=subprocess.DEVNULL, env=session_environment())
        deadline = time.monotonic() + MPV_START_TIMEOUT
        while time.monotonic() < deadline:
            if self.proc.poll() is not None:
                break
            try:
                sock = socket.socket(socket.AF_UNIX, socket.SOCK_STREAM)
                sock.connect(self.ipc_path)
                self.sock = sock
                self.buf = b""
                self.events = []
                return True
            except OSError:
                sock.close()
                time.sleep(0.05)
        log("mpv did not come up")
        self.close()
        return False

    def close(self):
        if self.sock is not None:
            try:
                self.sock.close()
            except OSError:
                pass
            self.sock = None
        if self.proc is not None:
            if self.proc.poll() is None:
                self.proc.terminate()
                try:
                    self.proc.wait(timeout=2)
                except subprocess.TimeoutExpired:
                    self.proc.kill()
                    self.proc.wait()
            self.proc = None

    def _read_messages(self, timeout):
        """Returns the decoded messages available within timeout, None if mpv went away."""
        try:
            ready, _, _ = select.select([self.sock], [], [], timeout)
            if not ready:
                return []
            chunk = self.sock.recv(65536)
        except OSError:
            chunk = b""
        if not chunk:
            self.close()
            return None
        self.buf += chunk
        *lines, self.buf = self.buf.split(b"\n")
        messages = []
        for line in lines:
            try:
                messages.append(json.loads(line))
            except ValueError:
                pass
        return messages

    def command(self, *args):
        """Runs an mpv command, returns (ok, data)."""
        if not self.alive():
            return False, None
        self.request_id += 1
        request_id = self.request_id
        payload = json.dumps({"command": list(args), "request_id": request_id}) + "\n"
        try:
            self.sock.sendall(payload.encode())
        except OSError:
            self.close()
            return False, None
        deadline = time.monotonic() + IPC_TIMEOUT
        while True:
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                return False, None
            messages = self._read_messages(remaining)
            if messages is None:
                return False, None
            reply = None
            for message in messages:
                if "event" in message:
                    self.events.append(message)
                elif message.get("request_id") == request_id:
                    reply = message
            if reply is not None:
                return reply.get("error") == "success", reply.get("data")

    def get(self, name):
        ok, data = self.command("get_property", name)
        return data if ok else None

    def set(self, name, value):
        return self.command("set_property", name, value)[0]

    def take_events(self):
        """Drains pending events without blocking."""
        if self.alive():
            messages = self._read_messages(0)
            for message in messages or []:
                if "event" in message:
                    self.events.append(message)
        events, self.events = self.events, []
        return events


class Daemon:
    def __init__(self, mpv, debug, offset):
        self.mpv = mpv
        self.debug = debug
        self.offset = offset
        self.mpv_speed = None
        self.proxy = StreamProxy()
        self.direct_url = None
        self.page_url = None
        self.title = None
        self.using_fallback = False
        self.cooldown_until = 0.0
        self.seek_latency = 0.0
        self.calibrate = False
        # last state reported by the phone: (position_s, playing, speed, monotonic time)
        self.phone = (0.0, False, 1.0, time.monotonic())

    def remember(self, msg, smooth=False):
        try:
            position = float(msg.get("position_ms", 0)) / 1000.0
            speed = float(msg.get("speed", 1.0))
        except (TypeError, ValueError):
            return None
        if speed <= 0:
            speed = 1.0
        position = max(position, 0.0)
        playing = bool(msg.get("playing", self.phone[1]))
        if smooth and playing and self.phone[1] and speed == self.phone[2]:
            # a packet can be delayed by the network but never arrive early, so a position
            # slightly behind the prediction is mostly latency jitter
            predicted = self.phone_position_now()
            error = position - predicted
            if -LATE_PACKET_WINDOW < error < 0:
                position = predicted + error * LATE_PACKET_WEIGHT
        self.phone = (position, playing, speed, time.monotonic())
        return self.phone

    def phone_position_now(self):
        position, playing, speed, at = self.phone
        if playing:
            position += (time.monotonic() - at) * speed
        return position

    def set_speed(self, speed):
        if self.mpv_speed is None or abs(speed - self.mpv_speed) > 0.002:
            self.mpv.set("speed", round(speed, 3))
            self.mpv_speed = speed

    def seek(self, target, compensate):
        if compensate:
            target += self.phone[2] * self.seek_latency
        self.mpv.set("time-pos", max(target, 0.0))
        self.cooldown_until = time.monotonic() + SEEK_COOLDOWN
        self.calibrate = compensate

    def sync(self):
        """Brings mpv towards where the phone is right now."""
        if not self.mpv.alive() or self.direct_url is None:
            return
        _, playing, speed, _ = self.phone
        if self.mpv.get("seeking"):
            return
        current = self.mpv.get("time-pos")
        if current is None:
            return
        target = self.phone_position_now() + self.offset
        drift = target - current
        can_seek = time.monotonic() >= self.cooldown_until
        if not playing:
            if abs(drift) > PAUSED_DRIFT_THRESHOLD and can_seek:
                self.seek(target, False)
            return
        if self.mpv.get("core-idle"):
            return  # mpv is buffering, let it catch up
        if self.calibrate:
            # what is left after a compensated seek is the error of the latency estimate
            self.calibrate = False
            if abs(drift) < MAX_SEEK_LATENCY:
                self.seek_latency = min(max(self.seek_latency + drift, 0.0), MAX_SEEK_LATENCY)
        if abs(drift) > SEEK_DRIFT_THRESHOLD:
            self.set_speed(speed)
            if can_seek:
                self.seek(target, True)
        elif abs(drift) < SPEED_DEADBAND:
            self.set_speed(speed)
        else:
            factor = min(max(1.0 + drift * SPEED_GAIN, SPEED_FACTOR_MIN), SPEED_FACTOR_MAX)
            self.set_speed(speed * factor)

    def load_into_mpv(self, url, title, user_agent):
        _, playing, speed, _ = self.phone
        if user_agent:
            self.mpv.set("options/user-agent", str(user_agent))
        if title:
            self.mpv.set("options/force-media-title", str(title))
        self.mpv.set("options/start", "%.3f" % max(self.phone_position_now() + self.offset, 0))
        self.mpv_speed = None
        self.set_speed(speed)
        self.mpv.set("pause", not playing)
        self.mpv.command("loadfile", url, "replace")
        self.cooldown_until = time.monotonic() + SEEK_COOLDOWN
        self.calibrate = False

    def on_load(self, msg):
        url = msg.get("url")
        if not is_allowed_url(url):
            log("load: refusing url", repr(url)[:80])
            return
        if self.remember(msg) is None:
            return
        if self.mpv.alive() and url == self.direct_url:
            # the phone repeats load packets in case one got lost
            self.on_state(msg)
            return
        if not self.mpv.alive() and not self.mpv.start():
            return
        page_url = msg.get("page_url")
        self.direct_url = url
        self.page_url = page_url if is_allowed_url(page_url) and page_url != url else None
        self.using_fallback = False
        self.title = msg.get("title")
        log("load:", self.title or url[:80])
        if self.debug:
            log("load packet:", json.dumps(msg))
        user_agent = msg.get("user_agent")
        self.load_into_mpv(self.proxy.publish(url, user_agent) or url, self.title, user_agent)

    def on_state(self, msg):
        if self.remember(msg) is None or not self.mpv.alive():
            return
        self.mpv.set("pause", not self.phone[1])
        self.sync()

    def on_seek(self, msg):
        try:
            position = float(msg["position_ms"]) / 1000.0
        except (KeyError, TypeError, ValueError):
            return
        _, playing, speed, _ = self.phone
        self.phone = (max(position, 0.0), playing, speed, time.monotonic())
        self.cooldown_until = 0.0
        self.sync()

    def on_heartbeat(self, msg):
        if self.remember(msg, smooth=True) is None or not self.mpv.alive():
            return
        if self.mpv.get("pause") == self.phone[1]:
            self.mpv.set("pause", not self.phone[1])
        self.sync()

    def on_stop(self, _msg):
        self.direct_url = None
        self.page_url = None
        if self.mpv.alive():
            log("stop")
            self.mpv.command("quit")
        self.mpv.close()

    def handle_packet(self, msg):
        handler = {
            "load": self.on_load,
            "state": self.on_state,
            "seek": self.on_seek,
            "heartbeat": self.on_heartbeat,
            "stop": self.on_stop,
        }.get(msg.get("type"))
        if handler is not None:
            handler(msg)

    def handle_mpv_events(self):
        for event in self.mpv.take_events():
            if (event.get("event") == "end-file" and event.get("reason") == "error"
                    and self.page_url and not self.using_fallback):
                log("direct stream failed, falling back to", self.page_url)
                self.using_fallback = True
                self.load_into_mpv(self.page_url, self.title, None)
        if self.mpv.proc is not None and not self.mpv.alive():
            # window closed by the user; stay quiet until the next load
            self.mpv.close()
            self.direct_url = None


def read_packets(udp):
    """Reads everything queued, keeping a heartbeat only if nothing newer follows it."""
    packets = []
    while True:
        try:
            data, (sender, _) = udp.recvfrom(65535)
        except BlockingIOError:
            break
        if not ipaddress.ip_address(sender).is_private:
            continue  # only devices on the local network may control mpv
        try:
            msg = json.loads(data)
        except ValueError:
            continue
        if isinstance(msg, dict):
            packets.append(msg)
    return [msg for i, msg in enumerate(packets)
            if msg.get("type") != "heartbeat" or i == len(packets) - 1]


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--port", type=int, default=DEFAULT_PORT)
    parser.add_argument("--bind", default="0.0.0.0")
    parser.add_argument("--ipc", default=DEFAULT_IPC_PATH)
    parser.add_argument("--mpv", default="mpv")
    parser.add_argument("--offset-ms", type=float, default=0.0,
                        help="shift the video: positive shows it ahead of the phone's position")
    parser.add_argument("--debug", action="store_true", help="log full load packets")
    args = parser.parse_args()

    udp = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    udp.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    udp.bind((args.bind, args.port))
    udp.setblocking(False)

    mpv = Mpv(args.ipc, args.mpv)
    daemon = Daemon(mpv, args.debug, args.offset_ms / 1000.0)

    def shutdown(_signum, _frame):
        raise SystemExit(0)
    signal.signal(signal.SIGTERM, shutdown)
    signal.signal(signal.SIGINT, shutdown)

    log("listening on %s:%d" % (args.bind, args.port))
    try:
        while True:
            watched = [udp, mpv] if mpv.alive() else [udp]
            ready, _, _ = select.select(watched, [], [], SYNC_INTERVAL)
            if udp in ready:
                for msg in read_packets(udp):
                    daemon.handle_packet(msg)
            else:
                daemon.sync()
            daemon.handle_mpv_events()
    finally:
        mpv.close()


if __name__ == "__main__":
    main()
