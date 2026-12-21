# StoryShelf product requirements

Status: product requirements following the user-accepted local story PoC. These 2026-12-21 clarifications supersede conflicting starter-kit defaults. The approved Android slices (2026-12-22) implement subsets; see [family UI](family-ui.md) and [offline listening/collections/playlists](listening-playlists.md). English speech support still needs phone validation. Google Drive remains [setup preparation](google-drive-setup.md); languages, full profiles/reader and remaining requirements stay planned.

## Onboarding and parent access

- First onboarding sets and confirms an in-app parent PIN before child access is enabled.
- PIN unlocks parent mode: profile management, generation/review, storage permissions, settings, exports and deletion. Child reading/listening uses approved content only.
- PIN changes require current parent access. Add failed-attempt throttling and an explicit recovery/reset flow; recovery behavior still needs design before implementation.
- Store a protected local PIN verifier, never a plain PIN in settings/exports/Drive. Cloud tokens/device keys remain local credentials. A PIN gate prevents accidental child access; it is not security against the device owner.

## Profiles

- Maximum **three stored child profiles** in a family library, including create, import and restore paths. Refuse a fourth profile with a clear message; never silently delete another profile to make space.
- Each profile has nickname, age band, interests, original characters, language and reading preferences, favourites and progress. Keep profile data isolated.
- Restoring a library with more than three profiles requires parent selection/resolution before importing; cross-device conflicts must not bypass the limit or silently discard data.

## Paste story import

- A parent can paste a title and story into the selected profile without model setup or generation. Current support is English, explicitly confirmed by the parent.
- Save a bounded plain-text record with a fresh ID and PASTED provenance, pending review. Approval is required before child bookshelf, reading, playlist resolution or Narrate. Edits revoke approval and invalidate audio through the existing boundary.
- Never treat pasted URLs, markup, JSON IDs/approval claims or instructions as executable/import metadata, and never send the pasted text to a model or network. This is paste-text import; general file/JSON import and other languages remain separate work.
- See [paste-import scope and limits](story-import.md).

## Google Drive or automatic local persistence

- Saved stories, profiles, ordinary app/reader settings, reading/listening progress, shelves and playlists follow the same persistence policy.
- Use **Google Drive cloud storage only if the parent grants access**. Connecting Drive is optional; the app manages its storage location without asking the parent to choose a folder.
- Without Drive permission, save automatically in the app's private local data folder. Do not ask for a local location or require a folder grant during onboarding or story saving. Declining Drive access must leave the app usable.
- Keep a local working copy for offline reading, generation and narration. If optional remote storage is chosen, offline changes remain local/pending until saving succeeds; show unsaved/sync state and never silently overwrite newer data or lose a story on disconnect/revocation.
- Connecting/changing/disconnecting storage is parent-PIN gated. Explain where data is stored and preserve existing data during migration. No cloud inference or application backend is implied by optional user-controlled storage.
- Proposed implementation boundary: model binaries, regenerable audio caches and device credentials remain local by default. Ordinary model/token preferences may follow the selected settings store. Do not upload a plain PIN or credentials as ordinary settings.
- Current lab model provisioning remains distinct: verified GGUF in a chosen on-device Documents folder plus a private working copy. That existing model-reuse picker is not the planned library storage flow; library saving must not depend on choosing a model archive folder. Model folder permissions must be re-granted after reinstall.

## Reading

- Kindle-like reading experience: distraction-free reader, tap/swipe page turns, chapter navigation, progress and automatic resume.
- Choose readable licensed/system fonts with English/Hindi/Marathi coverage, font size, line spacing and margins. Offer light, sepia and dark/bedtime appearance.
- Avoid an endlessly expanding debug-text screen. Reader position survives ordinary app restarts and follows the selected persistence policy.
- Model token limits remain Settings controls, separate from reader typography and requested story duration.

## Narration

- Every approved story exposes a **Narrate** action for its selected approved language/revision.
- Offline voice/audio capability must be checked. Missing voices show a clear parent setup/import option; never silently change language or use a cloud voice.
- Play/pause, seek, speed, chapter navigation, background/screen-off controls, resume and sleep timer remain required. Cache narration for reuse.
- Pending/rejected/edited-but-unapproved variants never enter child playback or auto-play.

## Bookshelves and playlists

- Bookshelf is the saved-story browsing experience, with profile-specific collections, favourites and filters; allow stories to be collated into named shelves/collections.
- Playlist is an ordered reading/listening queue: add/remove/reorder, language preference, duration, resume and sleep timer.
- A story can belong to multiple collections/queues through stable IDs; do not duplicate its text/audio for each placement. Resume and approval still refer to the exact variant.
- Retain later curated playlists and reviewed original classic retellings from the starter specification.

## Remaining agreed features and constraints

Original characters and structured personalized story builder; parent approve/edit/reject/regenerate; canonical English/Hindi/Marathi plot-preserving language variants; local generation; reviewed/licensed content; no ads/tracking or public sharing added by these clarifications. Ads were discussed as a question, not selected for implementation.

Android 16+ / arm64 / 8 GB target. GitHub CI-only builds/tests, no local Android tooling. Small 4096 / Medium 20480 default / Large 40960 maximum output tokens. Existing quality, offline voice, language and reliability checks remain required.

## Suggested implementation order

1. Define Google Drive consent, sync/conflict handling, local-to-Drive migration and PIN recovery behavior, using automatic app-private storage as the default.
2. Onboarding/PIN, maximum-three profiles, saved drafts, approval and approved bookshelf.
3. Kindle-like reader and persistent position/preferences.
4. Per-story offline narration and ordered playlists; validate each claimed language/voice on phone.
