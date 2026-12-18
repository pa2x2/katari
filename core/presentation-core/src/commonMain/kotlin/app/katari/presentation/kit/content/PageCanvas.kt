package app.katari.presentation.kit.content

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import app.katari.presentation.kit.control.ChoicePage
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.PageBackgroundColors

/** The colour pages are read on, as a reader's background setting picks it. */
enum class PageBackground {
    White,
    Black,
    Gray,

    /** Grey in a dark theme, white in a light one. */
    Automatic,
}

/**
 * The surface pages are read on: [background] behind [content], which shows in shades of grey when [grayscale] and in
 * negative when [inverted], as a reader's colour settings ask. They change the pages, not the background behind
 * them, so a black background stays black under inverted pages. What [content] draws besides the pages, such as the
 * card between two chapters, is in the dark theme on a dark background and the light one on a light background,
 * whatever the app's theme.
 */
@Composable
fun PageCanvas(
    background: PageBackground,
    grayscale: Boolean,
    inverted: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val darkTheme = KatariTheme.colors.background.luminance() < DARK_LUMINANCE
    val color = when (background) {
        PageBackground.White -> PageBackgroundColors.white
        PageBackground.Black -> PageBackgroundColors.black
        PageBackground.Gray -> PageBackgroundColors.gray
        PageBackground.Automatic -> if (darkTheme) PageBackgroundColors.gray else PageBackgroundColors.white
    }
    val filter = remember(grayscale, inverted) { pageColorFilter(grayscale, inverted) }
    PagePaper(
        modifier = modifier
            .background(color)
            .then(if (filter != null) Modifier.filtered(filter) else Modifier),
    ) {
        KatariTheme(dark = color.luminance() < DARK_LUMINANCE) {
            // Drawn under the filter, which inverts it back to the background
            val paper = if (inverted) Color(1f - color.red, 1f - color.green, 1f - color.blue) else color
            CompositionLocalProvider(LocalPagePaper provides paper) {
                ContentOn(SurfaceContainer.Background, content)
            }
        }
    }
}

/**
 * The colour of the paper pages are drawn on, where it is not the theme's background, as a leaf turned over shows it
 * behind what its page draws.
 */
internal val LocalPagePaper = staticCompositionLocalOf { Color.Unspecified }

/**
 * The colour of the paper pages are read on, as a page draws it under its [PageCanvas]'s colour settings: what a
 * page's own colours are compared with to tell whether they run on into the background.
 */
val pagePaper: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPagePaper.current.takeOrElse { KatariTheme.colors.background }

/**
 * The paper pages are read on, which [content] lays them on: a [app.katari.presentation.kit.pager.BookPager] in it
 * turns a page that marks no leaf across all of it, so margins the reader keeps round the pages, such as under the
 * status bar, turn with them.
 */
@Composable
fun PagePaper(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val paper = remember { PagePaperBounds() }
    Box(
        modifier = modifier.onGloballyPositioned { paper.inWindow = it.boundsInWindow() },
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalPagePaperBounds provides paper, content)
    }
}

/** Where a [PagePaper] lies in the window, or null before it is placed. */
@Stable
internal class PagePaperBounds {
    var inWindow by mutableStateOf<Rect?>(null)
}

internal val LocalPagePaperBounds = staticCompositionLocalOf<PagePaperBounds?> { null }

private fun Modifier.filtered(filter: ColorFilter): Modifier {
    val paint = Paint().apply { colorFilter = filter }
    return drawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            drawContent()
            canvas.restore()
        }
    }
}

private fun pageColorFilter(grayscale: Boolean, inverted: Boolean): ColorFilter? {
    if (!grayscale && !inverted) return null
    val matrix = ColorMatrix()
    if (grayscale) matrix.setToSaturation(0f)
    if (inverted) matrix.timesAssign(ColorMatrix(INVERT))
    return ColorFilter.colorMatrix(matrix)
}

// Each channel becomes its complement, alpha as it was
private val INVERT = floatArrayOf(
    -1f, 0f, 0f, 0f, 255f,
    0f, -1f, 0f, 0f, 255f,
    0f, 0f, -1f, 0f, 255f,
    0f, 0f, 0f, 1f, 0f,
)

private const val DARK_LUMINANCE = 0.5f

/**
 * [background] drawn on a small page, picturing a reader's background setting among its other choices; the automatic
 * one is split between black and white, as it follows each page.
 */
@Composable
fun PageBackgroundPicture(background: PageBackground, modifier: Modifier = Modifier) {
    ChoicePage(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (background) {
                PageBackground.White -> drawRect(PageBackgroundColors.white)
                PageBackground.Black -> drawRect(PageBackgroundColors.black)
                PageBackground.Gray -> drawRect(PageBackgroundColors.gray)
                PageBackground.Automatic -> {
                    drawRect(PageBackgroundColors.white)
                    drawPath(
                        Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(0f, size.height)
                            close()
                        },
                        PageBackgroundColors.black,
                    )
                }
            }
        }
    }
}
