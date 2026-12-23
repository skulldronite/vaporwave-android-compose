plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.dependency.analysis)
}

android {
    namespace = "com.vui.vaporwave.model"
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
    testFixtures {
        enable = true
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
    metricsDestination = layout.buildDirectory.dir("compose_compiler/metrics")
}

dependencies {
    testImplementation(libs.mockk.core)
    testImplementation(libs.mockk.dsl)
    lintChecks(libs.slack.compose.lint)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.runtime.annotation)
    api(libs.kotlinx.collections.immutable)

    testFixturesImplementation(platform(libs.androidx.compose.bom))
    testFixturesImplementation(libs.androidx.compose.runtime)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
}
