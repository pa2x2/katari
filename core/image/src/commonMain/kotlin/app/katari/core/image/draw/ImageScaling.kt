package app.katari.core.image.draw

/**
 * How an image or a video's picture is scaled up on screen where one of its pixels covers more than a screen pixel.
 * [videoShader] is the video player's user shader that scales this way, or null where the player's own scaling does.
 */
enum class ImageScaling(private val filterSource: String?, val videoShader: VideoShader?) {
    /** Blends the nearest pixels, as images are drawn everywhere else. */
    STANDARD(null, null),

    /** AMD's FidelityFX Super Resolution 1 upscaler, which keeps lines and text sharp. */
    FSR_1(FSR_EASU_SOURCE, VideoShader(FSR_EASU_VIDEO_SHADER)),
    ;

    /**
     * The filter that draws this scaling, compiled anew for each caller, or null where plain scaling draws it: for
     * [STANDARD], and where [runtimeShadersSupported] is false.
     */
    fun filter(): ImageScalingFilter? = filterSource?.let(::runtimeShaderProgram)?.let(::ImageScalingFilter)

    /** Whether [filter] gives a filter rather than null. */
    val filtered: Boolean get() = filterSource != null && runtimeShadersSupported
}
