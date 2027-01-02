# Versioned bundled catalogs and app updates

The Android source remains public. Private content CI selects the newest **published**
catalog version numerically (or an explicit tag), pins it once, verifies the private
release tag, detached/embedded manifests, checksums and bounded ZIP contract, then
copies only data into the ephemeral Android checkout. No GitHub credential enters
the APK. A new content pack reaches users through a new APK, not a runtime GitHub
story download.

`tools/import-catalog.py` independently verifies the archive without extracting
paths. It creates ignored `app/src/main/assets/bookbunny/catalog.json` only on private
CI; local fixture tests must output to temporary directories. Never commit this
generated file or upload a private-content APK in public CI. The importer includes
all immutable revisions, current-edition index, lanes, credits, languages and age
guidance, plus exact source/version/archive digest. Production imports reject test
packages. Bounds remain1000 revisions/16MiB source data/20MiB aggregate asset.

`BookBunnyApplication` loads the bundled data before library/playback services start.
`PublisherCatalog` validates metadata and adapts it to the existing reader, saved
stories, narration and collection behavior. English/Hindi/Marathi text is supported;
generation availability and installed offline voices remain separate. Minimum age
continues the existing youngest-profile safety gate; upper ages are editorial
guidance, not a newly imposed migration restriction. Previous revision text remains
available for old saved copies, while lanes/radio feature the current revisions.
The original publisher-UUID-rN IDs and Ramayana collection ID are retained. Existing
personal stories/settings/progress are never replaced from a catalog. Saved
collection identity checks preserve incompatible older queues for deliberate user
management; a playback batch remains bounded to64, personal playlists to30.

App version and content version are independent. v0.18 source defaults to versionCode18;
private CI assigns1000+workflow run number for monotonically increasing update builds.
Stable signing/package identity is retained. The source ref is separately pinned by
private CI configuration; “latest content” never means executing code from a package.
If public installed-version metadata exists, CI can skip an unchanged catalog/code
pair and refuses a non-increasing APK versionCode. Manual builds may force a new
APK for app code changes without changing content.

Settings → **App & story updates** shows app/build/catalog versions, a manual check
and an off-by-default “Check when app opens” setting. After opt-in, successful checks
are limited to once per24h when the app opens. It fetches only an8KiB public JSON
file at `https://raw.githubusercontent.com/ConfluxData/kiddo-apps/master/updates/latest.json`.
No profiles, prompts, saved stories, Drive data or app tokens are sent. The host sees
the network address; the screen discloses that. Timeouts/invalid data/offline use
leave reading available. A404 means no listed release yet. Requests do not follow
redirects. Only a newer app build, correct package and a fixed HTTPS GitHub release
page in this repository are accepted. The button opens the browser; Android/user
installation approval is retained, no install permission or silent updater is added.
The library, model and Drive workflows do not trigger update downloads.

Public metadata shape (no real release implied):

```json
{"schemaVersion":1,"packageName":"com.confluxdata.storyshelf","versionCode":1018,
 "versionName":"0.18","catalogVersion":"2027.01.1",
 "downloadUrl":"https://github.com/ConfluxData/kiddo-apps/releases/tag/bookbunny-v0.18-1018",
 "apkSha256":"<64 lowercase hexadecimal characters>","androidCommit":"<exact source SHA>"}
```

Publishing APKs/update metadata requires the selected distribution destination.
The user was asked whether to use public GitHub APK releases, keep downloads
private, or use Google Play later. Do not publish private-content APKs publicly
before that choice. A GitHub version file alone cannot make private APK downloads
available to ordinary users. Until a distribution is configured the app simply
reports that no newer version is listed.

Run Python importer tests locally; Android Gradle, JVM/lint/emulator checks only
in GitHub Actions. Final build/source/artifact/phone evidence is recorded separately.
