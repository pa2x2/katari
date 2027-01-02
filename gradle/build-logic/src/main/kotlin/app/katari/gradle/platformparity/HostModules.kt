package app.katari.gradle.platformparity

import app.katari.gradle.tasks.withoutCommentsAndStrings

/**
 * The modules that build the app for a platform, found by the production `@DependencyGraph` each declares, so a new
 * platform's host is held to the rules from its first graph on.
 */
internal fun hostModules(sources: List<PlatformSource>): Set<String> = sources
    .filter { it.relativePath.isMainSource() && GRAPH_NAME in it.content }
    .filter { GRAPH_DECLARATION.containsMatchIn(it.content.withoutCommentsAndStrings()) }
    .mapTo(mutableSetOf()) { it.relativePath.substringBefore("/src/") }

/** Whether this is a file of `main` or of a target's main source set, leaving out tests and debug variants. */
internal fun String.isMainSource(): Boolean = MAIN_SOURCE_SET.containsMatchIn(this)

internal fun String.isMainSourceOf(module: String): Boolean = startsWith("$module/src/") && isMainSource()

private const val GRAPH_NAME = "DependencyGraph"

private val GRAPH_DECLARATION = Regex("""@(?:dev\.zacsweers\.metro\.)?$GRAPH_NAME\b(?!\.)""")

private val MAIN_SOURCE_SET = Regex("""^[^/]+(?:/[^/]+)*?/src/(?:main|\w+Main)/""")
