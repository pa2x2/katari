package app.katari.tools.screenmap.surface

import app.katari.tools.screenmap.declaration.DeclarationIndex
import app.katari.tools.screenmap.graph.CodeGraph
import app.katari.tools.screenmap.graph.GraphNode
import app.katari.tools.screenmap.source.Platform
import app.katari.tools.screenmap.source.SourceFile
import java.io.File

/**
 * The surfaces of both apps: what each one opens on each platform, the way to it from where that platform's app starts,
 * and the files it draws. A surface opens another when code reached from its own, without passing through a third
 * surface, names a screen, tab or activity or calls a kit container (see [SurfaceContents]). A platform only follows
 * code its builds compile.
 */
internal class ScreenMap private constructor(
    val starts: Map<Platform, Surface>,
    private val openings: Map<Platform, Map<Surface, List<Surface>>>,
    private val firstOpeners: Map<Platform, Map<Surface, Surface>>,
    /** For each file of composables, the surfaces that draw them, on any platform. */
    val drawing: Map<SourceFile, List<Surface>>,
    /** The surfaces neither app's start leads to, with the code that names or opens each. */
    val unreached: Map<Surface, List<GraphNode>>,
) {
    /** What [surface] opens on [platform], in the map's order; empty when the platform doesn't reach it. */
    fun opens(platform: Platform, surface: Surface): List<Surface> = openings.getValue(platform)[surface].orEmpty()

    /** The surfaces [platform] reaches, in the order their ways from its start were found. */
    fun reached(platform: Platform): Set<Surface> = openings.getValue(platform).keys

    /** The surface that opens [surface] on its way on [platform], or null at its start or out of reach. */
    fun firstOpener(platform: Platform, surface: Surface): Surface? = firstOpeners.getValue(platform)[surface]

    /** The way to [surface] on [platform], from the start to it, or null when the platform doesn't reach it. */
    fun route(platform: Platform, surface: Surface): List<Surface>? {
        if (surface !in reached(platform)) return null
        return generateSequence(surface) { firstOpener(platform, it) }.toList().asReversed()
    }

    /** Every surface that opens [surface] on any platform. */
    fun openedFrom(surface: Surface): List<Surface> = openings.values
        .flatMap { platformOpenings -> platformOpenings.filterValues { surface in it }.keys }
        .distinct()
        .sortedWith(SURFACE_ORDER)

    companion object {
        fun build(root: File, index: DeclarationIndex): ScreenMap {
            // A base, such as an activity all others extend, opens only as one of them
            val bases = index.classes.flatMap { index.superClasses(it) }.toSet()
            val classSurfaces = index.classes
                .filter { it !in bases }
                .mapNotNull { declaration ->
                    ClassSurfaceKind.of(declaration, index)?.let { ClassSurface(declaration, it) }
                }
                .associateBy { it.declaration }
            val containers = kitContainers(index)
            val graph = CodeGraph.build(
                index = index,
                declarations = index.declarations,
                containers = containers.keys,
                opensContainers = { !it.isInKit() },
                reachedByReference = { it in classSurfaces },
            )
            val containerSurfaces = graph.sites.associateWith {
                ContainerSurface(it, containers.getValue(it.container))
            }
            val surfaceOf = { node: GraphNode -> classSurfaces[node] ?: containerSurfaces[node] }
            val contents = SurfaceContents(index, graph, surfaceOf)
            val starts = appStarts(root, index, surfaceOf)

            val openings = mutableMapOf<Platform, Map<Surface, List<Surface>>>()
            val firstOpeners = mutableMapOf<Platform, Map<Surface, Surface>>()
            starts.forEach { (platform, start) ->
                val ways = Ways(start) { contents.of(it, platform).opens }
                openings[platform] = ways.openings
                firstOpeners[platform] = ways.firstOpeners
            }

            val drawing = starts.keys
                .flatMap { platform ->
                    openings.getValue(platform).keys.map { it to contents.of(it, platform).drawnFiles }
                }
                .flatMap { (surface, files) -> files.map { it to surface } }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, surfaces) -> surfaces.distinct().sortedWith(SURFACE_ORDER) }

            val reached = openings.values.flatMap { it.keys }.toSet()
            val unreached = (classSurfaces.values + containerSurfaces.values)
                .filter { it !in reached }
                .sortedWith(SURFACE_ORDER)
                .associateWith { surface ->
                    val node = when (surface) {
                        is ClassSurface -> surface.declaration
                        is ContainerSurface -> surface.site
                        is StartSurface -> surface.declaration
                    }
                    graph.sources[node].orEmpty()
                }
            return ScreenMap(starts, openings, firstOpeners, drawing, unreached)
        }
    }
}

/**
 * The ways from [start] to every surface it leads to, each surface reached first along the app's own navigation: its
 * home, the surface the start opens that holds the tabs, then each tab. Only after that come what the home and the
 * start open themselves, such as the screen a notification or a link opens.
 */
private class Ways(private val start: Surface, private val opened: (Surface) -> List<Surface>) {
    val openings = LinkedHashMap<Surface, List<Surface>>()
    val firstOpeners = mutableMapOf<Surface, Surface>()

    init {
        val startOpens = opened(start)
        openings[start] = startOpens
        val homes = startOpens.filter { child -> opened(child).any { it.isTab } }
        homes.forEach { home ->
            openings[home] = opened(home)
            firstOpeners[home] = start
        }
        explore(homes.flatMap { home -> opened(home).filter { it.isTab }.map { it to home } })
        explore(homes.flatMap { home -> opened(home).map { it to home } })
        explore(startOpens.map { it to start })
    }

    /** Searches breadth first from each first surface, paired with what opens it. */
    private fun explore(firsts: List<Pair<Surface, Surface>>) {
        val queue = ArrayDeque<Surface>()
        firsts.filter { (first, _) -> first !in openings }.forEach { (first, opener) ->
            openings[first] = emptyList()
            firstOpeners[first] = opener
            queue += first
        }
        while (queue.isNotEmpty()) {
            val surface = queue.removeFirst()
            val opens = opened(surface)
            openings[surface] = opens
            opens.filter { it !in openings }.forEach { next ->
                openings[next] = emptyList()
                firstOpeners[next] = surface
                queue += next
            }
        }
    }
}

private val Surface.isTab: Boolean get() = this is ClassSurface && classKind == ClassSurfaceKind.TAB

/** Activities, tabs and screens before the containers open over them, each kind by name. */
internal val SURFACE_ORDER: Comparator<Surface> = compareBy<Surface>(
    { surface ->
        when (surface) {
            is StartSurface -> -1
            is ClassSurface -> surface.classKind.ordinal
            is ContainerSurface -> ClassSurfaceKind.entries.size
        }
    },
    { it.name },
    { it.file.path },
    { it.line },
)
