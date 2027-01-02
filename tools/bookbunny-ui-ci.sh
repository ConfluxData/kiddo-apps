#!/usr/bin/env bash
# GitHub-hosted CI only: never install or launch Android tools on the laptop.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
sdkmanager 'emulator' 'system-images;android-36;google_apis;x86_64'
# ARM64 dist/ was preserved by the earlier APK step.
./gradlew --no-daemon --console=plain -PciTranslationCheck=true assembleDebug assembleDebugAndroidTest
export ANDROID_USER_HOME="$RUNNER_TEMP/bookbunny-ui-android-home"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
printf 'no\n' | avdmanager create avd --force --name bookbunny-ui \
  --path "$ANDROID_AVD_HOME/bookbunny-ui.avd" --package 'system-images;android-36;google_apis;x86_64'
test -e /dev/kvm
sudo chmod 666 /dev/kvm
adb="$ANDROID_HOME/platform-tools/adb"
trap '"$adb" emu kill >/dev/null 2>&1 || true' EXIT
"$ANDROID_HOME/emulator/emulator" -avd bookbunny-ui -no-window -no-audio -no-boot-anim \
  -no-snapshot -gpu swiftshader_indirect -memory 3072 -cores 2 > "$RUNNER_TEMP/bookbunny-ui-emulator.log" 2>&1 &
emulator_pid=$!
booted=false
for attempt in $(seq 1 120); do
    if ! kill -0 "$emulator_pid" 2>/dev/null; then cat "$RUNNER_TEMP/bookbunny-ui-emulator.log"; exit 1; fi
    if [[ "$(timeout 5 "$adb" -e shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then booted=true; break; fi
    sleep 2
done
if [[ "$booted" != true ]]; then cat "$RUNNER_TEMP/bookbunny-ui-emulator.log"; exit 1; fi
# sys.boot_completed is set before the first-boot launcher/System UI work settles.
# Resizing during that work can leave an OS ANR dialog over every app test.
sleep 20
"$adb" shell input keyevent 82
"$adb" shell wm size 820x1800
"$adb" shell wm density 320
"$adb" shell settings put global window_animation_scale 0
"$adb" shell settings put global transition_animation_scale 0
"$adb" shell settings put global animator_duration_scale 0
"$adb" shell cmd connectivity airplane-mode enable
"$adb" shell svc wifi disable
"$adb" shell svc data disable
sleep 10
result=0
./gradlew --no-daemon --console=plain -PciTranslationCheck=true \
  -Pandroid.testInstrumentationRunnerArguments.class=com.confluxdata.storyshelf.BookBunnyUiTest \
  -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true connectedDebugAndroidTest || result=$?
mkdir -p ui-evidence
"$adb" logcat -d -v threadtime > ui-evidence/logcat.txt || true
"$adb" shell dumpsys activity lastanr > ui-evidence/last-anr.txt || true
"$adb" exec-out run-as com.confluxdata.storyshelf tar -cf - -C files bookbunny-ui > ui-evidence/screens.tar || true
if [[ -s ui-evidence/screens.tar ]]; then tar -xf ui-evidence/screens.tar -C ui-evidence; fi
exit "$result"
