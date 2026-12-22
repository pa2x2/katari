package app.katari.tools.uikitgallery.capture

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import app.katari.tools.uikitgallery.stage.Stage
import app.katari.tools.uikitgallery.stage.StageFontScale
import app.katari.tools.uikitgallery.stage.StageSettings
import app.katari.tools.uikitgallery.stage.StageSize
import app.katari.tools.uikitgallery.stories.StoryGroups
import app.katari.tools.uikitgallery.story.Story
import app.katari.tools.uikitgallery.story.StoryLayout
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.io.File
import kotlin.system.exitProcess

/** The settings drawn side by side into one picture, named [name]. */
private class Sheet(val name: String, val settings: List<StageSettings>)

private val SPECIMEN_SHEETS = listOf(
    Sheet("themes", listOf(StageSettings(dark = false), StageSettings(dark = true))),
    Sheet(
        "stress",
        listOf(
            StageSettings(size = StageSize.SmallPhone, fontScale = StageFontScale.Largest),
            StageSettings(dark = false, rightToLeft = true),
        ),
    ),
)

private val WINDOW_SHEETS = listOf(
    Sheet("phone", listOf(StageSettings(dark = false), StageSettings(dark = true))),
    Sheet("desktop", listOf(StageSettings(size = StageSize.Desktop))),
)

/** Draws the stories whose id starts with one of the third argument's prefixes into the first argument's folder. */
fun main(arguments: Array<String>) {
    val folder = File(arguments[0]).apply { mkdirs() }
    val prefixes = arguments[2].split(',').filter(String::isNotBlank)
    val stories = StoryGroups.flatMap { it.stories }
    stories
        .filter { story -> prefixes.isEmpty() || prefixes.any(story.id::startsWith) }
        .forEach { story ->
            val sheets = if (story.layout == StoryLayout.Specimens) SPECIMEN_SHEETS else WINDOW_SHEETS
            sheets.forEach { sheet ->
                val pictures = sheet.settings.map { draw(story, it) }
                File(folder, "${story.id}.${sheet.name}.png").writeBytes(sideBySide(pictures).png())
            }
            println(story.id)
        }
    val untold = componentsWithoutStory(File(arguments[1]).readText(), stories)
    println("${untold.size} components without a story: ${untold.joinToString()}")
    // Compose's threads would keep the process waiting
    exitProcess(0)
}

private fun draw(story: Story, settings: StageSettings): Image {
    val specimens = story.layout == StoryLayout.Specimens
    val height = if (specimens) TALLEST_PAGE else settings.size.height
    var contentHeight = 0
    val density = if (settings.size.width > WIDE_FROM) 1f else PHONE_DENSITY
    val scene = ImageComposeScene(
        width = (settings.size.width * density).toInt(),
        height = (height * density).toInt(),
        density = Density(density),
    ) {
        Stage(story, settings, onContentHeight = { contentHeight = it })
    }
    return scene.use {
        // Long enough for what slides or fades in to arrive, with waits in between for fonts and pictures to load
        var picture = scene.render(0)
        for (frame in 1..SETTLING_FRAMES) {
            Thread.sleep(LOADING_WAIT_MILLIS)
            picture = scene.render(frame * FRAME_NANOS)
        }
        if (specimens) picture.cutTo(contentHeight.coerceIn(1, picture.height)) else picture
    }
}

private fun Image.cutTo(height: Int): Image {
    val surface = Surface.makeRasterN32Premul(width, height)
    surface.canvas.drawImage(this, 0f, 0f)
    return surface.makeImageSnapshot(IRect.makeWH(width, height)) ?: this
}

private fun sideBySide(pictures: List<Image>): Image {
    val surface = Surface.makeRasterN32Premul(pictures.sumOf(Image::width), pictures.maxOf(Image::height))
    var x = 0f
    pictures.forEach { picture ->
        surface.canvas.drawImageRect(picture, Rect.makeXYWH(x, 0f, picture.width.toFloat(), picture.height.toFloat()))
        x += picture.width
    }
    return surface.makeImageSnapshot()
}

private fun Image.png(): ByteArray =
    checkNotNull(encodeToData(EncodedImageFormat.PNG)) { "The picture couldn't be encoded" }.bytes

private const val TALLEST_PAGE = 5000
private const val PHONE_DENSITY = 2f
private const val WIDE_FROM = 1000
private const val SETTLING_FRAMES = 12
private const val LOADING_WAIT_MILLIS = 10L
private const val FRAME_NANOS = 100_000_000L
