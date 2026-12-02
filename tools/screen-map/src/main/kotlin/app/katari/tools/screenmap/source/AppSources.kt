package app.katari.tools.screenmap.source

import org.jetbrains.kotlin.cli.jvm.compiler.setupIdeaStandaloneExecution
import org.jetbrains.kotlin.com.intellij.core.CoreApplicationEnvironment
import org.jetbrains.kotlin.com.intellij.core.CoreProjectEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiFileFactory
import org.jetbrains.kotlin.idea.KotlinFileType
import org.jetbrains.kotlin.idea.KotlinLanguage
import org.jetbrains.kotlin.parsing.KotlinParserDefinition
import org.jetbrains.kotlin.psi.KtFile
import java.io.File

/** The module groups the apps are built from; tools and build logic draw none of their screens. */
private val APP_MODULE_DIRECTORIES = listOf("app", "app-ui", "desktop", "core", "features", "sources")

// A module's production source set: `main`, or a multiplatform one such as `commonMain`. Build-type sets such as
// `debug` or `benchmark` only swap a release build's pieces, and test sets show no screens of the apps.
private val SOURCE_SET = Regex("""^(.+)/src/(main|[a-z]+Main)/(?:kotlin|java)/""")

/**
 * Parses the Kotlin sources of the apps' modules under [root], without type resolution, and hands them to [use]; their
 * syntax trees live only as long as the parser, so they must not escape it.
 */
internal fun <T> withAppSources(root: File, use: (List<SourceFile>) -> T): T {
    // Points the platform's configuration at nowhere, as the compiler does, since no IDE is installed
    setupIdeaStandaloneExecution()
    val disposable = Disposer.newDisposable()
    try {
        val application = CoreApplicationEnvironment(disposable)
        application.registerFileType(KotlinFileType.INSTANCE, "kt")
        application.registerParserDefinition(KotlinParserDefinition())
        val factory = PsiFileFactory.getInstance(CoreProjectEnvironment(disposable, application).project)
        val sources = APP_MODULE_DIRECTORIES
            .map(root::resolve)
            .flatMap { directory ->
                directory.walkTopDown().onEnter { it.name != "build" }.filter { it.extension == "kt" }
            }
            .mapNotNull { file ->
                val path = file.relativeTo(root).invariantSeparatorsPath
                val sourceSet = SOURCE_SET.find(path) ?: return@mapNotNull null
                val (moduleDirectory, sourceSetName) = sourceSet.destructured
                SourceFile(
                    path = path,
                    platforms = platformsOf(sourceSetName, root.resolve(moduleDirectory)),
                    kt = factory.createFileFromText(
                        file.name,
                        KotlinLanguage.INSTANCE,
                        file.readText().replace("\r\n", "\n"),
                    ) as KtFile,
                )
            }
            .toList()
        return use(sources)
    } finally {
        Disposer.dispose(disposable)
    }
}

private fun platformsOf(sourceSet: String, moduleDirectory: File): Set<Platform> = when (sourceSet) {
    "commonMain" -> Platform.entries.toSet()
    "androidMain" -> setOf(Platform.ANDROID)
    "desktopMain" -> setOf(Platform.DESKTOP)
    // A single-platform module: the Android app and libraries, or the desktop app and the JVM libraries only it uses
    "main" -> if (moduleDirectory.resolve("build.gradle.kts").readText().contains("katari.plugins.android.")) {
        setOf(Platform.ANDROID)
    } else {
        setOf(Platform.DESKTOP)
    }
    else -> error("$moduleDirectory has a source set $sourceSet whose platforms the screen map doesn't know")
}
