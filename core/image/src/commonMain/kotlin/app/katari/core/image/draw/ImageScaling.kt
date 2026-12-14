package app.katari.core.image.draw

/** How an image is scaled up on screen where one of its pixels covers more than a screen pixel. */
enum class ImageScaling(private val filterSource: String?) {
    /** Blends the nearest pixels, as images are drawn everywhere else. */
    STANDARD(null),

    /** AMD's FidelityFX Super Resolution 1 upscaler, which keeps lines and text sharp. */
    FSR_1(FSR_EASU_SOURCE),
    ;

    /**
     * The filter that draws this scaling, compiled anew for each caller, or null where plain scaling draws it: for
     * [STANDARD], and where [runtimeShadersSupported] is false.
     */
    fun filter(): ImageScalingFilter? = filterSource?.let(::runtimeShaderProgram)?.let(::ImageScalingFilter)
}
