# StoryShelf: first APK

A tiny native Kotlin/Jetpack Compose app to validate GitHub Actions → APK download → installation on an Android phone. It shows a greeting and a button that changes the message. No story generation or child data yet; no requested permissions, backend, accounts or model downloads.

## Build without a local Android SDK

The workflow in [.github/workflows/android.yml](.github/workflows/android.yml) runs on pushes to `main`/`master`, pull requests and manual dispatch. It uses a standard Ubuntu runner, installs the required Android packages there, and runs:

```sh
./gradlew --no-daemon --console=plain assembleDebug lintDebug
```

Only a Git client/editor is needed on your laptop. **All Android builds, lint and automated Android tests must run in GitHub CI. Do not install Android SDK/Studio, emulator, NDK or CMake here, and do not run Gradle locally.** This is a standing rule in [AGENTS.md](AGENTS.md). No signing secret is required for this demo. There are no business rules to unit-test yet; lint/build and the phone checks below are the smoke test.

Standard hosted-runner compute is free for public repositories. Private repositories consume the owner's included allowance. Artifact storage has separate limits; APK/lint artifacts expire after three days and this workflow does not create dependency caches. See [GitHub billing](https://docs.github.com/en/billing/concepts/product-billing/github-actions).

## Download and install

1. Open [Actions → Android APK](https://github.com/ConfluxData/kiddo-apps/actions/workflows/android.yml), then the latest successful run. You must be signed in to GitHub to download workflow artifacts.
2. Under **Artifacts**, download `storyshelf-debug-<run number>` and unzip it. It contains `storyshelf-debug.apk` and `SHA256SUMS.txt`.
3. Transfer the APK to your Android phone (Android 8.0/API 26 or later), or download it directly on the phone.
4. Open the APK in Files/Downloads. If prompted, allow **Install unknown apps** for that specific browser/file manager, then install. Device policy or Android security checks may require additional confirmation. You can turn that permission off afterward.
5. Open **StoryShelf Test**. Tap **Test button** and confirm the message becomes **It works! Ready for our next chapter.**
6. Rotate the phone: the message should remain. Close and reopen in airplane mode and repeat the button test. This app needs no network.

No Play Store account, listing or publication is needed for direct APK testing. This is a debug-signed development APK. Each fresh CI runner may create a different debug signing key: if an update reports a signature conflict, uninstall this test app before installing the next APK. Uninstalling deletes its data; this demo stores no persistent data. Stable update signing will be added before we store stories.

## Validation status

Build and lint **PASS** in [CI run 50808926750](https://github.com/ConfluxData/kiddo-apps/actions/runs/50808926750) at commit `cfb6761` (2026-12-21, job duration 2m28s). [Download that APK artifact](https://github.com/ConfluxData/kiddo-apps/actions/runs/50808926750/artifacts/17441126876), available for three days. Downloaded APK checksum and ZIP integrity also passed; APK size is 10,929,269 bytes.

Installation and interaction remain **NOT RUN** until checked on a real phone. A green workflow proves the build, not device behavior or AI feasibility. Future builds appear under the Actions link above.

## Build provenance

Pinned versions and official sources are recorded in [docs/build-toolchain.md](docs/build-toolchain.md). Original product discussion and later milestones remain in `StoryShelf_Codex_Starter/` locally. This initial task only proves the build/install path.
