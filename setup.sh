#!/usr/bin/env bash
(
set -euo pipefail
[[ $(uname -s) == Linux ]] || exit 1
if [[ ${ZWEISCREEN_VERIFY_ONLY:-} == 1 ]]; then set -- --verify-only; fi
if [[ ${1:-} != --verify-only ]]; then
    (( EUID != 0 )) || { echo 'Run as your desktop user.' >&2; exit 1; }
    exec </dev/tty
fi
python=/usr/bin/python3
if ! "$python" -c 'import sys; sys.exit(sys.version_info < (3,11))' 2>/dev/null; then
    source /etc/os-release
    case " ${ID:-} ${ID_LIKE:-} " in
        *" opensuse"*|*" suse "*) install=(zypper install --no-recommends python3) ;;
        *" fedora "*) install=(dnf install python3) ;;
        *" arch "*) install=(pacman -S --needed python) ;;
        *" debian "*|*" ubuntu "*) install=(apt-get install python3) ;;
        *) echo 'Install Python 3.11 or newer before running setup.' >&2; exit 1 ;;
    esac
    if [[ -x $python ]]; then
        echo 'The system Python must be 3.11 or newer. Upgrade your distribution first.' >&2
        exit 1
    fi
    read -rp "Install Python using ${install[0]}? [y/N] " answer
    [[ $answer == [Yy]* ]] || exit 1
    sudo "${install[@]}"
fi
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
for file in manage.py distribution.py; do
    curl --proto '=https' --proto-redir '=https' -fsSL --max-time 60 --retry 2 \
        "https://raw.githubusercontent.com/VMadhav007/ZweiScreen/main/$file" -o "$tmp/$file"
done
"$python" -E -s "$tmp/manage.py" "${1:-install}"
)
