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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.impl.use
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.milliseconds

/** The settings drawn side by side into one picture, named [name]. */
private class Sheet(val name: String, val settings: List<StageSettings>)

private val SPECIMEN_SHEETS = listOf(
    Sheet("themes", listOf(StageSettings(dark = false), StageSettings(dark = true))),
    Sheet(
        "stress",
        listOf(
            StageSettings(size = StageSize.SmallPhone, fontScale = StageFontScale.Largest),
            // A narrow desktop window: scrollbars, hover buttons and the rest a mouse brings where room is short
            StageSettings(dark = false, rightToLeft = true, mouse = true),
        ),
    ),
)

private val WINDOW_SHEETS = listOf(
    Sheet(
        "phone",
        listOf(
            StageSettings(dark = false),
            StageSettings(dark = true),
            StageSettings(dark = false, rightToLeft = true),
        ),
    ),
    Sheet("desktop", listOf(StageSettings(size = StageSize.Desktop))),
    Sheet("desktop-rtl", listOf(StageSettings(size = StageSize.Desktop, rightToLeft = true))),
)

/**
 * Draws the stories whose id starts with one of the first argument's prefixes into the second argument's folder, in
 * place of their earlier pictures. Fails after the last one when a story crashed: Compose reports that to the thread
 * and draws the rest of the picture without it.
 */
fun main(arguments: Array<String>) {
    val prefixes = arguments[0].storyPrefixes()
    val folder = File(arguments[1]).apply { mkdirs() }
    folder.pictures(prefixes).forEach(File::delete)
    var drawing = ""
    val crashed = ConcurrentHashMap.newKeySet<String>()
    Thread.setDefaultUncaughtExceptionHandler { _, crash ->
        crashed += drawing
        crash.printStackTrace()
    }
    StoryGroups.flatMap { it.stories }
        .filter { story -> prefixes.isEmpty() || prefixes.any(story.id::startsWith) }
        .forEach { story ->
            drawing = story.id
            println(story.id)
            val sheets = if (story.layout == StoryLayout.Specimens) SPECIMEN_SHEETS else WINDOW_SHEETS
            sheets.forEach { sheet ->
                val pictures = sheet.settings.map { draw(story, it) }
                File(folder, "${story.id}.${sheet.name}.png").writeBytes(sideBySide(pictures).png())
            }
        }
    if (crashed.isNotEmpty()) System.err.println("Crashed: ${crashed.sorted().joinToString()}")
    // Compose's threads would keep the process waiting
    exitProcess(if (crashed.isEmpty()) 0 else 1)
}

private fun draw(story: Story, settings: StageSettings): Image {
    val density = if (settings.size.width > WIDE_FROM) 1f else PHONE_DENSITY
    if (story.layout == StoryLayout.Window) return draw(story, settings, density, settings.size.height).picture
    var page = draw(story, settings, density, USUAL_PAGE)
    if (page.contentHeight > page.picture.height) {
        page.picture.close()
        page = draw(story, settings, density, ceil(page.contentHeight / density).toInt())
    }
    return page.picture.cutTo(page.contentHeight.coerceIn(1, page.picture.height))
}

/** [contentHeight] is how tall the page is in pixels, which may be more than the picture shows. */
private class Page(val picture: Image, val contentHeight: Int)

@OptIn(ExperimentalCoroutinesApi::class)
private fun draw(story: Story, settings: StageSettings, density: Float, height: Int): Page {
    var contentHeight = 0
    // Waits follow the frames instead of the machine's speed, so an unchanged story is the same picture every time
    val clock = TestCoroutineScheduler()
    val scene = ImageComposeScene(
        width = (settings.size.width * density).toInt(),
        height = (height * density).toInt(),
        density = Density(density),
        coroutineContext = UnconfinedTestDispatcher(clock),
    ) {
        Stage(story, settings, onContentHeight = { contentHeight = it })
    }
    return scene.use {
        // Long enough for what slides or fades in to arrive, with waits in between for fonts and pictures to load
        var picture = scene.render(0)
        for (frame in 1..SETTLING_FRAMES) {
            Thread.sleep(LOADING_WAIT_MILLIS)
            clock.advanceTimeBy(FRAME)
            // Tens of megabytes outside the Java heap, which the collector doesn't see and lets pile up
            picture.close()
            picture = scene.render(frame * FRAME.inWholeNanoseconds)
        }
        Page(picture, contentHeight)
    }
}

private fun Image.cutTo(height: Int): Image = use {
    Surface.makeRasterN32Premul(width, height).use { surface ->
        surface.canvas.drawImage(this, 0f, 0f)
        surface.makeImageSnapshot()
    }
}

private fun sideBySide(pictures: List<Image>): Image =
    Surface.makeRasterN32Premul(pictures.sumOf(Image::width), pictures.maxOf(Image::height)).use { surface ->
        var x = 0f
        pictures.forEach { picture ->
            picture.use {
                surface.canvas.drawImageRect(it, Rect.makeXYWH(x, 0f, it.width.toFloat(), it.height.toFloat()))
                x += it.width
            }
        }
        surface.makeImageSnapshot()
    }

private fun Image.png(): ByteArray = use {
    checkNotNull(encodeToData(EncodedImageFormat.PNG)) { "The picture couldn't be encoded" }.use(Data::bytes)
}

// In dp; a taller page is drawn again at its height
private const val USUAL_PAGE = 5000
private const val PHONE_DENSITY = 2f
private const val WIDE_FROM = 1000
private const val SETTLING_FRAMES = 12
private const val LOADING_WAIT_MILLIS = 10L
private val FRAME = 100.milliseconds
