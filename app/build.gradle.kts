import app.katari.gradle.Config
import app.katari.gradle.emulatorAbis
import app.katari.gradle.getCurrentTime
import app.katari.gradle.getLatestCommitCount
import app.katari.gradle.getLatestCommitSha
import app.katari.gradle.getLatestCommitTime
import app.katari.gradle.licences.GenerateLibmpvLicencesTask
import app.katari.gradle.platformparity.exposeAndroidPlatformApiLibraries
import app.katari.gradle.releasedAbis
import app.katari.gradle.tasks.CheckApkNativeLibrariesTask
import app.katari.gradle.tasks.ReplaceShortcutsPlaceholderTask
import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationVariant
import com.android.build.api.variant.BuildConfigField
import com.android.build.api.variant.FilterConfiguration
import com.posthog.android.PostHogGenerateMapIdTask
import org.gradle.api.tasks.testing.Test
import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(katari.plugins.android.application)
    alias(katari.plugins.artifact.sanitizer)
    alias(katari.plugins.compose)
    alias(katari.plugins.spotless)

    alias(libs.plugins.aboutLibraries)
    alias(libs.plugins.androidx.baselineProfile)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// Uploads the R8 mapping of every minified variant it assembles, which PostHog needs to deobfuscate the crash reports
if (Config.includeTelemetry) {
    apply(plugin = libs.plugins.posthog.android.get().pluginId)

    // The plugin looks for the mapping among R8's outputs by the name mapping.txt, which R8 no longer writes since AGP 9:
    // a later task does. The map id it derives, which ties a crash report to its mapping, would hash nothing and be
    // the same for every release. It is derived from the mapping the variant publishes instead, set as the task starts
    // because the plugin sets its own source after the project is evaluated.
    androidComponents.onVariants { variant ->
        if (!variant.isMinifyEnabled) return@onVariants
        val mapping = variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE)
        val taskName = "postHogGenerateMapIdTask${variant.name.replaceFirstChar { it.uppercase() }}"
        tasks.withType<PostHogGenerateMapIdTask>().matching { it.name == taskName }.configureEach {
            dependsOn(mapping)
            doFirst { proguardMappingFiles.setFrom(mapping) }
        }
    }
}

val keystorePropertiesFile = layout.settingsDirectory.file("keystore.properties").asFile

/** Build types whose APKs are published. */
val releasedBuildTypes = setOf("release", "foss")

android {
    namespace = "eu.kanade.tachiyomi"

    defaultConfig {
        applicationId = "app.katari"

        versionCode = 125
        versionName = "3.13.1"

        buildConfigField("String", "MPV_ADDON_RELEASES_URL", "\"\"")
    }

    testBuildType = "foss"

    if (System.getenv("KATARI_GITHUB_RELEASE").toBoolean()) {
        signingConfigs {
            named("debug") {
                storeFile = file(System.getenv("storeFile"))
                storePassword = System.getenv("storePassword")
                keyAlias = System.getenv("keyAlias")
                keyPassword = System.getenv("keyPassword")
            }
        }
    } else if (keystorePropertiesFile.exists()) {
        val keystoreProperties = FileInputStream(keystorePropertiesFile).use { Properties().apply { load(it) } }

        signingConfigs {
            named("debug") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        val debug = getByName("debug") {
            applicationIdSuffix = ".dev"
            isPseudoLocalesEnabled = true

            // GitHub's mpv add-on is signed with the release key, which a locally built Katari doesn't accept.
            // -PmpvAddonReleasesUrl=<URL of a GitHub-style releases list> serves a locally built one instead.
            val mpvAddonReleasesUrl = providers.gradleProperty("mpvAddonReleasesUrl").orNull.orEmpty()
            buildConfigField("String", "MPV_ADDON_RELEASES_URL", "\"$mpvAddonReleasesUrl\"")
        }
        val release = getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true

            signingConfig = debug.signingConfig

            isProfileable = true

            proguardFiles("proguard-android-optimize.txt", "proguard-rules.pro")
        }

        val commonMatchingFallbacks = listOf(release.name)

        create("foss") {
            initWith(release)

            applicationIdSuffix = ".foss"

            matchingFallbacks.addAll(commonMatchingFallbacks)
        }
        create("preview") {
            initWith(release)

            applicationIdSuffix = ".debug"

            matchingFallbacks.addAll(commonMatchingFallbacks)
        }
        create("benchmark") {
            initWith(release)

            versionNameSuffix = "-benchmark"
            applicationIdSuffix = ".benchmark"

            matchingFallbacks.addAll(commonMatchingFallbacks)
        }

        configureEach {
            // Replaces what initWith(release) copied.
            ndk.abiFilters.clear()
            ndk.abiFilters += if (name in releasedBuildTypes) releasedAbis else releasedAbis + emulatorAbis
        }
    }

    sourceSets {
        getByName("preview").res.directories.add("src/debug/res")
        getByName("benchmark").res.directories.add("src/debug/res")
    }

    splits {
        abi {
            isEnable = true
            isUniversalApk = true
            reset()
            include(*(releasedAbis + emulatorAbis).toTypedArray())
        }
    }

    packaging {
        jniLibs {
            keepDebugSymbols += listOf(
                "libandroidx.graphics.path",
                "libarchive-jni",
                "libimagedecoder",
                "libquickjs",
                "libsqlite3x",
            )
                .map { "**/$it.so" }
        }
        resources {
            excludes += setOf(
                "kotlin-tooling-metadata.json",
                "LICENSE.txt",
                "META-INF/**/*.properties",
                "META-INF/**/LICENSE.txt",
                "META-INF/*.properties",
                "META-INF/*.version",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/NOTICE",
                "META-INF/README.md",
            )
        }
    }

    dependenciesInfo {
        includeInApk = Config.includeDependencyInfo
        includeInBundle = Config.includeDependencyInfo
    }

    buildFeatures {
        buildConfig = true
        aidl = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.animation.ExperimentalAnimationApi",
            "-opt-in=androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi",
            "-opt-in=coil3.annotation.ExperimentalCoilApi",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=kotlinx.coroutines.FlowPreview",
            "-opt-in=kotlinx.coroutines.InternalCoroutinesApi",
            "-opt-in=kotlinx.serialization.ExperimentalSerializationApi",
        )
    }
}

// The FOSS build's libraries, without telemetry's, are what Android code can name everywhere it ships.
exposeAndroidPlatformApiLibraries(variantName = "foss")

baselineProfile {
    baselineProfileOutputDir = "baselineProfiles"
    mergeIntoMain = true
}

// The libmpv AAR's components ship in the mpv add-on, outside any POM, so their entries come from its own inventory.
val libmpvLicencesAar = configurations.register("libmpvLicencesAar") {
    isCanBeConsumed = false
    isTransitive = false
}

val generateLibmpvLicences = tasks.register<GenerateLibmpvLicencesTask>("generateLibmpvLicences") {
    aar.from(libmpvLicencesAar)
    idGroup.set(libs.libmpv.android.map { it.group })
    configDir.set(layout.buildDirectory.dir("generated/libmpvLicences"))
}

// Libraries resolved without a POM: the generated libmpv entries, and in licences/ quickjs-kt with what it builds in and
// the fonts the UI kit bundles
val aboutLibrariesDefinitions = tasks.register<Sync>("aboutLibrariesDefinitions") {
    val quickjsKtVersion = libs.versions.quickjs.kt.get()
    from(generateLibmpvLicences.flatMap { it.configDir })
    from(layout.projectDirectory.dir("licences")) {
        filter { it.replace("@quickjsKtVersion@", quickjsKtVersion) }
    }
    into(layout.buildDirectory.dir("generated/aboutLibrariesDefinitions"))
}

aboutLibraries {
    collect {
        configPath.set(layout.dir(aboutLibrariesDefinitions.map { it.destinationDir }))
    }
}

dependencies {
    constraints {
        implementation(libs.androidx.concurrent.futures)
        implementation(libs.androidx.concurrent.futures.ktx)
    }

    baselineProfile(dependencies.project(mapOf("path" to projects.tools.baselineProfile.path)))

    implementation(dependencies.project(mapOf("path" to projects.sources.aniyomiSourceApi.path)))
    implementation(dependencies.project(mapOf("path" to projects.appUi.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.appUpdate.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.backup.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.backup.googleDrive.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.i18n.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.libraryUpdate.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.archive.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.common.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.image.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.metro.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.coreMetadata.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.entryInteractions.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.entryInteractions.host.path)))
    implementation(dependencies.project(mapOf("path" to projects.sources.entrySourceApi.path)))
    implementation(dependencies.project(mapOf("path" to projects.sources.extensionRuntime.path)))
    implementation(dependencies.project(mapOf("path" to projects.sources.sourceApi.path)))
    implementation(dependencies.project(mapOf("path" to projects.sources.sourceCompat.path)))
    implementation(dependencies.project(mapOf("path" to projects.sources.scriptRuntime.path)))
    implementation(dependencies.project(mapOf("path" to projects.sources.sourceLocal.path)))
    implementation(dependencies.project(mapOf("path" to projects.sources.webPages.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.sync.client.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.data.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.domain.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.icons.customMaterialSymbols.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.icons.materialSymbols.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.icons.simpleIcons.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.entryViewerChromeUi.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.entryViewerSettingsUi.path)))
    implementation(dependencies.project(mapOf("path" to projects.core.presentationCore.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.presentationWidget.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.language.runtime.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.models.builder.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.models.engine.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.models.artifactStore.runtime.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.models.artifactStore.ui.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.enhancement.runtime.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.enhancement.providers.anime4k.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.enhancement.providers.onDevice.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.enhancement.providers.sdWebui.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.textRecognition.runtime.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.textRecognition.providers.openModels.path)))
    // ML Kit needs Google Play services, so FOSS builds only list it.
    "fossImplementation"(
        dependencies.project(mapOf("path" to projects.features.textRecognition.providers.mlkit.notIncluded.path)),
    )
    listOf("debug", "release", "preview", "benchmark").forEach { buildType ->
        "${buildType}Implementation"(
            dependencies.project(mapOf("path" to projects.features.textRecognition.providers.mlkit.path)),
        )
    }
    implementation(dependencies.project(mapOf("path" to projects.features.textRecognition.ui.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.subtitleSearch.runtime.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.subtitleSearch.providers.opensubtitles.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.translation.runtime.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.translation.ui.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.translation.providers.deepl.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.translation.providers.libretranslate.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.translation.providers.serverConnection.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.tts.runtime.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.tts.providers.android.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.tts.ui.path)))
    implementation(dependencies.project(mapOf("path" to projects.features.videoEngine.mpv.path)))

    // Compose
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.animationGraphics)
    debugImplementation(libs.androidx.compose.uiTooling)
    implementation(libs.androidx.compose.uiToolingPreview)
    implementation(libs.androidx.compose.uiUtil)
    implementation(libs.androidx.navigationEvent)
    // Painters for the Compose resources of multiplatform modules, such as the translation engines' artwork
    implementation(libs.compose.multiplatform.resources)

    implementation(libs.androidx.interpolator)

    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)

    implementation(libs.kotlin.reflect)

    implementation(libs.bundles.kotlinx.coroutines)

    implementation(libs.sqldelight.async)

    implementation(libs.kotlinx.datetime)

    // AndroidX libraries
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appCompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.core)
    implementation(libs.androidx.coreSplashScreen)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayerHls)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.datasourceOkhttp)
    implementation(libs.androidx.profileInstaller)

    implementation(libs.bundles.androidx.lifecycle)
    implementation(libs.metrox.viewmodel)
    implementation(libs.metrox.viewmodel.compose)

    // Job scheduling
    implementation(libs.androidx.work)

    // RxJava
    implementation(libs.rxJava)

    // Networking
    implementation(libs.bundles.okhttp)
    implementation(libs.okio)

    // Data serialization (JSON, protobuf, xml)
    implementation(libs.bundles.serialization)

    // HTML parser
    implementation(libs.jsoup)

    // Disk
    implementation(libs.diskLruCache)

    // Preferences
    implementation(libs.androidx.preference)

    // Dependency injection
    implementation(libs.injekt)

    // Image loading
    implementation(libs.bundles.coil)
    // Named as an AAR, which Gradle can't tell without metadata
    implementation(libs.image.decoder) {
        artifact { type = "aar" }
    }

    // UI libraries
    implementation(libs.material)
    implementation(libs.composeRichEditor)
    implementation(libs.aboutLibraries.core)
    // Its GitHub release has no metadata naming the artifact's type.
    libmpvLicencesAar(libs.libmpv.android) {
        artifact { type = "aar" }
    }
    implementation(libs.bundles.voyager)
    implementation(libs.composeMaterialMotion)
    implementation(libs.composeWebview)
    implementation(libs.composeGrid)
    implementation(libs.reorderable)
    implementation(libs.bundles.markdown)
    implementation(libs.materialKolor)

    // Logging
    implementation(libs.logcat)

    // Shizuku
    implementation(libs.bundles.shizuku)

    // String similarity
    implementation(libs.stringSimilarity)

    // Tests
    testImplementation(projects.core.testFixtures)
    testImplementation(libs.bundles.test)
    testRuntimeOnly(libs.junit.platform.launcher)

    // For detecting memory leaks; see https://square.github.io/leakcanary/
    // debugImplementation(libs.leakCanary.android)
    implementation(libs.leakCanary.plumber)

    testImplementation(libs.kotlinx.coroutines.test)
}

val latestCommitCount = getLatestCommitCount()
val latestCommitSha = getLatestCommitSha()
val latestCommitTime = getLatestCommitTime()
val currentTime = getCurrentTime()

fun ApplicationVariant.buildConfigField(type: String, name: String, value: Provider<String>) {
    buildConfigFields?.put(name, value.map { BuildConfigField(type, it, null) })
}

androidComponents {
    onVariants { variant ->
        if (variant.buildType !in releasedBuildTypes) return@onVariants
        variant.outputs
            .filter { output ->
                output.filters.any {
                    it.filterType == FilterConfiguration.FilterType.ABI &&
                        it.identifier in emulatorAbis
                }
            }
            .forEach { it.enabled.set(false) }
    }

    onVariants { variant ->
        val isUnstableBuild = variant.buildType == "debug" || variant.buildType == "preview"
        val buildTime = if (isUnstableBuild) currentTime else latestCommitTime

        variant.buildConfigField("String", "COMMIT_COUNT", latestCommitCount.map { "\"$it\"" })
        variant.buildConfigField("String", "COMMIT_SHA", latestCommitSha.map { "\"$it\"" })
        variant.buildConfigField("String", "BUILD_TIME", buildTime.map { "\"$it\"" })

        if (isUnstableBuild) {
            variant.outputs.forEach { output ->
                val versionName = output.versionName.get()
                output.versionName.set(latestCommitCount.map { "$versionName-$it" })
            }
        }

        val variantName = variant.name.replaceFirstChar { it.uppercase() }
        val checkNativeLibraries = tasks.register<CheckApkNativeLibrariesTask>("check${variantName}NativeLibraries") {
            apkDirectory.set(variant.artifacts.get(SingleArtifact.APK))
            report.set(layout.buildDirectory.file("reports/native-libraries/${variant.name}.txt"))
        }
        tasks.matching { it.name == "assemble$variantName" || it.name == "install$variantName" }.configureEach {
            dependsOn(checkNativeLibraries)
        }

        val resSource = variant.sources.res ?: return@onVariants

        val replaceShortcutsPlaceholderTask = tasks.register<ReplaceShortcutsPlaceholderTask>(
            "replace${variantName}ShortcutPlaceholder",
        ) {
            applicationId.set(variant.applicationId)
            shortcutsFile.set(projectDir.resolve("src/main/shortcuts.xml"))
        }
        resSource.addGeneratedSourceDirectory(replaceShortcutsPlaceholderTask) { it.outputDir }
    }

    onVariants(selector().withFlavor("default" to "standard")) {
        // Only excluding in standard flavor because this breaks
        // Layout Inspector's Compose tree
        it.packaging.resources.excludes.add("META-INF/*.version")
    }
}
