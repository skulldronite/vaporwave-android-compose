plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.dependency.analysis)
}

android {
    namespace = "com.vui.vaporwave.core"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        minSdk = 29
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        warningsAsErrors = true
    }
    // The side-by-side NDK installed in the SDK; the native audio engine is built with it.
    ndkVersion = libs.versions.ndk.get()
    defaultConfig {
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
    buildFeatures {
        // Lets CMake find the Oboe library that comes with its Gradle dependency.
        prefab = true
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

dependencies {
    // Keeps the emptied core-ktx in step with core, so no class is on the classpath twice.
    constraints {
        implementation(libs.androidx.core.ktx)
    }
    lintChecks(libs.slack.compose.lint)
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    api(project(":model"))
    api(libs.androidx.activity)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.annotation.experimental)
    implementation(libs.androidx.compose.runtime.annotation)
    implementation(libs.androidx.core)
    implementation(libs.kotlinx.collections.immutable)
    api(libs.androidx.lifecycle.viewmodel)
    api(libs.androidx.media3.common)
    api(libs.androidx.media3.session)
    api(libs.coil.core)
    api(libs.guava)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.okio)
    // Low-latency audio output for the native playback engine (see src/main/cpp).
    implementation(libs.oboe)

    testImplementation(testFixtures(project(":model")))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.mockk.core)
    testImplementation(libs.mockk.dsl)
    // The Android build ships org.json as stubs that do nothing in unit tests; this is the real one.
    testImplementation(libs.org.json)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.monitor)
    androidTestRuntimeOnly(libs.androidx.test.runner)
}
