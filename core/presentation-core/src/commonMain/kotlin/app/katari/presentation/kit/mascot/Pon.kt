package app.katari.presentation.kit.mascot

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.icons.mascot.Asleep
import app.katari.icons.mascot.Empty
import app.katari.icons.mascot.Error
import app.katari.icons.mascot.Hello
import app.katari.icons.mascot.PleasedWithItself
import app.katari.icons.mascot.PonBust
import app.katari.icons.mascot.PonDrawing
import app.katari.icons.mascot.PonFaceTones
import app.katari.icons.mascot.PonFull
import app.katari.icons.mascot.PonHead
import app.katari.icons.mascot.PonTones
import app.katari.icons.mascot.Read
import app.katari.icons.mascot.Search
import app.katari.presentation.kit.theme.KatariTheme

/** What Pon is doing: each pose says something about the screen it's on. */
enum class PonPose(internal val full: PonTones, internal val bust: PonTones) {
    /** Holds up a blank book: there is nothing here. */
    Empty(PonFull.Empty, PonBust.Empty),

    /** Looks through a magnifier: a search found nothing. */
    Search(PonFull.Search, PonBust.Search),

    /** Dozes over a book: nothing has happened lately. */
    Asleep(PonFull.Asleep, PonBust.Asleep),

    /** The disguise bursts in smoke and the leaf pops off: something failed. */
    Error(PonFull.Error, PonBust.Error),

    /** Waves: a greeting. */
    Hello(PonFull.Hello, PonBust.Hello),

    /** Reads a book: a pointer to something to read, such as the getting started guide. */
    Read(PonFull.Read, PonBust.Read),
}

/** How much of Pon shows. */
enum class PonCut(internal val bust: Boolean, internal val size: Dp) {
    /** All of Pon, about 160 dp tall: a screen with room for it. */
    Whole(bust = false, size = 160.dp),

    /** Head and shoulders, 96 dp wide: a heading, or a screen too short for the whole of Pon. */
    Bust(bust = true, size = 96.dp),

    /** Head and shoulders, 72 dp wide: a line in a list or sheet. */
    SmallBust(bust = true, size = 72.dp),
}

/** A face Pon makes when only its head shows. */
enum class PonFace(internal val tones: PonFaceTones) {
    Hello(PonHead.Hello),
    Asleep(PonHead.Asleep),

    /** One brow raised: proud of something, such as a year of reading. */
    PleasedWithItself(PonHead.PleasedWithItself),
}

/**
 * Pon, Katari's mascot, in [pose]. Pon takes the drawing for the surface it sits on, light or dark, and turns grey in
 * the Monochrome theme. The whole of Pon and the bust breathe, sway their tail and stir their leaf, and stay still when
 * the system asks for less motion. A bust fades out below the shoulders, so whatever is under it can overlap that.
 *
 * The kit's empty and problem screens choose the pose for their situation; other code draws Pon only in its own one-off
 * spots, such as the setup guide's first page. Never over content.
 */
@Composable
fun Pon(pose: PonPose, cut: PonCut, modifier: Modifier = Modifier) {
    val colors = KatariTheme.colors
    val tones = if (cut.bust) pose.bust else pose.full
    val drawing = tones.drawing(darkSurface = colors.isDark, monochrome = colors.isMonochrome)
    val aspect = drawing.vector.defaultWidth / drawing.vector.defaultHeight
    val size = if (cut.bust) Modifier.size(cut.size, cut.size / aspect) else Modifier.size(cut.size * aspect, cut.size)
    Image(
        painter = rememberPonPainter(drawing, moving = !rememberReducedMotion()),
        contentDescription = null,
        modifier = modifier.then(size).fade(drawing),
    )
}

/** Pon's head making [face], [size] wide: a small spot such as a sheet's title. Heads keep still. */
@Composable
fun Pon(face: PonFace, modifier: Modifier = Modifier, size: Dp = HEAD_SIZE) {
    val drawing = face.tones.drawing(monochrome = KatariTheme.colors.isMonochrome)
    val aspect = drawing.vector.defaultWidth / drawing.vector.defaultHeight
    Image(
        painter = rememberPonPainter(drawing, moving = false),
        contentDescription = null,
        modifier = modifier.size(size, size / aspect),
    )
}

private val HEAD_SIZE = 48.dp

// The drawing fades through the band its art gives: drawn whole, then masked by a gradient from kept to cleared
private fun Modifier.fade(drawing: PonDrawing): Modifier {
    val band = drawing.fade ?: return this
    return graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        val scale = size.height / drawing.vector.viewportHeight
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Black, Color.Transparent),
                startY = band.start * scale,
                endY = band.endInclusive * scale,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
}
