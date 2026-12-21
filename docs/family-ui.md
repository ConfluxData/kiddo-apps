# Family UI — first Android slice (0.8)

Historical scope for 0.8. The next [0.9 listening/collections/playlists slice](listening-playlists.md) delivers additional features listed as pending below; it does not establish phone validation for either slice.

Implements the approved visual direction: warm paper, forest green, serif headings and an original generated watercolor banner. Source asset: app/src/main/res/drawable-nodpi/story_banner.png, created with built-in image_gen on 2026-12-22; no remote image fetching. It is decorative, not a generated illustration for each story. Profile avatars are text choices in this slice.

## Included

- First launch sets/confirms a 4–8 digit parent PIN. Device-local salted PBKDF2-HMAC-SHA256 verifier, 210,000 iterations; no plain PIN in library/settings exports. Five failures impose a persisted 30-second wait. This is an accidental-child-access gate, not device-owner security.
- Parent access is memory-only and locks on background/process death; rotation retains the session. Returning from a system model picker requires unlocking again; selected file/folder stays pending in memory. Change PIN requires an unlocked parent session. Forgotten-PIN recovery is not implemented; no automatic destructive reset.
- Parent creates up to three nicknames and chooses Fox/Bear/Owl. Empty library on first launch; no pre-approved samples or real child data.
- Open a profile bookshelf, create a real local English draft using the existing engine, explicitly save for review, edit/approve or reject/delete. Only complete, screened, parent-approved text enters that profile's shelf. Editing increments revision, removes approval and resets reading progress.
- Reader uses system serif, Light/Sepia/Dark and 16–32 sp text. Measures one page at a time against available dimensions; Previous/Next and horizontal swipe turn pages. Text offset resumes per approved story; reading preferences persist. Previous-page history is session-local; after process restart Previous returns to the start until new page history is built.
- Model Settings and exact S/M/L limits remain available in parent mode. Library saving never requests a folder. The model archive picker remains a separate reuse feature.

## Persistence boundary

This bounded first slice uses a typed repository backed by one schema-versioned Android AtomicFile document in app-private storage, rather than introducing Room/KSP immediately. Writes run on IO and are serialized; memory publishes only after successful storage. Invalid/unknown persisted state fails closed and preserves the original file. Limit: 16 MiB; no library import/export yet. The starter's relational Room schema/migrations remain planned for variants, audio and collections; this private document is not that interchange format.

PIN verifier/retry state and existing model preferences remain separate private stores. Google Drive, cross-device conflicts/migrations, profile age/interests/cast, full structured builder, chapter navigation, alternate fonts/languages, offline narration and playlists remain pending. No OAuth/cloud SDK/network story upload was added. UI labels describe unavailable Drive/audio honestly.

## Validation

Build, 32 JVM tests (including eight library/approval regressions), seven native guard scenarios, lint and O3 checks PASS: [CI 50876684251](https://github.com/ConfluxData/kiddo-apps/actions/runs/50876684251), commit `f7fed6f67a3b0b6885382843b99006d2f5e78ea8`, 4m10s. [APK artifact storyshelf-debug-13](https://github.com/ConfluxData/kiddo-apps/actions/runs/50876684251/artifacts/17469548949), three-day retention. Downloaded checksum, ZIP integrity, arm64 libraries and native flags verified. No local Android tooling or Gradle execution.

Phone interaction: **NOT RUN**. Check PIN setup/mismatch/throttling/background lock, three-profile cap, model picker/re-unlock, offline generation, save draft, parent edit/reapproval, profile isolation, swipe/buttons, large system fonts, font/theme changes, restart/resume and storage error handling. Normal upgrade/reinstall behavior still depends on CI debug signing; uninstall removes private library/PIN/settings, while the selected external model archive survives. Stable signing is pending.
