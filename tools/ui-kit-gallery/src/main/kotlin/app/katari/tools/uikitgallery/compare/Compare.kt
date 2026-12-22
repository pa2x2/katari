package app.katari.tools.uikitgallery.compare

import app.katari.tools.uikitgallery.capture.pictures
import app.katari.tools.uikitgallery.capture.storyPrefixes
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.system.exitProcess

/**
 * Lists the captures that differ between the second argument's folder and the third's, of the stories the first
 * argument's prefixes pick. The fourth's gets the changed part of each, before and after side by side.
 */
fun main(arguments: Array<String>) {
    val prefixes = arguments[0].storyPrefixes()
    val (before, after, changes) = arguments.drop(1).map(::File)
    changes.deleteRecursively()
    changes.mkdirs()
    val earlier = before.pictures(prefixes).associateBy(File::getName)
    val later = after.pictures(prefixes).associateBy(File::getName)
    if (earlier.isEmpty()) {
        System.err.println("Nothing to compare with: run captureBefore on the code as it was before the change")
        exitProcess(1)
    }
    val found = (earlier.keys + later.keys).sorted().parallelStream().map { name ->
        val old = earlier[name] ?: return@map "$name is new"
        val new = later[name] ?: return@map "$name is gone"
        if (old.readBytes().contentEquals(new.readBytes())) return@map null
        val pictures = listOf(ImageIO.read(old), ImageIO.read(new))
        val rows = changedRows(pictures[0], pictures[1]) ?: return@map null
        ImageIO.write(sideBySide(pictures, rows), "png", File(changes, name))
        "$name changed"
    }.toList().filterNotNull()
    found.forEach(::println)
    println("${found.size} of ${(earlier.keys + later.keys).size} pictures differ; see $changes")
}

/** From the first row that differs to the last one, or null when none does. */
private fun changedRows(before: BufferedImage, after: BufferedImage): IntRange? {
    val height = maxOf(before.height, after.height)
    fun differs(y: Int) = !before.row(y).contentEquals(after.row(y))
    val first = (0 until height).firstOrNull(::differs) ?: return null
    return first..(height - 1 downTo first).first(::differs)
}

private fun BufferedImage.row(y: Int): IntArray? =
    if (y < height) getRGB(0, y, width, 1, null, 0, width) else null

private fun sideBySide(pictures: List<BufferedImage>, rows: IntRange): BufferedImage {
    val top = maxOf(0, rows.first - MARGIN)
    val bottom = minOf(pictures.maxOf { it.height }, rows.last + 1 + MARGIN)
    val width = pictures.sumOf { it.width } + GAP * (pictures.size - 1)
    return BufferedImage(width, bottom - top, BufferedImage.TYPE_INT_RGB).also { joined ->
        val graphics = joined.createGraphics()
        graphics.color = Color.MAGENTA
        graphics.fillRect(0, 0, joined.width, joined.height)
        var x = 0
        pictures.forEach { picture ->
            graphics.drawImage(picture, x, -top, null)
            x += picture.width + GAP
        }
        graphics.dispose()
    }
}

private const val MARGIN = 40
private const val GAP = 20
