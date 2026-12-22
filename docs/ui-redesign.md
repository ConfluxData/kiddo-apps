# StoryShelf v0.11 — approved wireframe implementation

Requested 2026-12-22. Native Compose implementation; all Android compilation, unit/native checks and lint run only in GitHub Actions. No Android tooling on the laptop.

## Navigation and visual design

- Bookshelf / Create / Settings bottom destinations; active-profile selector at the top.
- Each profile has its own Stories / Playlists; collections sit inside Bookshelf. Story details provide Read, Narrate, group membership, edit and confirmed delete.
- Warm cream #FFF8EE, deep teal #176B63, dark ink #243447; peach #F2AA91, lavender #DCD6F7 and yellow #F4C95D on profile symbols/title covers. Dark theme follows the device; reader appearance can independently use Light/Sepia/Dark.
- Covers are typographic color blocks, not AI-generated illustrations. Existing banner artwork is not required by the new screen layout.
- Reader keeps measured pages, swipes, resume, font size, adds serif/sans-serif and spacing preferences. Appearance opens as a dialog. Full player is accessed from Narrate/compact player; existing Media3 seek/speed/timer/background/resume behavior is retained.
- Settings groups profiles/ages, model setup, local storage/Drive status, reading, voice, premium status and help.

## Profiles, publication and migration

- Maximum three profiles; nickname, animal symbol and explicit numeric age range (1–17 inclusive, ordered endpoints). These numeric validity bounds do not define fixed product age bands or prove legal age/consent. Existing profiles retain IDs/names and have no invented age; generation asks for age setup.
- No parent/PIN setup, unlock or mandatory manual approval. Legacy PIN preferences are ignored and never synced; unused PIN implementation removed.
- Schema 4 adds nullable profile ages, story language and reader font/spacing. Schemas 1–3 preserve story IDs, source, completion/eligibility, text/progress and ordered playlist entry IDs. Old pending/incomplete drafts remain off shelves and queues, accessible through Create / Saved drafts; they are not marked approved in bulk.
- New complete generated stories are saved automatically after checks to their request profile, with idempotent draft identity. Failed publication leaves a retry-save option. Unfinished or failed generation never enters the bookshelf.
- Bring your story accepts bounded literal title/body plus required language. No clipboard background reads, file/URL fetching, execution, translation or model call. Editing preserves identity/group references, reruns checks, increments revision and resets reading progress.
- Historical `approved` field is retained internally for exact-revision content eligibility; current UI has no manual approval action. Legacy policy methods remain for historical migration/regression tests, not UI paths.
- Changing profile age reruns the bounded policy on published stories, increments affected revisions and stops/prunes old audio. Old pending drafts remain pending. Profile deletion cascades only its own stories/groups; story deletion prunes references.
- Content screen retains English pattern/format rules and adds a limited Hindi/Marathi restricted-term screen, script mismatch check and gentler-theme check for younger ages. Age-conditioned local prompts use the selected range/mood/length. This is not a contextual moderation classifier, safety guarantee or language-quality pass.

## Language and unavailable services

- Generation asks Create story in; English is enabled. Hindi/Marathi generation is visibly unavailable until validated on the local model; unsupported requests also fail before native inference. No silent language/provider fallback.
- Import supports explicit English/Hindi/Marathi language metadata, Unicode reading and matching installed offline voices. Hindi and Marathi share a script: manual selection is required, no automatic detector claimed. Romanized/mixed text may need a matching supported script; no translation implied.
- Voice selection matches each story's locale, excludes network/uninstalled voices and checks the full queue before synthesis. Missing voice is explicit and reading remains available. Audio identity includes language/revision/engine/voice. Actual speech quality/offline behavior on Moto Signature is NOT RUN.
- Premium has a status/fallback screen, no provider connection, credits, purchases or API secrets. Google Drive has a planned-status screen, no OAuth/sync. Local library/preferences remain automatic app-private storage with no library folder prompt.
- Model setup/download/import/archive and exact verified GGUF remain unchanged, exposed only in Settings. Medium 20,480 default / Small 4,096 / Large 40,960 remain output ceilings. Real phase/tokens/time and cancellation are retained.

## Installation and device checks

The v0.10 CI used an ephemeral debug signing key; its private key was not retained. Existing compatible app data is migrated, but replacing an APK signed with another key can fail. Do not uninstall an existing app containing wanted stories just to resolve signing: uninstall deletes private library data. Stable signing remains pending; no data-preserving upgrade is claimed across incompatible signatures.

Phone checks NOT RUN: fresh/no-PIN onboarding, existing-library migration on compatible upgrade, three-profile cap/edit/delete/isolation, explicit language import/save/restart, generation/age/auto-save/cancel, reader font/spacing/theme/swipe/restart, group ordering and audio background/timer/cache invalidation. GitHub build/test success does not establish phone interaction or story safety/quality.

## Build evidence (2026-12-22)

- Initial [CI 51116681028](https://github.com/ConfluxData/kiddo-apps/actions/runs/51116681028) PASS for `72507a9`, 3m18s.
- Final [CI 51117628913](https://github.com/ConfluxData/kiddo-apps/actions/runs/51117628913) **PASS**, source `2f7c28b97edb85297316bdb3a55f9912f8e11f6d`, job 4m04s. Final changes debounce duplicate writes, retain queued progress/idempotent auto-saves, expose real generation status across browsing tabs, match teal selection and save font-size slider on release.
- [APK storyshelf-debug-19](https://github.com/ConfluxData/kiddo-apps/actions/runs/51117628913/artifacts/17571303932), three-day retention, 41,170,397 bytes; SHA256 `8cbce1c6bcfbedd58ee2ffa3b5cceb95d499234b7e00eb8a35fddc4defe5a0ec`.
- Local download: `output/apk/storyshelf-v0.11/storyshelf-debug.apk`. Matching SHA256SUMS, ZIP CRC, arm64-only native libraries, ELF load alignment >=16 KB and final effective O3 in six compiler records verified. No bundled GGUF/audio.
- [67 JVM tests](https://github.com/ConfluxData/kiddo-apps/actions/runs/51117628913/artifacts/17572247797), 0 failed/ignored; includes 12 new redesign/migration/publication/language regressions. Seven native repetition/completion scenarios PASS. [Lint](https://github.com/ConfluxData/kiddo-apps/actions/runs/51117628913/artifacts/17572972332): 0 errors, 25 warnings (toolchain/dependency/ABI/service/backup/resource/style warnings), not a warning-free claim.
- Phone installation/interaction/real generation/voice/upgrade checks remain NOT RUN. CI did not use an Android emulator or validate the rendered UI.
