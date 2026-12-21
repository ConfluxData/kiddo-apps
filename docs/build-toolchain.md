# Initial CI toolchain

Selected 2026-12-21 for a minimal native build. Versions are explicit stable releases, not floating latest versions. No local Android SDK is required.

| Component | Version | Source / compatibility | License |
|---|---|---|---|
| Android Gradle plugin | 8.13.2 | [Release notes](https://developer.android.com/build/releases/agp-8-13-0-release-notes): Gradle 8.13, JDK 17, API 36 and Kotlin 2.3 support | Apache-2.0 |
| Gradle wrapper/distribution | 8.13 | [Official release](https://github.com/gradle/gradle/releases/tag/v8.13.0); scripts/JAR copied from upstream tag; checksums from services.gradle.org | Apache-2.0; upstream license retained in `third_party/gradle-LICENSE` |
| Kotlin + Compose compiler plugin | 2.3.21 | [Release history](https://kotlinlang.org/docs/releases.html), [Gradle compatibility](https://kotlinlang.org/docs/gradle-configure-project.html), [Compose plugin setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler) | Apache-2.0 |
| Compose BOM | 2025.12.00 | [Stable release announcement](https://developer.android.com/blog/posts/whats-new-in-the-jetpack-compose-december-release); manages Material3 and UI versions | Apache-2.0 |
| AndroidX activity-compose | 1.12.4 | [Stable release notes](https://developer.android.com/jetpack/androidx/releases/activity#1.12.4) | Apache-2.0 |
| JDK on CI | Temurin 17 | [setup-java](https://github.com/actions/setup-java); JDK 17 required by AGP | GPLv2 + Classpath Exception |
| Android compile/target SDK | 36 | [AGP compatibility](https://developer.android.com/build/releases/agp-8-13-0-release-notes); user-selected minimum phone API 36 (Android 16) | Android SDK terms; platform contains Apache-2.0 components |
| Android build tools | 35.0.0 | AGP 8.13 default; explicitly pinned | Android SDK terms |

GitHub Actions are pinned by commit, resolved from official `v4` tags on 2026-12-21: checkout `11d5960a326750d5838078e36cf38b85af677262` (MIT), setup-java `cf277c60eb25467037889841efdb72551f06f6c3` (MIT), upload-artifact `ea165f8d65b6e75b540449e92b4886f43607fa02` (MIT). The runner image (`ubuntu-24.04`) and Java 17 security updates are maintained upstream.

Wrapper SHA-256: `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f`.
Distribution SHA-256: `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`.

Story Lab additions: [NDK r28c 28.2.13676358](https://github.com/android/ndk/releases/tag/r28c), CMake 3.22.1 (BSD-3-Clause, Android SDK distribution), [kotlinx-coroutines-android 1.10.2](https://github.com/Kotlin/kotlinx.coroutines/releases/tag/1.10.2) (Apache-2.0), [JUnit 4.13.2](https://github.com/junit-team/junit4/releases/tag/r4.13.2) (EPL-1.0, test only). NDK r28 enables 16 KB page support by default; the native library also requests explicit 16 KB alignment. NDK/CMake are installed only in CI. Runtime/model provenance is in [story-lab.md](story-lab.md). No translation SDKs or TTS engines are involved yet.

Android SDK setup is explicit: [android-actions/setup-android](https://github.com/android-actions/setup-android) v3 at `9fc6c4e9069bf8d3d10b2204b1fb8f6ef7065407` (MIT), command-line tools build `12266719` (16.0). No reliance on a runner having sdkmanager on PATH. All SDK installation occurs inside CI.
