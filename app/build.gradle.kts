plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.confluxdata.storyshelf"
    compileSdk = 36
    buildToolsVersion = "35.0.0"
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.confluxdata.storyshelf"
        minSdk = 36
        targetSdk = 36
        versionCode = providers.environmentVariable("BOOKBUNNY_VERSION_CODE").orNull?.toInt() ?: 18
        versionName = "0.18"
        buildConfigField("boolean", "CATALOG_REQUIRED", (System.getenv("BOOKBUNNY_CATALOG_REQUIRED") == "true").toString())
        buildConfigField("String", "UPDATE_MANIFEST_URL", "\"https://raw.githubusercontent.com/ConfluxData/kiddo-apps/master/updates/latest.json\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += if (providers.gradleProperty("ciTranslationCheck").orNull == "true") "x86_64" else "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON"
            }
        }
    }

    buildTypes {
        debug {
            // Start the stable signing lineage alongside historical .debug installs.
            // Do not require uninstalling their app-private libraries to test a fix.
            versionNameSuffix = "-debug"
        }
    }
    signingConfigs.getByName("debug") {
        val configured = System.getenv("STORYSHELF_KEYSTORE_PATH")
        if (!configured.isNullOrBlank()) {
            storeFile = file(configured)
            storePassword = System.getenv("STORYSHELF_KEYSTORE_PASSWORD")
            keyAlias = "storyshelf"
            keyPassword = System.getenv("STORYSHELF_KEYSTORE_PASSWORD")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets.getByName("test").resources.srcDir("src/main/assets")

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("androidx.media3:media3-exoplayer:1.9.0")
    implementation("androidx.media3:media3-session:1.9.0")
    implementation("com.google.android.gms:play-services-auth:22.0.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}

tasks.withType<Test>().configureEach {
    // Re-run the publication phase after native inference, using the same built classes.
    outputs.upToDateWhen { System.getenv("STORYSHELF_SMOKE_PHASE").isNullOrBlank() }
}
