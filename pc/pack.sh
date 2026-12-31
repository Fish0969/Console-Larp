#!/usr/bin/env bash
# Packs the program for the kind of computer this runs on, together with a small Java, ADB and the app for the TV,
# so that nothing else has to be installed. The result is in the folder dist.
# Needs a JDK 21, and the app has to be built before. GitHub does all of it, see .github/workflows/packages.yml
set -euo pipefail
cd "$(dirname "$0")/.."

version=$(sed -n "s/.*versionName '\(.*\)'.*/\1/p" app/build.gradle)
apk=app/build/outputs/apk/debug/app-debug.apk
modules=java.desktop,java.net.http,java.prefs,jdk.compiler,jdk.crypto.ec
case "$(uname -s) $(uname -m)" in
    MINGW*|MSYS*) system=windows tools=win icon=ico modules+=,jdk.accessibility ;;
    "Darwin arm64") system=mac-apple-chip tools=darwin icon=icns ;;
    "Darwin x86_64") system=mac-intel tools=darwin icon=icns ;;
    "Linux x86_64") system=linux tools=linux icon=png ;;
    *) echo "There is no ADB from Google for this computer." >&2; exit 1 ;;
esac
name=console-larp-$system
out=build/pack
input=$out/input
rm -rf "$out" dist
mkdir -p "$input/$(dirname "$apk")" dist

# The same folders as in the project, so the program finds everything where it always is. Claude and ChatGPT need the code
cp -R pc tests gradle gradlew gradlew.bat gradle.properties settings.gradle "$input"
rm -r "$input"/pc/{icons,pack.sh,start.bat}
cp -R app/src app/build.gradle "$input/app"
cp "$apk" "$input/$apk"

# Classes start much faster than the code. They are not in the jar, so that an AI can replace them
javac -encoding UTF-8 -d "$input/classes" pc/ConsoleLarp.java
echo 'Class-Path: classes/' > "$out/manifest"
jar --create --file "$input/start.jar" --manifest "$out/manifest"

curl -fsSL -o "$out/tools.zip" "https://dl.google.com/android/repository/platform-tools_r37.0.0-$tools.zip"
# Not every computer has unzip, but there is always Java. It forgets that adb is a program
(cd "$out" && jar --extract --file tools.zip)
mkdir "$input/pc/platform-tools"
for file in adb adb.exe AdbWinApi.dll AdbWinUsbApi.dll libwinpthread-1.dll NOTICE.txt; do
    if [ -e "$out/platform-tools/$file" ]; then cp "$out/platform-tools/$file" "$input/pc/platform-tools"; fi
done
chmod +x "$input"/pc/platform-tools/adb*

jlink --add-modules "$modules" --strip-java-debug-attributes --no-header-files --no-man-pages --compress zip-6 --output "$out/java"
# $APPDIR is filled in by the program itself when it starts
jpackage --type app-image --name "Console Larp" --app-version "$version" --vendor Fish0969 --description "Console menus for Android TV" \
    --input "$input" --main-jar start.jar --main-class ConsoleLarp --runtime-image "$out/java" --icon "pc/icons/console-larp.$icon" \
    --java-options '-Dconsole-larp.folder=$APPDIR/pc' --java-options -Xmx512m --dest "$out"

case $system in
    windows) jar --create --no-manifest --file "dist/$name.zip" -C "$out" "Console Larp" ;;
    mac-*)
        jpackage --type dmg --name "Console Larp" --app-version "$version" --app-image "$out/Console Larp.app" --dest "$out"
        mv "$out"/*.dmg "dist/$name.dmg" ;;
    linux)
        tar -C "$out" -czf "dist/$name.tar.gz" "Console Larp"
        # The same for Debian, Ubuntu and Mint, where a double click installs it and it gets a place in the menu
        deb=$out/deb
        mkdir -p "$deb/DEBIAN" "$deb/opt" "$deb/usr/share/applications"
        cp -R "$out/Console Larp" "$deb/opt/console-larp"
        cat > "$deb/DEBIAN/control" <<END
Package: console-larp
Version: $version
Architecture: amd64
Maintainer: Fish0969 <https://github.com/Fish0969/Console-Larp>
Section: utils
Priority: optional
Depends: libc6, zlib1g, libx11-6, libxext6, libxi6, libxrender1, libxtst6, libfreetype6, libfontconfig1
Description: Console menus for Android TV
 Puts home screens that look like console menus on an Android TV or Google TV.
END
        cat > "$deb/usr/share/applications/console-larp.desktop" <<END
[Desktop Entry]
Type=Application
Name=Console Larp
Comment=Console menus for Android TV
Exec="/opt/console-larp/bin/Console Larp"
Icon=/opt/console-larp/lib/Console Larp.png
Categories=Utility;
StartupWMClass=ConsoleLarp
END
        # Older Debians only know xz
        dpkg-deb --root-owner-group -Zxz --build "$deb" "dist/$name.deb" ;;
esac
ls -l dist
