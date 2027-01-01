package app.katari.presentation.kit.mascot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.icons.mascot.Asleep
import app.katari.icons.mascot.Delighted
import app.katari.icons.mascot.Empty
import app.katari.icons.mascot.Error
import app.katari.icons.mascot.Hello
import app.katari.icons.mascot.LookingHard
import app.katari.icons.mascot.PleasedWithItself
import app.katari.icons.mascot.PonBust
import app.katari.icons.mascot.PonDrawing
import app.katari.icons.mascot.PonFaceTones
import app.katari.icons.mascot.PonFull
import app.katari.icons.mascot.PonHead
import app.katari.icons.mascot.PonTones
import app.katari.icons.mascot.Puzzled
import app.katari.icons.mascot.Read
import app.katari.icons.mascot.Search
import app.katari.icons.mascot.Surprised
import app.katari.icons.mascot.Worried
import app.katari.presentation.kit.list.rowGroupEdgeInset
import app.katari.presentation.kit.theme.KatariTheme
import kotlin.math.roundToInt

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

/** How much of Pon shows. Its height is given, so Pon is as large in a pose that reaches out sideways, such as smoke. */
enum class PonCut(internal val bust: Boolean, internal val height: Dp) {
    /** All of Pon, about 160 dp tall: a screen with room for it. */
    Whole(bust = false, height = 160.dp),

    /** Head and shoulders, about 96 dp wide: a heading, or a screen too short for the whole of Pon. */
    Bust(bust = true, height = 82.dp),

    /** Head and shoulders, about 72 dp wide: a line in a list or sheet. */
    SmallBust(bust = true, height = 61.5.dp),
}

/** A face Pon makes when only its head shows. */
enum class PonFace(internal val tones: PonFaceTones) {
    Hello(PonHead.Hello),
    Asleep(PonHead.Asleep),

    /** One brow raised: proud of something, such as a year of reading. */
    PleasedWithItself(PonHead.PleasedWithItself),

    /** Beaming: something to celebrate, such as a reading goal met or a year's recap waiting to be opened. */
    Delighted(PonHead.Delighted),

    /**
     * Squinting at something and scanning from side to side: work is checking, such as a running library update or a
     * search still waiting on sources.
     */
    LookingHard(PonHead.LookingHard),

    /** Brows knit: some of the work failed, such as entries a library update couldn't check. */
    Worried(PonHead.Worried),

    /** One brow up, mouth askew: something is missing, such as chapters skipped between two. */
    Puzzled(PonHead.Puzzled),

    /** Eyes wide: Pon is being pulled down to refresh. */
    Surprised(PonHead.Surprised),
}

/**
 * Pon, Katari's mascot, in [pose]. Pon takes the drawing for the surface it sits on, light or dark, and turns grey in
 * the Monochrome theme. The whole of Pon and the bust move as the pose does (breathing, a wave, a sleeper's bubble, …),
 * and stay still when the system asks for less motion. A bust fades out below the shoulders, so whatever is under it
 * can overlap that.
 *
 * The kit's empty and problem screens choose the pose for their situation; other code draws Pon only in its own one-off
 * spots, such as the setup guide's first page. Never over content.
 */
@Composable
fun Pon(pose: PonPose, cut: PonCut, modifier: Modifier = Modifier) {
    val drawing = ponDrawing(pose, cut)
    val aspect = drawing.vector.defaultWidth / drawing.vector.defaultHeight
    Image(
        painter = rememberPonPainter(drawing, moving = !KatariTheme.reducedMotion),
        contentDescription = null,
        modifier = modifier.size(cut.height * aspect, cut.height).fade(drawing),
    )
}

/**
 * Pon's head making [face], 48 dp wide: a small spot such as a sheet's title. Open eyes blink now and then, a face
 * with something that moves (a sleeper's bubble, tears) moves it, and a looking-hard head scans, unless the system asks for less motion.
 */
@Composable
fun Pon(face: PonFace, modifier: Modifier = Modifier) {
    Pon(face, HEAD_SIZE, modifier)
}

/** Pon's head making [face], [width] wide: for kit components that fit the head into a frame of their own. */
@Composable
internal fun Pon(face: PonFace, width: Dp, modifier: Modifier = Modifier) {
    val drawing = face.tones.drawing(monochrome = KatariTheme.colors.isMonochrome)
    val aspect = drawing.vector.defaultWidth / drawing.vector.defaultHeight
    Image(
        painter = rememberPonPainter(drawing, moving = !KatariTheme.reducedMotion),
        contentDescription = null,
        modifier = modifier.size(width, width / aspect),
    )
}

/**
 * Pon's bust in [pose] standing on the top edge of the row group that follows it in a list: the group's card covers
 * Pon below the shoulders, where the bust fades. About and More show it under the Katari logo. With a [speech] Pon
 * moves to the start edge to make room for its bubble, and back once it is gone.
 */
@Composable
fun PonOnRows(pose: PonPose, modifier: Modifier = Modifier, speech: PonSpeech? = null) {
    val motion = KatariTheme.motion
    val lean by animateFloatAsState(if (speech == null) 0f else -1f, motion.move())
    Box(modifier = modifier.fillMaxWidth().padding(horizontal = rowGroupEdgeInset())) {
        // A list draws later items over earlier ones, so the next one's card hides Pon below the shoulders
        PonToShoulders(pose, Modifier.align(BiasAlignment(horizontalBias = lean, verticalBias = 1f)))
        // Keeps its top where it is while the rows under it move, so it never passes over what is above
        PonSpeechVisibility(
            speech = speech,
            enter = expandVertically(motion.move(), Alignment.Top, clip = false),
            exit = shrinkVertically(motion.move(), Alignment.Top, clip = false),
        ) { shown ->
            PonBubble(
                speech = shown,
                pon = PonSide.Start,
                modifier = Modifier.padding(start = SpeakingPonRoom, bottom = KatariTheme.spacing.s),
            )
        }
    }
}

/** Pon saying [speech], standing on the line under it, such as the one over a sidebar's foot; nothing without one. */
@Composable
internal fun PonOnLine(speech: PonSpeech?, modifier: Modifier = Modifier) {
    PonSpeechVisibility(speech, modifier = modifier) { shown ->
        Column {
            PonBubble(shown, PonSide.Below)
            PonToShoulders(PonPose.Hello, Modifier.clipToBounds())
        }
    }
}

// Shows what was said last while it goes
@Composable
private fun PonSpeechVisibility(
    speech: PonSpeech?,
    modifier: Modifier = Modifier,
    enter: EnterTransition = EnterTransition.None,
    exit: ExitTransition = ExitTransition.None,
    content: @Composable (PonSpeech) -> Unit,
) {
    val motion = KatariTheme.motion
    var last by remember { mutableStateOf(speech) }
    if (speech != null) last = speech
    AnimatedVisibility(
        visible = speech != null,
        modifier = modifier,
        enter = fadeIn(motion.fade()) + enter,
        exit = fadeOut(motion.fade()) + exit,
    ) {
        last?.let { content(it) }
    }
}

// Takes only the height down to where the bust fades, and draws the rest below it
@Composable
private fun PonToShoulders(pose: PonPose, modifier: Modifier = Modifier) {
    val drawing = ponDrawing(pose, PonCut.SmallBust)
    val shown = drawing.fade?.let { it.start / drawing.vector.viewportHeight } ?: 1f
    Pon(
        pose = pose,
        cut = PonCut.SmallBust,
        modifier = modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, (placeable.height * shown).roundToInt()) { placeable.place(0, 0) }
        },
    )
}

@Composable
private fun ponDrawing(pose: PonPose, cut: PonCut): PonDrawing {
    val colors = KatariTheme.colors
    val tones = if (cut.bust) pose.bust else pose.full
    return tones.drawing(darkSurface = colors.isDark, monochrome = colors.isMonochrome)
}

private val HEAD_SIZE = 48.dp

// The small bust's width and the gap to its bubble
private val SpeakingPonRoom = 84.dp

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
