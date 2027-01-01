package app.katari.gradle.platformparity

/*
 * Code lives where every platform can run it unless it needs one platform (§3.2 of the parity layout):
 * - A1: a platform's class implementing a shared contract needs its platform, or it belongs in shared code;
 * - A2: a binding in a platform-only source set names something only its platform has, or it belongs in a shared
 *   container;
 * - A3: background work is a shared task rather than a worker of Android's WorkManager;
 * - A4: Linux code is opted in to only where the desktop switches on its operating system;
 * - A5: no file is written twice, for two platforms alike.
 * Whether a file needs its platform is [PlatformBinding]'s. A file these rules can't place on a platform is reported
 * itself, so that a new platform's code is never left unread.
 */

internal fun checkPlatformPlacement(
    sources: List<PlatformSource>,
    buildFiles: List<PlatformBuildFile>,
    apis: PlatformApis,
): List<PlatformFinding> {
    val codebase = PlatformCodebase(sources, buildFiles, apis)
    val binding = PlatformBinding(codebase)
    return listOf(
        unknownPlacementFindings(codebase),
        contractImplementationFindings(codebase, binding),
        bindingPlacementFindings(codebase),
        backgroundWorkerFindings(codebase),
        linuxApiOptInFindings(sources, buildFiles),
        platformCopyFindings(codebase),
    ).flatten().sortedWith(compareBy({ it.relativePath }, { it.lineNumber }))
}

private fun unknownPlacementFindings(codebase: PlatformCodebase): List<PlatformFinding> =
    codebase.unknownPlacements.distinctBy { (_, placement) -> placement.sourceSet }.map { (source, placement) ->
        PlatformFinding(
            relativePath = source.relativePath,
            lineNumber = 1,
            reason = "the platform checks can't read ${placement.sourceSet}: ${placement.problem}",
        )
    }
