package eu.kanade.tachiyomi.ui.video.player.subtitle

import androidx.compose.ui.geometry.Rect
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPictureGeometry
import tachiyomi.domain.entry.model.PictureFraming
import tachiyomi.domain.entry.model.SubtitlePosition

/**
 * Where the app draws text subtitles, in pixels of a player [playerWidth] by [playerHeight].
 *
 * Their size and drag offsets stay a share of the picture's size, as when they were always drawn over it. A fitted
 * picture leaves bands above and below it; when the band under it holds two lines, subtitles resting at the bottom move
 * into it unless the viewer keeps them in the picture.
 *
 * Cues their file places go in the area [areaLeft], [areaTop], [areaWidth] by [areaHeight]: the fitted picture, or the
 * whole player once the picture fills or is zoomed past it. The rest stack up and rest in the cell of [position]: the
 * stack's top on [restTop], its middle on [restMiddle] or its bottom on [restBottom], and each cue's left edge on
 * [restLeft], its middle on the area's or its right edge on [restRight]. Every cue is then moved by [shiftX] and
 * [shiftY], the appearance's offsets as shares of the area, and held [marginPx] inside the player and [marginPx]
 * above the [controls] it would otherwise run under: the bottom panel and the skip button over its end while they show,
 * in the player's pixels. A cue they would cover rises above them, one already higher or beside them stays where it is,
 * and one too tall for the room above them keeps to the player's bottom as if they weren't there.
 */
internal data class VideoSubtitleLayout(
    val playerWidth: Float,
    val playerHeight: Float,
    val textSizePx: Float,
    val position: SubtitlePosition,
    val restTop: Float,
    val restMiddle: Float,
    val restBottom: Float,
    val restLeft: Float,
    val restRight: Float,
    val areaLeft: Float,
    val areaTop: Float,
    val areaWidth: Float,
    val areaHeight: Float,
    val shiftX: Float,
    val shiftY: Float,
    val marginPx: Float,
    val controls: List<Rect>,
) {
    val areaCentreX: Float get() = areaLeft + areaWidth / 2f

    /** Where a stack [height] tall resting in [row] has its top, before the shift. */
    fun restingTop(row: SubtitlePosition.Row, height: Float): Float = when (row) {
        SubtitlePosition.Row.TOP -> restTop
        SubtitlePosition.Row.MIDDLE -> restMiddle - height / 2f
        SubtitlePosition.Row.BOTTOM -> restBottom - height
    }

    /** Where a cue, or a stack, [width] wide resting in [column] has its left edge, before the shift. */
    fun restingLeft(column: SubtitlePosition.Column, width: Float): Float = when (column) {
        SubtitlePosition.Column.LEFT -> restLeft
        SubtitlePosition.Column.CENTER -> areaCentreX - width / 2f
        SubtitlePosition.Column.RIGHT -> restRight - width
    }

    /**
     * [bounds] moved the least that lays it [marginPx] inside the player and above the [controls] under it, or to that
     * room's top left if larger.
     */
    fun held(bounds: Rect): Rect {
        val playerBottom = playerHeight - marginPx
        val controlsBottom = controls
            .filter { it.left < bounds.right && it.right > bounds.left }
            .minOfOrNull { it.top - marginPx }
            ?.takeIf { it < playerBottom && bounds.height <= it - marginPx }
        return bounds.translate(
            translateX = heldBy(bounds.left, bounds.width, marginPx, playerWidth - marginPx),
            translateY = heldBy(bounds.top, bounds.height, marginPx, controlsBottom ?: playerBottom),
        )
    }
}

private fun heldBy(start: Float, size: Float, min: Float, max: Float): Float = when {
    start < min || size > max - min -> min - start
    start + size > max -> max - (start + size)
    else -> 0f
}

/**
 * [gapPx] keeps band subtitles off the picture's edge and every subtitle off the player's and off the [controls] along
 * its bottom, given in the player's pixels.
 */
internal fun videoSubtitleLayout(
    playerWidth: Float,
    playerHeight: Float,
    aspectRatio: Float?,
    framing: PictureFraming,
    appearance: VideoSubtitleAppearance,
    keepInPicture: Boolean,
    gapPx: Float,
    controls: List<Rect> = emptyList(),
): VideoSubtitleLayout {
    val normalizedAppearance = appearance.normalized()
    val geometry = aspectRatio?.takeIf { playerWidth > 0f && playerHeight > 0f }
        ?.let { VideoPictureGeometry(playerWidth, playerHeight, it) }
    // Fill and zoom lay the subtitles over the whole player
    val fitted = framing == PictureFraming.Fit && geometry != null
    val baseWidth = if (fitted) geometry.fitWidth else playerWidth
    val baseHeight = if (fitted) geometry.fitHeight else playerHeight
    val textSizePx = normalizedAppearance.textSize * baseHeight
    val band = (playerHeight - baseHeight) / 2f
    val areaLeft = (playerWidth - baseWidth) / 2f
    val twoLinesPx = textSizePx * TWO_LINES_HEIGHT
    val inBand = fitted && !keepInPicture && band >= twoLinesPx + gapPx * 2f
    // The same distance from every edge of the picture
    val edgePx = baseHeight * SUBTITLE_EDGE_FRACTION
    return VideoSubtitleLayout(
        playerWidth = playerWidth,
        playerHeight = playerHeight,
        textSizePx = textSizePx,
        position = normalizedAppearance.position,
        restTop = band + edgePx,
        restMiddle = band + baseHeight / 2f,
        restBottom = if (inBand) band + baseHeight + gapPx + twoLinesPx else band + baseHeight - edgePx,
        restLeft = areaLeft + edgePx,
        restRight = areaLeft + baseWidth - edgePx,
        areaLeft = areaLeft,
        areaTop = band,
        areaWidth = baseWidth,
        areaHeight = baseHeight,
        shiftX = baseWidth * normalizedAppearance.offsetX,
        shiftY = baseHeight * normalizedAppearance.offsetY,
        marginPx = gapPx,
        controls = controls,
    )
}

// Two lines of the subtitle font with the padding of the box behind them, in text sizes
private const val TWO_LINES_HEIGHT = 2.6f
