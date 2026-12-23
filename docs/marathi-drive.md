# v0.12 — Marathi generation and Drive snapshots

Historical v0.12 implementation/evidence. The current v0.13 Marathi translation path, stable signing and Drive login diagnostics supersede the experimental model/setup limitations below; see [current investigation](marathi-login-fix.md) and [setup guide](google-drive-setup.md).

Requested 2026-12-22. All Android builds/tests/lint run in GitHub Actions. Phone and real Google-account checks remain NOT RUN until performed.

## Marathi

Create → Generate → Create story in → मराठी. Uses the existing verified Qwen2.5-0.5B local model with Marathi/Devanagari instructions, profile age/mood/length and shared explicit ending marker. No cloud call, larger auto-download or new model file is required.

This path is **experimental**: the [upstream model card](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct) does not establish Marathi story quality on this phone. The publication check requires predominantly Devanagari plus multiple Marathi language cues and retains regional restricted-term/format/incomplete checks. These are heuristics, not a language classifier or safety certification. English/unclear/repetitive output is rejected, not silently labelled a successful Marathi story. Actual language quality/latency needs physical-phone testing. Hindi generation stays disabled.

Native repetition detection now accepts non-ASCII UTF-8 word bytes, including bytes split between generated pieces; memory remains bounded. Tests include repeated Marathi paragraphs, split UTF-8 and completion markers. Native test output is not a real model-quality result. A future Qwen3 multilingual candidate needs a separately verified model/runtime/provisioning change; it is not enabled by this work.

## Drive behavior

- Settings → Storage & Google Drive → Connect Google Drive. Native Google authorization uses only `drive.appdata`, with no server/client secret, account email/profile scopes or embedded credentials. Tokens remain memory-only and the Google SDK manages reauthorization. [Android authorization](https://developer.android.com/identity/authorization), [hidden app data](https://developers.google.com/workspace/drive/api/guides/appdata).
- Connect explains that it enables automatic snapshots while the app runs. Every save first stays local; after consent, debounced/rate-limited changes are uploaded (at most one automatic attempt per minute). Save to Drive now is explicit. Offline/revoked/failed requests leave local data/pending status; no claim that an unsuccessful upload saved data. No WorkManager/background guarantee while the app process is closed.
- Snapshots are immutable new files in the hidden app-data folder, never a mutable overwritten library. There is no library-location picker or whole-Drive permission. Latest 20 snapshots are shown; older snapshots are retained and count against the user's Drive quota. No automatic deletion/retention policy is imposed.
- Existing/changed remote data pauses automatic saving for an explicit reload or save-as-new-version choice. Concurrent devices may create separate versions; no automatic merge or cross-device deletion is claimed. This is versioned backup/restore, not live collaborative sync.
- Reload from Drive lists snapshots; selecting one downloads/validates a preview before replacement. It shows profile/story/group counts and warns about replacing unsaved local changes. A local fingerprint guard rejects stale previews. A durable local before-restore snapshot and pending journal preserve undo and finish interrupted restore on the next launch. Undo last reload works offline.
- Restore enforces size/schema/UUID/profile cap/referential integrity, reruns publication checks, preserves pending/incomplete status, increments revisions past local values and stops/prunes obsolete audio. It never trusts a cloud `approved` flag by itself.
- Payload allowlist: profiles/ages, story IDs/text/source/language/eligibility, groups/order, reader preferences/progress, token-size preference and stable queue-entry/part/position listening progress. No provider/Google credentials, PIN verifier, signing keys, device paths/folder grants, model weights or cached audio. Model folder grants remain on this device. Sleep deadlines are session-only.
- Disconnect stops this device's automatic saves and forgets the memory token; it keeps local and cloud snapshots. Revoke the app's permission separately in Google account settings. No real account/content is accessed by development tests.

## One-time external setup is still required

No Google Cloud project/Android OAuth client has been supplied. Current GitHub credentials return HTTP 403 for repository Actions secrets, so stable signing cannot be configured through this session's credential. The integration code can build, but real Google access cannot be claimed until the developer completes the setup in [google-drive-setup.md](google-drive-setup.md).

CI accepts `STORYSHELF_KEYSTORE_BASE64` and `STORYSHELF_KEYSTORE_PASSWORD` together; alias must be `storyshelf`, with matching store/key password. The private key is restored only in RUNNER_TEMP with mode 0600 and never enters source/artifacts/logs. Without these secrets CI uses ephemeral test signing. Every APK artifact includes **public** `signing-certificate.txt` from apksigner, containing the package-signing fingerprints for Android OAuth registration. Do not put keystores, passwords or OAuth tokens in chat/public Git. An Android client identifier/fingerprint is not a secret.

Register package `com.confluxdata.storyshelf.debug` and the stable certificate's SHA-1 in a Google Cloud project with Drive API and the consent/test audience configured. This native-only access-token path does not request server auth codes or require a backend/client secret. Do not enable Gemini or other model APIs for Drive storage. If temporary signing is used, a rebuild changes its certificate and requires matching OAuth registration again; durable Drive setup needs stable signing first.

Existing v0.11 used an ephemeral signing key; its private key is unavailable. A new APK is not guaranteed to install over it. Do not uninstall an app containing wanted private stories to work around a signature conflict. No data-preserving cross-signature upgrade is claimed.

## Verification

Build/run/commit/artifact and test evidence will be appended after CI. Required phone checks: Marathi story completion/quality/refusal/repeat handling, account consent/deny/cancel/revoke, initial empty vs existing cloud library, offline changes/retry, account switching, save/preview/reload/undo/restart/interrupted restore, stale local changes, quota failure, matching Marathi voice and stable-signature upgrades. These are NOT RUN.

### CI evidence

- Initial [51133768309](https://github.com/ConfluxData/kiddo-apps/actions/runs/51133768309) PASS, source `10eaa10416a59cb1ce3059720e5757f008d9ff55`, job 4m10s.
- Final [51134985277](https://github.com/ConfluxData/kiddo-apps/actions/runs/51134985277) **PASS**, source `a807e11306694b268342e97607d71f8c259c0cf0`, job 5m20s. [APK storyshelf-debug-21](https://github.com/ConfluxData/kiddo-apps/actions/runs/51134985277/artifacts/17579353065), 3-day retention.
- APK 42,875,334 bytes; SHA256 `c650cc122ef8c34e352a84959b9708e4a0aa060db9d2dc37b82f7c580d8cca3f`. Downloaded checksum/ZIP/arm64/16 KB native alignment/effective O3 verified; no model/audio/private signing key bundled.
- [81 JVM tests](https://github.com/ConfluxData/kiddo-apps/actions/runs/51134985277/artifacts/17581001025), 0 failed/ignored (14 added: nine snapshot-policy and five Marathi-contract cases). Ten native repetition/completion cases PASS. [Lint](https://github.com/ConfluxData/kiddo-apps/actions/runs/51134985277/artifacts/17580896285): 0 errors, 29 warnings.
- Signing mode: CI confirmed stable secrets absent; APK uses an ephemeral Android Debug certificate. Public SHA-1 `B9:C3:B9:02:C4:DB:71:B9:79:16:D3:4E:64:B5:F6:9B:DC:78:96:DA`. This fingerprint is valid only for this test build, not a durable signing identity. Private key not retained or exposed.
- Local APK: `output/apk/storyshelf-v0.12/storyshelf-debug.apk`; public certificate in `signing-certificate.txt` beside it. No local Android tooling/builds/tests, real model inference, Google account consent, Drive upload or phone interaction occurred during development. Cloud live checks and Marathi quality remain NOT RUN.
