#!/usr/bin/env bash
# Puts Console Larp on a virtual Android TV with the program that package-test.sh installed, and changes the menu there.
# Only for the Linux computers of GitHub. The photos of the TV are in the folder shots.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p shots
app=/opt/console-larp/lib/app
adb=$app/pc/platform-tools/adb
image="system-images;android-34;android-tv;x86"
tools=$ANDROID_HOME/cmdline-tools/latest/bin

# Without this the virtual TV may not use the fast way of the processor
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm.rules > /dev/null
sudo udevadm control --reload-rules
sudo udevadm trigger --name-match=kvm
(yes 2> /dev/null || true) | "$tools/sdkmanager" "$image" emulator > /dev/null
# The two tools look in different places when nobody tells them where
export ANDROID_AVD_HOME=$HOME/.android/avd
mkdir -p "$ANDROID_AVD_HOME"
echo no | "$tools/avdmanager" create avd --name tv --package "$image" --device tv_1080p
"$ANDROID_HOME/emulator/emulator" -avd tv -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect > shots/tv.log 2>&1 &
sleep 10
kill -0 $! || { cat shots/tv.log; exit 1; }
timeout 300 "$adb" wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done'
sleep 20

"$adb" install -r "$app/app/build/outputs/apk/debug/app-debug.apk"
"$adb" shell am start -W -n io.github.fish0969.consolelarp/.HomeActivity
sleep 5

ask() {
    echo "{\"jsonrpc\":\"2.0\",\"id\":$1,\"method\":\"tools/call\",\"params\":{\"name\":\"$2\",\"arguments\":$3}}"
}
{
    ask 1 tv_status '{}'
    ask 2 show_menu '{"menu":"PS4 interface"}'
    sleep 15
    ask 3 photo_of_tv '{}'
    ask 4 show_menu '{"menu":"Wii interface"}'
    sleep 15
    ask 5 photo_of_tv '{}'
    sleep 30
} | /opt/console-larp/lib/runtime/bin/java -Djava.awt.headless=true -Dconsole-larp.folder=$app/pc $app/pc/ConsoleLarp.java mcp > shots/answers.txt
python3 - <<'END'
import base64, json
for line in open("shots/answers.txt", encoding="utf-8"):
    answer = json.loads(line)
    result = answer["result"]
    for part in result["content"]:
        if part["type"] == "image":
            open(f"shots/tv-{answer['id']}.jpg", "wb").write(base64.b64decode(part["data"]))
        else:
            print(answer["id"], part["text"])
    assert not result.get("isError"), "The TV did not do it"
END
[ -s shots/tv-3.jpg ] && [ -s shots/tv-5.jpg ]
rm shots/answers.txt
echo "The TV shows the menus."
