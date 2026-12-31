#!/usr/bin/env bash
# Unpacks what pc/pack.sh made, like somebody who downloaded it, and starts it. It leaves pictures in the folder shots.
# Only for the computers of GitHub, because it installs the program. On Linux it needs a screen: xvfb-run bash tests/package-test.sh
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p shots
shots=$PWD/shots
# A space and an accent, because names of users have them too
place=$(mktemp -d)/"próba mappa"
mkdir -p "$place"

case "$(uname -s)" in
    MINGW*|MSYS*)
        (cd "$place" && jar --extract --file "$(cygpath -w "$OLDPWD/dist/console-larp-windows.zip")")
        start=$place/"Console Larp/Console Larp.exe" app=$place/"Console Larp/app" java=$place/"Console Larp/runtime/bin/java.exe"
        shots=$(cygpath -m "$shots") here=$(cygpath -m "$app/pc")
        photo() {
            powershell -NoProfile -Command "Add-Type -AssemblyName System.Windows.Forms, System.Drawing
                \$all = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds; \$picture = New-Object System.Drawing.Bitmap \$all.Width, \$all.Height
                [System.Drawing.Graphics]::FromImage(\$picture).CopyFromScreen(0, 0, 0, 0, \$all.Size); \$picture.Save('$1')"
        } ;;
    Darwin)
        hdiutil attach -nobrowse -mountpoint "$place/dmg" dist/console-larp-mac-*.dmg
        ls -la "$place/dmg"
        cp -R "$place/dmg/Console Larp.app" /Applications
        hdiutil detach "$place/dmg"
        inside="/Applications/Console Larp.app/Contents"
        codesign --verify --deep "/Applications/Console Larp.app"
        start=$inside/"MacOS/Console Larp" app=$inside/app java=$inside/runtime/Contents/Home/bin/java here=$app/pc
        photo() { screencapture -x "$1"; } ;;
    Linux)
        tar -C "$place" -xzf dist/console-larp-linux.tar.gz
        "$place/Console Larp/bin/Console Larp" check Xbox "$shots/folder.png"
        [ -s "$shots/folder.png" ]
        sudo dpkg -i dist/console-larp-linux.deb
        start="/opt/console-larp/bin/Console Larp" app=/opt/console-larp/lib/app java=/opt/console-larp/lib/runtime/bin/java here=$app/pc
        photo() { import -window root "$1"; } ;;
esac

echo "--- Starts without a window and draws its first page"
"$start" check PlayStation "$shots/page.png"
[ -s "$shots/page.png" ]

echo "--- Has its own ADB"
"$app/pc/platform-tools/adb" version

echo "--- The window opens and stays open"
"$start" &
window=$!
sleep 12
photo "$shots/window.png"
kill -0 $window
kill $window || true

echo "--- Answers an AI, the same way the switches on the AI page start it"
answer=$({
    echo '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"test","version":"1"}}}'
    echo '{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"tv_status","arguments":{}}}'
    sleep 20
} | "$java" -Djava.awt.headless=true "-Dconsole-larp.folder=$here" "$here/ConsoleLarp.java" mcp)
echo "$answer" | cut -c1-300
grep -q '"id":2.*No TV yet' <<< "$answer"
echo "The package works."
