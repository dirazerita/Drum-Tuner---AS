#!/usr/bin/env bash
# Starts an emulator and runs :devicetest against the release-like build.
set -uo pipefail
source .github/emulator.sh 36

# The part to run: BehaviourTest, StartupTest or ProfileGenerator.
part=$1
extra=("${@:2}")
[ "$part" = ProfileGenerator ] && extra+=(-Pprofile)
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
