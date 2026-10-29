import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.vui.vaporwave"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.vui.vaporwave"
        minSdk = 29
        targetSdk = 37
        versionCode = 3
        versionName = "2.0.0"
    }

    // Release signing credentials live in a git-ignored keystore.properties at the project root.
    val keystoreProps = Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }
    val hasReleaseKey = keystoreProps.containsKey("storeFile")

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 code + resource shrinking. Matters most for material-icons-extended, which ships
            // thousands of vector icons of which this app references a few dozen; unshrunk they
            // are all packaged and all counted against dex/method limits.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Sign with the production key when keystore.properties is present. Otherwise fall back
            // to the debug keystore so the release build type stays installable for local testing
            // (needed to get wildcard baseline-prof.txt rules expanded -- AGP only runs that
            // expansion, expandReleaseArtProfileWildcards, for the release variant, not debug).
            signingConfig = signingConfigs.getByName(if (hasReleaseKey) "release" else "debug")
        }
        debug {
            // Keep debug builds fast to iterate on -- no shrinking.
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        aidl = false
        buildConfig = false
        shaders = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    jvmToolchain(17)
}

// Compose compiler stability/skippability reports, written to app/build/compose_compiler.
// Opt in with `./gradlew assembleRelease -PcomposeReports`; off by default so normal builds are unaffected.
if (providers.gradleProperty("composeReports").isPresent) {
    composeCompiler {
        reportsDestination = layout.buildDirectory.dir("compose_compiler")
        metricsDestination = layout.buildDirectory.dir("compose_compiler")
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Core Android dependencies
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    // SAF folder access for reading sibling .lrc lyric files -- scoped storage blocks direct
    // File/MediaStore access to non-owned, non-audio files on some devices (see MusicRepository's
    // fetchLyrics), so this is the reliable fallback.
    implementation(libs.androidx.documentfile)
    // Installs app/src/main/baseline-prof.txt as an ahead-of-time compilation profile at install
    // time, so ART can compile the app's cold-start hot path (splash -> MediaStore scan -> Library)
    // instead of interpreting/JIT-warming it from scratch on every fresh install -- see the profile
    // file itself for why this exists.
    implementation(libs.androidx.profileinstaller)

    // Arch Components
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Compose
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // Tooling
    debugImplementation(libs.androidx.compose.ui.tooling)
    // Instrumented tests
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Local tests: jUnit, coroutines, Android runner
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    // Instrumented tests: jUnit rules and runners
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)

    // Media3 & Audio Engine (Supports MP3, FLAC, WAV, AAC, OGG, OPUS, M4A, ALAC, etc.)
    // media3-ui is deliberately absent: it ships the View-based player UI, which a Compose-only
    // app never touches.
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)

    // Coil for Album Artwork loading
    implementation(libs.coil.compose)
    // Generates a full Material 3 palette from a single picked colour (the custom Theme colour).
    // Kolor 6 declares the JetBrains (multiplatform) Material 3 build, currently an alpha, as a
    // runtime dependency. On Android the androidx Material 3 from the Compose BOM already provides
    // the same classes, so the alpha is excluded rather than shipped in the APK.
    implementation(libs.material.kolor) {
        exclude(group = "org.jetbrains.compose.material3")
    }

    // Extended Material 3 Icons
    implementation(libs.androidx.compose.material.icons.extended)
}
