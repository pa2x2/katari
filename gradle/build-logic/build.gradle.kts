plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.samWithReceiver)
    alias(libs.plugins.spotless)
    `java-gradle-plugin`
}

// Configuration should be synced with [/gradle/build-logic/root/src/main/kotlin/PluginSpotless.kt]
val ktlintVersion = libs.ktlint.bom.get().version
val editorConfigFile = rootProject.file("../../.editorconfig")
spotless {
    kotlin {
        target("src/**/*.kt", "root/src/**/*.kt", "settings/src/**/*.kt")
        ktlint(ktlintVersion).setEditorConfigPath(editorConfigFile)
        trimTrailingWhitespace()
        endWithNewline()
    }

    kotlinGradle {
        target("*.kts", "root/*.kts", "settings/*.kts")
        ktlint(ktlintVersion).setEditorConfigPath(editorConfigFile)
        trimTrailingWhitespace()
        endWithNewline()
    }
}

dependencies {
    // The root project's classloader, the parent of the one these plugins get, has it.
    compileOnly(project(":root"))
    compileOnly(gradleKotlinDsl())
    compileOnly(libs.android.gradle)
    compileOnly(libs.android.gradle.asProvider().runtimeDependency("sdk-common"))
    compileOnly(libs.compose.multiplatform.gradle)
    // checkUiKitBoundaries runs its parser in a worker that brings the compiler itself.
    compileOnly(libs.kotlin.compiler.embeddable)
    compileOnly(libs.kotlin.compose.compiler.gradle)
    compileOnly(libs.kotlin.gradle)
    // Read class files and Kotlin facades for indexPlatformApis.
    implementation(libs.asm.asProvider())
    implementation(libs.kotlin.metadata.jvm)
    implementation(libs.tapmoc.gradle)

    // These allow us to reference the dependency catalog inside our compiled plugins
    compileOnly(files(libs::class.java.superclass.protectionDomain.codeSource.location))
    compileOnly(files(katari::class.java.superclass.protectionDomain.codeSource.location))

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions)
    testImplementation(project(":root"))
    testImplementation(libs.kotlin.compiler.embeddable)
    testRuntimeOnly(libs.junit.platform.launcher)
}

kotlin {
    compilerOptions {
        allWarningsAsErrors = true
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

samWithReceiver {
    annotation("org.gradle.api.HasImplicitReceiver")
}

gradlePlugin {
    plugins {
        register("artifact-sanitizer") {
            id = katari.plugins.artifact.sanitizer.get().pluginId
            implementationClass = "PluginArtifactSanitizer"
        }
        register("android-application") {
            id = katari.plugins.android.application.get().pluginId
            implementationClass = "PluginAndroidApplication"
        }
        register("android-base") {
            id = katari.plugins.android.base.get().pluginId
            implementationClass = "PluginAndroidBase"
        }
        register("android-library") {
            id = katari.plugins.android.library.get().pluginId
            implementationClass = "PluginAndroidLibrary"
        }
        register("android-test") {
            id = katari.plugins.android.test.get().pluginId
            implementationClass = "PluginAndroidTest"
        }
        register("compose") {
            id = katari.plugins.compose.get().pluginId
            implementationClass = "PluginCompose"
        }
        register("desktop-application") {
            id = katari.plugins.desktop.application.get().pluginId
            implementationClass = "PluginDesktopApplication"
        }
        register("kotlin-jvm") {
            id = katari.plugins.kotlin.jvm.get().pluginId
            implementationClass = "PluginKotlinJvm"
        }
        register("kotlin-multiplatform") {
            id = katari.plugins.kotlin.multiplatform.get().pluginId
            implementationClass = "PluginKotlinMultiplatform"
        }
        register("repository-checks") {
            id = katari.plugins.repository.checks.get().pluginId
            implementationClass = "PluginRepositoryChecks"
        }
    }
}

fun Provider<MinimalExternalModuleDependency>.runtimeDependency(name: String): Provider<String> = map { dependency ->
    configurations.detachedConfiguration(dependencies.create(dependency))
        .attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME)) }
        .incoming.resolutionResult.allComponents
        .firstOrNull { it.moduleVersion?.name == name }
        ?.moduleVersion
        ?.toString()
        ?: error("${dependency.module} has no runtime dependency named $name")
}
