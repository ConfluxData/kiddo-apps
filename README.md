# StoryShelf: a local family story library

**Version 0.11 implements the approved wireframes (2026-12-22):** Bookshelf / Create / Settings, profile switcher, cream/teal storybook colors, up to three editable age-range profiles, Stories / Playlists and collections, focused reader and full audio controls. Parent PIN and mandatory manual review are removed. Complete generated stories save after content checks; previous pending drafts remain separate. [Implementation, migration and phone checks](docs/ui-redesign.md).

**Bring your story** accepts pasted title/text and a required English/Hindi/Marathi language choice, saves to the selected bookshelf after checks, and supports later reading/narration. Import does not translate, detect automatically, fetch URLs or call a model. Creation also asks for language; local generation currently enables English only, with Hindi/Marathi explicitly unavailable pending validation. Narration requires an installed offline voice matching the story language; phone voice quality/availability is not yet verified.

Reader preferences include size, serif/sans-serif, spacing and Light/Sepia/Dark pages. Listening retains cached audio, background media controls, seeking, speed, sleep timer and queue resume. Premium generation/credits and Google Drive are status screens only: no APIs, billing or sync configured. [Product specification](docs/product-spec.md) records remaining provider/credit requirements; [Drive setup instructions](docs/google-drive-setup.md) remain preparation only. Historical [v0.10 import](docs/story-import.md), [v0.9 listening](docs/listening-playlists.md) and [v0.8 family UI](docs/family-ui.md) documents describe superseded approval/PIN flows.

A native Kotlin/Jetpack Compose app: enter a fictional story idea and generate locally on an Android 16+ arm64 phone, targeting 8 GB RAM. In **Settings → Free story model**, choose an on-device model folder, then download or pick the 491 MB model once. The verified reusable file stays in your Documents folder; startup checks it and restores a private working copy without downloading again. After reinstalling, select the same folder once to grant access again. No backend, accounts or cloud inference. Historical model/runtime details are in the [setup guide](docs/story-lab.md); its parent-gate instructions are superseded in v0.11.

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
5. Open **StoryShelf Test**, create a fictional nickname/age-range profile and open its bookshelf; there is no PIN. **Create → Bring your story** works without a model. For generation, set up the model in **Settings → Free story model**. Returning from a file picker no longer requires unlocking.
6. After provisioning, close and reopen in airplane mode and generate a story. This app needs no network at runtime.

No Play Store publication is needed for direct APK testing. Debug keys can differ between CI runs. **If an update conflicts and you want to keep existing stories, stop before uninstalling:** uninstall removes private stories, profiles, settings and working model. Compatible upgrades migrate the existing library; cross-signature data preservation is not guaranteed. A model saved in your chosen Documents folder survives uninstall and can be reselected. Stable signing and library export remain future work.

## Validation status

UI redesign (0.11): **build, 67 JVM tests (0 failures/ignored), seven native guard scenarios, lint and O3 PASS** in [CI 51117628913](https://github.com/ConfluxData/kiddo-apps/actions/runs/51117628913), source `2f7c28b97edb85297316bdb3a55f9912f8e11f6d`, job 4m04s. [Download APK: storyshelf-debug-19](https://github.com/ConfluxData/kiddo-apps/actions/runs/51117628913/artifacts/17571303932), three-day retention. APK 41,170,397 bytes; SHA256 `8cbce1c6bcfbedd58ee2ffa3b5cceb95d499234b7e00eb8a35fddc4defe5a0ec`. Downloaded checksum/ZIP/arm64/native 16 KB alignment/O3 metadata verified. Lint: 0 errors, 25 warnings. No local Android tools. Phone UI/upgrade/offline generation/language voice checks **NOT RUN**; [scope and checklist](docs/ui-redesign.md).

Paste import (0.10): **build, 55 JVM tests, seven native guard scenarios, lint/O3 PASS** in [CI 50887106123](https://github.com/ConfluxData/kiddo-apps/actions/runs/50887106123) at `79f9225b208fe673d7269816afc8254449133159` (2026-12-22 IST, 3m26s). [Download APK: storyshelf-debug-17](https://github.com/ConfluxData/kiddo-apps/actions/runs/50887106123/artifacts/17475867132), three-day retention. APK 41,072,093 bytes; SHA256 `63e7f26f6bc93d64287158e7bb277f3778d50c5b82ae39b146e47c53850e27fc`. Downloaded checksum/ZIP/arm64/O3 verified. Import/approval/reader/narration and upgrade phone checks **NOT RUN**; see [import guide](docs/story-import.md).

Offline listening/collections (0.9): **build, 46 JVM tests, 7 native guard scenarios, lint and O3 checks PASS** in [CI 50883528858](https://github.com/ConfluxData/kiddo-apps/actions/runs/50883528858) at `36c7449637bb77ac86e0367b62a440ccd6d9adca` (2026-12-22 IST, 4m05s). [Download APK: storyshelf-debug-16](https://github.com/ConfluxData/kiddo-apps/actions/runs/50883528858/artifacts/17472553792), three-day retention. APK 41,039,329 bytes; SHA-256 `d52a042b370c50dca234c2bb3b67189ea1735d6e8a28dbe34a59627fbc5be7dc`. Downloaded checksum/ZIP/arm64/O3 verified; no model weights or rendered audio bundled. Actual phone voices, background playback, timer and data upgrade checks are **NOT RUN**; see [listening checklist](docs/listening-playlists.md#validation). [Drive setup](docs/google-drive-setup.md) is preparation only.

Family UI (0.8): **build, 32 JVM tests, 7 native guard scenarios, lint and optimization checks PASS** in [CI 50876684251](https://github.com/ConfluxData/kiddo-apps/actions/runs/50876684251) at `f7fed6f67a3b0b6885382843b99006d2f5e78ea8` (2026-12-22 IST, job 4m10s). [Download APK: storyshelf-debug-13](https://github.com/ConfluxData/kiddo-apps/actions/runs/50876684251/artifacts/17469548949), three-day retention. Downloaded APK: 33,379,580 bytes; SHA-256 `c2a9bb0209c37ab54d1f455c1d59b3da677eeb2d6502b5fcae171c6b8b4baece`. Checksum, ZIP integrity, arm64-only native libraries and O3 metadata verified. Physical-phone checks are **NOT RUN**; do not infer UI, PIN, persistence or reader quality from mockups or a successful source build. Use the [phone checklist](docs/family-ui.md#validation).

Repetition controls **build, 7 native guard scenarios, 24 unit tests, lint and native optimization checks PASS** in [CI 50846189093](https://github.com/ConfluxData/kiddo-apps/actions/runs/50846189093) at `ddacf8a` (2026-12-21, job 3m52s). [Download v0.7 APK](https://github.com/ConfluxData/kiddo-apps/actions/runs/50846189093/artifacts/17456873149), three-day retention. APK 30,746,792 bytes; downloaded checksum/ZIP integrity and effective `-O3` compiler flags passed. INTERNET permission is present for explicit parent-started model setup; no story idea/text is sent.

The sampler now penalizes repeated generated tokens. An incremental guard rejects three consecutive copies of an 8–128 word passage, ignoring case/punctuation, before it consumes the full budget. Repeated drafts are discarded with a clear error; normal model EOS or a standalone ending marker completes the draft. These controls do not establish that the small model produces good stories; physical quality testing remains required. Model file and S/M/L settings are unchanged.

This version keeps the screen awake while busy and shows generation phase, elapsed seconds and actual token count. It distinguishes native timeout, cancellation, working-memory allocation, context and other decode failures. The three-minute limit requests cancellation; stopping may take longer while native work unwinds. Manual screen locking/backgrounding still cancels this foreground lab.

Prior phone reports include generic decode failure, reaching the old token cap, and freeze/flicker. Their exact causes/build versions are unconfirmed. The new folder picker/reinstall flow, rolling context, phone speed/quality and UI responsiveness need device validation. A green workflow proves build/fixture/compiler checks. Future builds appear under the Actions link above.

## Build provenance

Pinned build versions are in [docs/build-toolchain.md](docs/build-toolchain.md); model/runtime provenance and validation are in [docs/story-lab.md](docs/story-lab.md). Original product discussion and later milestones remain in `StoryShelf_Codex_Starter/` locally.
