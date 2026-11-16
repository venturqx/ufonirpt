# NewPipe "Watch on PC" companion

Mirrors the video of whatever NewPipe is playing in a silent `mpv` window on this PC, while the
audio keeps playing on the phone. The phone sends UDP JSON packets (port `44555`) over the LAN.

Requires `python3` and `mpv` (plus `yt-dlp` for the fallback when a direct stream URL is refused).

## Install

From this folder:

```sh
install -Dm755 newpipe_mpv_daemon.py ~/.local/bin/newpipe_mpv_daemon.py && install -Dm644 newpipe-mpv.service ~/.config/systemd/user/newpipe-mpv.service && systemctl --user daemon-reload && systemctl --user enable --now newpipe-mpv.service
```

Logs: `journalctl --user -u newpipe-mpv -f`. Run by hand instead: `./newpipe_mpv_daemon.py`.

If a firewall is active, allow inbound UDP `44555` from the LAN.

## Use

In the NewPipe main player, tap the computer icon. Long-press it to set the PC's IP address
(default `255.255.255.255`, LAN broadcast; set the PC's IP if your router filters broadcasts).

## Notes

- mpv is started on the first `load` packet and quit on `stop`; closing the window by hand is fine.
- Anyone on the LAN can send packets, so the daemon ignores senders outside private networks and
  only opens YouTube URLs (`googlevideo.com`, `youtube.com`, `youtu.be`). Packets are not
  encrypted: others on the same network can see what is playing.
- Sync thresholds are the constants at the top of the script.

## Packets

| type | fields |
|---|---|
| `load` | `url`, `page_url`, `title`, `position_ms`, `playing`, `speed`, `user_agent` |
| `state` | `playing`, `position_ms`, `speed` |
| `seek` | `position_ms` |
| `heartbeat` | `playing`, `position_ms`, `speed` (every 2 s) |
| `stop` | |
