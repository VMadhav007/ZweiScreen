#!/usr/bin/env bash
# Package only tracked desktop runtime files and shared editor resources from HEAD.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
version=$(git show HEAD:mobile-native/app/build.gradle | awk -F"'" '/versionName / {print $2}')
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
res=mobile-native/app/src/main/res
art=$res/drawable-nodpi
git archive --format=zip --prefix=ZweiScreen-Bridge/ \
    -o "ZweiScreen-Bridge-$version.zip" HEAD -- \
    ':(top,glob)*.py' windows_backend tests docs/*.md README.md Geist-OFL.txt \
    editor-geist.ttf editor-icon.svg editor.css editor.html editor.js snip.js website_icons.json \
    install-linux.sh install-windows.cmd start-editor.cmd start-windows.cmd \
    requirements-windows.txt setup.sh setup.ps1 mobile-native/app/src/main/assets \
    "$res/font/kubeon.otf" "$art/jewel_case.webp" "$art/calendar_*.png" \
    "$art/widget_*.webp" "$art/cassette_*.webp"
