# BookBunny v0.16: longer Ramayana pilots

User requested APK publication on 2026-12-24 after the three English manuscripts. This release adds Sita and the Great Bow (601 words), Jatayu's Courage (598) and Sita and the Ring (600), with occasional city, village and forest-life detail. New collection: **Ramayana · Longer stories**, ages **6+**, English only. Approximately 4–5 minutes is a planning estimate, not measured phone narration.

## Content and compatibility

- New immutable IDs `rama-long-bow-v1`, `rama-long-jatayu-v1`, `rama-long-ring-v1` and collection `ramayana-long-v1`. The existing ten stories, twenty language editions, old collection IDs and saved copies/progress remain intact. Total catalog: 13 stories/23 available language editions. Story Radio has 13 eligible English entries for ages 6+, 10 Marathi entries.
- Manuscripts and source/adaptation notes: [`content/ramayana/pilots`](../content/ramayana/pilots/README.md). Generated [`RamayanaPilots.kt`](../app/src/main/java/com/confluxdata/storyshelf/RamayanaPilots.kt) is checked against the manuscript export in CI. Historical plot references and imaginative scene-setting are distinguished; original environment/dialogue is not an archaeological reconstruction.
- English-only availability is explicit, including when the previous shelf language was Marathi. No silent translation or language fallback. Unsupported restored editions remain ineligible without throwing from the catalog matcher. All actual saves still run existing content/script/profile checks; no safeguards weakened.
- Story details display estimated duration and content notes, including Jatayu's non-graphic death/grief. These are selected-scenes adaptations, not the complete epic. User requests publication of this bounded pilot collection, not the remaining 27 scripts or a 30-story completed season. Independent literary/age review and actual voice timing are not claimed.
- Stable package/signing/Drive/model identity retained, versionCode 16 / versionName 0.16-debug. Update in place without uninstalling wanted private data.

## Narration startup

- Renderer publishes each completed story as it becomes ready. The player starts once the first story (or saved resume story) is ready; later stories append in order. The player remains usable during remaining preparation. New selections cancel/join old preparation; cache rendering is serialized and library-change epoch checks remain in place.
- Resume keeps the same entry/chunk when voice/cache IDs change; if chunk layout changes, it starts that saved story without applying the old chunk offset to a different section. A temporarily exhausted prepared queue retains its resume when the logical collection has more eligible entries. Autoplay/sleep/manual pause are respected when further audio arrives.
- The existing five-minute aggregate synthesis timeout and roughly 256 MB cache guard remain. This is incremental **startup**, not a bounded look-ahead/LRU implementation or a guarantee that the future 120–150-minute season fits the cache. If remaining preparation stops, already prepared stories can play; reopen the collection to prepare/resume the rest. No voice is downloaded or substituted.

## Reading-position storage fix

The first CI run showed a page advancing on screen while its persisted position remained unchanged. Separate `LibraryStore` instances could open an `AtomicFile` while another instance was committing it. Android explicitly requires the caller to provide [mutual exclusion for AtomicFile](https://developer.android.com/reference/android/util/AtomicFile). Reads and writes now share a process-wide lock; the app's activity/service use the default process. An additional native test performs 30 progress writes while 200 reads use separate store instances, then checks the final persisted position. No storage format/location migration is needed.

## Validation

- Local: lightweight manuscript/export/diff checks only. No local Android SDK, Gradle, emulator, NDK or Android build tools used.
- GitHub Actions: compilation/JVM/native guards/lint/stable signing plus offline API 36 native UI checks requested. New native scenario covers English-only availability, longer reading/page persistence and unchanged old Marathi saved copies; existing starter/bilingual/profile flow retained, plus concurrent atomic-file reads/writes.
- Actual speech synthesis/start latency/4–5-minute duration/pronunciation/background/timer on the physical phone: **NOT RUN**. Offline CI UI scenarios do not download a model or speech pack, generate audio or verify TTS behavior. No Drive/network/provider changes.
- Exact source commit, CI result and APK/artifact evidence will be recorded after the run completes.
- First [CI 51586182033](https://github.com/ConfluxData/kiddo-apps/actions/runs/51586182033), source `710234bbd06948e37c5c51b20af8947712203c4b`, failed the old starter reader's persisted-page assertion after 10m47s. Compilation, 109 JVM tests, native guards, lint and signing passed; the new longer-story native scenario passed. No installable artifact published. Evidence downloaded under `output/ci/ramayana-pilots-51586182033/`; storage synchronization fix above is included for the replacement run.
