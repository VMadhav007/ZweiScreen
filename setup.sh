#!/usr/bin/env bash
(
set -euo pipefail
[[ $(uname -s) == Linux ]] || exit 1
if [[ ${ZWEISCREEN_VERIFY_ONLY:-} == 1 ]]; then set -- --verify-only; fi
if [[ ${1:-} != --verify-only ]]; then
    (( EUID != 0 )) || { echo 'Run as your desktop user.' >&2; exit 1; }
    exec </dev/tty
fi
if ! /usr/bin/python3 -c 'import sys; sys.exit(sys.version_info < (3,11))' 2>/dev/null; then
    read -rp 'Install Python 3.11+ with apt? [y/N] ' answer
    [[ $answer == [Yy]* ]] || exit 1
    sudo apt-get install python3
fi
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
for file in manage.py distribution.py; do
    curl --proto '=https' --proto-redir '=https' -fsSL --max-time 60 --retry 2 \
        "https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/$file" -o "$tmp/$file"
done
/usr/bin/python3 -E -s "$tmp/manage.py" "${1:-install}"
)
