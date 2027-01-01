package app.katari.gradle.platformparity

/*
 * B4. The features ask a registry, a map by entry type, for a type's viewer or processor, and answer for a type it
 * lacks as for one the feature doesn't apply to. So a platform that leaves one out compiles and runs, and only its
 * users find what is missing. What one platform's code binds for an entry type, every platform binds for it, or binds
 * the registry's stand-in, which says the platform lacks it.
 */

internal fun entryTypeCoverageFindings(codebase: PlatformCodebase): List<PlatformFinding> {
    val elements = codebase.files
        .filter { it.sourceSet.module.path in codebase.appModules }
        .flatMap { file ->
            file.bindings.filter { ENTRY_TYPE_KEY in it.annotations }.mapNotNull { binding ->
                val type = ENTRY_TYPE.find(file.code, binding.offset)?.groupValues?.get(1) ?: return@mapNotNull null
                val registry = binding.boundTypes.firstOrNull() ?: return@mapNotNull null
                EntryTypeElement(type, registry.substringAfterLast('.'), file, file.lineNumberAt(binding.offset))
            }
        }
    return elements.groupBy { it.type to it.registry }.flatMap { (key, bound) ->
        val (type, registry) = key
        val standIns = elements.filter { it.type == type && it.registry == STAND_INS[registry] }
        val covered = (bound + standIns).map { it.file.platform }
        if (null in covered || registry in STAND_INS.values) return@flatMap emptyList()
        (codebase.platforms - covered.filterNotNull().toSet()).map { missing ->
            PlatformFinding(
                relativePath = bound.first().file.relativePath,
                lineNumber = bound.first().lineNumber,
                reason = "$type's $registry is bound on ${bound.first().file.platform!!.name}, but ${missing.name} " +
                    "binds neither it nor a stand-in, so what it does is missing there without a word",
                subject = "${missing.name} lacks $type's $registry",
            )
        }
    }
}

private class EntryTypeElement(val type: String, val registry: String, val file: PlatformFile, val lineNumber: Int)

private const val ENTRY_TYPE_KEY = "EntryTypeKey"

private val ENTRY_TYPE = Regex("""@$ENTRY_TYPE_KEY\(\s*(?:EntryType\.)?(\w+)""")

/** What a platform binds in place of a registry's element it lacks. */
private val STAND_INS = mapOf("EntryOpenProcessor" to "EntryViewerStandIn")
