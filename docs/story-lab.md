# Local story prompt demo

User requested real prompt-to-story generation before the fixture bookshelf. Target: Android 16+ (API 36), arm64, 8 GB RAM. This is a parent-only English draft lab, not a child-facing chatbot. No simulated inference and no network fallback.

## Install and provision

1. Install the latest StoryShelf debug APK from GitHub Actions. If Android reports a signing conflict with the first demo, uninstall that demo before installing this one. Do this before importing a model: uninstall removes the private model copy.
2. Open **StoryShelf Test → I’m the parent → Download model · 491 MB**. Leave about 600 MB free, use Wi-Fi if preferred, and keep the app open while downloading. Progress, cancel and retry are shown in the app. Setup downloads and installs automatically after this explicit parent action; no browser or file picker is required. Leaving the app cancels this foreground demo's setup; retry restarts the download.
3. The app downloads [qwen2.5-0.5b-instruct-q4_k_m.gguf from official Qwen](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/9217f5db79a29953eb74d5343926648285ec7e67/qwen2.5-0.5b-instruct-q4_k_m.gguf?download=true): **491,400,032 bytes (491 MB)**, Apache-2.0. SHA-256 and exact size must match before installation. Weights are not bundled or downloaded by CI/the agent. Selected instead of 1.5B because the user requested a smaller model. Existing-file import remains optional; that path needs space for both the downloaded file and the app's copy.
4. Enter a short fictional idea, e.g. **A small dragon and a squirrel learn to share a moonlit garden**, then tap **Generate story on this phone**. Keep the screen open while it runs. The result is an unreviewed draft; parent review is required before sharing.
5. After setup, enable airplane mode and repeat with a different idea. INTERNET permission is used only for explicit model provisioning; generation uses local files and JNI and never sends story ideas or drafts. The local model remains available after app restart, while drafts and the parent confirmation do not persist after process death.

Hash: `74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db`. Source revision: `9217f5db79a29953eb74d5343926648285ec7e67`, [official model card](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF). Model size/hash came from Hugging Face's official model metadata, not from a local inference test.

## Runtime and limitations

- [llama.cpp b5046](https://github.com/ggml-org/llama.cpp/tree/74d4f5b041ad837153b0e90fc864b8290e01d8d5), MIT, pinned commit `74d4f5b041ad837153b0e90fc864b8290e01d8d5`. Upstream API/example reviewed before writing JNI. Runtime source is fetched and compiled only in CI; license is packaged in APK assets and included in the artifact.
- CPU-only baseline, up to 4 threads, context 1536 tokens, at most 512 output tokens, seed 42, top-k 40, top-p 0.9, temperature 0.7. Three-minute timeout; exact timing includes model load. Model/context/sampler allocations are released after each attempt, success or failure.
- Target approximately 120 English words, with a title and a complete happy ending. The smaller 0.5B model may struggle with coherence and instruction-following; this is a hardware/quality experiment, not a claim that 8 GB RAM guarantees speed or quality. Missing/wrong model and failed/cancelled generation produce explicit errors, with no fake fallback story. Token-limit endings are labelled unfinished.
- Plain story ideas are bounded to 240 characters. Role-control tokens, selected unsafe themes and obvious instruction overrides are rejected. The model uses its own chat template with separate system/user roles. Output screening is a limited conservative check, not a safety guarantee. Every result stays parent-only, even if no keyword was detected. There is no child shelf, auto-approval, saving, translation or audio in this task.
- Parent confirmation prevents accidental entry, not access by a determined device owner. No personal data in diagnostics; native log output is suppressed. Model stored in no-backup private files; no broad storage permission.
- While generating, downloading or importing, the activity uses [FLAG_KEEP_SCREEN_ON](https://developer.android.com/develop/background-work/background-tasks/awake/screen-on) to prevent automatic dimming/lock from stopping the foreground task. It clears the flag on completion, error, cancellation or UI disposal. No wake-lock permission or system screen-timeout setting change. Explicitly locking the phone or leaving the app still cancels work. Physical screen-timeout validation is pending.
- Download uses the platform HTTPS client, system certificate/hostname validation, a fixed pinned model URL, at most five trusted Hugging Face/CDN redirects, and 15-second connect/read timeouts. Cleartext HTTP is disabled. Only verified complete files replace the installed model; failed/cancelled attempts remove partial files and allow explicit retry. No downloads happen at launch, during generation or without a parent tap. The model host/CDN receives an ordinary file request/IP, never story inputs. No network library or analytics SDK was added.

## Validation protocol

CI: `./gradlew --no-daemon --console=plain assembleDebug testDebugUnitTest lintDebug`. Unit tests cover input bounds, unsafe/override requests, malformed output and exact model acceptance. Unit tests do not load model weights or claim inference feasibility.

Setup unit tests additionally cover trusted HTTPS redirects, complete verified installation, wrong hash, truncated/oversized files, cancelled writes preserving a previous model, progress completion and retry after an interrupted partial file. These use tiny local fixtures, no external services or real model downloads.

Phone checks (NOT RUN until reported): import correct model; reject a wrong file; cold-start with imported model; generate two distinct ideas and review relevance/coherence; cancel generation; retry; rotate during generation; leave app during generation; force-stop/reopen; repeat offline. Record elapsed time shown on screen. No generation/quality benchmark is claimed from a green CI build.

## Import-only build evidence — 2026-12-21

[CI 50814726516](https://github.com/ConfluxData/kiddo-apps/actions/runs/50814726516), commit `9aadc871856761a9078717594386e430ae6da35d`: assembleDebug, 7 unit tests (0 failures, 0 ignored), lintDebug PASS; job 3m37s. [APK artifact](https://github.com/ConfluxData/kiddo-apps/actions/runs/50814726516/artifacts/17444585371), three-day retention. Downloaded APK 33,699,988 bytes, SHA-256 `eb1eabae5226f91520079c9b1f6163da510d001ed499b47ba47fd8b473f36d8b`; checksum and ZIP integrity PASS. Both packaged native libraries pass 16 KB ELF load-segment and ZIP alignment checks. Packaged manifest has no INTERNET permission string. These are artifact checks, not a physical-device inference result.

## In-app setup build evidence — 2026-12-21

[CI 50817179353](https://github.com/ConfluxData/kiddo-apps/actions/runs/50817179353), commit `0d6819b0865efed06cef01ccea41e1182cfd9d62`: assembleDebug, 15 unit tests (0 failures, 0 ignored), lintDebug PASS; job 3m37s. [Updated APK](https://github.com/ConfluxData/kiddo-apps/actions/runs/50817179353/artifacts/17444342487), three-day retention. APK 33,716,432 bytes, SHA-256 `5612b1753e50ed20b3cce14e9b0c3fe4737864b63829f5c0d208dfc6e6375a86`; downloaded checksum/ZIP integrity PASS. INTERNET permission present as expected for provisioning. Actual phone download, cancel/retry, restart and offline inference NOT RUN. No model weights downloaded by agent/CI; setup tests use tiny fixtures.
