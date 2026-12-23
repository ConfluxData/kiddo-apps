#!/usr/bin/env bash
# CI only. Never install or launch this tooling on the laptop.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
model="$RUNNER_TEMP/model-smoke/ENGLISH.gguf"
test -f "$model"
sdkmanager 'emulator' 'system-images;android-36;google_apis;x86_64'
# Build the emulator ABI before allocating RAM to the emulator. ARM dist/ is already preserved.
./gradlew --no-daemon --console=plain -PciTranslationCheck=true assembleDebug assembleDebugAndroidTest
printf 'no\n' | avdmanager create avd --force --name storyshelf-translation --package 'system-images;android-36;google_apis;x86_64'
test -e /dev/kvm
sudo chmod 666 /dev/kvm
adb="$ANDROID_HOME/platform-tools/adb"
trap '"$adb" emu kill >/dev/null 2>&1 || true' EXIT
"$ANDROID_HOME/emulator/emulator" -avd storyshelf-translation -no-window -no-audio -no-boot-anim \
  -no-snapshot -gpu swiftshader_indirect -memory 3072 -cores 2 > "$RUNNER_TEMP/emulator.log" 2>&1 &
timeout 240 "$adb" wait-for-device
for attempt in $(seq 1 90); do
    if [[ "$("$adb" shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
    sleep 2
done
test "$("$adb" shell getprop sys.boot_completed | tr -d '\r')" = 1
"$adb" shell input keyevent 82
"$adb" push "$model" /data/local/tmp/storyshelf-test-model.gguf
result=0
./gradlew --no-daemon --console=plain -PciTranslationCheck=true connectedDebugAndroidTest || result=$?
mkdir -p translation-evidence
"$adb" exec-out run-as com.confluxdata.storyshelf cat files/translation-smoke.json > translation-evidence/translation-smoke.json || true
exit "$result"
