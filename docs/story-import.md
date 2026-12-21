# Paste a story (0.10)

User request, 2026-12-22: paste a story, save it into the bookshelf and narrate it later. This flow uses the existing parent PIN, review, reading and narration boundaries.

## Flow

1. Unlock parent mode, open the intended profile's bookshelf and tap **Import story · paste text**. No story model setup is required.
2. Enter a title (up to 100 characters) and paste the story (up to 100,000 characters). Use the keyboard/system Paste action; the app never automatically reads the clipboard.
3. Confirm the story is in English, the currently supported text/narration language. This is the parent's declaration, not automatic language detection or translation. Other languages need the future language feature.
4. Tap **Save for parent review**. The local record is marked Imported text and remains outside child shelves and queues. Save errors retain the form for retry. Unsubmitted text is kept only in the current screen's memory; rotation/navigation/background lock/process death can discard it, avoiding large saved-instance bundles.
5. Review/edit the full text in parent Review, then tap **Approve for bookshelf**. The selected profile can Read/Narrate it and use it in collections/playlists. Narration starts only when explicitly requested and requires an installed offline English voice; it does not require the story model. Actual voice/phone behavior remains unverified.

## Data and validation

Treat pasted content as literal text, never model instructions, fetched URLs, HTML execution, JSON metadata, supplied IDs or supplied approval. Assign a fresh stable story ID and PASTED provenance; always save unapproved. Preserve the supplied body except normalizing CRLF/lone CR line endings to LF; trim title edges. Oversized pastes are rejected visibly without replacing/truncating the previous field value.

Short imported tales can be approved without the generated-output minimum of 80 characters. Existing content/control-marker checks and parent review still apply. Generated draft checks remain unchanged. A pasted record's complete flag means it is a supplied text rather than an interrupted model result; the parent decides completeness/suitability during review. Editing an imported story increments revision, revokes approval and resets reading position, using the existing audio cancellation/pruning boundary.

Schema 3 persists story source. Private schema 1/2 libraries retain IDs, text, approval/revisions, progress/preferences and existing groups while old stories default to GENERATED provenance. Unknown schemas/source values still fail closed. The internal file path and model/PIN storage remain unchanged. No general file/JSON import, cloud upload, new dependency, permission, automatic synthesis or model generation was added. Google Drive remains disabled; app-private saving is automatic and asks for no location.

## Validation

Build, 55 JVM tests (nine new import regressions), seven native guard scenarios, lint and O3 checks **PASS** in [CI 50887106123](https://github.com/ConfluxData/kiddo-apps/actions/runs/50887106123) at commit `79f9225b208fe673d7269816afc8254449133159`, 3m26s. [APK storyshelf-debug-17](https://github.com/ConfluxData/kiddo-apps/actions/runs/50887106123/artifacts/17475867132), three-day retention. Downloaded APK 41,072,093 bytes; SHA256 `63e7f26f6bc93d64287158e7bb277f3778d50c5b82ae39b146e47c53850e27fc`; checksum/ZIP/arm64/O3 verified. No local Android tooling/Gradle execution.

New tests cover pending visibility/profile isolation, short-import approval without weakening generation policy, bounds/empty/invalid data, line endings, metadata-as-text, English confirmation, persistence/reapproval/audio identity and schema-2 migration with playlists/progress. Existing schema-1 and 0.9 regressions also pass; these are not real voice or phone measurements.

Phone checks **NOT RUN**: no-model import in airplane mode, keyboard/system paste, over-limit error preserving previous text, save/restart, parent approval, child bookshelf/reader, later Narrate, playlist use, edit/reapproval/audio cleanup and background lock. Existing CI debug signatures may require uninstall, deleting private stories/profiles/PIN/settings; stable signing is still pending.
