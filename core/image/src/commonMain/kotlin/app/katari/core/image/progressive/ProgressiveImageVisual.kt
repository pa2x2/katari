package app.katari.core.image.progressive

import app.katari.core.image.PlatformBitmap

sealed interface ProgressiveImageVisual {
    val bitmap: PlatformBitmap
    val generation: Long

    data class Still(
        override val bitmap: PlatformBitmap,
        val updatedRegion: ProgressiveImageRegion,
        override val generation: Long,
    ) : ProgressiveImageVisual

    data class AnimationFrame(
        override val bitmap: PlatformBitmap,
        val frame: ProgressiveAnimationFrame,
        override val generation: Long,
    ) : ProgressiveImageVisual
}

data class ProgressiveAnimationBuffer(
    val frames: List<ProgressiveAnimationFrameVisual>,
    val retainedBytes: Long,
    val isComplete: Boolean = false,
    val isReplayable: Boolean = true,
    val loopCount: Int? = null,
)

data class ProgressiveAnimationFrameVisual(
    val bitmap: PlatformBitmap,
    val frame: ProgressiveAnimationFrame,
    val generation: Long,
)

data class ProgressiveAnimationFrame(
    val index: Int,
    val durationMillis: Long,
    val updatedRegion: ProgressiveImageRegion,
    val blendOperation: ProgressiveBlendOperation,
    val disposalOperation: ProgressiveDisposalOperation,
) {
    // Browsers show frames that ask for 10 ms or less for 100 ms, as old GIF encoders wrote 0 meaning "as fast as
    // allowed"
    internal val shownMillis: Long
        get() = durationMillis.takeIf { it > MINIMUM_HONOURED_FRAME_MILLIS } ?: FAST_FRAME_MILLIS
}

private const val MINIMUM_HONOURED_FRAME_MILLIS = 10L
private const val FAST_FRAME_MILLIS = 100L

enum class ProgressiveBlendOperation {
    SOURCE,
    OVER,
}

enum class ProgressiveDisposalOperation {
    NONE,
    BACKGROUND,
    PREVIOUS,
}
