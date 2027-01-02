# Starts a phone emulator. Use: source .github/emulator.sh <API level> [ABI]. Always name the level,
# because a sourced script without arguments sees those of the calling script.
image="system-images;android-${1:-36};google_apis;${2:-x86_64}"
sdk=$ANDROID_HOME
manager=$sdk/cmdline-tools/latest/bin

echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules && sudo udevadm trigger --name-match=kvm
yes 2> /dev/null | "$manager/sdkmanager" "emulator" "platform-tools" "$image" > /dev/null
export ANDROID_AVD_HOME=$HOME/.android/avd
mkdir -p "$ANDROID_AVD_HOME"
echo no | "$manager/avdmanager" create avd --force --name phone --package "$image" --device pixel_6 > /dev/null
printf 'hw.ramSize=4096\nhw.keyboard=yes\nhw.audioInput=yes\n' >> "$ANDROID_AVD_HOME/phone.avd/config.ini"
"$sdk/emulator/emulator" -avd phone -no-window -no-snapshot -no-boot-anim -gpu swiftshader_indirect -cores 4 > /tmp/emulator.log 2>&1 &
adb=$sdk/platform-tools/adb
timeout 300 "$adb" wait-for-device || { tail -40 /tmp/emulator.log; exit 1; }
for _ in $(seq 120); do [ "$("$adb" shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] && break; sleep 2; done
"$adb" shell getprop ro.build.version.release_or_codename
for scale in window_animation_scale transition_animation_scale animator_duration_scale; do "$adb" shell settings put global $scale 0; done
"$adb" shell settings put system screen_off_timeout 1800000
"$adb" shell input keyevent 82

