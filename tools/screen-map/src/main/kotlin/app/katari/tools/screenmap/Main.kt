package app.katari.tools.screenmap

import app.katari.tools.screenmap.declaration.DeclarationIndex
import app.katari.tools.screenmap.render.renderScreenMap
import app.katari.tools.screenmap.source.withAppSources
import app.katari.tools.screenmap.surface.ScreenMap
import java.io.File

fun main(args: Array<String>) {
    require(args.size == 2) { "Usage: screen-map <repository root> <output file>" }
    val root = File(args[0])
    val output = File(args[1])
    withAppSources(root) { sources ->
        val map = ScreenMap.build(root, DeclarationIndex(sources))
        output.parentFile.mkdirs()
        output.writeText(renderScreenMap(map))
    }
    println("Wrote the screen map to $output")
}
