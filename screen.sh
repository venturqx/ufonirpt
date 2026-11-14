#!/usr/bin/env bash
# Usage: ./screen.sh [name]  -> .screens/<timestamp>[-name].png
set -euo pipefail
cd "$(dirname "$0")"

pick_device() {
  # Prefer a USB device; fall back to any ready device (e.g. wireless).
  adb devices | awk 'NR>1 && $2=="device" {print $1}' | sort -t: -k2 | head -1
}

adb start-server >/dev/null 2>&1
serial=$(pick_device)
if [[ -z $serial ]]; then
  echo "Waiting for device..." >&2
  timeout 20 adb wait-for-device || true
  serial=$(pick_device)
fi
if [[ -z $serial ]]; then
  if adb devices | grep -q unauthorized; then
    echo "Device unauthorized: accept the USB debugging prompt once with 'Always allow'." >&2
  else
    echo "No device found. Is USB debugging enabled and the cable data-capable?" >&2
  fi
  exit 1
fi

a() { adb -s "$serial" "$@"; }

if ! a shell dumpsys power 2>/dev/null | grep -q 'mWakefulness=Awake'; then
  a shell input keyevent KEYCODE_WAKEUP
  a shell wm dismiss-keyguard >/dev/null 2>&1 || true
  sleep 0.7
fi

mkdir -p .screens
out=".screens/$(date +%Y%m%d-%H%M%S)${1:+-$1}.png"
a exec-out screencap -p > "$out"
echo "$out"
