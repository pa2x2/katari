package app.katari.tools.screenmap.render

import app.katari.tools.screenmap.declaration.Declaration
import app.katari.tools.screenmap.graph.ContainerSite
import app.katari.tools.screenmap.graph.GraphNode
import app.katari.tools.screenmap.source.Platform
import app.katari.tools.screenmap.surface.SURFACE_ORDER
import app.katari.tools.screenmap.surface.ScreenMap
import app.katari.tools.screenmap.surface.Surface

internal fun renderScreenMap(map: ScreenMap): String = buildString {
    val names = SurfaceNames(map)
    appendLine("# Screen map")
    appendLine()
    appendLine(INTRODUCTION)
    map.starts.forEach { (platform, start) ->
        appendLine()
        appendLine("## ${platform.label}")
        appendLine()
        appendTree(map, names, platform, start, depth = 0)
    }
    appendLine()
    appendLine("## Ways to each surface")
    appendLine()
    appendLine(INDEX_INTRODUCTION)
    appendLine()
    map.starts.keys.flatMap { map.reached(it) }.distinct().sortedWith(SURFACE_ORDER).forEach { surface ->
        appendLine("- ${names.title(surface)}")
        map.starts.keys.forEach { platform ->
            map.route(platform, surface)?.let { route ->
                appendLine("  - ${platform.label}: ${route.joinToString(" › ") { names[it] }}")
            }
        }
        val openers = map.openedFrom(surface)
        if (openers.isNotEmpty()) appendLine("  - Opened from: ${openers.joinToString(", ") { names[it] }}")
    }
    appendLine()
    appendLine("## Files and what draws them")
    appendLine()
    appendLine(FILES_INTRODUCTION)
    appendLine()
    map.drawing.entries.sortedBy { it.key.path }.forEach { (file, surfaces) ->
        appendLine("- `${file.path}`: ${surfaces.joinToString(", ") { "${it.kind} ${names[it]}" }}")
    }
    appendLine()
    appendLine("## Not reached from either start")
    appendLine()
    appendLine(UNREACHED_INTRODUCTION)
    appendLine()
    map.unreached.forEach { (surface, sources) ->
        appendLine("- ${names.title(surface)}")
        if (sources.isNotEmpty()) appendLine("  - Named in: ${sources.joinToString(", ") { it.describe() }}")
    }
}

private fun StringBuilder.appendTree(
    map: ScreenMap,
    names: SurfaceNames,
    platform: Platform,
    surface: Surface,
    depth: Int,
) {
    appendLine("${"  ".repeat(depth)}- ${names.title(surface)}")
    map.opens(platform, surface).forEach { next ->
        if (map.firstOpener(platform, next) === surface) {
            appendTree(map, names, platform, next, depth + 1)
        } else {
            appendLine("${"  ".repeat(depth + 1)}- ↗ ${next.kind} ${names[next]}")
        }
    }
}

/** Each surface's name, made unique where two share one by adding where it is, such as two dialogs of one function. */
private class SurfaceNames(map: ScreenMap) {
    private val names: Map<Surface, String> = (map.starts.keys.flatMap { map.reached(it) } + map.unreached.keys)
        .distinct()
        .groupBy { it.name }
        .flatMap { (name, surfaces) ->
            if (surfaces.size == 1) {
                listOf(surfaces.single() to name)
            } else {
                surfaces.map { it to "$name @ ${it.file.path.substringAfterLast('/')}:${it.line}" }
            }
        }
        .toMap()

    operator fun get(surface: Surface): String = names.getValue(surface)

    fun title(surface: Surface): String = "${surface.kind} ${get(surface)} · `${surface.file.path}:${surface.line}`"
}

private fun GraphNode.describe(): String = when (this) {
    is Declaration -> "$displayName `${file.path}:$line`"
    is ContainerSite -> "${container.name} in ${caller.displayName} `${file.path}:$line`"
    else -> error("Unknown node $this")
}

private val INTRODUCTION = """
    Generated from the sources by `./gradlew :tools:screen-map:run`; don't edit it. It lists every screen, tab and
    activity of both apps, and every place code opens a kit dialog, sheet or menu, with the file and line it is in. Each
    line starts with the kind of surface; a container is named after the kit component and the code that calls it. Each
    app's tree starts where the app starts and puts under each surface what it opens: a surface appears in full once, at
    the first way to it along the app's own navigation (its home, then the tabs), and other surfaces that open it name
    it after `↗`. Then come each surface with its way and what opens it, each file of composables with the surfaces
    that draw it, and the surfaces the map couldn't reach. The map follows code by names, without types, so it may show
    a way the app never takes, and misses surfaces opened only through data, such as a service's setup screen.
""".trimIndent().replace("\n", " ")

private val INDEX_INTRODUCTION = """
    Each surface the apps reach, once, with its way from each app's start and everything that opens it.
""".trimIndent()

private val FILES_INTRODUCTION = """
    Each file whose composables a surface draws, with the surfaces that draw them, on either platform: where a change
    to the file shows.
""".trimIndent().replace("\n", " ")

private val UNREACHED_INTRODUCTION = """
    Surfaces the map couldn't follow code to from either start, such as those opened through data, a notification or
    another app. They may still open in the app; each names the code that refers to it.
""".trimIndent().replace("\n", " ")
