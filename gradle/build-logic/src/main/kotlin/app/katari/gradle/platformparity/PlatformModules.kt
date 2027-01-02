package app.katari.gradle.platformparity

/**
 * The repository's modules as their build files describe them: which platforms a module's source sets compile for,
 * which modules it depends on outside its tests, and whether its shared code compiles against the Android API (D063).
 * Read from the build files' text, as the checks read sources, so they run without configuring the build.
 */
internal data class PlatformBuildFile(val modulePath: String, val content: String)

/**
 * A platform the app is built for, by the name its targets and source sets carry: `desktop` has `desktopMain`. The
 * checks know the platforms `indexPlatformApis` has the libraries of ([PlatformApis.platforms]).
 */
internal data class Platform(val name: String) {
    companion object {
        val ANDROID = Platform("android")
        val DESKTOP = Platform("desktop")
    }
}

internal data class PlatformModule(
    val path: String,
    /** The platform all of the module's code is for, or null for a multiplatform module. */
    val platform: Platform?,
    val dependencies: Set<String>,
    val sharedCodeSeesAndroidApi: Boolean,
)

/** A production source set; [platform] is null for the code every platform compiles. */
internal data class PlatformSourceSet(val module: PlatformModule, val name: String, val platform: Platform?) {
    val id: String = "${module.path}/src/$name"
}

/** Where a Kotlin file is, as far as the platform checks can tell. */
internal sealed interface SourcePlacement {
    data class Production(val sourceSet: PlatformSourceSet) : SourcePlacement

    /** Tests, and the build's own code. */
    data object NotShipped : SourcePlacement

    /** Code no platform rule would read; [sourceSet] is the folder it is in and [problem] what to do about it. */
    data class Unknown(val sourceSet: String, val problem: String) : SourcePlacement
}

internal class PlatformModules(buildFiles: List<PlatformBuildFile>, private val platforms: Set<Platform>) {

    val modules: Map<String, PlatformModule>

    private val buildFileContents = buildFiles.associate { it.modulePath to it.content }

    init {
        val accessors = buildFiles.associate { it.modulePath.toProjectAccessor() to it.modulePath }
        modules = buildFiles.mapNotNull { buildFile ->
            val platform = buildFile.content.modulePlatform()
            if (platform == null && !buildFile.content.isMultiplatform()) return@mapNotNull null
            PlatformModule(
                path = buildFile.modulePath,
                platform = platform,
                dependencies = buildFile.content.productionProjectDependencies(accessors),
                sharedCodeSeesAndroidApi = SHARED_CODE_AGAINST_ANDROID_API.containsMatchIn(buildFile.content),
            )
        }.associateBy { it.path }
    }

    /**
     * The modules whose shared code every platform compiles. Those left out are a platform's own, and those whose
     * shared code needs the Android API and which only the former or each other depend on: a platform that can't run
     * code written for Android does without them.
     */
    val onEveryPlatform: Set<String> by lazy {
        modules.values
            .filter { it.platform == null && !it.sharedCodeSeesAndroidApi }
            .flatMapTo(mutableSetOf()) { closure(it.path) }
    }

    /** [root] and every module it depends on outside tests, directly or not, leaving out what only [without] bring. */
    fun closure(root: String, without: Set<String> = emptySet()): Set<String> {
        val reached = mutableSetOf<String>()
        val pending = ArrayDeque(listOfNotNull(modules[root]?.path))
        while (pending.isNotEmpty()) {
            val module = pending.removeFirst()
            if (module !in without && reached.add(module)) pending += modules[module]?.dependencies.orEmpty()
        }
        return reached
    }

    fun placementOf(relativePath: String): SourcePlacement {
        if (relativePath.startsWith("gradle/")) return SourcePlacement.NotShipped
        val folder = relativePath.substringBefore("/kotlin/").substringBefore("/java/")
        if (folder.substringAfter("/src/").contains("test", ignoreCase = true)) return SourcePlacement.NotShipped
        val module = modules.values
            .filter { relativePath.startsWith("${it.path}/src/") }
            .maxByOrNull { it.path.length }
            ?: return SourcePlacement.Unknown(folder, "its module applies no platform's convention plugin")
        // A module may keep alternatives of its source sets in folders of their own, as `posthog/desktopMain`.
        val name = folder.substringAfterLast('/')
        val platform = when {
            module.platform != null -> module.platform
            name == SHARED_SOURCE_SET -> null
            name.endsWith(MAIN_SUFFIX) -> Platform(name.removeSuffix(MAIN_SUFFIX))
            // A folder the module adds to its platforms' source sets itself, so each of them compiles it.
            "\"src/$name/" in buildFileContents.getValue(module.path) -> null
            else -> return SourcePlacement.Unknown(
                folder,
                "it is neither $SHARED_SOURCE_SET nor a platform's source set, and its module's build file adds it " +
                    "to none",
            )
        }
        if (platform != null && platform !in platforms) {
            return SourcePlacement.Unknown(
                folder,
                "indexPlatformApis has no libraries of the platform ${platform.name}, which tell what only it has; " +
                    "let its app expose them and add it in tools/repository-checks",
            )
        }
        return SourcePlacement.Production(PlatformSourceSet(module, name, platform))
    }

    private companion object {
        const val SHARED_SOURCE_SET = "commonMain"
        const val MAIN_SUFFIX = "Main"
    }
}

private fun String.isMultiplatform(): Boolean = contains("katari.plugins.kotlin.multiplatform")

/** The platform of a module that is for one alone, which its convention plugin is named after. */
private fun String.modulePlatform(): Platform? = when {
    isMultiplatform() -> null
    contains("katari.plugins.kotlin.jvm") -> Platform.DESKTOP
    else -> PLATFORM_PLUGIN.find(this)?.let { Platform(it.groupValues[1]) }
}

/**
 * The modules this build file depends on through type-safe project accessors, leaving out test configurations and
 * test source sets' blocks, and the baseline profile producer.
 */
private fun String.productionProjectDependencies(accessors: Map<String, String>): Set<String> {
    val blocks = ArrayDeque<String>()
    val dependencies = mutableSetOf<String>()
    lineSequence().forEach { rawLine ->
        val line = rawLine.substringBefore("//")
        val isTestLine = TEST_CONFIGURATION.containsMatchIn(line) ||
            (blocks + line.substringBefore('{', missingDelimiterValue = "")).any { it.contains("test", true) }
        if (!isTestLine) {
            PROJECT_ACCESSOR.findAll(line).forEach { match ->
                val segments = match.groupValues[1].split('.')
                (segments.size downTo 1)
                    .firstNotNullOfOrNull { size -> accessors[segments.take(size).joinToString(".")] }
                    ?.let(dependencies::add)
            }
        }
        val opened = line.count { it == '{' }
        val closed = line.count { it == '}' }
        repeat(closed - opened) { blocks.removeLastOrNull() }
        repeat(opened - closed) { blocks.addLast(line.substringBefore('{').trim()) }
    }
    return dependencies
}

/**
 * The accessor Gradle generates for the module at [this] path: `features/entry-interactions/api` →
 * `features.entryInteractions.api`.
 */
private fun String.toProjectAccessor(): String = split('/').joinToString(".") { segment ->
    segment.split('-').mapIndexed { index, part ->
        if (index == 0) part else part.replaceFirstChar(Char::uppercase)
    }.joinToString("")
}

private val PLATFORM_PLUGIN = Regex("""\bkatari\.plugins\.(\w+)\.(?:application|library|test)\b""")

private val PROJECT_ACCESSOR = Regex("""\bprojects\.([\w.]+)""")

private val TEST_CONFIGURATION = Regex("""(?i)^\s*"?\w*(?:test|baselineProfile)\w*"?\s*\(""")

private val SHARED_CODE_AGAINST_ANDROID_API = Regex("""(?m)^\s*compileSharedCodeAgainstAndroidApi\(""")
