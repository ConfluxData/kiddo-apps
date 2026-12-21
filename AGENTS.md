# kiddo-apps — repository rules

## Build environment: GitHub CI only

- Do not install, download or configure the Android SDK, Android Studio, emulator/system images, NDK, CMake or other Android build tooling on this laptop.
- Run Android compilation, Gradle builds, lint and automated Android tests only in GitHub Actions. Do not run the Gradle wrapper locally: it can download build tools and dependencies.
- Make source/configuration edits and lightweight static checks locally. Use the GitHub CLI to trigger and inspect CI runs and download APKs/reports.
- Use standard GitHub-hosted runners. Keep artifact retention short and avoid paid runners or services.
- Validate installation and interaction on the user's physical Android phone using the APK built by CI. Report phone checks as NOT RUN until actually performed.
- Record the exact CI run URL, commit, result and artifact when reporting a build. Do not claim an APK was built from local checks alone.

## Product scope

- Follow the product, architecture, safety and milestone specifications in `StoryShelf_Codex_Starter/` when implementing story features. Read its `AGENTS.md` and design documents before that work.
- Basic local story PoC accepted 2026-12-21. User approved the visual direction and proceeding on 2026-12-22: first family UI slice covers onboarding PIN, up to three nickname profiles, local saved drafts/approval, bookshelf and reader using the existing generator. See `docs/family-ui.md` for delivered boundaries. Target Android 16+ (API 36), 8 GB RAM, arm64 phones. Keep generated drafts parent-only. Drive/audio/playlists and full MVP remain separate steps.
- Keep runtime offline: no backend, cloud inference, login, analytics or API keys. Use fictional data only. Future generated/translated content requires parent approval before child access.
- Model provisioning happens inside the parent lab after an explicit "Download model · 491 MB" tap. INTERNET permission is only for this fixed, verified model download from Hugging Face/CDN. No prompt or story data goes to the network. Keep file import as an alternative. Never auto-download at launch or during generation.
- Never commit secrets, signing keys, SDK paths, model weights, generated audio or personal child data.
- Settings owns model download, existing-file import, on-device folder selection and token sizing. Retain a verified reusable GGUF in a parent-selected Documents folder, plus a private working copy. Check remembered storage at startup, reuse verified files without network, and never overwrite an unknown/damaged user file automatically. After uninstall the file remains, but the folder grant must be selected again.
- Token budgets: Small 4096, Medium 20480 (default), Large 40960. Treat these as maximum generated output, not requested story length or context allocation. Keep runtime memory bounded and show the actual phase/token/time status. Larger budgets do not establish long-story quality or runtime feasibility.
- Product clarifications are in `docs/product-spec.md`: maximum three child profiles, onboarding-set parent PIN, Kindle-like reader/fonts, Narrate on every approved story, shelves and ordered playlists. Use Google Drive for library data and ordinary settings only after parent consent; otherwise save automatically in the app-private data folder. Do not ask for a library storage location. Retain an offline working copy. This optional storage integration is a planned exception to the current lab's network/login restrictions, never cloud inference. Parent PIN credentials/keys must not be serialized as ordinary shared settings. The delivered local subset and remaining features are listed in `docs/family-ui.md`; Drive, narration and playlists remain planned. The model archive picker is a separate model-reuse control.
