#!/usr/bin/env bash
# Starts an emulator and runs :devicetest against the release-like build.
set -uo pipefail
image="system-images;android-36;google_apis;x86_64"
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

# The part to run: BehaviourTest, StartupTest or ProfileGenerator.
part=$1
extra=()
[ "$part" = ProfileGenerator ] && extra=(-Pprofile)
"$adb" logcat -c
timeout 1500 .github/gradle.sh :devicetest:connectedBenchmarkAndroidTest "${extra[@]}" \
  "-Pandroid.testInstrumentationRunnerArguments.class=com.jodmdia.drumtuner.device.$part"
status=$?
"$adb" logcat -d -b crash | tail -60
output=devicetest/build/outputs
find "$output/androidTest-results" -name "TEST-*.xml" -exec cat {} + | grep -E "<testsuite |<testcase|<failure" | cut -c1-500
mkdir -p /tmp/device
cp -r "$output/connected_android_test_additional_output" /tmp/device 2> /dev/null
find /tmp/device -name "*benchmarkData.json" -exec cat {} + | grep -A8 -E '"timeTo|"name"' | head -80
find /tmp/device -name "*.perfetto-trace" -delete
echo "@@@BEGIN"
tar czf - -C /tmp/device . | base64 -w 20000
echo "@@@END"
exit $status
