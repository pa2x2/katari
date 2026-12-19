package app.katari.core.image.progressive

enum class ProgressiveImageFormat(val mimeType: String, val fileExtension: String) {
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp"),
    GIF("image/gif", "gif"),
    HEIF("image/heif", "heif"),
    AVIF("image/avif", "avif"),
    JXL("image/jxl", "jxl"),
}

data class ProgressiveImageCapabilities(
    val stillImageUpdates: Boolean,
    val animationFrames: Boolean,
)

data class ProgressiveImageMetadata(
    val format: ProgressiveImageFormat,
    val width: Int,
    val height: Int,
    val outputWidth: Int,
    val outputHeight: Int,
    val isAnimated: Boolean,
    val hasAlpha: Boolean,
    val frameCount: Int?,
    val loopCount: Int?,
)

data class ProgressiveImageRegion(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)
