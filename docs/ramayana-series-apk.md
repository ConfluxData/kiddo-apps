# BookBunny v0.17 — privately bundled Marathi Ramayana series

The user requested the 21 reviewed publisher stories inside the APK while cloud
distribution is pending. They are Marathi-only editions, editorial ages 5–10.
The private content build injects them as **Ramayana · 21 stories**, with explicit
Marathi selection, ordered reading/saving and the existing offline narration path.
No model download or server connection is required to read the bundled text.

The public source contains an empty `PublisherRamayanaSeries` placeholder and the
generic `tools/bundle-publisher-series.py` converter. Manuscripts remain in the
private content repository and are injected only in its manual GitHub Actions
APK job. Ordinary public builds retain the starter catalog without private text.
The converter requires exactly 21 unique ordered revision-1 Marathi editions from
the pinned reviewed source, retains literal text/credits, and writes body hashes
and a provenance asset. CI JVM checks verify the compiled text against those hashes.

Catalog entries support language-specific availability without an English fallback.
IDs include publisher edition identity and revision; the old 13 stories/23 editions,
saved progress, profiles and private stories remain intact. The private build adds
21 stories, for 34 stories/44 language editions. Larger built-in collections/radio
remain bounded to 64 entries; personal playlists retain their 30-entry bound.

The regional content screen now requires a restricted root to start a Unicode word.
This avoids false positives inside innocent Marathi words such as निरखून, राखून
and नव्हत्या. Actual restricted roots/inflections still fail, and profile/language/
exact-edition checks remain mandatory; no blanket content approval was added.

Version code 17 / 0.17-debug retains package `com.confluxdata.storyshelf`, stable
signing, app-private/Drive/model identities and update-in-place compatibility.
CI requires the approved stable certificate rather than falling back to an ephemeral key.

Narration uses an installed matching offline Marathi voice. Existing per-story,
five-minute preparation and 256 MB audio-cache limits remain: this change does not
claim that all 21 long stories can be synthesized in a single uninterrupted batch.
Phone installation, actual Marathi voice quality and whole-series playback are
**NOT RUN** until tested on the physical phone.

Android compilation, unit tests, lint and native emulator checks run only on GitHub
Actions. No SDK, Gradle, emulator, NDK or CMake is run on the laptop. Final run and
artifact evidence belongs in the private work-item notes; APKs are short-lived
private Actions artifacts rather than public manuscript/source exports.
