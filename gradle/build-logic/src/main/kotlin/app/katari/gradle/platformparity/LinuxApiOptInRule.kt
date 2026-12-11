package app.katari.gradle.platformparity

import app.katari.gradle.tasks.withoutCommentsAndStrings

/*
 * A4. Code marked `@LinuxApi` speaks to Linux itself, and the compiler lets only code that opts in, or carries the
 * marker, use it. The opt-in, `@OptIn(LinuxApi::class)`, belongs only on the function or property that switches on the
 * operating system, so Linux code is reached through a `DesktopOperatingSystem.LINUX` branch and a second operating
 * system has one place to go: an opt-in on another declaration, on a file or in a module's compiler options would let
 * Linux code in without a switch. Tests of Linux code may opt in.
 */

internal fun linuxApiOptInFindings(
    sources: List<PlatformSource>,
    buildFiles: List<PlatformBuildFile>,
): List<PlatformPlacementFinding> =
    sources.filterNot { it.relativePath.isTestSource() }.flatMap(::optInFindings) + buildFiles.mapNotNull { file ->
        val optIn = BUILD_OPT_IN.find(file.content) ?: return@mapNotNull null
        PlatformPlacementFinding(
            "${file.modulePath}/build.gradle.kts",
            file.content.lineNumberAt(optIn.range.first),
            "opts the whole module in to LinuxApi; opt in on the declaration that switches on the operating system",
        )
    }

private fun optInFindings(source: PlatformSource): List<PlatformPlacementFinding> {
    val code = source.content.withoutCommentsAndStrings()
    return OPT_IN.findAll(code).mapNotNull { optIn ->
        reasonAgainst(code, optIn)?.let {
            PlatformPlacementFinding(source.relativePath, code.lineNumberAt(optIn.range.first), it)
        }
    }.toList()
}

private fun reasonAgainst(code: String, optIn: MatchResult): String? {
    if (optIn.groupValues[1].isNotEmpty()) return "opts a whole file in to LinuxApi; $WHERE"
    val declaration = DECLARATION.find(code, optIn.range.last + 1) ?: return "opts in to LinuxApi; $WHERE"
    val kind = declaration.groupValues[1]
    if (kind !in setOf("fun", "val", "var")) return "opts a whole $kind in to LinuxApi; $WHERE"
    val bodyStart = code.bodyStart(declaration.range.last + 1)
    val switches =
        bodyStart != null && LINUX_BRANCH.containsMatchIn(code.substring(code.bracketed(bodyStart, '{', '}')))
    return if (switches) null else "opts in to LinuxApi without a DesktopOperatingSystem.LINUX branch; $WHERE"
}

private const val WHERE = "opt in only on the function or property that switches on the operating system, or mark " +
    "the Linux code @LinuxApi"

/** `@OptIn(…)` naming `LinuxApi`, as a file annotation when the first group isn't empty. */
private val OPT_IN = Regex("""@(file:)?OptIn\s*\(([^)]*\bLinuxApi::class[^)]*)\)""")

/** The keyword of the declaration an annotation stands on; `::class` in other annotations isn't one. */
private val DECLARATION = Regex("""(?<![:\w])(fun|val|var|class|object|interface)\b""")

private val LINUX_BRANCH = Regex("""\bDesktopOperatingSystem\.LINUX\s*->""")

private val BUILD_OPT_IN = Regex("""opt-?[iI]n\b[^\n]*LinuxApi|optIn\([^\n]*LinuxApi""")
