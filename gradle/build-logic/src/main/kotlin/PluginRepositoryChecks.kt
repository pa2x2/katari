import app.katari.gradle.extensioncompatibility.CheckReadmeExtensionTableTask
import app.katari.gradle.extensioncompatibility.UpdateReadmeExtensionTableTask
import app.katari.gradle.extensions.alias
import app.katari.gradle.extensions.katari
import app.katari.gradle.extensions.libs
import app.katari.gradle.extensions.plugins
import app.katari.gradle.platformparity.ANDROID_PLATFORM_API_LIBRARIES
import app.katari.gradle.platformparity.HostParityCheckTask
import app.katari.gradle.platformparity.PLATFORM_API_LIBRARIES_ATTRIBUTE
import app.katari.gradle.platformparity.PlatformApiIndexTask
import app.katari.gradle.platformparity.PlatformFacilityCheckTask
import app.katari.gradle.platformparity.PlatformPlacementCheckTask
import app.katari.gradle.preferencescope.PreferenceScopeCheckTask
import app.katari.gradle.tasks.EntryInteractionBoundaryCheckTask
import app.katari.gradle.tasks.MetroContributionVisibilityCheckTask
import app.katari.gradle.tasks.RecordTranslationsTask
import app.katari.gradle.tasks.TranslationsCheckTask
import app.katari.gradle.tasks.TranslationsCompleteCheckTask
import app.katari.gradle.tasks.UnusedStringsCheckTask
import app.katari.gradle.tasks.VendoredScriptsCheckTask
import app.katari.gradle.tasks.WebsiteTranslationsCheckTask
import app.katari.gradle.uikit.UiKitBoundaryCheckTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.gradle.api.file.FileCollection
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register

@Suppress("UNUSED")
class PluginRepositoryChecks : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        plugins {
            alias(katari.plugins.spotless)
        }

        val repository = layout.settingsDirectory
        val boundaryCheck = tasks.register<EntryInteractionBoundaryCheckTask>("checkEntryInteractionBoundaries") {
            description = "Checks Entry and application Feature boundary hardening rules."
            group = "verification"
            repositoryRoot.set(repository)
        }
        val uiKitBoundaryCheck = tasks.register<UiKitBoundaryCheckTask>("checkUiKitBoundaries") {
            description =
                "Checks that screens leave to presentation-core what the compiler can't keep in it, and " +
                "that every kit component has a doc comment to be found by and a story in the gallery."
            group = "verification"
            repositoryRoot.set(repository)
            kotlinParserClasspath.from(kotlinParser())
            report.set(layout.buildDirectory.file("reports/ui-kit-boundaries.txt"))
        }
        val metroContributionCheck = tasks.register<MetroContributionVisibilityCheckTask>(
            "checkMetroContributionVisibility",
        ) {
            description = "Checks that Metro contributions outside the graph modules are public."
            group = "verification"
            repositoryRoot.set(repository)
        }
        val preferenceScopeCheck = tasks.register<PreferenceScopeCheckTask>("checkPreferenceScopes") {
            description = "Checks that every preference key is marked as following the person or the device."
            group = "verification"
            repositoryRoot.set(repository)
        }
        val hostParityCheck = tasks.register<HostParityCheckTask>("checkHostParity") {
            description = "Checks that every platform's graph composes shared code the same way."
            group = "verification"
            repositoryRoot.set(repository)
        }
        val platformApiIndex = registerPlatformApiIndex()
        val platformPlacementCheck = tasks.register<PlatformPlacementCheckTask>("checkPlatformPlacement") {
            description = "Checks that platform-only source sets hold only code that needs their platform."
            group = "verification"
            repositoryRoot.set(repository)
            platformApis.set(platformApiIndex.flatMap { it.index })
            exceptions.set(layout.projectDirectory.file("exceptions/platform-placement.txt"))
        }
        val platformFacilityCheck = tasks.register<PlatformFacilityCheckTask>("checkPlatformFacilities") {
            description =
                "Checks that the platform facilities are all that a platform implements itself."
            group = "verification"
            repositoryRoot.set(repository)
            platformApis.set(platformApiIndex.flatMap { it.index })
            exceptions.set(layout.projectDirectory.file("exceptions/platform-facilities.txt"))
        }
        val architectureCheck = tasks.register("checkArchitecture") {
            description = "Checks every rule on where code belongs and what it may use."
            group = "verification"
            dependsOn(
                boundaryCheck,
                uiKitBoundaryCheck,
                metroContributionCheck,
                preferenceScopeCheck,
                hostParityCheck,
                platformPlacementCheck,
                platformFacilityCheck,
            )
        }

        val extensionFamilies = repository.file("app/extension-compatibility.json")
        val updateReadmeExtensionTable = tasks.register<UpdateReadmeExtensionTableTask>(
            "updateReadmeExtensionTable",
        ) {
            description = "Writes README.md's table of the extension families the app loads."
            source.set(extensionFamilies)
            readme.set(repository.file("README.md"))
        }
        val checkReadmeExtensionTable = tasks.register<CheckReadmeExtensionTableTask>("checkReadmeExtensionTable") {
            description = "Checks that README.md's table of extension families matches what the app loads."
            group = "verification"
            source.set(extensionFamilies)
            readme.set(repository.file("README.md"))
        }
        val checkVendoredScripts = tasks.register<VendoredScriptsCheckTask>("checkVendoredScripts") {
            description = "Checks that committed script bundles match the SHA256SUMS their npm build wrote."
            group = "verification"
            manifests.from(fileTree(repository) { include("tools/*/SHA256SUMS") })
        }
        val stringFiles = fileTree(repository.dir("core/i18n/src")) {
            include("*/moko-resources/*/strings.xml", "*/moko-resources/*/plurals.xml")
        }
        val checkTranslations = tasks.register<TranslationsCheckTask>("checkTranslations") {
            description = "Checks the keys, placeholders and plural forms of the translations against English."
            group = "verification"
            this.stringFiles.from(stringFiles)
        }
        val translationRecord = repository.file("core/i18n/translated.txt")
        val checkTranslationsComplete = tasks.register<TranslationsCompleteCheckTask>("checkTranslationsComplete") {
            description = "Checks that every text is translated and compared with its current English."
            group = "verification"
            this.stringFiles.from(stringFiles)
            record.set(translationRecord)
        }
        tasks.register<RecordTranslationsTask>("recordTranslations") {
            description = "Records that the translations of the given --keys fit their current English."
            this.stringFiles.from(stringFiles)
            record.set(translationRecord)
        }
        val checkUnusedStrings = tasks.register<UnusedStringsCheckTask>("checkUnusedStrings") {
            description = "Checks that every English string is referenced from Kotlin or Android XML."
            group = "verification"
            repositoryRoot.set(repository)
            this.stringFiles.from(stringFiles)
            sources.from(
                fileTree(repository) {
                    include("**/*.kt", "**/*.xml")
                    exclude("**/build/**", "**/.*/**", "**/node_modules/**", "**/moko-resources/**")
                },
            )
        }
        val textCheck = tasks.register("checkTexts") {
            description = "Checks the app's strings and their translations."
            group = "verification"
            dependsOn(checkTranslations, checkTranslationsComplete, checkUnusedStrings)
        }
        val checkWebsiteTranslations = tasks.register<WebsiteTranslationsCheckTask>("checkWebsiteTranslations") {
            description = "Checks that the website's translations name things in the app as the app does."
            group = "verification"
            website.set(repository.dir("website"))
        }
        tasks.named("spotlessApply") {
            dependsOn(updateReadmeExtensionTable)
        }
        tasks.named("spotlessCheck") {
            dependsOn(
                architectureCheck,
                textCheck,
                checkReadmeExtensionTable,
                checkVendoredScripts,
                checkWebsiteTranslations,
            )
        }
    }
}

/**
 * Registers `indexPlatformApis` over the libraries the applying build script hands it: `platformApiDesktop` takes the
 * desktop app and the libraries its runtime carries, `platformApiAndroid` the Android app (which exposes its libraries
 * through `exposeAndroidPlatformApiLibraries`) and `platformApiAndroidStandIns` the module of the Android API's
 * desktop stand-ins.
 */
private fun Project.registerPlatformApiIndex(): TaskProvider<PlatformApiIndexTask> {
    val desktop = jvmLibraries(resolvableFrom("platformApiDesktop"), externalOnly = true)
    val android = resolvableFrom("platformApiAndroid").apply {
        attributes.attribute(PLATFORM_API_LIBRARIES_ATTRIBUTE, ANDROID_PLATFORM_API_LIBRARIES)
    }
    val standIns = jvmLibraries(resolvableFrom("platformApiAndroidStandIns").apply { isTransitive = false }, false)
    return tasks.register<PlatformApiIndexTask>("indexPlatformApis") {
        description = "Indexes the names outside the repository that desktop and Android code can use."
        group = "verification"
        desktopLibraries.from(desktop)
        desktopJdkVersion.set(providers.systemProperty("java.version"))
        androidLibraryNames.from(android)
        androidStandIns.from(standIns)
        index.set(layout.buildDirectory.file("platform-apis/index.txt"))
    }
}

private fun Project.resolvableFrom(dependencyScope: String): Configuration {
    val dependencies = configurations.dependencyScope(dependencyScope)
    return configurations.resolvable("${dependencyScope}Classpath") { extendsFrom(dependencies.get()) }.get()
}

private fun Project.kotlinParser(): FileCollection {
    val parser = resolvableFrom("kotlinParser")
    dependencies.add("kotlinParser", libs.kotlin.compiler.embeddable)
    return jvmLibraries(parser, externalOnly = true)
}

/** The jars of [configuration] as a desktop JVM compilation resolves them; only external ones when [externalOnly]. */
private fun Project.jvmLibraries(configuration: Configuration, externalOnly: Boolean): FileCollection {
    configuration.attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category::class.java, Category.LIBRARY))
        attribute(
            LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
            objects.named(LibraryElements::class.java, LibraryElements.JAR),
        )
        attribute(
            TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
            objects.named(TargetJvmEnvironment::class.java, TargetJvmEnvironment.STANDARD_JVM),
        )
    }
    if (!externalOnly) return configuration
    return configuration.incoming.artifactView { componentFilter { it is ModuleComponentIdentifier } }.files
}
