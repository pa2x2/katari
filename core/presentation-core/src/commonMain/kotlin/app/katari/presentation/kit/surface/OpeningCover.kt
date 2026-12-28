package app.katari.presentation.kit.surface

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.content.shape
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A cover in a grid that swings open like a book for as long as it has an [inside], and shuts once that is null again.
 * It goes in a [CoverCell], or a [ShelfBook] that faces out, and [CoverRest] has the inside for as long as the pointer
 * or the keyboard rests on it, such as in the library. One bound by [CoverBinding.None] slides up instead, and one too
 * narrow for a page only lifts. [over] stays where it is as the cover opens, such as the resume button, which takes
 * [overWidth] of the cover's bottom end corner.
 */
@Composable
fun OpeningCover(
    inside: CoverInside?,
    modifier: Modifier = Modifier,
    over: @Composable BoxScope.() -> Unit = {},
    overWidth: Dp = 0.dp,
    cover: @Composable BoxScope.() -> Unit,
) {
    val opening = remember { Opening() }
    val move = KatariTheme.motion.move<Float>()
    LaunchedEffect(inside) {
        if (inside != null) opening.inside = inside
        opening.amount.animateTo(if (inside != null) 1f else 0f, move)
        if (inside == null) opening.inside = null
    }
    var width by remember { mutableIntStateOf(0) }
    val narrow = with(LocalDensity.current) { width.toDp() } < NarrowestPage
    val shown = opening.inside
    val slides = shown != null && !narrow && shown.binding == CoverBinding.None
    val shape = CoverFrame.Cover.shape()
    // Drawn on the cell's stage, as the cell clips what is in it
    val leaf = if (shown != null && !slides) {
        rememberLeaf(opening) { size, coverLayer, overLayer ->
            if (narrow) {
                lifted(opening.amount.value, size) { drawLayer(coverLayer) }
            } else {
                val swing = swing(size, opening.amount.value, shown.binding)
                withTransform({ transform(swing.matrix) }) {
                    drawLayer(coverLayer)
                    drawOutline(
                        shape.createOutline(size, layoutDirection, this),
                        Color.Black.copy(alpha = COVER_SHADE * swing.turned),
                    )
                }
            }
            drawLayer(overLayer)
        }
    } else {
        null
    }

    Box(modifier.onSizeChanged { width = it.width }.onPlaced { opening.place = it }) {
        if (shown != null && !narrow) {
            if (slides) {
                FilmPage(shown, overWidth, opening)
            } else {
                BookPage(shown, opening)
            }
        }
        Box(
            modifier = Modifier.matchParentSize().then(
                when {
                    slides -> Modifier.coverFrame(overlay = true).slidUp(opening)
                    leaf != null -> Modifier.drawnInto(leaf.coverLayer)
                    else -> Modifier
                },
            ),
            content = cover,
        )
        Box(
            modifier = Modifier.matchParentSize().then(leaf?.let { Modifier.drawnInto(it.overLayer) } ?: Modifier),
            content = over,
        )
    }
}

/** How far a cover is open, and what is seen inside until it is shut again. */
@Stable
private class Opening {
    var inside by mutableStateOf<CoverInside?>(null)
    val amount = Animatable(0f)

    /** How much a poster slides up, which is as much as the text under it needs. */
    var slide by mutableIntStateOf(0)

    var place: LayoutCoordinates? = null
}

private class StagedLeaf(val coverLayer: GraphicsLayer, val overLayer: GraphicsLayer)

@Composable
private fun rememberLeaf(
    opening: Opening,
    draw: DrawScope.(size: Size, cover: GraphicsLayer, over: GraphicsLayer) -> Unit,
): StagedLeaf {
    val stage = LocalCoverStage.current
    val coverLayer = rememberGraphicsLayer()
    val overLayer = rememberGraphicsLayer()
    val currentDraw by rememberUpdatedState(draw)
    DisposableEffect(stage, opening) {
        val leaf = CoverStage.Leaf({ opening.place }) { currentDraw(it, coverLayer, overLayer) }
        stage.show(leaf)
        onDispose { stage.clear(leaf) }
    }
    return remember(coverLayer, overLayer) { StagedLeaf(coverLayer, overLayer) }
}

/** The first page of a book or a comic, on paper in every theme. Its text is beside the open cover. */
@Composable
private fun BoxScope.BookPage(inside: CoverInside, opening: Opening) {
    val paper = if (KatariTheme.colors.isDark) SurfaceContainer.Inverse else SurfaceContainer.Lowest
    Box(
        Modifier.matchParentSize().drawWithContent {
            if (opening.amount.value <= 0f) return@drawWithContent
            val swing = swing(size, opening.amount.value, inside.binding)
            // A cover that fades, such as one in the library already, would let the page through
            clipPath(swing.outline(), ClipOp.Difference) {
                this@drawWithContent.drawContent()
                drawShadowBeside(swing)
            }
        },
    ) {
        Surface(Modifier.matchParentSize().coverFrame(), container = paper) {
            Box {
                CoverInsideText(
                    inside = inside,
                    modifier = Modifier
                        .align(
                            if (inside.binding ==
                                CoverBinding.Right
                            ) {
                                AbsoluteAlignment.TopLeft
                            } else {
                                AbsoluteAlignment.TopRight
                            },
                        )
                        .fillMaxWidth(1 - OPEN_SHARE)
                        .padding(KatariTheme.spacing.s),
                )
            }
        }
    }
}

/** What is under a poster, dark as a screen in every theme. */
@Composable
private fun BoxScope.FilmPage(inside: CoverInside, overWidth: Dp, opening: Opening) {
    Box(
        Modifier.matchParentSize().drawWithContent {
            clipRect(top = size.height - opening.slid()) { this@drawWithContent.drawContent() }
        },
    ) {
        Surface(Modifier.matchParentSize().coverFrame(), container = SurfaceContainer.Media) {
            Box {
                CoverInsideText(
                    inside = inside,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .onSizeChanged { opening.slide = it.height }
                        .padding(KatariTheme.spacing.s)
                        .padding(end = overWidth),
                )
            }
        }
    }
}

private fun Opening.slid(): Float = slide * amount.value.coerceAtLeast(0f)

private fun Modifier.slidUp(opening: Opening): Modifier = drawWithContent {
    translate(top = -opening.slid()) { this@drawWithContent.drawContent() }
}

private fun Modifier.drawnInto(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
}

private fun Density.swing(size: Size, amount: Float, binding: CoverBinding) =
    CoverSwing(size, amount, mirrored = binding == CoverBinding.Right, nearer = NearEdge.toPx())

/** What the open cover throws on the page, which it stands over. */
private fun DrawScope.drawShadowBeside(swing: CoverSwing) {
    val reach = ShadowReach.toPx() * if (swing.mirrored) -1 else 1
    val shade = Color.Black.copy(alpha = PAGE_SHADE * swing.turned)
    drawRect(Brush.horizontalGradient(listOf(shade, Color.Transparent), swing.freeEdge, swing.freeEdge + reach))
}

private fun DrawScope.lifted(amount: Float, size: Size, draw: DrawScope.() -> Unit) {
    val up = Lift.toPx() * amount
    val growth = 1 + LIFT_GROWTH * amount
    withTransform(
        {
            translate(top = -up)
            scale(growth, growth, pivot = size.center)
        },
        draw,
    )
}

private val NarrowestPage = 90.dp
private val NearEdge = 10.dp
private val ShadowReach = 14.dp
private val Lift = 4.dp
private const val LIFT_GROWTH = 0.03f

private const val COVER_SHADE = 0.2f
private const val PAGE_SHADE = 0.3f
