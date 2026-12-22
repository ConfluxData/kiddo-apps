# StoryShelf: a local family story library

**Latest planned direction (2026-12-22):** remove parent PIN/manual review; keep up to three profiles, each with an age range and its own bookshelf; offer free local small-model generation and a credit-limited premium API tier. [Updated product spec](docs/product-spec.md) records provider/credit constraints and undecided details. This is a requirements update: the v0.10 APK below still has earlier PIN/review/local-only behavior. UI redesign is the next discussion.

Version 0.10 adds **Import story · paste text** in an unlocked parent's profile bookshelf: enter a title/paste English text, save for review, approve into the bookshelf, and Read/Narrate later. No story model is needed for imported text. [Import guide and phone checks](docs/story-import.md).

StoryShelf brings the approved warm storybook design into Android: onboarding parent PIN, up to three nickname profiles, local drafts/review, approved bookshelves and a paged reader. Version 0.9 adds named collections/ordered playlists and approved English narration using an installed offline voice, cached audio, background media controls, seeking, speed, sleep timer and queue resume. See [listening scope and phone checks](docs/listening-playlists.md) and the [first family UI slice](docs/family-ui.md). Actual voice/device behavior is not yet validated. Google Drive sync remains disabled; [setup instructions](docs/google-drive-setup.md) are prepared as requested.

A native Kotlin/Jetpack Compose parent lab: enter a fictional story idea and generate an English draft locally on an Android 16+ arm64 phone, targeting 8 GB RAM. In **Settings**, choose an on-device model folder, then download or pick the 491 MB model once. The verified reusable file stays in your Documents folder; startup checks it and restores a private working copy without downloading again. After reinstalling, select the same folder once to grant access again. No backend, accounts or cloud inference. See the [setup guide](docs/story-lab.md).

Settings also provides **Small (4,096), Medium (20,480, default), Large (40,960)** maximum output tokens. These are ceilings, not requested story lengths. The model can end earlier; the three-minute generation limit remains. Story and Settings are separate views, with fixed navigation, keyboard-aware scrolling and a bounded reader for large drafts.

## Build without a local Android SDK

The workflow in [.github/workflows/android.yml](.github/workflows/android.yml) runs on pushes to `main`/`master`, pull requests and manual dispatch. It uses a standard Ubuntu runner, installs the required Android packages there, and runs:

```sh
./gradlew --no-daemon --console=plain assembleDebug testDebugUnitTest lintDebug
```

Only a Git client/editor is needed on your laptop. **All Android builds, lint and automated Android tests must run in GitHub CI. Do not install Android SDK/Studio, emulator, NDK or CMake here, and do not run Gradle locally.** This is a standing rule in [AGENTS.md](AGENTS.md). No signing secret is required for this demo. CI installs NDK/CMake on its runner and compiles the pinned llama.cpp runtime.

Standard hosted-runner compute is free for public repositories. Private repositories consume the owner's included allowance. Artifact storage has separate limits; APK/lint artifacts expire after three days and this workflow does not create dependency caches. See [GitHub billing](https://docs.github.com/en/billing/concepts/product-billing/github-actions).

## Download and install

1. Open [Actions → Android APK](https://github.com/ConfluxData/kiddo-apps/actions/workflows/android.yml), then the latest successful run. You must be signed in to GitHub to download workflow artifacts.
2. Under **Artifacts**, download `storyshelf-debug-<run number>` and unzip it. It contains `storyshelf-debug.apk` and `SHA256SUMS.txt`.
3. Transfer the APK to your Android phone (Android 16/API 36 or later, arm64), or download it directly on the phone.
4. Open the APK in Files/Downloads. If prompted, allow **Install unknown apps** for that specific browser/file manager, then install. Device policy or Android security checks may require additional confirmation. You can turn that permission off afterward.
5. Open **StoryShelf Test**, set/confirm a parent PIN, create a fictional nickname profile and open its bookshelf. In parent **Settings**, set up the model using the [model guide](docs/story-lab.md). Returning from a file picker locks parent mode; enter the PIN again to finish the selected model operation.
6. After provisioning, close and reopen in airplane mode and generate a story. This app needs no network at runtime.

No Play Store publication is needed for direct APK testing. Debug keys can differ between CI runs; if an update conflicts, uninstalling the old test app removes its private stories, profiles, PIN, settings and working model. A model saved in your chosen Documents folder survives: select that folder again after reinstalling, and the app verifies/reuses it. Older versions stored the only model privately, so uninstalling those versions loses it; this change cannot recover an already deleted copy. Stable signing and library export remain future work.

## Validation status

Paste import (0.10): **build, 55 JVM tests, seven native guard scenarios, lint/O3 PASS** in [CI 50887106123](https://github.com/ConfluxData/kiddo-apps/actions/runs/50887106123) at `79f9225b208fe673d7269816afc8254449133159` (2026-12-22 IST, 3m26s). [Download APK: storyshelf-debug-17](https://github.com/ConfluxData/kiddo-apps/actions/runs/50887106123/artifacts/17475867132), three-day retention. APK 41,072,093 bytes; SHA256 `63e7f26f6bc93d64287158e7bb277f3778d50c5b82ae39b146e47c53850e27fc`. Downloaded checksum/ZIP/arm64/O3 verified. Import/approval/reader/narration and upgrade phone checks **NOT RUN**; see [import guide](docs/story-import.md).

Offline listening/collections (0.9): **build, 46 JVM tests, 7 native guard scenarios, lint and O3 checks PASS** in [CI 50883528858](https://github.com/ConfluxData/kiddo-apps/actions/runs/50883528858) at `36c7449637bb77ac86e0367b62a440ccd6d9adca` (2026-12-22 IST, 4m05s). [Download APK: storyshelf-debug-16](https://github.com/ConfluxData/kiddo-apps/actions/runs/50883528858/artifacts/17472553792), three-day retention. APK 41,039,329 bytes; SHA-256 `d52a042b370c50dca234c2bb3b67189ea1735d6e8a28dbe34a59627fbc5be7dc`. Downloaded checksum/ZIP/arm64/O3 verified; no model weights or rendered audio bundled. Actual phone voices, background playback, timer and data upgrade checks are **NOT RUN**; see [listening checklist](docs/listening-playlists.md#validation). [Drive setup](docs/google-drive-setup.md) is preparation only.

Family UI (0.8): **build, 32 JVM tests, 7 native guard scenarios, lint and optimization checks PASS** in [CI 50876684251](https://github.com/ConfluxData/kiddo-apps/actions/runs/50876684251) at `f7fed6f67a3b0b6885382843b99006d2f5e78ea8` (2026-12-22 IST, job 4m10s). [Download APK: storyshelf-debug-13](https://github.com/ConfluxData/kiddo-apps/actions/runs/50876684251/artifacts/17469548949), three-day retention. Downloaded APK: 33,379,580 bytes; SHA-256 `c2a9bb0209c37ab54d1f455c1d59b3da677eeb2d6502b5fcae171c6b8b4baece`. Checksum, ZIP integrity, arm64-only native libraries and O3 metadata verified. Physical-phone checks are **NOT RUN**; do not infer UI, PIN, persistence or reader quality from mockups or a successful source build. Use the [phone checklist](docs/family-ui.md#validation).

Repetition controls **build, 7 native guard scenarios, 24 unit tests, lint and native optimization checks PASS** in [CI 50846189093](https://github.com/ConfluxData/kiddo-apps/actions/runs/50846189093) at `ddacf8a` (2026-12-21, job 3m52s). [Download v0.7 APK](https://github.com/ConfluxData/kiddo-apps/actions/runs/50846189093/artifacts/17456873149), three-day retention. APK 30,746,792 bytes; downloaded checksum/ZIP integrity and effective `-O3` compiler flags passed. INTERNET permission is present for explicit parent-started model setup; no story idea/text is sent.

The sampler now penalizes repeated generated tokens. An incremental guard rejects three consecutive copies of an 8–128 word passage, ignoring case/punctuation, before it consumes the full budget. Repeated drafts are discarded with a clear error; normal model EOS or a standalone ending marker completes the draft. These controls do not establish that the small model produces good stories; physical quality testing remains required. Model file and S/M/L settings are unchanged.

This version keeps the screen awake while busy and shows generation phase, elapsed seconds and actual token count. It distinguishes native timeout, cancellation, working-memory allocation, context and other decode failures. The three-minute limit requests cancellation; stopping may take longer while native work unwinds. Manual screen locking/backgrounding still cancels this foreground lab.

Prior phone reports include generic decode failure, reaching the old token cap, and freeze/flicker. Their exact causes/build versions are unconfirmed. The new folder picker/reinstall flow, rolling context, phone speed/quality and UI responsiveness need device validation. A green workflow proves build/fixture/compiler checks. Future builds appear under the Actions link above.

## Build provenance

Pinned build versions are in [docs/build-toolchain.md](docs/build-toolchain.md); model/runtime provenance and validation are in [docs/story-lab.md](docs/story-lab.md). Original product discussion and later milestones remain in `StoryShelf_Codex_Starter/` locally.
