// Top-level build file where you can add configuration options common to all sub-projects/modules.
// Spotify Ruler is opt-in (-Pruler) because it must first be published to Maven Local from its main branch.
buildscript {
    if (project.hasProperty("ruler")) {
        repositories {
            exclusiveContent {
                forRepository { mavenLocal() }
                filter { includeGroup("com.spotify.ruler") }
            }
            google()
            mavenCentral()
        }
        // Gradle pins this classpath to its embedded stdlib, older than the dependency-analysis plugin needs.
        configurations.classpath {
            resolutionStrategy.force("org.jetbrains.kotlin:kotlin-stdlib:${libs.versions.kotlin.get()}")
        }
        dependencies { classpath(libs.ruler.gradle.plugin) }
    }
}

plugins {
    id("jvm-toolchains")
    alias(libs.plugins.dependency.analysis)
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.detekt)
}

// ktlint runs from its own CLI: Spotless cannot load ktlint 2, which the current Compose rules require.
val ktlintClasspath =
    configurations.create("ktlintClasspath") {
        isCanBeConsumed = false
        attributes {
            attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
            attribute(
                TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                objects.named(TargetJvmEnvironment.STANDARD_JVM),
            )
        }
    }

dependencies {
    ktlintClasspath(libs.ktlint.cli)
    ktlintClasspath(libs.compose.rules)
}

val ktlintLauncher =
    extensions.getByType<JavaToolchainService>().launcherFor {
        languageVersion.set(JavaLanguageVersion.of(17))
    }

val sourceRoots = listOf("app", "core", "model", "ui").map { "$it/src" }

fun registerKtlint(
    name: String,
    vararg options: String,
) = tasks.register<JavaExec>(name) {
    group = "verification"
    classpath = ktlintClasspath
    // ktlint's embedded compiler still calls sun.misc.Unsafe, which JDK 24+ deprecates: run it on the app's toolchain.
    javaLauncher.set(ktlintLauncher)
    mainClass.set("io.github.ktlint.core.Main")
    args(*options, *sourceRoots.map { "$it/**/*.kt" }.toTypedArray())
    args("*.gradle.kts", "*/*.gradle.kts", "!third_party/**", "!**/build/**")
}

val ktlintCheck = registerKtlint("ktlintCheck")
val ktlintFormat = registerKtlint("ktlintFormat", "--format")

// The familiar Spotless task names stay as aliases for the two ktlint tasks.
tasks.register("spotlessCheck") { dependsOn(ktlintCheck) }
tasks.register("spotlessApply") { dependsOn(ktlintFormat) }
detekt {
    source.setFrom(
        sourceRoots.map { root ->
            fileTree(root) {
                include("**/*.kt")
                exclude("**/third_party/**")
            }
        },
    )
    buildUponDefaultConfig = true
    config.setFrom("config/detekt/detekt.yml")
}

// Unused or misdeclared dependencies fail the build, like every other warning.
dependencyAnalysis {
    issues {
        all {
            onAny { severity("fail") }
            // Only the C++ engine uses Oboe (linked through prefab), which bytecode analysis cannot see.
            onUnusedDependencies { exclude("com.google.oboe:oboe") }
        }
    }
}

// Detekt only limits class length, so the per-file limit needs its own check.
val checkFileLength =
    tasks.register("checkFileLength") {
        group = "verification"
        description = "Fails if a source file is longer than 300 lines (aim for 150-250)."
        val maxLines = 300
        val sources =
            files(
                sourceRoots.map { root ->
                    fileTree(root) {
                        include("**/*.kt", "**/*.java", "**/*.cpp", "**/*.c", "**/*.h")
                        exclude("**/third_party/**")
                    }
                },
            ).asFileTree
        inputs.files(sources)
        doLast {
            val tooLong =
                sources.files
                    .associateWith { file -> file.useLines { it.count() } }
                    .filterValues { it > maxLines }
            check(tooLong.isEmpty()) {
                tooLong.entries.joinToString("\n", "Files over $maxLines lines:\n") { "${it.key}: ${it.value}" }
            }
        }
    }

tasks.named("detekt") {
    dependsOn(checkFileLength)
    mustRunAfter(ktlintFormat)
}

// Formatting must finish before checks or compilers consume source files in a combined invocation.
ktlintCheck.configure { mustRunAfter(ktlintFormat) }
subprojects {
    tasks.matching { it.name.startsWith("compile") }.configureEach {
        mustRunAfter(ktlintFormat)
    }
}

// Compose stability is locked: an unstable or uncertain class, an unstable input or a restartable composable that cannot be skipped
// fails the build. The reports come from the release compile only, because the other variants would overwrite them.
subprojects {
    pluginManager.withPlugin("org.jetbrains.kotlin.plugin.compose") {
        val reports = layout.buildDirectory.dir("compose_compiler/release_reports")
        val moduleName = project.name
        val checkComposeStability =
            tasks.register("checkComposeStability") {
                group = "verification"
                description = "Fails if the Compose compiler found anything unstable, uncertain or unskippable."
                dependsOn("compileReleaseKotlin")
                inputs.dir(reports)
                doLast {
                    val directory = reports.get().asFile
                    val classes = directory.resolve("$moduleName-classes.txt")
                    val composables = directory.resolve("$moduleName-composables.txt")
                    check(classes.isFile && composables.isFile) { "No Compose reports in $directory" }
                    val problems = mutableListOf<String>()
                    problems +=
                        classes.readLines().filter {
                            it.startsWith("unstable class ") || it.startsWith("runtime class ")
                        }
                    var function = ""
                    composables.forEachLine { line ->
                        if ("fun " in line) function = line.substringAfter("fun ").substringBefore('(')
                        if ("restartable " in line && "fun " in line && "skippable " !in line) {
                            problems += "restartable but not skippable: $function"
                        }
                        if (line.trimStart().startsWith("unstable ")) {
                            problems += "unstable input of $function: ${line.trim()}"
                        }
                    }
                    check(problems.isEmpty()) { problems.joinToString("\n", "Compose stability regressed:\n") }
                }
            }
        tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile>().configureEach {
            if (name == "compileReleaseKotlin") {
                outputs.dir(reports).withPropertyName("composeStabilityReports")
                compilerOptions.freeCompilerArgs.addAll(
                    "-P",
                    "plugin:androidx.compose.compiler.plugins.kotlin:reportsDestination=" +
                        reports.get().asFile.absolutePath,
                )
                finalizedBy(checkComposeStability)
            }
        }
        tasks.matching { it.name == "lint" }.configureEach { dependsOn(checkComposeStability) }
    }
}
