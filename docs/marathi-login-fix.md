# Marathi generation and Drive login investigation — v0.13

Reported on 2026-12-23: Marathi generation errors and Drive login failure on v0.12. Exact phone error text has been requested; no precise device root cause is assumed.

## Marathi model and runtime

v0.12 used Qwen2.5-0.5B with a Marathi prompt without an actual model-inference validation. v0.13 requires a separate explicitly provisioned **Qwen3-0.6B Q4_K_M**, whose base model lists Marathi among its supported languages. Settings → Free story model selects **English & Marathi**, then the user explicitly downloads/imports it. The old English working/archive files remain intact; model selection and startup verification never initiate downloads. Marathi remains experimental: supported-language listings and CI completion checks do not establish phone quality or speed.

- Model: [unsloth/Qwen3-0.6B-GGUF](https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/tree/50968a4468ef4233ed78cd7c3de230dd1d61a56b), Apache-2.0, `Qwen3-0.6B-Q4_K_M.gguf`, 396,705,472 bytes; SHA-256 `ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a`.
- Runtime: [llama.cpp b5214](https://github.com/ggml-org/llama.cpp/tree/eaea3253244dc4bbe07f6cd81325847ccc6cf93e), MIT; the previous b5046 predates Qwen3 support.
- [Qwen3 languages](https://qwenlm.github.io/blog/qwen3/) and [non-thinking configuration](https://huggingface.co/Qwen/Qwen3-0.6B): the app prefills a closed empty thinking block, preventing the default reasoning phase from consuming the story budget. Qwen3 uses top-k 20 / top-p 0.8 / temperature 0.7; legacy English sampling is retained.
- Prompt allowance increases from 768 to 1,536 tokens for multilingual instructions/input. The context remains 4,096, microbatch 128, CPU threads at most four, and the three-minute cancellation bound remains. Output size settings are unchanged. No larger KV allocation or performance guarantee.
- JNI and optional CI host inference now call the same `story_engine.h`. Manual CI `model_smoke=true` downloads and verifies both pinned model files on the runner, performs legacy English/new English/two Marathi short-story cases, and validates actual output through `PublicationPolicy` and fictional bookshelf publication. Only fictional results/prompts/public hashes/timings are retained for three days; weights are excluded from artifacts.

## Drive diagnostics and external registration

The previous build discarded Google status codes and often reduced errors to a generic reconnect/setup message. v0.13 preserves `ApiException.statusCode` from both authorization stages, including error results accompanying a cancelled activity. Connection setup expands to show the **installed APK's public package and signing SHA-1**, selectable for exact OAuth registration. Tokens and raw exception payloads are not shown or persisted.

Code 10 is Google `DEVELOPER_ERROR` (misconfigured app), not a network retry condition. Other/unknown codes remain visible without asserting a cause. [Google status reference](https://developers.google.com/android/reference/com/google/android/gms/common/api/CommonStatusCodes).

Actual Drive login still requires [Google Cloud Drive API, consent/test users and Android OAuth registration](google-drive-setup.md). No project or registered client has been supplied. Current active CLI account has read-only repo access; another already-authenticated account has admin/secrets access. Automatic approval review rejected generating/storing a new signing key and changing repository secrets without explicit user authorization. A specific approval request is pending; the prepared helper has not run. No secret or key was created by the rejected operation.

Local library/Drive backup/restore/undo behavior is unchanged. Real Google login/save/reload and physical-phone generation remain **NOT RUN** until actually performed. Never uninstall wanted stories to bypass a signing mismatch.

## Validation evidence

CI build and real model results pending. No local Android SDK, Gradle, NDK, CMake or host-model build is run.
