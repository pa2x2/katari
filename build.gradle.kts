import app.katari.gradle.configurations.VERIFY_TESTS_TASK_NAME
import app.katari.gradle.extensionabi.DesktopExtensionSurfaceCheckTask
import app.katari.gradle.extensionabi.ExtensionAbiCheckTask
import app.katari.gradle.extensionabi.ExtensionRuntimeAbiCheckTask
import org.gradle.api.attributes.Bundling
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.gradle.api.file.FileCollection
import org.gradle.api.file.RegularFile
import org.gradle.api.tasks.TaskProvider

buildscript {
    dependencies {
        classpath(libs.kotlin.gradle)
    }
}

val extensionAbiChecker = configurations.create("extensionAbiChecker") {
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
        attribute(
            TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
            objects.named(TargetJvmEnvironment.STANDARD_JVM),
        )
    }
}

// Libraries the app bundles that extensions link against directly, so R8 must keep their surface too.
val extensionLinkedLibraries = configurations.create("extensionLinkedLibraries") {
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
    }
}

// What the desktop extension host gives extensions in place of the Android jars: the SDK modules' desktop variants and
// the Android stand-ins.
val desktopExtensionHost = configurations.create("desktopExtensionHost") {
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(
            TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
            objects.named(TargetJvmEnvironment.STANDARD_JVM),
        )
    }
}

dependencies {
    extensionAbiChecker(libs.japicmp)
    extensionLinkedLibraries(libs.nanohttpd)

    desktopExtensionHost(projects.sources.aniyomiSourceApi)
    desktopExtensionHost(projects.sources.bookApi)
    desktopExtensionHost(projects.core.common)
    desktopExtensionHost(projects.sources.entrySourceApi)
    desktopExtensionHost(projects.sources.extensionRuntime.androidCompat)
    desktopExtensionHost(projects.sources.sourceApi)

    // What indexPlatformApis reads: each app's libraries, and the Android API's desktop stand-ins.
    "platformApiDesktop"(projects.desktop)
    // JCEF, which desktop code compiles against and the JetBrains Runtime carries, so no library of the app has it
    "platformApiDesktop"(libs.jcef)
    "platformApiAndroid"(projects.app)
    "platformApiAndroidStandIns"(projects.sources.extensionRuntime.androidCompat)
}

plugins {
    alias(libs.plugins.aboutLibraries) apply false
    alias(libs.plugins.aboutLibraries.jvm) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineProfile) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.compose.compiler) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.metro) apply false
    alias(libs.plugins.moko.resources) apply false
    alias(libs.plugins.posthog.android) apply false
    alias(libs.plugins.sqldelight) apply false

    alias(katari.plugins.spotless)
}

val buildLogic: IncludedBuild = gradle.includedBuild("build-logic")

val legacySourceApiJar = layout.projectDirectory.file(
    "sources/source-api/build/intermediates/aar_main_jar/androidMain/syncAndroidMainLibJars/classes.jar",
)
val coreCommonJar = layout.projectDirectory.file(
    "core/common/build/intermediates/aar_main_jar/androidMain/syncAndroidMainLibJars/classes.jar",
)
val aniyomiSourceApiJar = layout.projectDirectory.file(
    "sources/aniyomi-source-api/build/intermediates/aar_main_jar/androidMain/syncAndroidMainLibJars/classes.jar",
)
val entrySourceApiJar = layout.projectDirectory.file(
    "sources/entry-source-api/build/intermediates/aar_main_jar/androidMain/syncAndroidMainLibJars/classes.jar",
)
val bookApiJar = layout.projectDirectory.file(
    "sources/book-api/build/intermediates/aar_main_jar/androidMain/syncAndroidMainLibJars/classes.jar",
)

val extensionAbiChecks = mutableListOf<TaskProvider<ExtensionAbiCheckTask>>()

fun registerExtensionAbiCheck(
    taskName: String,
    baseline: String,
    baselineLabel: String,
    expectedSha256Value: String,
    currentJarFiles: List<RegularFile>,
    buildTasks: List<String>,
    includedElements: List<String>,
    excludedElements: List<String>,
    compatibleChanges: List<String> = emptyList(),
    acceptedChangeEntries: List<String> = emptyList(),
    currentLibraryJars: FileCollection = files(),
): TaskProvider<ExtensionAbiCheckTask> = tasks.register<ExtensionAbiCheckTask>(taskName) {
    group = "verification"
    description = "Checks the extension runtime ABI against $baselineLabel"

    dependsOn(buildTasks)
    encodedBaseline.set(layout.projectDirectory.file("$baseline.jar.b64"))
    expectedSha256.set(expectedSha256Value)
    currentJars.from(currentJarFiles, currentLibraryJars)
    includes.set(includedElements)
    excludes.set(excludedElements)
    compatibleChangeTypes.set(compatibleChanges)
    acceptedChanges.set(acceptedChangeEntries)
    japicmpClasspath.from(extensionAbiChecker)
    report.set(layout.buildDirectory.file("extension-abi/$taskName.txt"))
    runtimeSurface.set(layout.buildDirectory.file("extension-abi/surface/$taskName.txt"))
}.also(extensionAbiChecks::add)

val legacySourceExcludes = listOf(
    "eu.kanade.tachiyomi.source.ConfigurableSource\$getSourcePreferences\$\$inlined\$get\$1",
    "eu.kanade.tachiyomi.source.ConfigurableSourceKt\$sourcePreferences\$\$inlined\$get\$1",
    "eu.kanade.tachiyomi.source.ConfigurableSourceKt\$sourcePreferences\$\$inlined\$get\$2",
    "eu.kanade.tachiyomi.source.online.HttpSource\$special\$\$inlined\$injectLazy\$1",
    "eu.kanade.tachiyomi.source.online.HttpSource\$special\$\$inlined\$injectLazy\$1\$1",
)
// Every extensions-lib stub declares it, but no host has had it and no extension calls it.
val stubOnlyNetworkHelperConstructor =
    "eu.kanade.tachiyomi.network.NetworkHelper#NetworkHelper(android.content.Context)"

// The app's JavaScript engine left core-common, so JavaScriptEngine is an abstract class the app binds and extensions
// inject, as Mihon documents it. None of 1,680 Keiyoushi and Yūzōnō extensions constructs it or uses it at all.
val injectedJavaScriptEngineChanges = listOf(
    "eu.kanade.tachiyomi.network.JavaScriptEngine:CLASS_NOW_ABSTRACT",
    "eu.kanade.tachiyomi.network.JavaScriptEngine.JavaScriptEngine(android.content.Context):CONSTRUCTOR_REMOVED",
    "eu.kanade.tachiyomi.network.JavaScriptEngine.evaluate(java.lang.String,kotlin.coroutines.Continuation)" +
        ":METHOD_NOW_ABSTRACT",
)

val verifyLegacySourceAbi16 = registerExtensionAbiCheck(
    taskName = "verifyLegacySourceAbi16",
    baseline = "sources/source-api/abi/upstream-mihon-source-api-1.6",
    baselineLabel = "original upstream Mihon 1.6",
    expectedSha256Value = "2204a07ed2e89bcee8fac8808269808a00d629880bd8c5b720ad75c7c7901d90",
    currentJarFiles = listOf(legacySourceApiJar),
    buildTasks = listOf(":sources:source-api:assemble"),
    includedElements = listOf("eu.kanade.tachiyomi.source.*"),
    excludedElements = legacySourceExcludes,
)
val verifyKeiyoushiSourceAbi16 = registerExtensionAbiCheck(
    taskName = "verifyKeiyoushiSourceAbi16",
    baseline = "sources/source-api/abi/keiyoushi-extensions-lib-1.6-6e0c96cea8",
    baselineLabel = "Keiyoushi extensions-lib 1.6 (6e0c96cea8)",
    expectedSha256Value = "b77f2f2d01ca03a5362eb6477c272f0392ebf5725b62a17ac657b7e1ad9791a2",
    currentJarFiles = listOf(legacySourceApiJar, coreCommonJar),
    buildTasks = listOf(":sources:source-api:assemble", ":core:common:syncAndroidMainLibJars"),
    includedElements = listOf(
        "eu.kanade.tachiyomi.source.*",
        "eu.kanade.tachiyomi.network.*",
        "eu.kanade.tachiyomi.util.*",
        "eu.kanade.tachiyomi.AppInfo",
    ),
    excludedElements = legacySourceExcludes + stubOnlyNetworkHelperConstructor,
    acceptedChangeEntries = injectedJavaScriptEngineChanges,
)

// Library versions disagree on which calls have default bodies; giving an abstract method one never breaks linking.
val defaultBodiesAdded = listOf("METHOD_ABSTRACT_NOW_DEFAULT")

val verifyTachiyomixAbi17 = registerExtensionAbiCheck(
    taskName = "verifyTachiyomixAbi17",
    baseline = "sources/source-api/abi/mihon-tachiyomix-1.7-3467baf88c",
    baselineLabel = "Mihon tachiyomix 1.7 before its release (3467baf88c)",
    expectedSha256Value = "f82b0f83040d3bae79e4c667ae5b8ac4c730c2b41c3c51ab473cbe49b50c2455",
    currentJarFiles = listOf(legacySourceApiJar, coreCommonJar),
    buildTasks = listOf(":sources:source-api:assemble", ":core:common:syncAndroidMainLibJars"),
    includedElements = listOf(
        "eu.kanade.tachiyomi.source.*",
        "eu.kanade.tachiyomi.network.*",
        "eu.kanade.tachiyomi.util.*",
        "eu.kanade.tachiyomi.AppInfo",
    ),
    excludedElements = legacySourceExcludes + stubOnlyNetworkHelperConstructor + listOf(
        // Kotlin's holders for upstream's deprecations; only reflection reads them.
        "eu.kanade.tachiyomi.source.CatalogueSource\$DefaultImpls#getLang\$annotations()",
        "eu.kanade.tachiyomi.source.model.Page#getIndex\$annotations()",
    ),
    compatibleChanges = defaultBodiesAdded,
    acceptedChangeEntries = injectedJavaScriptEngineChanges,
)

val aniyomiExcludes = listOf(
    stubOnlyNetworkHelperConstructor,
    // Every public member is inline, so extensions carry their own copies and never link against these classes.
    "eu.kanade.tachiyomi.util.CoroutinesExtensionsKt*",
    "eu.kanade.tachiyomi.util.JsonExtensionsKt*",
    // Kotlin's holders for 17's @Deprecated(level = ERROR) on internalData; only reflection reads them.
    "eu.kanade.tachiyomi.animesource.model.Hoster#getInternalData\$annotations()",
    "eu.kanade.tachiyomi.animesource.model.Video#getInternalData\$annotations()",
)

fun registerAniyomiSourceAbiCheck(
    taskName: String,
    baseline: String,
    baselineLabel: String,
    expectedSha256Value: String,
    additionalExcludes: List<String> = emptyList(),
    additionalCompatibleChanges: List<String> = emptyList(),
) = registerExtensionAbiCheck(
    taskName = taskName,
    baseline = "sources/aniyomi-source-api/abi/$baseline",
    baselineLabel = baselineLabel,
    expectedSha256Value = expectedSha256Value,
    currentJarFiles = listOf(aniyomiSourceApiJar, coreCommonJar, legacySourceApiJar),
    buildTasks = listOf(
        ":sources:aniyomi-source-api:syncAndroidMainLibJars",
        ":core:common:syncAndroidMainLibJars",
        ":sources:source-api:assemble",
    ),
    includedElements = listOf(
        "eu.kanade.tachiyomi.animesource.*",
        "eu.kanade.tachiyomi.torrentutils.*",
        "eu.kanade.tachiyomi.network.*",
        "eu.kanade.tachiyomi.util.*",
        "eu.kanade.tachiyomi.AppInfo",
        // NanoHTTPD, which torrent extensions serve streams with; the extensions-libs leave it to the host.
        "fi.iki.elonen.*",
    ),
    excludedElements = aniyomiExcludes + additionalExcludes,
    compatibleChanges = defaultBodiesAdded + additionalCompatibleChanges,
    acceptedChangeEntries = injectedJavaScriptEngineChanges,
    currentLibraryJars = extensionLinkedLibraries,
)

val verifyAniyomiSourceAbi14 = registerAniyomiSourceAbiCheck(
    taskName = "verifyAniyomiSourceAbi14",
    baseline = "aniyomi-extensions-lib-14",
    baselineLabel = "Aniyomi extensions-lib 14",
    expectedSha256Value = "44b9dabf5bd14377a48a73e8ce3da0223e829407098e09547a174770608c9e49",
    additionalExcludes = listOf(
        // The RxJava 1 calls are left out of the host on purpose; no extension in use overrides or calls them.
        "eu.kanade.tachiyomi.animesource.*#fetch*(*)",
        "eu.kanade.tachiyomi.animesource.*#fetchSearchAnime(*,*,*)",
        // 14's Video data class had a different primary constructor; no extension destructures a Video.
        "eu.kanade.tachiyomi.animesource.model.Video#component3()",
        "eu.kanade.tachiyomi.animesource.model.Video#component4()",
        "eu.kanade.tachiyomi.animesource.model.Video#component5()",
        "eu.kanade.tachiyomi.animesource.model.Video#component6()",
    ),
    additionalCompatibleChanges = listOf(
        // Raised on every subclass of a class that lost an Rx call; a real removal still fails on the class itself.
        "METHOD_REMOVED_IN_SUPERCLASS",
        // japicmp misses that AnimeCatalogueSource gives 16's new abstract AnimeSource calls a body, so subclasses
        // must implement exactly what 14 required. 16, 17 and Komikku still check this change.
        "METHOD_ABSTRACT_ADDED_IN_IMPLEMENTED_INTERFACE",
    ),
)
val verifyAniyomiSourceAbi16 = registerAniyomiSourceAbiCheck(
    taskName = "verifyAniyomiSourceAbi16",
    baseline = "aniyomi-extensions-lib-16",
    baselineLabel = "Aniyomi extensions-lib 16",
    expectedSha256Value = "cf981398207aaf4249784ed3772e426dd0a9de27f3ca83d6851e6f45a8a047c0",
)
val verifyAniyomiSourceAbi17 = registerAniyomiSourceAbiCheck(
    taskName = "verifyAniyomiSourceAbi17",
    baseline = "aniyomi-extensions-lib-17",
    baselineLabel = "Aniyomi extensions-lib 17",
    expectedSha256Value = "7b4f6d648f556b337ab7b8a7c0e2ea22b64f693c40a9e395e701f42323c6d86a",
)
val verifyAniyomiSourceAbi18 = registerAniyomiSourceAbiCheck(
    taskName = "verifyAniyomiSourceAbi18",
    baseline = "aniyomi-extensions-lib-18-rc1",
    baselineLabel = "Aniyomi extensions-lib 18 before its release (18-rc1)",
    expectedSha256Value = "2f8206cc879eb4cd620b58f413f617a9b194ad4f44afea08d5511eb75f880ee9",
)
val verifyKomikkuAniyomiSourceAbi = registerAniyomiSourceAbiCheck(
    taskName = "verifyKomikkuAniyomiSourceAbi",
    baseline = "komikku-aniyomi-extensions-lib-f5961b5dfb",
    baselineLabel = "Komikku's Aniyomi extensions-lib fork (f5961b5dfb)",
    expectedSha256Value = "85913c74fa02583a6e2cfae28cf62d0bd1fd408eb32a412ef426d5f12ec726ac",
)

/**
 * A module of the Entry SDK: the packages extensions use, and the SHA-256 of the baseline of each SDK release that
 * changed something in them. A release without one of its own is covered by the one before it.
 */
class EntrySdkAbiModule(val name: String, val includedElements: List<String>, val baselines: Map<String, String>)

val entrySdkAbiModules = listOf(
    EntrySdkAbiModule(
        name = "entry-source-api",
        includedElements = listOf("eu.kanade.tachiyomi.source.entry.*"),
        baselines = mapOf(
            "5.0.0" to "1259efdaf6e1d15a244940ea9163f5df64048ffde19f6edaf0742c04e2a73261",
            "5.1.0" to "83b4129a61a169aaac31a3f5bd8b380c908e5ecbce7b74545f47dc582299f613",
            "5.2.0" to "c3d02c001021b967060c9362e4b6cb4c20195bd82a5de5cc9d6fbcdfcdaed13d",
            "5.3.0" to "e47886298f01e7de9be6fb419e51c1ca55a9a970be1af9a2300a5165f7b8ca79",
            "5.3.1" to "7ae28e32729a542d48c7f32eb147388f094ad91695ed3e21c56f726b72579f3a",
        ),
    ),
    EntrySdkAbiModule(
        name = "book-api",
        includedElements = listOf("app.katari.book.api.*"),
        baselines = mapOf(
            "5.0.0" to "8cfdde46b26d4527991ec0154658dc8c72495e0b683d46f189b9cdec914b9437",
            "5.1.0" to "664db56e31e0b7029d3f0ef3860f20e1765e285ab5ebcf85fb35b16b5c69144e",
        ),
    ),
    // Only the part extensions use: the rest of core-common is the app's own code, which the SDK publishes because
    // entry-source-api depends on the module.
    EntrySdkAbiModule(
        name = "core-common",
        includedElements = listOf(
            "eu.kanade.tachiyomi.network.*",
            "eu.kanade.tachiyomi.util.*",
            "tachiyomi.core.common.util.lang.*",
        ),
        baselines = mapOf(
            "5.0.0" to "1b92614a78560b28ceefb9efd841fc8f2dcd04f5316ed25e99dff62dea436c32",
            "5.1.0" to "0a2eb2241b8356e4a015d6cf7d277760ac0622a09f12a51a61be511ba5ee6082",
            "5.2.0" to "11b1df1755eca30914e3c33bdfa9d3c3230cb34f91637e576e22182fd7f5147c",
        ),
    ),
)

// Every check compares against all three SDK modules, so a class moving between them still links.
val entrySdkAbiChecks = entrySdkAbiModules.flatMap { module ->
    module.baselines.map { (version, sha256) ->
        val taskModule = module.name.split('-').joinToString("") { it.replaceFirstChar(Char::uppercase) }
        registerExtensionAbiCheck(
            taskName = "verify${taskModule}Abi${version.replace(".", "")}",
            baseline = "sources/entry-source-api/abi/${module.name}-sdk-$version",
            baselineLabel = "Entry SDK $version ${module.name}",
            expectedSha256Value = sha256,
            currentJarFiles = listOf(entrySourceApiJar, bookApiJar, coreCommonJar),
            buildTasks = listOf(
                ":sources:entry-source-api:syncAndroidMainLibJars",
                ":sources:book-api:syncAndroidMainLibJars",
                ":core:common:syncAndroidMainLibJars",
            ),
            includedElements = module.includedElements,
            excludedElements = emptyList(),
        )
    }
}

tasks.register("verifyEntrySdkAbi") {
    group = "verification"
    description = "Checks runtime ABI compatibility with Katari extensions built against every Entry SDK the app loads"
    dependsOn(entrySdkAbiChecks)
}

tasks.register("verifyLegacySourceAbi") {
    group = "verification"
    description = "Checks runtime ABI compatibility with supported Mihon and Keiyoushi manga extensions"
    dependsOn(
        verifyLegacySourceAbi16,
        verifyKeiyoushiSourceAbi16,
        verifyTachiyomixAbi17,
        ":sources:source-compat:testAndroidHostTest",
    )
}

tasks.register("verifyAniyomiSourceAbi") {
    group = "verification"
    description =
        "Checks runtime ABI compatibility with Aniyomi extensions built against extensions-lib 14, 16, 17, 18 " +
        "and Komikku's fork"
    dependsOn(
        verifyAniyomiSourceAbi14,
        verifyAniyomiSourceAbi16,
        verifyAniyomiSourceAbi17,
        verifyAniyomiSourceAbi18,
        verifyKomikkuAniyomiSourceAbi,
    )
}

fun registerExtensionRuntimeAbiCheck(taskName: String, variant: String) =
    tasks.register<ExtensionRuntimeAbiCheckTask>(taskName) {
        group = "verification"
        description = "Checks that R8 keeps everything external extensions link against in the $variant APK"

        // The final mapping is post-processed by the Compose mapping task after R8 finishes.
        // Depend on the assembled artifact so clean builds cannot race that post-processing.
        dependsOn(":app:assemble${variant.replaceFirstChar(Char::uppercase)}")
        seeds.set(layout.projectDirectory.file("app/build/outputs/mapping/$variant/seeds.txt"))
        runtimeSurfaces.from(extensionAbiChecks.map { check -> check.flatMap { it.runtimeSurface } })
        // AppInfo reports the app version to extensions by reading these reflectively.
        additionalElements.set(
            listOf(
                "eu.kanade.tachiyomi.BuildConfig: int VERSION_CODE",
                "eu.kanade.tachiyomi.BuildConfig: java.lang.String VERSION_NAME",
            ),
        )
        report.set(layout.buildDirectory.file("extension-abi/$taskName.txt"))
    }

registerExtensionRuntimeAbiCheck("verifyExtensionRuntimeAbi", "release")
registerExtensionRuntimeAbiCheck("verifyFossExtensionRuntimeAbi", "foss")

tasks.register<DesktopExtensionSurfaceCheckTask>("verifyDesktopExtensionSurface") {
    group = "verification"
    description = "Checks that the desktop extension host has everything the extension ABI checks pin on Android"

    runtimeSurfaces.from(extensionAbiChecks.map { check -> check.flatMap { it.runtimeSurface } })
    desktopJars.from(desktopExtensionHost, extensionLinkedLibraries)
    javassistClasspath.from(extensionAbiChecker)
    report.set(layout.buildDirectory.file("extension-abi/verifyDesktopExtensionSurface.txt"))
}

tasks.register("publishEntrySdkToMavenLocal") {
    group = "publishing"
    description = "Publishes every Entry SDK artifact with the same version to Maven Local"
    dependsOn(
        ":core:common:publishToMavenLocal",
        ":sources:book-api:publishToMavenLocal",
        ":sources:entry-source-api:publishToMavenLocal",
    )
}

tasks.register(VERIFY_TESTS_TASK_NAME) {
    group = "verification"
    description = "Runs the build logic tests; running the task by name also verifies every module's tests"
    dependsOn(buildLogic.task(":test"))
}

tasks {
    wrapper {
        // Retry transient distribution download failures; regenerating the wrapper otherwise resets these.
        retries.set(3)
        retryBackOffMs.set(1000)
    }

    listOf("clean", "spotlessApply", "spotlessCheck").forEach { task ->
        named(task) {
            dependsOn(buildLogic.task(":$task"))
        }
    }
}
