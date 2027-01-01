package app.katari.gradle.platformparity

/*
 * B3. What a platform's graph binds alone, rather than as an element of a set or map, is what a new platform has to
 * bind too. A contract marked `@PlatformFacility` and an `expect` type say so where they are declared, and a type of
 * the platform's own concerns no other. Any other type is either built the same way everywhere, and then a shared
 * container builds it from the facilities, or is a fact each platform has to give, and then it is marked.
 */

internal fun platformContractFindings(codebase: PlatformCodebase): List<PlatformFinding> {
    return codebase.files
        .filter { it.platform != null && it.sourceSet.module.path in codebase.appModules }
        .flatMap { file ->
            val platform = file.platform!!
            file.bindings
                .filter { it.bindsAlone() }
                .mapNotNull { binding ->
                    // A type argument of the platform's own makes the whole type its own.
                    if (binding.boundTypes.any { codebase.isOwn(file, it) }) return@mapNotNull null
                    val written = binding.boundTypes.firstOrNull() ?: return@mapNotNull null
                    val candidates = file.candidates(written)
                    if (candidates.any(codebase::isPlatformSupplied)) return@mapNotNull null
                    val bound = candidates.firstOrNull { codebase.isKnown(file, it) } ?: candidates.first()
                    PlatformFinding(
                        relativePath = file.relativePath,
                        lineNumber = file.lineNumberAt(binding.offset),
                        reason = "the ${platform.name} graph binds $bound alone, but nothing says each platform has " +
                            "to; bind it in a shared container, or mark it @PlatformFacility",
                        subject = "${platform.name} binds $bound",
                    )
                }
        }
}

private fun BindingDeclaration.bindsAlone(): Boolean =
    annotations.any { it == "Binds" || it == "Provides" } && annotations.none { it in MULTIBINDING_ANNOTATIONS }

/** Whether only [file]'s platform has the type it writes as [name]. */
private fun PlatformCodebase.isOwn(file: PlatformFile, name: String): Boolean = file.candidates(name).any { candidate ->
    val declaringFiles = declarations[candidate]
    if (declaringFiles != null) return@any declaringFiles.none { it.platform == null }
    isKnown(file, candidate) &&
        otherPlatforms(file.platform!!).none { isVisible(candidate, it, file.sourceSet.module) }
}

private fun PlatformCodebase.isKnown(file: PlatformFile, qualifiedName: String): Boolean =
    isVisible(qualifiedName, file.platform!!, file.sourceSet.module)
