package app.katari.tools.screenmap.surface

import app.katari.tools.screenmap.declaration.Declaration
import app.katari.tools.screenmap.declaration.DeclarationIndex
import app.katari.tools.screenmap.declaration.FunctionDeclaration
import app.katari.tools.screenmap.graph.CodeGraph
import app.katari.tools.screenmap.graph.GraphNode
import app.katari.tools.screenmap.source.Platform
import app.katari.tools.screenmap.source.SourceFile

/** What a surface opens on a platform, and the files whose composables it draws. */
internal class Contents(val opens: List<Surface>, val drawnFiles: Set<SourceFile>)

/**
 * Follows a surface's own code, and the code it calls, up to the surfaces it opens. A surface's own code is its class's
 * construction and members, or a container's arguments. The walk leaves out code no one surface owns: work that
 * suspends, such as syncing or storing, which may name a screen without opening it, and the kit, which draws what
 * screens hand it.
 */
internal class SurfaceContents(
    private val index: DeclarationIndex,
    private val graph: CodeGraph,
    private val surfaceOf: (GraphNode) -> Surface?,
) {
    private val cache = HashMap<Pair<Surface, Platform>, Contents>()

    fun of(surface: Surface, platform: Platform): Contents = cache.getOrPut(surface to platform) {
        walk(surface, platform)
    }

    private fun walk(surface: Surface, platform: Platform): Contents {
        val seen = HashSet<GraphNode>()
        val queue = ArrayDeque(ownNodes(surface))
        val opens = LinkedHashSet<Surface>()
        val drawnFiles = LinkedHashSet<SourceFile>()
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (!seen.add(node)) continue
            if (node is FunctionDeclaration && node.isComposable) drawnFiles += node.file
            // A member runs on an instance, so its class's construction ran too, such as a default argument naming the
            // activity a service opens
            val owner = (node as? Declaration)?.owner
            if (owner != null && surfaceOf(owner) == null && platform in owner.file.platforms) queue += owner
            for (target in graph.targets(node)) {
                if (!follows(target, platform)) continue
                val targetSurface = surfaceOf(target)
                if (targetSurface == null) {
                    queue += target
                } else if (targetSurface !== surface) {
                    opens += targetSurface
                }
            }
        }
        return Contents(opens.sortedWith(SURFACE_ORDER), drawnFiles)
    }

    private fun follows(target: GraphNode, platform: Platform): Boolean = platform in target.file.platforms &&
        !(target is FunctionDeclaration && target.isSuspend) &&
        !(target is Declaration && target.isInKit())

    private fun ownNodes(surface: Surface): List<GraphNode> = when (surface) {
        is ClassSurface -> {
            val declaration = surface.declaration
            listOf(declaration) + (listOf(declaration) + index.superClasses(declaration)).flatMap { it.members }
        }
        is ContainerSurface -> listOf(surface.site)
        is StartSurface -> listOf(surface.declaration)
    }
}
