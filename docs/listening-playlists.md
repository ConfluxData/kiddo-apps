# Offline listening, collections and playlists (0.9)

Historical schema-2 delivery scope. [Version 0.10 paste import](story-import.md) adds source provenance/schema 3 and reuses these approved-story listening and queue features.

Scope authorized 2026-12-22: continue the next features after the first family UI. Google Drive setup instructions requested separately; sync is not included in this build.

## Use

1. Unlock parent mode, open a profile bookshelf and approve at least one complete English story.
2. Tap **Narrate** on an approved story or in its reader. Audio preparation checks the installed Android speech engine, then shows story/section progress. The screen stays awake while preparing. Cancel or leave the app to stop preparation; finished playback can continue with the screen off.
3. Use Play/Pause/Stop; expand Controls for seeking, previous/next audio sections, 0.75–1.5× playback and Off/5/10/20/30-minute sleep timer. Sections are bounded speech chunks, not generated story chapters. Notification/lock-screen media controls are provided through Media3.
4. In a profile bookshelf, open **Collections & playlists**. A parent creates a named collection/playlist, expands it and adds approved stories, removes or reorders entries. Playlists allow repeated stories with distinct stable entry IDs; collections avoid duplicate membership. Deleting a collection does not delete its stories.
5. Children can Read/Resume and Next story through approved entries, or Narrate the ordered queue. Items awaiting review are skipped with a count; their draft titles/text stay out of child lists. Editing a story revokes its approval; existing references become available again only after reapproval. Deleting it removes its references.

## Audio policy and cache

- English only in this slice. Select only an English voice reported as offline and installed; reject network-required, missing-data and other-language voices. Prefer en-IN where available. Do not download packs automatically or silently use a cloud/different-language voice. A parent must install missing offline voice data through Android's speech settings before retrying.
- Use Android TextToSpeech file synthesis, with callback success/error/cancel handling; normalize synthesis rate/pitch to 1.0. Split on sentence/word boundaries below the engine's input limit while preserving every character and surrogate pair. A 60-second section timeout and five-minute preparation timeout bound failures.
- Render to private temporary files, check byte size and a readable positive media duration, then publish a complete manifest and cache directory. Incomplete audio is never playable. Cache identity includes story ID/revision/content/title, English, engine package/version and voice. Playback speed does not regenerate audio. Cache misses after OS eviction recreate the approved audio on the next explicit Narrate action.
- Cached audio is regenerable in app-private cache, with a 256 MB preparation budget and free-space checks. Current renderer supports up to 100,000 story characters and 30 queue entries; it fails clearly above those limits instead of truncating. Clear cached narration in parent Settings; story text remains intact. Current cache lookup/reuse initializes the installed speech engine, so a removed engine/voice still needs setup even if older cache files remain.
- The engine is selected by its advertised offline capabilities; its implementation and actual offline behavior require phone/airplane-mode validation. No new inference/analytics/cloud SDK or network media URL was introduced. This does not certify third-party engine telemetry or every device voice.

## Playback and approval boundary

The Media3 MediaSessionService hosts ExoPlayer, speech audio attributes/audio focus, noisy-output pause and local-playback wake handling. Playback uses only service-resolved private audio files. Untrusted controllers are rejected; only this app's UID may change the media queue or timer. Trusted system controls can operate the existing queue without supplying content URLs.

The service rechecks current approval/revision and cached files before accepting media items. A main-thread interlock stops/clears playback before content, approval or membership/order changes are written; asynchronous queue preparation also checks its epoch. Changing reading position/font/theme does not stop narration. Switching profile stops playback. This conservative first version may also stop unrelated playback when another story/collection changes.

An approval/content/queue mutation cancels pending audio preparation. After a successful library commit, obsolete or unapproved revision caches and removed-queue resume keys are pruned. Cleanup failure does not roll back or misreport the saved library: it displays a parent action to clear cached narration, while approval checks continue to reject the stale audio. Temporary files are removed on cancellation/retry.

Listening resume is saved privately about every five seconds and on transitions/pause/stop, keyed by queue ID and stable audio/entry ID. New/changed cache identities fall back to the queue start; completed queues can be replayed from the start. Reading resume uses stable playlist entry IDs and each story's saved text offset. Sleep timer uses a monotonic deadline while the service lives, pauses playback at expiry and checks expiry again on playback; it is not restored after process death, when playback has also stopped.

## Persistence and dependencies

Private document schema 2 adds groups/entries/reading progress. Schema 1 is read without changing story/profile IDs, approval, revisions, saved positions or reading preferences; its next successful write upgrades to schema 2 atomically. Unknown/invalid schemas fail closed and preserve the file. The existing internal filename remains unchanged. No general external import or Drive restore is exposed.

Media3 exoplayer/session **1.9.0** pinned from the [upstream release](https://github.com/androidx/media/releases/tag/1.9.0), minSdk 23 compatible with this app's 36; [Apache 2.0 licence](https://github.com/androidx/media/blob/1.9.0/LICENSE). Existing Kotlin/Compose/coroutines versions unchanged. JVM migration tests use **org.json:json:20260814**, test-only, verified against [upstream release history](https://github.com/stleary/JSON-java/blob/master/docs/RELEASES.md); its runtime implementation remains Android's built-in org.json. No voice/model/audio files bundled.

Manifest adds TTS service visibility, media-playback foreground-service permissions and wake-lock permission. The pinned [ExoPlayer manifest](https://github.com/androidx/media/blob/1.9.0/libraries/exoplayer/src/main/AndroidManifest.xml) also contributes ACCESS_NETWORK_STATE and WAKE_LOCK; its network-state permission string is present in the downloaded APK. Existing INTERNET permission is still for explicit fixed-model provisioning, not speech uploads. Media-session notifications are used; no general engagement/push notification feature was added.

## Validation

Android compilation, 46 JVM tests (including 14 new collection/codec/audio-policy regressions), seven native guard scenarios, lint and O3 checks **PASS**: [CI 50883528858](https://github.com/ConfluxData/kiddo-apps/actions/runs/50883528858), commit `36c7449637bb77ac86e0367b62a440ccd6d9adca`, 4m05s. [APK storyshelf-debug-16](https://github.com/ConfluxData/kiddo-apps/actions/runs/50883528858/artifacts/17472553792), three-day retention. Downloaded APK 41,039,329 bytes; SHA256 `d52a042b370c50dca234c2bb3b67189ea1735d6e8a28dbe34a59627fbc5be7dc`; checksum/ZIP/arm64/O3 verified. No Android tools or Gradle execution locally.

Physical-phone checks **NOT RUN**: actual offline English voice/quality; two-story queue; pause/seek/rate/reorder/resume after restart; screen lock/background/notification/headphones/audio focus; timer including pause/sleep/resume; missing/evicted audio, failed synthesis, storage full/cancel; approval edit/deletion during playback; schema upgrade using actual app data. Prior v0.8 phone validation was also not reported.

Stable signing is still pending: current CI debug APKs may require uninstall, deleting private stories/profiles/PIN/settings. A reusable external model archive survives, but the folder grant must be selected again. [Google Drive preparation](google-drive-setup.md) is documentation only.
