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
CI reads prior private APK release metadata, can skip an unchanged catalog/code
pair and refuses a non-increasing APK versionCode. Manual builds may force a new
APK for app code changes without changing content.

Deepak chose to keep APKs private on2027-01-02. Settings → **App & story updates**
shows installed app/build/catalog versions and **Open private updates**. It opens
`https://github.com/ConfluxData/bookbunny-content/releases` in the browser. Users
must sign in to a GitHub account with repository access. The app itself does not
poll private GitHub, store a repository token, send a library or download/install
APKs. No public version file is hosted. Reading works offline. Existingv0.17 users
must manually install the first new build once to get this Settings entry.

After full build/JVM/lint/native checks, private CI creates an immutable private
`bookbunny-v0.18-<versionCode>` release with the APK, checksum, licence, signer and
private `latest.json` metadata. Assets are uploaded as a draft, downloaded and
verified before publishing. Only the owning private repository's ephemeral token
is needed; no cross-repository write secret or new service. APK release names show
both app build and content version. Source/content tags coexist in the same private
repo; “latest catalog” filters to published production `catalog-*` tags only.
Monthly/manual content publication can chain the APK build; unchanged private APK
source/catalog metadata can skip an automatic build. This is a private-beta update
page, not automatic update notifications for arbitrary families. Wider distribution
requires a separately chosen authenticated delivery or store approach.

Run Python importer tests locally; Android Gradle, JVM/lint/emulator checks only
in GitHub Actions. Final build/source/artifact/phone evidence is recorded separately.
