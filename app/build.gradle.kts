import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.dependency.analysis)
}

// App size report: ./gradlew -Pruler :app:analyzeReleaseBundle
if (project.hasProperty("ruler")) {
    apply(plugin = "com.spotify.ruler")
    apply(from = "ruler.gradle")
}

android {
    namespace = "com.vui.vaporwave"
    // 37.2 is the latest stable platform; current Compose and Coil releases need at least 37.1.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    // The side-by-side NDK installed in the SDK; the native audio engine is built with it.
    ndkVersion = "30.0.16248370"
    defaultConfig {
        applicationId = "com.vui.vaporwave"
        minSdk = 29
        targetSdk = 37
        versionCode = 3
        versionName = "2.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            // 64-bit phones, plus x86_64 for the emulator.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
        externalNativeBuild {
            cmake {
                // Oboe ships as a shared library that needs the shared C++ runtime.
                arguments += "-DANDROID_STL=c++_shared"
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "4.4.5"
        }
    }

    // Release signing credentials live in a git-ignored keystore.properties at the project root.
    val keystoreProps =
        Properties().apply {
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
        // Lets CMake find the Oboe library that comes with its Gradle dependency.
        prefab = true
    }

    androidResources {
        localeFilters += "en"
    }

    lint {
        warningsAsErrors = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // MockK instruments Android stubs; CDS cannot share these test-only instrumented classes.
        unitTests.all { it.jvmArgs("-Xshare:off") }
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        allWarningsAsErrors = true
    }
}

// Keep stability decisions reviewable and generate evidence on every build.
composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose-stability.conf"))
    reportsDestination = layout.buildDirectory.dir("compose_compiler/reports")
    metricsDestination = layout.buildDirectory.dir("compose_compiler/metrics")
}

dependencies {
    lintChecks(libs.slack.compose.lint)
    implementation(libs.kotlinx.collections.immutable)
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Core Android dependencies
    implementation(libs.androidx.activity.compose)
    // Installs app/src/main/baseline-prof.txt as an ahead-of-time compilation profile at install
    // time, so ART can compile the app's cold-start hot path (splash -> MediaStore scan -> Library)
    // instead of interpreting/JIT-warming it from scratch on every fresh install -- see the profile
    // file itself for why this exists.
    runtimeOnly(libs.androidx.profileinstaller)

    // Arch Components
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Compose
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    // Tooling
    debugImplementation(libs.androidx.compose.ui.tooling)
    // Instrumented tests
    debugRuntimeOnly(libs.androidx.compose.ui.test.manifest)

    // Local tests: jUnit, coroutines, Android runner
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    // The Android build ships org.json as stubs that do nothing in unit tests; this is the real one.
    testImplementation(libs.org.json)

    // Instrumented tests: jUnit rules and runners
    androidTestImplementation(libs.androidx.test.core)
    androidTestRuntimeOnly(libs.androidx.test.runner)

    // Media3 & Audio Engine (Supports MP3, FLAC, WAV, AAC, OGG, OPUS, M4A, ALAC, etc.)
    // media3-ui is deliberately absent: it ships the View-based player UI, which a Compose-only
    // app never touches.
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)

    // Low-latency audio output for the native playback engine (see src/main/cpp).
    implementation(libs.oboe)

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

    // Used directly by the code, so declared directly rather than inherited from another library.
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.annotation.experimental)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.animation.core)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.runtime.annotation)
    implementation(libs.androidx.compose.runtime.saveable)
    implementation(libs.androidx.compose.ui.geometry)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.text)
    implementation(libs.androidx.compose.ui.unit)
    implementation(libs.androidx.compose.ui.util)
    implementation(libs.androidx.lifecycle.common)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.coil)
    implementation(libs.coil.core)
    implementation(libs.guava)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.material.color.utilities)
    implementation(libs.material.kolor.core)
    implementation(libs.okio)
    // Libraries still ask for an older core-ktx, whose classes now live in core itself: keep the two in step so no
    // class is on the classpath twice.
    constraints {
        implementation(libs.androidx.core.ktx)
    }
    testImplementation(libs.mockk.core)
    testImplementation(libs.mockk.dsl)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.monitor)
}
