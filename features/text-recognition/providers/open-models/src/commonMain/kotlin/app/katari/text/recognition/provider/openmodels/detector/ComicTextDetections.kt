package app.katari.text.recognition.provider.openmodels.detector

import app.katari.text.recognition.api.image.ImageRect
import app.katari.text.recognition.spi.component.DetectedTextRegion
import app.katari.text.recognition.spi.component.DetectedTextRegionKind
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor

/**
 * Turns the detector's per-query outputs into regions of a [width]×[height] bitmap, as RT-DETR's post-processing does:
 * every query and class pair is scored, the best [queries] of them are kept, and those below [threshold] or whose
 * boxes collapse after clipping are dropped.
 *
 * @param logits [classes] values per query.
 * @param boxes centre x, centre y, width and height per query, as fractions of the image.
 */
internal fun decodeDetections(
    logits: FloatArray,
    boxes: FloatArray,
    width: Int,
    height: Int,
    threshold: Float = DEFAULT_THRESHOLD,
): List<DetectedTextRegion> {
    val queries = boxes.size / 4
    require(boxes.size == queries * 4 && logits.size == queries * CLASSES.size) { "Detector outputs disagree in size" }
    return logits.indices.sortedByDescending { logits[it] }.take(queries).mapNotNull { index ->
        val score = 1f / (1f + exp(-logits[index]))
        if (score < threshold) return@mapNotNull null
        val box = index / CLASSES.size * 4
        val centerX = boxes[box] * width
        val centerY = boxes[box + 1] * height
        val halfWidth = boxes[box + 2] * width / 2
        val halfHeight = boxes[box + 3] * height / 2
        val left = floor(centerX - halfWidth).toInt().coerceIn(0, width)
        val top = floor(centerY - halfHeight).toInt().coerceIn(0, height)
        val right = ceil(centerX + halfWidth).toInt().coerceIn(0, width)
        val bottom = ceil(centerY + halfHeight).toInt().coerceIn(0, height)
        if (right <= left || bottom <= top) return@mapNotNull null
        DetectedTextRegion(ImageRect(left, top, right, bottom), CLASSES[index % CLASSES.size], score)
    }
}

/**
 * The model's author reads it at this threshold. Free text and bubbles holding only "?" or "!!" often score between
 * 0.3 and 0.4, and hardly any non-text object scores in that band.
 */
private const val DEFAULT_THRESHOLD = 0.3f

private val CLASSES = listOf(
    DetectedTextRegionKind.Bubble,
    DetectedTextRegionKind.BubbleText,
    DetectedTextRegionKind.FreeText,
)
