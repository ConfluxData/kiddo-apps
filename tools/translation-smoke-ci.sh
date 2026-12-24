#!/usr/bin/env bash
# CI only. Never install or launch this tooling on the laptop.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
model="$RUNNER_TEMP/model-smoke/ENGLISH.gguf"
test -f "$model"
sdkmanager 'emulator' 'system-images;android-36;google_apis;x86_64'
# Build the emulator ABI before allocating RAM to the emulator. ARM dist/ is already preserved.
./gradlew --no-daemon --console=plain -PciTranslationCheck=true assembleDebug assembleDebugAndroidTest
export ANDROID_USER_HOME="$RUNNER_TEMP/storyshelf-android-home"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
printf 'no\n' | avdmanager create avd --force --name storyshelf-translation \
  --path "$ANDROID_AVD_HOME/storyshelf-translation.avd" --package 'system-images;android-36;google_apis;x86_64'
test -f "$ANDROID_AVD_HOME/storyshelf-translation.ini"
"$ANDROID_HOME/emulator/emulator" -list-avds
test -e /dev/kvm
sudo chmod 666 /dev/kvm
adb="$ANDROID_HOME/platform-tools/adb"
trap '"$adb" emu kill >/dev/null 2>&1 || true' EXIT
"$ANDROID_HOME/emulator/emulator" -avd storyshelf-translation -no-window -no-audio -no-boot-anim \
  -no-snapshot -gpu swiftshader_indirect -memory 3072 -cores 2 > "$RUNNER_TEMP/emulator.log" 2>&1 &
emulator_pid=$!
booted=false
for attempt in $(seq 1 120); do
    if ! kill -0 "$emulator_pid" 2>/dev/null; then cat "$RUNNER_TEMP/emulator.log"; exit 1; fi
    if [[ "$(timeout 5 "$adb" -e shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then booted=true; break; fi
    sleep 2
done
if [[ "$booted" != true ]]; then cat "$RUNNER_TEMP/emulator.log"; exit 1; fi
"$adb" shell input keyevent 82
"$adb" push "$model" /data/local/tmp/storyshelf-test-model.gguf
result=0
./gradlew --no-daemon --console=plain -PciTranslationCheck=true \
  -Pandroid.testInstrumentationRunnerArguments.class=com.confluxdata.storyshelf.MarathiOfflineTest \
  -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true connectedDebugAndroidTest || result=$?
mkdir -p translation-evidence
"$adb" exec-out run-as com.confluxdata.storyshelf cat files/translation-smoke.json > translation-evidence/translation-smoke.json
python3 - <<'PY'
import json
from pathlib import Path
data = json.loads(Path('translation-evidence/translation-smoke.json').read_text())
assert data['offline'] is True and len(data['stories']) == 2, 'Missing real offline generation evidence'
assert all(story['story'] and story['englishDraftTokens'] > 0 for story in data['stories'])
print('Verified offline story evidence: two saved/reloaded Marathi stories')
PY
exit "$result"
