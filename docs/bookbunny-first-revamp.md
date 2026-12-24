# BookBunny first revamp — v0.15

User approved the library-first visual preview and requested implementation on 2026-12-24. Android work runs only in GitHub CI. This document describes the implementation; build/device results below must be recorded separately.

## Experience

- Bookshelf opens on **Explore stories**, including on a fresh install. No model download or profile is required to browse. Ramayana and Mahabharata story lanes, Hanuman and Ganapati character collections, animal tales, an English/Marathi selector and Story Radio follow the approved cream/teal/pastel design with original vector scenes and the existing mascot.
- Read, Listen and Save request a profile when needed. Maximum three profiles; existing numeric age ranges remain unchanged. Included editions use a minimum reading/listening age, compared against the profile's youngest age. This is content guidance, not age assurance. Little Rabbit/Duck start at 1; fables/Ganapati at 3; Ramayana/Hanuman/Bhima at 5; Arjuna at 6. Reading with a caregiver is appropriate for young listeners. No new fixed age-band onboarding or exact DOB collection.
- Collection pages show ordered stories and **Play all stories**. Story Radio saves a deduplicated mixed queue of available stories in the chosen language; shared episodes appearing in two collections are counted once in Radio. Saved collections are accessible inside the existing bookshelf's Collections, and personal ordered playlists remain available.
- Included collections retain their published order; their saved entries can be read or the saved collection removed. Personal playlists/custom collections remain editable. Saving an included collection again repairs references after a deleted copy or age-range change, but refuses to overwrite an unknown/reordered saved edition. Create a personal playlist to choose a different order.
- Opening or saving an included story creates one deterministic copy in the selected profile. Reopening keeps text, revision and reading position; it does not duplicate it. **My saved stories** includes those copies alongside existing generated/imported stories. Remove saved copy clears that profile's progress/references; Explore retains the bundled edition. Bundled text is read-only; Bring your story creates a separate personal edition.
- Story detail, full Story Radio player/Up next, compact browsing/reader mini-player and Kindle-like measured pages share the same saved story identity. Reader retains font/spacing/theme and swipe/page navigation. Playback duration/seek and Previous/Next now operate on whole stories rather than individual synthesis chunks. Repeated entries in personal playlists remain distinct. Autoplay off pauses at the last chunk of a story; speech chunks within that story continue. Sleep timer/speed/background playback use the existing offline service.
- Settings/Create remain: explicit local model setup, generation/import, reading/voice settings, consented Drive backup/previewed restore/undo. Premium stays unconfigured. No ads, public sharing or added analytics.

## Starter text and sources

Ten distinct texts, each newly written in English and Marathi (20 editions). These are short starter adaptations, not full epic books or a finished 100-stories-per-age-group offering. Marathi text is bundled and does not initialize ML Kit or require its optional language pack. Grammar, cultural nuance and suitability still need reader feedback; automated checks do not certify editorial quality.

| Story | Source / scope |
|---|---|
| Rama and the Great Bow | Valmiki, R. T. H. Griffith's 1870–1874 translation, Bala Kanda bow episode |
| Hanuman's Great Leap | Same translation, Sundara Kanda journey/ring message; journey abridged |
| Rama Comes Home | Same translation, return to Ayodhya/Bharata welcome; no unsupported lamps-as-source claim |
| Arjuna Learns to Focus | Ganguli's 1883–1896 Mahabharata, Adi Parva CXXXIV–CXXXV; wooden bird's **head**, not an asserted eye-only source detail |
| Bhima Meets Hanuman | Ganguli, Vana Parva forest/tail/recognition episode |
| Ganapati's Whole World | Imaginative family retelling inspired by traditional folklore; Wilkins's 1882 Hindu Mythology, Kartikeya chapter, pp. 280–282 documents the world-circuit challenge but not our family dialogue/ending. Not presented as a literal scripture translation; omits the marriage contest/aftermath |
| The Crow and the Pitcher; The Hare and the Tortoise | Aesop, George Fyler Townsend's 1867 Three Hundred Aesop's Fables |
| Little Rabbit's Good Night; Duck's Little Puddle | Original BookBunny animal mini-stories, 2026 |

Historical sources: [Griffith](https://www.gutenberg.org/ebooks/24869), [Ganguli Volume 1](https://www.gutenberg.org/ebooks/15474), [Townsend](https://www.gutenberg.org/ebooks/21), [Wilkins 1882 scan](https://archive.org/details/hindumythologyve00wilk/page/280/mode/2up) and [transcribed Kartikeya chapter](https://murugan.org/research/wilkins.htm). These old authors/translators died over 70 years ago; source texts were published before 1931. Newly written prose avoids modern protected retellings. The app bundles no scanned illustrations, Gutenberg headers/branding, music or recordings. Artwork is original code from the approved preview; no Marvel or other licensed modern characters included. Versions of devotional tales differ; the app discloses abridgment and source on each detail page.

## Storage, migration and eligibility

`LibraryCodec` schema 6 adds explicit `BUNDLED` provenance/nullable `catalogId`, catalog-language and autoplay preferences, and reads schemas 1–5 without publishing old drafts or discarding personal data. Preferences persist locally and participate in consented Drive snapshots. Catalog edition 1 is immutable; UUIDs include profile, language and edition. New editions must have new identities. No catalog copy is written merely by browsing. Collection/Radio queues and copies are persisted atomically through `FamilyViewModel` and the existing private store. Only selected/read stories are copied, not the entire catalog at launch.

Drive snapshots retain selected catalog text, IDs, language, queues and progress with the existing consent/restore flow. Restore increments revisions and rechecks content plus exact bundled identity/text and profile age; unknown/altered copies stay preserved but unavailable. Age edits hold unsuitable copies back; explicitly opening an eligible exact copy later re-screens and increments its revision. Model files, credentials, grants and cached audio are excluded as before. Existing snapshots remain readable; **older APKs cannot open schema 6**. Update in place with the same package/key; do not uninstall to update.

Playback service validates persisted exact revision, bundled identity/age, same-profile queues and queue-entry membership before attaching cached local files. UI does not supply trusted URIs or playable flags. Audio preparation still checks installed matching non-network voices, is bounded/cancellable and reports each story/section. First listening can take time to prepare the chosen queue; no pre-generated narration is shipped. Cached narration is reused and may be evicted by Android. Actual device voice availability/quality and transition timing remain phone checks.

## Validation

- Local: source/diff/shell checks only; no Gradle, SDK, emulator, NDK or Android lint/test commands run on the laptop.
- JVM tests added for all 20 editions/content checks, stable IDs/progress, profile isolation/minimum ages, collection ordering, Radio deduplication, personal-story preservation, Drive round-trip/tamper holds, old schema/draft migration and whole-story seek/repeated playlist entries/autoplay boundaries. Run only in Actions.
- Optional `ui_smoke` workflow runs the actual app on an offline API 36 GitHub-hosted emulator with fictional data; checks fresh Explore/profile gate, collection/detail/reader, page persistence/reopen, Marathi reader and preserved private stories, and exports screenshots. No model/language pack/paid API is provisioned. This does not verify voice synthesis or claim a physical-phone test.
- CI run, commit, results and installable artifact: pending.
- Physical Android phone update, UI/accessibility/rotation, Drive account backup/restore, offline voice quality and actual radio/skip/autoplay/background/sleep behavior: **NOT RUN**.
