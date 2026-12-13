package app.katari.presentation.kit.pager

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositeShader
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.drawBlurredPath
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp

/**
 * Draws a leaf part way through a turn from the pages' recorded layers: the pages it uncovers and lies beside, the
 * part of it still flat, the part bent round the cylinder, shaded as it turns from the light, and the part lying face
 * down, with the shadows they cast. The cylinder is drawn as bands, each mapped straight, which keeps them within a
 * pixel of the curve. Pages draw nothing where they have no content, so each face of the leaf is laid on its paper
 * before anything is printed or shaded on it: a part's paper, print and shade drawn one after another, each through its
 * anti-aliased edge, would let its paper through between it and the part beside it.
 *
 * One page alone shows its print faintly through its back: the painter records the print into [showThrough], whose own
 * alpha fades it as a whole within the page's bounds, as a layer reaching past the pager would be cut to the pager.
 */
internal class PageCurlPainter(private val showThrough: GraphicsLayer) {
    private val path = Path()
    private val shadow = Path()
    private val matrix = Matrix()

    init {
        showThrough.alpha = SHOW_THROUGH
    }

    /** Draws [pose], laying its leaf on [paper] where its pages mark none of their own. */
    fun DrawScope.drawLeaf(pose: LeafPose, layers: (Any) -> GraphicsLayer?, paper: Color) {
        val turn = pose.turn
        val space = pose.space
        val side = turn.side.toFloat()
        val spine = space.spine
        val toScreen = Affine(side, 0f, 0f, 1f, spine, space.top)
        val fromFront = Affine(side, 0f, 0f, 1f, -side * spine, -space.top)
        // The leaf's back carries the other half of the page it turns to, which lands mirrored across the spine
        val fromBack = Affine(-side, 0f, 0f, 1f, side * spine, -space.top)

        val area = space.area
        clipRect(area.left, area.top, area.right, area.bottom) { layers(turn.under)?.let(::drawLayer) }
        clipRect(area.left, area.top, area.right, area.bottom, ClipOp.Difference) {
            layers(turn.still)?.let(::drawLayer)
        }
        val leaf = layers(turn.leaf)
        val back = turn.back?.let(layers)
        val leafRect = space.rect
        val facePaper = turn.paper ?: SolidColor(paper)
        val curl = space.curlOf(pose.grab, pose.held)
        if (curl == null) {
            clipRect(area.left, area.top, area.right, area.bottom) {
                drawRect(facePaper)
                leaf?.let(::drawLayer)
            }
            return
        }

        val radius = curl.radius
        val far = 2f * (space.width + space.height)
        drawCylinderShadow(curl, space, toScreen, far)

        val faceUp = faceUpParts(curl, far)
        layPaper(faceUp, leafRect, toScreen, facePaper, fromFront)
        if (leaf != null) faceUp.forEach { part -> print(part, leafRect, toScreen, leaf, fromFront) }
        shade(faceUp.filter { it.from >= 0f }, curl, leafRect, toScreen) { past -> frontShade(past / radius) }

        val faceDown = faceDownParts(curl, far)
        drawFlipShadow(faceDown, curl, leafRect, toScreen, turn.side, far)
        // One page alone shows its own sheet from behind
        val backFrom = if (turn.back != null) fromBack else fromFront
        layPaper(faceDown, leafRect, toScreen, turn.backPaper ?: SolidColor(paper), backFrom)
        if (back != null) {
            faceDown.forEach { part -> print(part, leafRect, toScreen, back, fromBack) }
        } else if (leaf != null) {
            showThrough.record { drawLayer(leaf) }
            // Printed edge to edge, as parts reaching under one another would show it twice there
            faceDown.forEach { part -> print(part, leafRect, toScreen, showThrough, fromFront, reach = false) }
        }
        val backPaper = if (back == null) SHOW_THROUGH_PAPER else 1f
        val turnedOver = HALF_TURN * radius
        shade(faceDown, curl, leafRect, toScreen) { past ->
            if (past >= turnedOver) faceDownShade(backPaper) else backShade(past / radius, backPaper)
        }
    }

    /**
     * Lays [paper] under a face of the leaf as one shape, so it lies solid under all of it. The paper is placed on the
     * page, then moved with the page by [fromPage] and the face's first part, so a paper that varies across the page,
     * such as a gradient, follows the page's flat part exactly and its bands round the cylinder only roughly.
     */
    private fun DrawScope.layPaper(
        parts: List<LeafPart>,
        leafRect: List<Offset>,
        toScreen: Affine,
        paper: Brush,
        fromPage: Affine,
    ) {
        if (!path.setFace(parts, leafRect, toScreen)) return
        val transform = toScreen.after(parts.first().shown).after(fromPage)
        val toPage = transform.inverse() ?: return
        // The shape is moved back to the page and drawn through the move, so the screen sees the same one shape
        path.transform(matrix.setTo(toPage))
        withTransform({ transform(matrix.setTo(transform)) }) { drawPath(path, paper) }
    }

    /**
     * Prints [layer], moved by [fromPage] from its place to the leaf's, on [part], reaching under the next part when
     * [reach] so the print lies solid under that one's anti-aliased edge.
     */
    private fun DrawScope.print(
        part: LeafPart,
        leafRect: List<Offset>,
        toScreen: Affine,
        layer: GraphicsLayer,
        fromPage: Affine,
        reach: Boolean = true,
    ) {
        if (!path.setPart(part, leafRect, toScreen, reach)) return
        val transform = toScreen.after(part.shown).after(fromPage)
        clipPath(path) { withTransform({ transform(matrix.setTo(transform)) }) { drawLayer(layer) } }
    }

    /**
     * Shades [parts], which meet edge to edge, with the [overlay] their material takes that far past the axis, through
     * every part's ends. They are shaded as one shape, as each part's anti-aliased edge shaded on its own would let a
     * hairline of what lies under it through where they meet, and as the paper under them lies, so the face's outline
     * is smoothed the same way for both: Android smooths a shape of many parts differently from one of a single part.
     */
    private inline fun DrawScope.shade(
        parts: List<LeafPart>,
        curl: Curl,
        leafRect: List<Offset>,
        toScreen: Affine,
        overlay: (past: Float) -> Color,
    ) {
        if (!path.setFace(parts, leafRect, toScreen)) return
        // The shade changes only round the cylinder, so the gradient spans just that: Android draws one of many stops
        // from a short table of colours along its whole length, which blurs a turn that takes up a sliver of it
        val turnedOver = HALF_TURN * curl.radius
        val ends = parts.flatMap { listOf(it.from, it.to) }.map { it.coerceIn(0f, turnedOver) }.distinct()
            .map { past -> curl.shownAt(past) to overlay(past) }
            .sortedBy { (shown, _) -> shown }
        val first = ends.first().first
        val last = ends.last().first
        val start = toScreen.map(curl.direction * (curl.axis + first))
        val end = toScreen.map(curl.direction * (curl.axis + last))
        if ((end - start).getDistanceSquared() < MIN_GRADIENT_LENGTH) {
            drawPath(path, ends.first().second)
        } else {
            val stops = ends.map { (shown, color) -> (shown - first) / (last - first) to color }.toTypedArray()
            drawPath(path, Brush.linearGradient(*stops, start = start, end = end))
        }
    }

    /**
     * The shade the cylinder casts on the page it uncovers, fading out from its rim: the leaf's material a quarter turn
     * past the axis, or before that its farthest edge, as dark as it stands high. Where the leaf's top and bottom edges
     * slant across the axis, the rim ends a little along the axis from where its material lay flat, and the shade ends
     * softly there; toward the leaf's free edge it runs on to the edge of the page, beside the lifted edge.
     */
    private fun DrawScope.drawCylinderShadow(curl: Curl, space: LeafSpace, toScreen: Affine, far: Float) {
        val radius = curl.radius
        val direction = curl.direction
        val quarterTurn = HALF_TURN * radius / 2f
        val farthest = space.rect.maxOf { it.x * direction.x + it.y * direction.y } - curl.axis
        val rimPast = minOf(quarterTurn, farthest)
        val rimShown = curl.shownAt(rimPast)
        val rimShift = (rimShown - rimPast) * direction.y
        val width = radius * CYLINDER_SHADOW_PER_RADIUS + CYLINDER_SHADOW_WIDTH.toPx()
        val fade = width * CYLINDER_SHADOW_END_FADE
        val top = rimShift - fade / 2f
        val bottom = space.height + rimShift + fade / 2f
        val rimSpan = listOf(Offset(-far, top), Offset(far, top), Offset(far, bottom), Offset(-far, bottom))
        // It reaches a pixel under the rim, so its own edge doesn't fade the rim's anti-aliased edge a second time
        val band = rimSpan.bandOf(curl, rimShown - SEAM, rimShown + width)
        if (band.size < 3) return
        path.setPolygon(band, toScreen::map)
        val start = toScreen.map(direction * (curl.axis + rimShown))
        val end = toScreen.map(direction * (curl.axis + rimShown + width))
        val height = if (rimPast < quarterTurn) 1f - cos(rimPast / radius) else 1f
        // Darkest at the cylinder, falling off with the square of the distance
        val stops = List(CYLINDER_SHADOW_STOPS) { index -> index / (CYLINDER_SHADOW_STOPS - 1f) }
        val colors = stops.map { position ->
            val strength = (1f - position) * (1f - position)
            Color.Black.copy(alpha = CYLINDER_SHADOW * height * strength)
        }
        // Each end blurs across the rim's end, as a shadow's edge blurs across the edge that casts it
        val ends = fade / (bottom - top)
        val endFade = LinearGradientShader(
            from = Offset(0f, space.top + top),
            to = Offset(0f, space.top + bottom),
            colors = listOf(Color.Transparent, Color.Black, Color.Black, Color.Transparent),
            colorStops = listOf(0f, ends, 1f - ends, 1f),
        )
        // Masked in the shader, as a layer reaching past the pager would be cut to it
        val shade =
            CompositeShader(dst = LinearGradientShader(start, end, colors, stops), src = endFade, BlendMode.DstIn)
        val area = space.area
        clipRect(area.left, area.top, area.right, area.bottom) { drawPath(path, ShaderBrush(shade)) }
    }

    /**
     * The soft shadow the leaf's face down, round the cylinder and flat past it, casts on what lies under it, a little
     * below and outward as from a light above the reader: on the page and on the inside of the cylinder, which shows
     * where the leaf's edges slant across the axis, and not past the rim, where the cylinder casts its own.
     */
    private fun DrawScope.drawFlipShadow(
        faceDown: List<LeafPart>,
        curl: Curl,
        leafRect: List<Offset>,
        toScreen: Affine,
        side: Int,
        far: Float,
    ) {
        val underRim = listOf(Offset(-far, -far), Offset(far, -far), Offset(far, far), Offset(-far, far))
            .clippedTo(curl.direction, curl.axis + curl.radius)
        if (underRim.size < 3) return
        val offset = Offset(side * FLIP_SHADOW_OFFSET_X.toPx(), FLIP_SHADOW_OFFSET_Y.toPx())
        shadow.reset()
        faceDown.forEach { part ->
            val material = leafRect.bandOf(curl, part.from, part.to)
            if (material.size >= 3) shadow.addPolygon(material) { toScreen.map(part.shown.map(it)) + offset }
        }
        if (shadow.isEmpty) return
        path.setPolygon(underRim, toScreen::map)
        val blur = 2f * (FLIP_SHADOW_BLUR.toPx() + curl.radius * FLIP_SHADOW_BLUR_PER_RADIUS)
        clipPath(path) { drawBlurredPath(shadow, Color.Black.copy(alpha = FLIP_SHADOW), blur) }
    }

    private inline fun Path.setPolygon(points: List<Offset>, toScreen: (Offset) -> Offset) {
        reset()
        addPolygon(points, toScreen)
    }

    private inline fun Path.addPolygon(points: List<Offset>, toScreen: (Offset) -> Offset) {
        points.forEachIndexed { index, point ->
            val screen = toScreen(point)
            if (index == 0) moveTo(screen.x, screen.y) else lineTo(screen.x, screen.y)
        }
        close()
    }

    /** Sets the path to all of [parts], which meet edge to edge, as one shape; false if they show nowhere. */
    private fun Path.setFace(parts: List<LeafPart>, leafRect: List<Offset>, toScreen: Affine): Boolean {
        reset()
        parts.forEach { part ->
            val material = leafRect.bandOf(part.curl, part.from, part.to)
            if (material.size >= 3) addPolygon(material) { toScreen.map(part.shown.map(it)) }
        }
        return !isEmpty
    }

    /** Sets the path to where [part] shows, reaching under or over the parts beside it when [reach]; false if nowhere. */
    private fun Path.setPart(part: LeafPart, leafRect: List<Offset>, toScreen: Affine, reach: Boolean): Boolean {
        val from = if (reach) part.from - part.reachBack else part.from
        val to = if (reach) part.to + part.reachOn else part.to
        val material = leafRect.bandOf(part.curl, from, to)
        if (material.size < 3) return false
        setPolygon(material) { toScreen.map(part.shown.map(it)) }
        return true
    }
}

/**
 * A part of the leaf mapped straight: its material from [from] to [to] past [curl]'s axis. Drawn solid, it reaches
 * [reachBack] before that, over the part drawn before it, and [reachOn] past it, under the part drawn after it, so
 * where their anti-aliased edges meet, something solid lies under each.
 */
private class LeafPart(val curl: Curl, val from: Float, val to: Float, val reachBack: Float, val reachOn: Float) {
    val shown = Affine.band(curl, from, to)
}

/**
 * The parts face up, in the order drawn: the part still flat, then the bands rising round the cylinder, each reaching a
 * pixel on under the next. The rim, and the axis of a leaf folded flat, are the leaf's outline and reach nowhere.
 */
private fun faceUpParts(curl: Curl, far: Float): List<LeafPart> {
    val radius = curl.radius
    val flat = LeafPart(curl, -far, 0f, reachBack = 0f, reachOn = if (radius > 0f) SEAM else 0f)
    if (radius == 0f) return listOf(flat)
    return listOf(flat) + bands(0f, HALF_TURN * radius / 2f) { index, from, to ->
        val reachOn = if (index < BANDS_PER_QUARTER - 1) curl.seamOf(from, to) else 0f
        LeafPart(curl, from, to, reachBack = 0f, reachOn = reachOn)
    }
}

/**
 * The parts face down, in the order drawn: the part lying flat past the cylinder, reaching a pixel back under it, then
 * the bands falling round it from the rim, each reaching a pixel back over the one before.
 */
private fun faceDownParts(curl: Curl, far: Float): List<LeafPart> {
    val radius = curl.radius
    val turnedOver = HALF_TURN * radius
    val down = LeafPart(curl, turnedOver, far, reachBack = if (radius > 0f) SEAM else 0f, reachOn = 0f)
    if (radius == 0f) return listOf(down)
    return listOf(down) + bands(turnedOver / 2f, turnedOver) { index, from, to ->
        val reachBack = if (index > 0) curl.seamOf(from, to) else 0f
        LeafPart(curl, from, to, reachBack = reachBack, reachOn = 0f)
    }
}

private inline fun bands(
    from: Float,
    to: Float,
    part: (index: Int, from: Float, to: Float) -> LeafPart,
): List<LeafPart> {
    val step = (to - from) / BANDS_PER_QUARTER
    return List(BANDS_PER_QUARTER) { part(it, from + it * step, from + (it + 1) * step) }
}

/**
 * How much further than the band of material from [from] to [to] past the axis to draw it to cover [SEAM] more pixels
 * on screen, which the cylinder foreshortens it to toward its rim.
 */
private fun Curl.seamOf(from: Float, to: Float): Float {
    val width = to - from
    val shown = abs(shownAt(to) - shownAt(from))
    // A band shown narrower than that reaches across the whole next one
    return if (shown > SEAM) SEAM * width / shown else width
}

/** A turn's leaf held at [held] by its point [grab]. */
internal class LeafPose(val turn: LeafTurn, val grab: Offset, val held: Offset) {
    val space: LeafSpace get() = turn.space
}

/**
 * The pages a turn draws, by key: [leaf] is the face of the leaf up where it starts flat, [under] the page it uncovers
 * where the leaf lies, and [still] the page turned from, which stays where it is everywhere else, as the other half of
 * two pages and whatever lies round a leaf smaller than its page. [back] is the page whose other half the leaf's back
 * carries with two pages; one page alone has plain paper behind it. The leaf's face is laid on [paper] and its back on
 * [backPaper], as the pages mark them; null for the paper the pages are read on.
 */
internal class LeafTurn(
    val space: LeafSpace,
    val leaf: Any,
    val under: Any,
    val back: Any?,
    val still: Any,
    val paper: Brush?,
    val backPaper: Brush?,
) {
    /** The side of the spine the leaf lies on, 1 for its right. */
    val side: Int get() = space.side
}

private fun Matrix.setTo(transform: Affine): Matrix {
    reset()
    values[Matrix.ScaleX] = transform.a
    values[Matrix.SkewX] = transform.b
    values[Matrix.SkewY] = transform.c
    values[Matrix.ScaleY] = transform.d
    values[Matrix.TranslateX] = transform.tx
    values[Matrix.TranslateY] = transform.ty
    return this
}

/** How the leaf's face up is darkened as it rises round the cylinder, [angle] radians from flat. */
private fun frontShade(angle: Float): Color =
    Color.Black.copy(alpha = 1f - (FRONT_LIGHT_FLAT - FRONT_LIGHT_RANGE * (1f - cos(angle))))

/** How the part of the leaf lying face down past the cylinder is darkened, by [paper] as [backShade] has it. */
private fun faceDownShade(paper: Float): Color = Color.Black.copy(alpha = 1f - FACE_DOWN_LIGHT * paper)

/**
 * How the leaf's face down is darkened and lit as it falls round the cylinder, [angle] radians from flat, on [paper]
 * that a little print showing through greys.
 */
private fun backShade(angle: Float, paper: Float): Color {
    val light = (BACK_LIGHT - BACK_LIGHT_RANGE * cos(angle)) * paper
    val gleam = GLEAM * exp(-((angle - GLEAM_ANGLE) * GLEAM_SHARPNESS).let { it * it })
    val alpha = (1f - light).coerceIn(0f, 1f)
    // Over the face, a grey of this alpha darkens it to the light and adds the gleam
    val grey = if (alpha > 0f) (gleam / alpha).coerceIn(0f, 1f) else 0f
    return Color(grey, grey, grey, alpha)
}

private const val BANDS_PER_QUARTER = 8

// Parts of the leaf side by side overlap by this many pixels on screen, so no hairline of what lies under them shows
// where their anti-aliased edges meet
private const val SEAM = 1f

private const val MIN_GRADIENT_LENGTH = 0.01f

private const val FRONT_LIGHT_FLAT = 1f
private const val FRONT_LIGHT_RANGE = 0.36f
private const val BACK_LIGHT = 0.71f
private const val BACK_LIGHT_RANGE = 0.26f
private const val FACE_DOWN_LIGHT = 0.97f
private const val GLEAM = 0.16f
private const val GLEAM_ANGLE = 0.68f * HALF_TURN
private const val GLEAM_SHARPNESS = 4.5f

// One page alone shows its own print this faintly through its back, which reads a little greyer than the front
private const val SHOW_THROUGH = 0.14f
private const val SHOW_THROUGH_PAPER = 0.955f

private const val CYLINDER_SHADOW = 0.34f
private const val CYLINDER_SHADOW_PER_RADIUS = 0.9f
private val CYLINDER_SHADOW_WIDTH = 8.dp
private const val CYLINDER_SHADOW_STOPS = 5

// The shade's ends blur over this share of its width
private const val CYLINDER_SHADOW_END_FADE = 0.5f

private const val FLIP_SHADOW = 0.3f
private val FLIP_SHADOW_BLUR = 3.dp
private const val FLIP_SHADOW_BLUR_PER_RADIUS = 0.15f
private val FLIP_SHADOW_OFFSET_X = 2.dp
private val FLIP_SHADOW_OFFSET_Y = 3.dp
