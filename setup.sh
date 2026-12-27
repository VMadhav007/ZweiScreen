#!/usr/bin/env bash
# Keep the entire installer in one block so a truncated pipe cannot start it.
(
set -euo pipefail
fail() { echo "$*" >&2; exit 1; }
ask() {
    local answer
    read -r -p "$1 [y/N] " answer || fail "Setup cancelled."
    [[ $answer =~ ^[Yy]([Ee][Ss])?$ ]]
}
fetch() { curl --proto '=https' --proto-redir '=https' -fsSL --connect-timeout 15 --speed-limit 100 --speed-time 30 --retry 2 "$@"; }
verified() {
    local file=$1 hash
    hash=$(awk -v name="$file" '$2 == name || $2 == "*"name {print $1}' SHA256SUMS)
    [[ $hash =~ ^[[:xdigit:]]{64}$ ]] || fail "Missing or ambiguous checksum for $file"
    fetch "$base/$file" -o "$file"
    printf '%s  %s\n' "$hash" "$file" | sha256sum -c -
}

verify=false
case ${1:-} in
    --verify-only) verify=true ;;
    '') ;;
    *) fail "Usage: bash setup.sh [--verify-only]" ;;
esac
dest="$HOME/.local/share/ZweiScreen"
if ! $verify; then
    (( EUID != 0 )) || fail "Run as your desktop user without sudo."
    exec </dev/tty
    command -v apt-get >/dev/null || fail "Automatic installation supports Ubuntu and Debian."
    missing=()
    for pkg in python3 adb android-sdk-platform-tools-common python3-cryptography python3-gi \
        python3-pil python3-yaml unzip xdg-utils gir1.2-nm-1.0 pulseaudio-utils bluez ddcutil; do
        if [[ $(dpkg-query -W -f='${db:Status-Status}' "$pkg" 2>/dev/null || true) != installed ]]; then
            missing+=("$pkg")
        fi
    done
    if (( ${#missing[@]} )); then
        echo "Missing packages: ${missing[*]}"
        ask "Install these packages using sudo apt-get?" || fail "Install missing packages and retry."
        sudo apt-get update
        sudo apt-get install -y "${missing[@]}"
    fi
    export PATH="/usr/bin:/bin:$PATH"
fi

tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
cd "$tmp"
repo=https://github.com/VMadhav007/ZweiScreen
url=$(fetch -o /dev/null -w '%{url_effective}' "$repo/releases/latest")
version=${url##*/v}
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "Unexpected release URL: $url"
base="$repo/releases/download/v$version"
echo "Downloading ZweiScreen $version"
fetch "$base/SHA256SUMS" -o SHA256SUMS
zip="ZweiScreen-Bridge-$version.zip"
apk="ZweiScreen-$version.apk"
verified "$zip"
unzip -q "$zip"
[[ -f ZweiScreen-Bridge/install-linux.sh && -f ZweiScreen-Bridge/zweiscreen.py ]] || fail "Unexpected archive layout."
art=ZweiScreen-Bridge/mobile-native/app/src/main/res/drawable-nodpi
for asset in cassette_{4..7} widget_bg{3..7}; do
    [[ -s "$art/$asset.webp" ]] || fail "Incomplete bridge archive: missing $asset.webp"
done
if [[ -f "$dest/zweiscreen.py" ]] && ! $verify; then
    echo "Updating $dest in place. Settings and pairing will be kept."
fi
if $verify; then
    verified "$apk"
    exit 0
fi

if ask "Install or update the Android app over USB?"; then
    verified "$apk"
    echo "Connect one unlocked phone with USB debugging enabled. Accept the phone prompt."
    adb devices
    read -r -p "Press Enter once authorized. "
    adb -d install -r "$apk" || echo "Phone installation failed. Check adb devices and retry. Continuing PC setup."
fi
auto=false
if ask "Start at desktop sign-in? Choose N for this terminal only."; then
    auto=true
    systemctl --user show-environment >/dev/null || fail "Sign in to a systemd desktop session and retry."
fi
unit="${XDG_CONFIG_HOME:-$HOME/.config}/systemd/user/zweiscreen.service"
if [[ -f $unit ]]; then
    grep -Fxq "WorkingDirectory=${dest//%/%%}" "$unit" || fail "Remove the previous installation's startup entry first. See docs/linux.md."
    python3 ZweiScreen-Bridge/startup.py --remove
fi
mkdir -p "$dest"
cp -R ZweiScreen-Bridge/. "$dest/"
cd "$dest"
echo "Installed in $dest"
if $auto; then
    sh install-linux.sh
else
    echo "Leave this terminal open. Press Ctrl+C to stop."
fi
(
    for attempt in {1..20}; do
        if curl -fsS --max-time 1 http://127.0.0.1:8766/ >/dev/null 2>&1; then
            xdg-open http://127.0.0.1:8766/ >/dev/null 2>&1 || echo "Open http://127.0.0.1:8766/"
            exit 0
        fi
        sleep 1
    done
    echo "Editor unavailable. Check the bridge logs."
) &
if $auto; then wait; else python3 zweiscreen.py; fi
)
