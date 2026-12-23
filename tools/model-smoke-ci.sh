#!/usr/bin/env bash
# Invoked only on GitHub Actions. No Android or host inference tooling on the laptop.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
root="$RUNNER_TEMP/model-smoke"
runtime="$RUNNER_TEMP/llama-host"
cmake -S third_party/llama.cpp -B "$runtime" -DCMAKE_BUILD_TYPE=Release \
  -DBUILD_SHARED_LIBS=OFF -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_EXAMPLES=OFF \
  -DLLAMA_BUILD_TOOLS=OFF -DLLAMA_BUILD_COMMON=OFF -DLLAMA_BUILD_SERVER=OFF \
  -DLLAMA_CURL=OFF -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DGGML_LLAMAFILE=OFF
cmake --build "$runtime" --parallel 4 --target llama
mapfile -t libraries < <(find "$runtime" -name '*.a' -type f | sort)
g++ -std=c++17 -O3 -pthread -Iapp/src/main/cpp -Ithird_party/llama.cpp/include \
  -Ithird_party/llama.cpp/ggml/include app/src/test/cpp/model_smoke.cpp \
  -Wl,--start-group "${libraries[@]}" -Wl,--end-group -ldl -o "$runtime/story-smoke"
python3 - "$root" "$runtime/story-smoke" <<'PY'
import hashlib, json, subprocess, sys, urllib.request
from pathlib import Path
root, executable = Path(sys.argv[1]), sys.argv[2]
models = json.loads((root / 'models.json').read_text())
cases = json.loads((root / 'cases.json').read_text())
# Fixture artifacts can include old results. Never treat them as a new completion.
(root / 'publication.txt').unlink(missing_ok=True)
for case in cases:
    for suffix in ('.result', '.stats.txt', '.story.txt'):
        (root / (case['name'] + suffix)).unlink(missing_ok=True)
for key, spec in models.items():
    path = root / (key + '.gguf')
    digest, count = hashlib.sha256(), 0
    with urllib.request.urlopen(spec['url'], timeout=60) as source, path.open('wb') as target:
        while block := source.read(128 * 1024):
            count += len(block)
            assert count <= spec['bytes'], 'Oversized model'
            digest.update(block)
            target.write(block)
    assert count == spec['bytes'] and digest.hexdigest() == spec['sha256'], 'Model verification failed'
failed = []
for case in cases:
    name = case['name']
    try:
        result = subprocess.run([executable, str(root / (case['model'] + '.gguf')),
            str(root / (name + '.system.txt')), str(root / (name + '.idea.txt')),
            str(root / (name + '.result'))], text=True, capture_output=True, timeout=200)
        details = result.stdout + result.stderr
        if result.returncode != 0:
            failed.append(name)
    except subprocess.TimeoutExpired:
        details = 'Host test exceeded 200 seconds and was terminated.\n'
        failed.append(name)
    output = root / (name + '.result')
    if output.is_file():
        try:
            (root / (name + '.story.txt')).write_text(output.read_bytes()[1:].decode('utf-8'))
        except UnicodeDecodeError:
            details += 'Malformed UTF-8 output; not a usable story.\n'
            failed.append(name)
            (root / (name + '.invalid.txt')).write_text(output.read_bytes()[1:].decode('utf-8', errors='replace'))
    (root / (name + '.stats.txt')).write_text(details)
    print(name, details.strip(), flush=True)
assert not failed, 'Real generation failed: ' + ', '.join(failed)
PY
