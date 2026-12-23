#!/bin/sh
# Install in the signed-in user's desktop session from the extracted directory.
set -eu
cd "$(dirname "$0")"
if [ "$(id -u)" -eq 0 ]; then
    echo "Run this installer as your desktop user without sudo." >&2
    exit 1
fi
for tool in python3 adb systemctl busctl; do
    if ! command -v "$tool" >/dev/null; then
        echo "Missing $tool. See Linux setup in README.md." >&2
        exit 1
    fi
done
exec python3 startup.py "$@"
