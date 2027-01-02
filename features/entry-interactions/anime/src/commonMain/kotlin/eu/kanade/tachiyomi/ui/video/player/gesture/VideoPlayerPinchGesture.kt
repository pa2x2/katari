package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPictureGeometry
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPicturePlacement

/**
 * Two fingers zoom and move the picture, keeping the point of the picture between them under them. Once a second finger
 * lands the touch is the pinch's until every finger lifts, so the finger left behind neither swipes nor taps. Each move
 * previews its framing on [target], and the last one is committed when the fingers lift.
 */
internal class VideoPlayerPinchGesture(private val target: VideoPlayerInputTarget) {
    private var geometry: VideoPictureGeometry? = null
    private var base = VideoPicturePlacement(1f, 0f, 0f)
    private var fingersAtBase: List<Offset> = emptyList()
    private var latest: VideoPicturePlacement? = null

    val active: Boolean get() = geometry != null

    /** Starts with two [fingers] down; false while the video has no shape to zoom yet. */
    fun start(fingers: List<Offset>, size: IntSize): Boolean {
        val aspectRatio = target.videoAspectRatio ?: return false
        if (size.width <= 0 || size.height <= 0) return false
        val geometry = VideoPictureGeometry(size.width.toFloat(), size.height.toFloat(), aspectRatio)
        this.geometry = geometry
        latest = null
        base = geometry.place(target.pictureFraming)
        fingersAtBase = fingers
        return true
    }

    /** The [fingers] still down after an event of the touch, in the order they landed. */
    fun onFingers(fingers: List<Offset>) {
        val geometry = geometry ?: return
        when {
            fingers.isEmpty() -> {
                latest?.let { target.commitPictureFraming(geometry.framingOf(it)) }
                this.geometry = null
            }
            // It carries on from where it is with the fingers now down
            fingers.size != fingersAtBase.size -> {
                base = latest ?: base
                fingersAtBase = fingers
            }
            fingers.size >= 2 -> move(geometry, fingers)
        }
    }

    private fun move(geometry: VideoPictureGeometry, fingers: List<Offset>) {
        val spanAtBase = fingersAtBase.span()
        if (spanAtBase <= 0f) return
        val from = fingersAtBase.middle()
        val to = fingers.middle()
        val placement = geometry.pinch(
            base = base,
            factor = fingers.span() / spanAtBase,
            fromX = from.x,
            fromY = from.y,
            toX = to.x,
            toY = to.y,
        )
        latest = placement
        target.previewPictureFraming(geometry.framingOf(placement))
    }

    // Of the first two fingers down
    private fun List<Offset>.span() = (this[0] - this[1]).getDistance()

    private fun List<Offset>.middle() = (this[0] + this[1]) / 2f
}
