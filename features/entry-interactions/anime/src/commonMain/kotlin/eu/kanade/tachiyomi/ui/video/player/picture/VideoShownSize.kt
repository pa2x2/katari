package eu.kanade.tachiyomi.ui.video.player.picture

import app.katari.video.engine.spi.player.VideoSize
import tachiyomi.domain.entry.model.PictureFraming
import kotlin.math.roundToInt

/** The heights in pixels of the video and of the picture showing it. */
internal data class VideoShownSize(val videoHeight: Int, val shownHeight: Int)

/** The video of [size] shown as [framing] in an area [width] by [height] pixels; null while either size is unknown. */
internal fun videoShownSize(size: VideoSize?, width: Int, height: Int, framing: PictureFraming): VideoShownSize? {
    val aspectRatio = size?.displayAspectRatio ?: return null
    if (width <= 0 || height <= 0) return null
    val geometry = VideoPictureGeometry(width.toFloat(), height.toFloat(), aspectRatio)
    return VideoShownSize(size.height, geometry.shownHeight(framing).roundToInt())
}
