plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.dependency.analysis)
}

android {
    namespace = "com.vui.vaporwave.ui"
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
    buildFeatures {
        compose = true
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
    implementation(libs.coil)
    // Keeps the emptied core-ktx in step with core, so no class is on the classpath twice.
    constraints {
        implementation(libs.androidx.core.ktx)
    }
    lintChecks(libs.slack.compose.lint)
    val composeBom = platform(libs.androidx.compose.bom)
    api(composeBom)

    api(project(":core"))
    api(project(":model"))
    api(libs.kotlinx.collections.immutable)
    api(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.animation.core)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.compose.material.icons.core)
    // Extended Material 3 Icons
    implementation(libs.androidx.compose.material.icons.extended)
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.runtime.annotation)
    implementation(libs.androidx.compose.runtime.saveable)
    api(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.geometry)
    api(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.text)
    api(libs.androidx.compose.ui.unit)
    implementation(libs.androidx.compose.ui.util)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.common)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.media3.common)
    implementation(libs.coil.compose)
    implementation(libs.coil.core)
    api(libs.kotlinx.coroutines.core)
    // Generates a full Material 3 palette from a single picked colour (the custom Theme colour).
    // Kolor 6 declares the JetBrains (multiplatform) Material 3 build, currently an alpha, as a
    // runtime dependency. On Android the androidx Material 3 from the Compose BOM already provides
    // the same classes, so the alpha is excluded rather than shipped in the APK.
    implementation(libs.material.kolor) {
        exclude(group = "org.jetbrains.compose.material3")
    }
    implementation(libs.material.kolor.core)
    implementation(libs.material.color.utilities)
    // Tooling
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugRuntimeOnly(libs.androidx.compose.ui.test.manifest)

    testImplementation(testFixtures(project(":model")))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.mockk.core)
    testImplementation(libs.mockk.dsl)
}
