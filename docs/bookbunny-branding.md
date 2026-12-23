# BookBunny branding — v0.14

The user chose **BookBunny** and requested a small, friendly rabbit reading an open book while wearing headphones, with the compact charm of their Trino-like mascot reference. The generated mark is a new illustration; no Trino logo asset is bundled.

## Changes

- Main/debug app label **BookBunny**, versionCode 14/versionName 0.14.
- Small 36 dp mascot beside the brand on Bookshelf/Create/Settings; back navigation replaces that image on detail pages to preserve room for the profile selector. One-line brand text respects available width. About uses the same mascot at 96 dp.
- Adaptive color launcher with cream background and padded transparent foreground; a simple native monochrome outline supports themed icons. [Android adaptive icon design](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive).
- Visible storage/help/compatibility error and narration labels use BookBunny. Existing model folders can still be reselected; the suggested new folder name is Documents/BookBunnyModels.
- Stable package/namespace **com.confluxdata.storyshelf**, existing signing key, native library/JNI identifiers, private storage, model filenames/grants, Drive app-data keys/snapshot names and schemas remain compatible. Do not uninstall StoryShelf Next to apply this update. Historical `.debug` installs remain separate as before.
- The Google consent-screen brand is external Cloud configuration and may still say StoryShelf until the owner updates Branding. Existing Android OAuth package/SHA registration is unchanged; a display-name change does not require a new key/client.
- Catalog/provider/pricing ideas remain proposals; this update only changes branding.

## Distribution and build names

The user also authorized renaming the APK and related build labels. New deliveries use **bookbunny-debug.apk**, artifact **bookbunny-debug-&lt;run number&gt;**, workflow **BookBunny Android APK**, and Gradle root project **BookBunny**. Checksum/certificate/aapt steps all consume the renamed APK. Existing artifact URLs/names remain historical evidence; do not rewrite them. Package/signing/storage/Drive identifiers stay compatible. Version remains 0.14 because this follow-up changes build/distribution labels, not app features.

Verified source **`e7735133e344229e072cff2ecf9b679bc14a6648`** / [CI 51398427208](https://github.com/ConfluxData/kiddo-apps/actions/runs/51398427208): **SUCCESS**, job 4m34s, 92 JVM tests (zero failed/ignored), 10 native guards, lint zero errors/33 warnings, six O3 records. [Download bookbunny-debug-34](https://github.com/ConfluxData/kiddo-apps/actions/runs/51398427208/artifacts/17690436842), three-day retention. Its **bookbunny-debug.apk** is byte-identical to the verified APK-33 below: 66,850,530 bytes, SHA256 `635e4530e97c366b4223312f7051928e18284fa4403257c5c61218f92016b33f`. Renamed checksum entry, compiled label/version/package and stable EE signing certificate verified after download. Existing v0.14 installs need no reinstall for this naming-only delivery. Local copy: `output/apk/bookbunny-v0.14-run-51398427208/bookbunny-debug.apk`.

## Assets and generation

Built-in **image_gen**, transparent-background generation; final unedited 1254 × 1254 RGBA PNG copied into the workspace at **app/src/main/res/drawable-nodpi/bookbunny_mascot.png**. The original generated file remains in the tool's default generated_images directory. No API-key/CLI fallback or Python image editing used.

Launcher resources: `mipmap-anydpi-v26/ic_launcher.xml`, `drawable/ic_bookbunny_foreground.xml`, `drawable/ic_bookbunny_monochrome.xml`, `drawable/ic_bookbunny_monochrome_foreground.xml`, `values/brand.xml`. Foreground inset is 22.5% per side; transparent canvas is square and retains the original artwork proportions. Actual PNG alpha/safe-circle bounds are checked without modifying the image. No masks or backgrounds are painted into the source PNG.

Final generation prompt:

```text
Create one original BookBunny app mascot mark, as a square transparent PNG with real alpha. Subject: a small charming cartoon rabbit, wearing clearly recognizable over-ear headphones and holding an open book in its two paws, visibly enjoying reading. Long upright rabbit ears, simple kind eyes looking down at the pages, tiny contented smile. Compact front-facing head-and-paws composition with the open book filling the lower third. Friendly minimal flat vector-like illustration, bold smooth dark-ink outlines, rounded shapes and a clean strong silhouette that stays recognizable at Android launcher icon size. Use the existing app palette: cream/off-white rabbit, dark ink #243447 outlines, teal #176B63 headphones and book, soft peach #F2AA91 inner ears, cream book pages. General cheerful simple rabbit-mascot feel inspired by the user's Trino-like reference, but make an original rabbit character with actual headphones and a book. No astronaut helmet, no antenna, no background shape, no scene, no gradient, no shadows, no lettering or wordmark, no extra props. Center the full complete mark on the transparent square with modest clear padding so ears and book are not clipped. Intended for both an Android adaptive launcher foreground and a small in-app header logo.
```

## Validation

Static XML/resource/label checks pass. The 984,626-byte RGBA asset's SHA256 is `31e11f82d95f4f34e14de5a6f8f4b05e41425bacd6ea18a3975800ff896ef0d8`; actual alpha decoding confirms 761,317 fully transparent pixels and a 32.323 dp maximum opaque-art radius after the inset, within the 33 dp safe circle.

Source **`93ca4a704d971a2218560a6129150d730722045b`** / [CI 51392184105](https://github.com/ConfluxData/kiddo-apps/actions/runs/51392184105): **SUCCESS**, 2026-12-23, job 4m30s. Android build, 92 JVM tests (zero failed/ignored), 10 native guard cases, lint (zero errors/33 warnings) and effective O3 checks passed. Real model/translation experiments were not rerun for this branding-only update.

[Download artifact storyshelf-debug-33](https://github.com/ConfluxData/kiddo-apps/actions/runs/51392184105/artifacts/17686249364), three-day retention. APK **66,850,530 bytes**, SHA256 **`635e4530e97c366b4223312f7051928e18284fa4403257c5c61218f92016b33f`**. Downloaded SHA/ZIP CRC/three ARM64 libraries/16 KB ELF and stored-library ZIP alignment/six O3 records verified. Compiled aapt metadata confirms **BookBunny**, package `com.confluxdata.storyshelf`, versionCode 14/versionName 0.14-debug, min/target 36. Color/themed launcher resources and mascot are packaged. Public certificate SHA-1 **`EE:20:7C:AB:85:39:8A:8E:52:16:76:B8:1D:7E:7C:5E:35:75:41:F5`** matches v0.13; no model weights/audio/private key bundled.

Local phone-ready copy: `output/apk/bookbunny-v0.14-run-51392184105/bookbunny-debug.apk` (same bytes as the artifact's legacy-named storyshelf-debug.apk).

No local Android SDK/Gradle/NDK/CMake/emulator or Android build/test was used. Actual phone launcher/themed icon, header at large font sizes, update/data retention, narration label and Drive consent/reconnect checks remain **NOT RUN** until performed. Existing functional phone feedback applies to the prior version, not a completed rebrand check.
