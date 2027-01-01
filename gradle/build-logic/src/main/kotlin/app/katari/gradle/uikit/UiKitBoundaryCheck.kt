package app.katari.gradle.uikit

import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.workers.WorkAction
import org.gradle.workers.WorkParameters
import java.io.File

/*
 * presentation-core is the UI kit. Most of what separates it from the apps' screens is enforced by the compiler: its
 * Material components, colours and shapes aren't visible outside it. This check covers what the compiler can't:
 * platform calls and typed-in values that belong to the kit, animations left to Compose's own springs, lines of text
 * that fall apart in a language written right to left, and that every kit component can be found by its doc comment and
 * seen in the gallery. What a rendered result looks like is for review, not for a rule.
 */

internal data class UiKitFinding(val relativePath: String, val lineNumber: Int?, val reason: String)

/** Runs in a worker of its own, since the Kotlin parser it uses would clash with the build's compiler. */
abstract class UiKitBoundaryCheck : WorkAction<UiKitBoundaryCheck.Parameters> {

    interface Parameters : WorkParameters {
        val repositoryRoot: DirectoryProperty
        val report: RegularFileProperty
    }

    override fun execute() {
        val root = parameters.repositoryRoot.get().asFile
        val sources = root.walkTopDown()
            .onEnter { it == root || (it.name !in SKIPPED_DIRECTORIES && !it.isHidden) }
            .filter { it.isFile && it.extension == "kt" }
            .map { it.toSource(root) }
            .toList()
        report(withKotlinParser { parser -> checkUiKit(parser, sources) })
    }

    private fun report(findings: List<UiKitFinding>) {
        val lines = findings.map { finding ->
            val location = finding.lineNumber?.let { "${finding.relativePath}:$it" } ?: finding.relativePath
            "- $location: ${finding.reason}"
        }
        val reportFile = parameters.report.get().asFile
        reportFile.parentFile.mkdirs()
        reportFile.writeText(lines.joinToString(separator = "\n", postfix = "\n"))
        if (findings.isEmpty()) return

        val shown = lines.take(MAX_SHOWN_FINDINGS)
        val rest = if (lines.size > shown.size) "\n- ... ${lines.size - shown.size} more, see $reportFile" else ""
        throw GradleException(
            "UI kit boundary check failed (${lines.size} findings):\n${shown.joinToString("\n")}$rest",
        )
    }

    private fun File.toSource(root: File) = SourceText(relativeTo(root).invariantSeparatorsPath, readText())

    private companion object {
        val SKIPPED_DIRECTORIES = setOf("build", "node_modules", "website")
        const val MAX_SHOWN_FINDINGS = 80
    }
}

internal fun checkUiKit(parser: KotlinParser, sources: List<SourceText>): List<UiKitFinding> {
    val screens = sources
        // Every name and value the rules know comes from Compose or the window library, so a file that writes
        // neither package can't use one; skipping it saves parsing most of the repository
        .filter { it.relativePath.isOutsideTheKit() && WINDOW_AND_COMPOSE.any(it.content::contains) }
        .map(parser::parse)
        .flatMap { checkKitOnlyNames(it) + checkLiterals(it) + checkMotion(it) }
    val kit = sources.filter { it.relativePath.isKitSource() }.map(parser::parse)
    val stories = sources.filter { it.relativePath.startsWith(UI_KIT_STORIES) }.map(parser::parse)
    val components = kit.kitComponents()
    // Lines of text are also put together away from the UI, such as for notifications
    val lines = sources
        .filter { !it.relativePath.isTest() && it.relativePath.hasAppTexts() && mayMixDirections(it.content) }
        .map(parser::parse)
        .flatMap(::checkDirection)
    return screens + lines + kit.filterNot { it.relativePath.endsWith(ITEM_MOTION) }.flatMap(::checkMotion) +
        checkUiKitDocComments(components) + checkUiKitStories(stories, kit, components)
}

// The one place Compose's own animateItem is called
private const val ITEM_MOTION = "/kit/list/ItemMotion.kt"

private val WINDOW_AND_COMPOSE = listOf("androidx.compose.", "androidx.window.")

// Rendering engines lay out what they show from its content and the reader's settings, down to single glyphs and pages
private val RENDERING_ENGINES = listOf(
    "/app/katari/entry/interactions/book/document/reader/",
    "/app/katari/entry/interactions/manga/media/immersive/",
    "/eu/kanade/tachiyomi/ui/reader/viewer/",
)

internal fun String.isRenderingEngine(): Boolean = RENDERING_ENGINES.any(::contains)

private fun String.isKitSource(): Boolean =
    substringBefore("/src/") == KIT_MODULE && !isTest() && contains("/kotlin/app/katari/presentation/kit/")

// Generated icon modules draw with the same calls but aren't UI, and tests build whatever harness they need
private fun String.isOutsideTheKit(): Boolean {
    val module = substringBefore("/src/", missingDelimiterValue = "")
    return module.isNotEmpty() && !isKitSource() && !"$module/".startsWith("core/icons/") &&
        !module.startsWith("gradle/") && !isTest()
}

private fun String.isTest(): Boolean =
    substringAfter("/src/").substringBefore("/").contains("test", ignoreCase = true)

private const val KIT_MODULE = "core/presentation-core"
