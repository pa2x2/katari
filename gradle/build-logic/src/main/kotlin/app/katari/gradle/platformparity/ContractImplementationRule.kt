package app.katari.gradle.platformparity

/*
 * A1. A platform's class that implements a shared contract (an interface or abstract class of `commonMain`) answers
 * that contract for its platform. If its file needs nothing another platform lacks, the answer is the same there, and
 * keeping it to one platform is how the others come to lack it or to copy it. Only the modules the apps ship count,
 * so test apps and the showcase extension are out. Platform facilities are each platform's own by declaration, so a
 * file implementing one is bound to its platform by definition, as [PlatformBinding] counts it.
 */

internal fun contractImplementationFindings(
    codebase: PlatformCodebase,
    binding: PlatformBinding,
): List<PlatformFinding> {
    return codebase.files
        .filter { it.platform != null && it.sourceSet.module.path in codebase.appModules }
        .filterNot(binding::isBound)
        .flatMap { file ->
            file.types.filter { "actual" !in it.modifiers && it.kind != TypeKind.INTERFACE }.mapNotNull { type ->
                val contract = codebase.sharedSupertypes(file, type)
                    .firstOrNull { (_, declaration) ->
                        declaration.isContract() && declaration.qualifiedName !in codebase.facilities
                    }
                    ?: return@mapNotNull null
                val name = type.name ?: "An object"
                PlatformFinding(
                    relativePath = file.relativePath,
                    lineNumber = file.lineNumberAt(type.offset),
                    reason = "$name implements the shared ${contract.second.qualifiedName} but needs nothing only " +
                        "${file.platform!!.name} has; move ${file.relativePath.substringAfterLast('/')} to commonMain",
                    subject = "${file.platform!!.name} keeps ${type.qualifiedName ?: file.relativePath}",
                )
            }
        }
}

private fun TypeDeclaration.isContract(): Boolean =
    kind == TypeKind.INTERFACE || (kind == TypeKind.CLASS && ("abstract" in modifiers || "sealed" in modifiers))
