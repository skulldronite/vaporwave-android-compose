import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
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
    // Needed to strip the native libraries while packaging.
    ndkVersion = libs.versions.ndk.get()
    defaultConfig {
        applicationId = "com.vui.vaporwave"
        minSdk = 29
        targetSdk = 37
        versionCode = 3
        versionName = "2.0.0"

        ndk {
            // 64-bit phones, plus x86_64 for the emulator.
            abiFilters += listOf("arm64-v8a", "x86_64")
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
        aidl = false
        buildConfig = false
        shaders = false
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
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        allWarningsAsErrors = true
    }
}

dependencies {
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.kotlinx.coroutines.core)
    lintChecks(libs.slack.compose.lint)

    implementation(project(":core"))
    implementation(project(":ui"))
    implementation(project(":model"))

    implementation(libs.androidx.activity)
    implementation(libs.androidx.core)
    implementation(libs.coil)
    implementation(libs.coil.core)
    // Installs app/src/main/baseline-prof.txt as an ahead-of-time compilation profile at install
    // time, so ART can compile the app's cold-start hot path (splash -> MediaStore scan -> Library)
    // instead of interpreting/JIT-warming it from scratch on every fresh install -- see the profile
    // file itself for why this exists.
    runtimeOnly(libs.androidx.profileinstaller)

    // Libraries still ask for an older core-ktx, whose classes now live in core itself: keep the two in step so no
    // class is on the classpath twice.
    constraints {
        implementation(libs.androidx.core.ktx)
    }
}
