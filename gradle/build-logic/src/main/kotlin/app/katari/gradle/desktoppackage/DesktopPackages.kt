package app.katari.gradle.desktoppackage

import app.katari.gradle.chromium.CheckChromiumLicencesTask
import app.katari.gradle.chromium.ChromiumFiles
import app.katari.gradle.chromium.UpdateChromiumLicencesTask
import app.katari.gradle.configurations.VERIFY_TESTS_TASK_NAME
import app.katari.gradle.desktop.DesktopTarget
import app.katari.gradle.javaruntime.provisionJavaRuntime
import app.katari.gradle.jetbrainsruntime.JCEF_JVM_OPTIONS
import app.katari.gradle.jetbrainsruntime.jetBrainsRuntime
import app.katari.gradle.jetbrainsruntime.jetBrainsRuntimeSdk
import app.katari.gradle.linuxpackage.LinuxPackaging
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedArtifactResult
import org.gradle.api.attributes.Attribute
import org.gradle.api.attributes.AttributeContainer
import org.gradle.api.file.RegularFile
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.bundling.Jar
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.desktop.DesktopExtension

/** How the app is packaged for each [DesktopTarget]. */
private val PACKAGINGS: List<DesktopPackaging> = listOf(LinuxPackaging)

/**
 * Registers the tasks that package the desktop app with the JetBrains Runtime for the system this build runs on
 * ([DesktopPackaging]), as [release] or as the development build. The two install side by side under their own names,
 * as `DesktopAppVariant` keeps their data apart; only the release opens the app's links. [icon] is the SVG of that
 * build's icon, and [splash] the PNG shown while the app starts. Where the app can't be packaged, the tasks say so.
 */
fun Project.registerDesktopPackages(release: Boolean, icon: Provider<RegularFile>, splash: Provider<RegularFile>) {
    PACKAGINGS.filter { it.target != DesktopTarget.current }.forEach { packaging ->
        packaging.packageTasks.forEach { name ->
            tasks.register(name) {
                group = "distribution"
                doLast {
                    throw GradleException("This packages the desktop app on ${packaging.target.libraryBuild} only")
                }
            }
        }
    }
    val packaging = PACKAGINGS.find { it.target == DesktopTarget.current } ?: return
    packaging.register(this, packagedApp(packaging.target, release, icon, splash))
}

/** Registers what every system's packages are made from, and the checks of it. */
private fun Project.packagedApp(
    target: DesktopTarget,
    release: Boolean,
    icon: Provider<RegularFile>,
    splash: Provider<RegularFile>,
): PackagedApp {
    val application = (extensions.getByType<ComposeExtension>() as ExtensionAware).extensions
        .getByType<DesktopExtension>().application
    val runtime = jetBrainsRuntime(target.system)
    val provisionRuntime = provisionJavaRuntime(runtime.pinned)
    val sdk = jetBrainsRuntimeSdk(target)
    val provisionSdk = provisionJavaRuntime(sdk.pinned)
    val jar = tasks.named<Jar>("jar")
    val libraries = packageClasspath(target).incoming.artifacts.resolvedArtifacts
        .map { artifacts -> artifacts.distinctBy { it.file } }

    val linkRuntime = tasks.register<LinkPackageRuntimeTask>("linkPackageRuntime") {
        description = "Links the runtime the desktop app's packages ship from the JetBrains Runtime's SDK."
        dependsOn(provisionRuntime, provisionSdk)
        sdkName.set(sdk.archiveName)
        sdkHome.set(sdk.home)
        runtimeRelease.set(runtime.release)
        excludedModules.set(LinkPackageRuntimeTask.DEVELOPMENT_MODULES)
        excludedChromiumFiles.set(ChromiumFiles.leftOutOf(target))
        this.runtime.set(layout.buildDirectory.dir("desktopPackage/runtime"))
    }
    tasks.register<UpdateChromiumLicencesTask>("updateChromiumLicences") {
        description = "Writes the JetBrains Runtime's Chromium, CEF and JCEF versions into the licences screen."
        dependsOn(provisionRuntime)
        runtimeRelease.set(runtime.release)
        licenceLibraries.set(layout.projectDirectory.dir(LICENCE_LIBRARIES))
    }
    val checkChromiumLicences = tasks.register<CheckChromiumLicencesTask>("checkChromiumLicences") {
        group = "verification"
        description = "Checks that the licences screen names the JetBrains Runtime's Chromium, CEF and JCEF versions."
        dependsOn(provisionRuntime)
        runtimeRelease.set(runtime.release)
        licenceLibraries.set(layout.projectDirectory.dir(LICENCE_LIBRARIES))
    }
    tasks.named(VERIFY_TESTS_TASK_NAME) { dependsOn(checkChromiumLicences) }
    val checkModules = tasks.register<CheckPackageModulesTask>("checkPackageModules") {
        description = "Checks that the packages' runtime has every module the desktop app's jars need."
        dependsOn(provisionSdk)
        jars.from(jar.flatMap { it.archiveFile })
        jars.from(libraries.map { artifacts -> artifacts.map { it.file } })
        sdkName.set(sdk.archiveName)
        sdkHome.set(sdk.home)
        runtimeRelease.set(linkRuntime.flatMap { it.runtime.file("release") })
        report.set(layout.buildDirectory.file("reports/desktopPackage/modules.txt"))
    }
    return PackagedApp(
        identity = if (release) DesktopPackageIdentity.RELEASE else DesktopPackageIdentity.DEVELOPMENT,
        jars = files(jar.flatMap { it.archiveFile }, libraries.map { artifacts -> artifacts.map { it.file } }),
        jarNames = jar.flatMap { it.archiveFileName }.zip(libraries) { appJar, artifacts ->
            (listOf(appJar) + artifacts.map { it.libName() }).also(::checkDistinct)
        },
        unusedFiles = libraries.map { unusedFilesByJar(target, it) },
        runtime = linkRuntime.flatMap { it.runtime },
        mainClass = provider { application.mainClass },
        jvmArguments = provider { (application.jvmArgs + JCEF_JVM_OPTIONS).distinct() },
        icon = icon,
        splash = splash,
        check = checkModules,
    )
}

/**
 * The app's runtime class path as the package for [target] ships it: with Skiko's natives for that one only, where
 * Compose brings those of every platform it runs on, which took a ninth of the AppImage.
 */
private fun Project.packageClasspath(target: DesktopTarget): Configuration {
    val runtimeClasspath = configurations.getByName("runtimeClasspath")
    return configurations.create("packageRuntimeClasspath") {
        isCanBeConsumed = false
        isCanBeResolved = true
        setExtendsFrom(runtimeClasspath.extendsFrom)
        // The same variants of each library and module as the app's own run resolves
        runtimeClasspath.attributes.keySet().forEach { attributes.copy(it, runtimeClasspath.attributes) }
        resolutionStrategy.eachDependency {
            if (requested.group == SKIKO_GROUP && requested.name == "$SKIKO_RUNTIME-all") {
                useTarget("$SKIKO_GROUP:$SKIKO_RUNTIME-${target.libraryBuild}:${requested.version}")
                because("the package runs on ${target.libraryBuild} only")
            }
        }
    }
}

private fun <T : Any> AttributeContainer.copy(key: Attribute<T>, from: AttributeContainer) {
    from.getAttribute(key)?.let { attribute(key, it) }
}

private const val SKIKO_GROUP = "org.jetbrains.skiko"
private const val SKIKO_RUNTIME = "skiko-awt-runtime"

/** A name among the packaged jars that no other jar has, as many modules' jars share names such as `api.jar`. */
private fun ResolvedArtifactResult.libName(): String = when (val component = id.componentIdentifier) {
    is ProjectComponentIdentifier -> "${component.projectPath.removePrefix(":").replace(':', '-')}-${file.name}"
    is ModuleComponentIdentifier -> "${component.group}-${file.name}"
    else -> file.name
}

/** What the package for [target] leaves out of [artifacts]' jars, by each jar's packaged name. */
private fun unusedFilesByJar(
    target: DesktopTarget,
    artifacts: List<ResolvedArtifactResult>,
): Map<String, UnusedLibraryFiles> {
    val unused = UnusedLibraryFiles.of(target)
    val byJar = artifacts.mapNotNull { artifact ->
        val library = artifact.id.componentIdentifier as? ModuleComponentIdentifier ?: return@mapNotNull null
        unused.find { it.group == library.group && it.name == library.module }
            ?.let { artifact.libName() to it }
    }.toMap()
    val gone = unused - byJar.values.toSet()
    if (gone.isNotEmpty()) {
        throw GradleException(
            "The desktop app no longer has ${gone.map { "${it.group}:${it.name}" }}; " +
                "remove them from what its packages leave out of its libraries, in UnusedLibraryFiles.kt",
        )
    }
    return byJar
}

private fun checkDistinct(names: List<String>) {
    val repeated = names.groupBy { it }.filterValues { it.size > 1 }.keys
    if (repeated.isNotEmpty()) throw GradleException("Jars of the desktop app share names in its packages: $repeated")
}
private const val LICENCE_LIBRARIES = "licences/libraries"
