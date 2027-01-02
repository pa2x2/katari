package app.katari.gradle.platformparity

/*
 * A5. Two platforms' files that say the same to the compiler and need nothing of either are one file written twice,
 * which the next change edits once. That each implements a facility is no reason for it: a shared class may, and each of
 * the platforms binds it.
 */

internal fun platformCopyFindings(codebase: PlatformCodebase): List<PlatformFinding> {
    val binding = PlatformBinding(codebase, facilitiesBind = false)
    return codebase.files
        .filter { it.platform != null && it.sourceSet.module.path in codebase.appModules }
        .filterNot(binding::isBound)
        .groupBy { it.compiledText }
        .values
        .filter { copies -> copies.distinctBy { it.platform }.size > 1 }
        .flatMap { copies ->
            copies.map { file ->
                PlatformFinding(
                    relativePath = file.relativePath,
                    lineNumber = 1,
                    reason =
                    "the same file is written for ${copies.joinToString(" and ") { it.platform!!.name }}, and " +
                        "needs nothing of either; keep one in commonMain",
                )
            }
        }
}
