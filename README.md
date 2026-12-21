# StoryShelf: local story lab

A native Kotlin/Jetpack Compose parent lab: enter a fictional story idea and generate a short English draft locally on an Android 16+ arm64 phone, targeting 8 GB RAM. Open the parent lab and tap **Download model · 491 MB** once; the app downloads, verifies and installs it. Then generate stories offline. Downloads start only after the parent taps setup; no backend, accounts or cloud inference. See the [setup guide](docs/story-lab.md).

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
5. Open **StoryShelf Test** and follow the [model import/story prompt instructions](docs/story-lab.md).
6. After provisioning, close and reopen in airplane mode and generate a story. This app needs no network at runtime.

No Play Store account, listing or publication is needed for direct APK testing. This is a debug-signed development APK. Each fresh CI runner may create a different debug signing key: if an update reports a signature conflict, uninstall this test app before installing the next APK. Uninstalling deletes the private model; run setup again after reinstalling. Stable update signing will be added before we store stories.

## Validation status

Generation diagnostics **build, 15 unit tests, lint and native optimization checks PASS** in [CI 50821592918](https://github.com/ConfluxData/kiddo-apps/actions/runs/50821592918) at `6b824d5` (2026-12-21, job 3m47s). [Download the updated APK](https://github.com/ConfluxData/kiddo-apps/actions/runs/50821592918/artifacts/17445364168), three-day retention. APK 30,654,792 bytes; downloaded checksum/ZIP integrity and effective `-O3` compiler flags passed. INTERNET permission is present for explicit parent-started model setup; no story idea/text is sent.

This version keeps the screen awake while busy and shows generation phase, elapsed seconds and actual token count. It distinguishes native timeout, cancellation, working-memory allocation, context and other decode failures. The three-minute limit requests cancellation; stopping may take longer while native work unwinds. Manual screen locking/backgrounding still cancels this foreground lab.

The previous phone attempt exceeded three minutes and returned a generic decode failure with the screen on and no user cancellation. Its cause is unconfirmed. The updated build's physical speed, progress, cancellation and story quality need phone validation. A green workflow proves build/fixture/compiler checks, not successful inference. Future builds appear under the Actions link above.

## Build provenance

Pinned build versions are in [docs/build-toolchain.md](docs/build-toolchain.md); model/runtime provenance and validation are in [docs/story-lab.md](docs/story-lab.md). Original product discussion and later milestones remain in `StoryShelf_Codex_Starter/` locally.
