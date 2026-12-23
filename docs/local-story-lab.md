# Local story-quality lab

Story text can be compared on the Mac without Android. The user authorized this non-Android local inference path on 2026-12-23; Android SDK/Gradle/NDK/CMake/emulator builds remain GitHub CI-only. This lab does not change the APK or upload stories to a provider.

## Budget and comparison

The initial lab budget is **2 GiB (2,147,483,648 bytes)** for the whole engine container, with swap disabled. It is an engineering starting point based on the user's example, not a measured Android limit. `--memory-mib` makes the experiment budget explicit/configurable. Model weights, KV context, inference buffers, server and diagnostic processes count toward the container's cgroup limit. UI, ML Kit, narration and Android services are not in this container; a whole-app phone budget needs additional headroom.

- One model loaded at a time; CPU-only, four threads/four-CPU quota, one request at a time, no GPU/Metal acceleration.
- Context 4096, batch 1536, microbatch 128, maximum response 768 tokens, seed 42 and recorded sampling settings. Output cap is an experiment setting, not a change to app Small/Medium/Large ceilings.
- `--load-mode none` disables mapped loading in this pinned runtime and loads weights into process memory so oversized models cannot appear to fit by repeatedly reclaiming/re-reading mapped weight pages. This is a conservative screening difference from the app's default mmap behavior, not a byte-for-byte Android runtime recreation. OS memory accounting also differs.
- `--memory` equals `--memory-swap`, which disables container swap. The runner verifies cgroup v2 `memory.max`/`memory.swap.max`, records `memory.peak`, counters, engine-process VmHWM/RSS and OOM state, then removes only its own uniquely named container. Container usage includes charged file cache; process RSS and Android PSS are different metrics. [Docker resource limits](https://docs.docker.com/engine/containers/resource_constraints/).
- Generation runs with `--network none`; a curl subprocess inside the same container talks only to loopback. No host port is published. Downloads/pulls are separate explicit setup steps.
- The prebuilt ARM64 CPU image is pinned by digest and verifies OCI source revision **7b923e60af99239b876f33c192b736623ab573cf**, the app's llama.cpp version. No compiler or Android tools are installed on the laptop. Server chat-template/sampling behavior and publication guards are not identical to the app JNI adapter; this is a writing comparison and memory screen.

## Initial models

Pinned repository revisions, byte counts and SHA256 values are in [models.json](../tools/story-lab/models.json). All three repositories identify Apache-2.0; retain applicable upstream license/notice files for any later distribution.

| Candidate | Q4_K_M weight bytes | Purpose |
| --- | ---: | --- |
| Qwen2.5-0.5B-Instruct | 491,400,032 | Exact current model baseline |
| Qwen2.5-1.5B-Instruct | 1,117,320,736 | Larger writer in the same family |
| SmolLM2-1.7B-Instruct | 1,055,609,536 | Different model family |

This smaller shortlist replaces the earlier 3B/4B proposal for the initial constrained test. Gemma 4B is not a suitable 2 GiB candidate; SmolLM3 3B Q4_K_M weights alone are [1.92 GB](https://huggingface.co/ggml-org/SmolLM3-3B-GGUF/tree/main), leaving little headroom for context/buffers. Different quantization can change fit and quality and must be evaluated explicitly. No quality winner or Android fit is assumed.

## Run on this Mac

Docker Desktop is already installed/running, ARM64 with cgroup v2. Host has 48 GiB RAM/14 logical CPUs; Docker VM currently has about 7.75 GiB. The experiment limits each container rather than changing global Docker settings or running three resident servers. Ollama CLI is installed but no server was running; Ollama settings alone would not establish a hard whole-process memory cap.

From the repository root:

```sh
# Explicit one-time runtime/model setup; about 2.66 GB of model files in total.
docker pull --platform linux/arm64 ghcr.io/ggml-org/llama.cpp@sha256:d7d4c73afa1a2d8fbb9a4ad5d031dbe1c89d7559969542c92732e0aa8c9b2522
python3 tools/story-lab/lab.py download

# Two ideas × current/revised prompt × three models = 12 outputs.
python3 tools/story-lab/lab.py run --cases 2 --memory-mib 2048

# Optional: a single candidate or all five bundled fictional cases.
python3 tools/story-lab/lab.py run --models smollm2-1.7b --cases 5 --memory-mib 2048
```

The downloader streams and verifies fixed official weights, reuses verified complete files, and refuses to overwrite unknown/damaged/partial files. No Hugging Face token is needed. All model files and run output are under ignored `output/story-lab/`; nothing is committed. Each unique run stores config/source fingerprints, prompts, raw responses, actual timings, memory counters, engine logs and `review.html`. The lab binds no public service. It cleans up its own containers; do not prune unrelated Docker resources.

## Review and limits

Open the printed local `review.html` file in a browser. Compare requested-idea fit, age fit, opening interest, character consistency, causal plot, fun/dialogue and ending (1–5 each). The page escapes model output as literal text. There is no automated quality winner or semantic safety certification; generated evaluation text is unreviewed, not an eligible story automatically imported into the app. Record truncated/error/OOM results separately from writing scores.

The current system prompt is extracted from StoryPolicy.kt; the revised prompt adds concrete opening, goal/obstacles/character agency, consistent small cast and no generic moral summary. These are experimental changes only. The full app's content/repetition/publication/Marathi checks do not run here, and no translation SDK is installed on the Mac. English writing and Marathi translation must be evaluated separately.

Mac CPU/container speed, memory peaks, and a successful 2 GiB run do **not** establish Android peak RSS/PSS, performance, thermals, background behavior or whole-app fit. Validate shortlisted GGUFs in the app with its exact settings on the physical phone. The phone's current actual memory usage has not been measured; the current 491 MB model file is not a complete RAM measurement.

## First measured screen — 2026-12-23

Local run `20261223T132615Z-0fc6fc`, 2 GiB, swap 0, context 4096, 4 CPUs, same two ideas/current+structured prompts. Actual Linux counters and generated text inspected:

| Model | Peak engine-process RSS | Peak container usage including charged file cache | Result |
| --- | ---: | ---: | --- |
| Qwen baseline 0.5B | 633.8 MiB | 1,089.0 MiB | Four outputs completed; no OOM |
| Qwen 1.5B | 1,322.1 MiB | 2,048.0 MiB | Four outputs completed; file-cache reclaim hit cap, no OOM |
| SmolLM2 1.7B | 2,012.6 MiB before kill | 2,048.0 MiB | Two outputs completed; next request OOM-killed, Docker exit 137/OOMKilled=true |

Ten outputs completed out of the intended twelve; one SmolLM2 request failed, and its remaining case/variant was not run. Last captured cgroup memory.events predates the SmolLM2 kill; Docker's final OOMKilled state establishes the failure. A process RSS peak alone is not the whole-container metric. CPU response times were 2.45–4.29s baseline, 4.75–9.04s Qwen 1.5B and 4.93/12.60s for the two completed SmolLM2 outputs; these are Mac observations, not phone latency.

Writing inspection found no quality-ready winner: baseline drifts and the structured prompt sometimes elicits an outline; Qwen 1.5B is more fluent but changes a requested squirrel into a mouse and later changes its identity/pronouns; SmolLM2 remains wordy, moralizing and introduces an unnecessary guardian figure. This is a small screening run, not a broad/blind quality benchmark. Keep APK/model selection unchanged. The useful outcome is a working constrained environment and evidence that parameter/file size does not alone determine RAM or story quality.

Bootstrap attempt `20261223T132159Z-12364d` failed an obsolete `--no-mmap` argument before inference (not OOM). Corrected to this runtime's `--load-mode none`; baseline bootstrap `20261223T132413Z-fab645` then completed two outputs. No Android tooling or local compiler/build was used. Model files and these local results remain ignored under output/story-lab/.
