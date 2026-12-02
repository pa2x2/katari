package app.katari.tools.screenmap.surface

import app.katari.tools.screenmap.declaration.Declaration
import app.katari.tools.screenmap.declaration.DeclarationIndex
import app.katari.tools.screenmap.declaration.FunctionDeclaration
import app.katari.tools.screenmap.graph.CodeGraph

private const val KIT_DIRECTORY = "core/presentation-core/"
private const val KIT_PACKAGE = "app.katari.presentation.kit"

/** The kit's packages of things that open over a screen and are dismissed, each named after what it holds. */
private val CONTAINER_KINDS = listOf("dialog", "sheet", "menu")

internal fun Declaration.isInKit(): Boolean = file.path.startsWith(KIT_DIRECTORY)

/**
 * The kit composables a screen calls to open something over itself, with the kinds of container they open: `dialog`,
 * `sheet` or `menu`. They are found from the kit rather than listed, so a new one counts at once: those of the
 * container packages that can be dismissed, and every public kit composable that opens one of them, such as an app bar
 * whose actions overflow into a menu, which opens that menu's kind.
 */
internal fun kitContainers(index: DeclarationIndex): Map<FunctionDeclaration, String> {
    val kitDeclarations = index.declarations.filter { it.isInKit() }
    val kitFunctions = kitDeclarations.filterIsInstance<FunctionDeclaration>()
    val graph = CodeGraph.build(
        index = index,
        declarations = kitDeclarations,
        containers = emptySet(),
        opensContainers = { false },
        reachedByReference = { false },
    )
    val kinds = mutableMapOf<FunctionDeclaration, Set<String>>()
    kitFunctions.forEach { function ->
        val kind = CONTAINER_KINDS.firstOrNull { function.packageName == "$KIT_PACKAGE.$it" }
        if (kind != null && function.element.valueParameters.any { it.name.orEmpty().startsWith("onDismiss") }) {
            kinds[function] = setOf(kind)
        }
    }
    check(kinds.isNotEmpty()) { "No kit container found in the packages ${CONTAINER_KINDS.joinToString()}" }
    do {
        val added = kitFunctions.filter { it !in kinds }.associateWith { function ->
            graph.targets(function).flatMap { target -> kinds[target].orEmpty() }.toSet()
        }.filterValues { it.isNotEmpty() }
        kinds += added
    } while (added.isNotEmpty())
    return kinds
        .filterKeys { it.owner == null && it.isComposable && !it.isPrivate }
        .mapValues { (_, kinds) -> kinds.sorted().joinToString("/") }
}
