# Marathi generation and Drive login fix — v0.13

User reported v0.12 Marathi **Text doesn't match the selected language's script** and Drive **wasn't connected**. The first was wrong-language LLM output correctly held back; the second came from an overly generic authorization-result branch and did not prove user cancellation.

## Marathi: local draft plus local translation

Direct Marathi trials on small Qwen models produced wrong-language, poor, repetitive or malformed output. Passing script/keyword checks did not establish language quality. Those candidates were not delivered. v0.13 keeps the existing **491 MB English model/archive** and adds explicitly enabled **on-device ML Kit translation** with a roughly 30 MB Marathi pack.

- Settings → Free story model explains the data disclosure and enables/downloads the pack over Wi-Fi. SDK initialization is deferred until enabled; startup/generation only check existing models. SDK-managed download requests may continue in the background. The pack stays in app-specific SDK storage, and may need downloading after reinstall.
- A Marathi-script idea is translated to English first. The local LLM drafts English under the selected age/mood/length instructions; English output is screened before translation. The finished story is translated locally into Marathi and screened again. Failures are never saved or made playable. Imported stories remain literal/untranslated.
- Translation uses bounded sequential sections, with actual section progress and distinct idea/story phases. LLM token counts describe the English draft, not translation credits. Three-minute overall and per-section bounds/cancellation remain; malformed UTF-8 is rejected rather than silently replaced.
- Saved stories retain machine-translation attribution through local/Drive persistence and edits (library schema 5; old stories default false). Official unmodified Google badges appear with translated text/titles and playback. Narration still requires an installed matching offline voice; the translation pack is not a speech voice.
- User explicitly approved Google SDK diagnostics/usage metadata as a narrow exception to no analytics. Device-local opt-in is excluded from Drive snapshots. No ads, general analytics, paid model calls or cloud story translation/inference are enabled.

Dependency: [ML Kit Translate 17.0.3](https://developers.google.com/ml-kit/language/translation/android). [Supported languages](https://developers.google.com/ml-kit/language/translation/translation-language-support), [data disclosure](https://developers.google.com/ml-kit/android-data-disclosure), [manual initialization](https://developers.google.com/android/reference/com/google/mlkit/common/MlKit), [usage/attribution](https://developers.google.com/ml-kit/language/translation/translation-terms). Translations are intended for casual use; quality/content checks do not guarantee linguistic accuracy or semantic child safety.

## Drive: exact APK registration and useful diagnostics

Authorization preserves Google status codes from both stages, including error data accompanying a cancelled activity. Connection setup displays selectable public identity from the installed APK: package and signing SHA-1. Tokens/raw exception payloads are not displayed or persisted.

Stable signing is configured with explicit user approval. The public SHA-1 `EE:20:7C:AB:85:39:8A:8E:52:16:76:B8:1D:7E:7C:5E:35:75:41:F5` matches the actual signed v0.13 APK-31 certificate. **StoryShelf Next**, package `com.confluxdata.storyshelf`, installs alongside historical `.debug` without removing wanted private stories. Libraries/grants are separate; no automatic transfer is claimed. Reuse the existing on-device LLM archive by selecting its folder again.

Google Cloud still needs Drive API, consent/test-account and the exact Android package/certificate registration. No client ID/secret config belongs in the APK. OAuth download files are kept private/ignored. [Setup guide](google-drive-setup.md) includes the old v0.12 certificate for optional existing-app registration/backups. Local-first storage, versioned Drive backups, conflict preservation, preview/reload/undo and separate Drive/model permissions remain.

## Verification

Source **`4d2e152bd0bc86664897a4d02a7fa55a99e7c4a4`**, [CI 51326506403](https://github.com/ConfluxData/kiddo-apps/actions/runs/51326506403), **SUCCESS** on 2026-12-23; job 14m57s. Build, 92 JVM tests (zero failed/ignored), 10 native guards, actual English inference/publication, lint (zero errors/32 warnings) and one actual Android instrumentation test passed. A fresh Android 16 CI emulator downloads the model/pack explicitly, disables network and exercises English/Marathi ideas → local Marathi → save/reload/attribution. Exported [actual story evidence](https://github.com/ConfluxData/kiddo-apps/actions/runs/51326506403/artifacts/17661736029) is valid JSON and was inspected.

- English dragon/garden idea: 448 English draft tokens, 57.755s pipeline time.
- Marathi rabbit/tree idea: 353 English draft tokens, 43.023s pipeline time.
- These are emulator observations, not physical-phone benchmarks. Saved output has a recognizable story but awkward grammar, inconsistent names/word choices and occasional English words. The fixed translation sample is also grammatically rough. **Functional offline pipeline passes; Marathi linguistic/story quality does not have a pass and remains experimental.** Publication checks do not prove semantic safety or faithful translation.

[APK storyshelf-debug-32](https://github.com/ConfluxData/kiddo-apps/actions/runs/51326506403/artifacts/17660812128), three-day retention: **65,863,358 bytes**, SHA256 **`bd9da4a476e30a59537c6a8816420230094708d3d353e24336a12cebec85df21`**. Downloaded checksum/ZIP CRC/ARM64-only/16 KB ELF and stored-library ZIP alignment/six effective O3 records/stable public certificate passed. No model weights, rendered audio or private signing key is bundled. APK-32 is byte-identical to APK-31; no reinstall needed just for the evidence-export fix.

Earlier CI 51319834330 failed emulator discovery before translation ran. CI 51323194633 passed the actual Android test and supplied APK-31, but AGP removed app data before exporting stories. The final CI-only fix retains installed test APK/data and fails on missing/invalid JSON, closing that evidence gap without changing app code.

No Android/Gradle/NDK/CMake/emulator/model tooling or weights were installed on the laptop. Java keytool was used only for approved signing setup/public certificate inspection. Real phone generation/voice/latency and Google account consent/save/reload/undo/conflict/revocation checks remain **NOT RUN**.
