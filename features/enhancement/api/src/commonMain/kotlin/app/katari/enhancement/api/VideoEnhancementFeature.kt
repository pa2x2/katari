package app.katari.enhancement.api

/** Enhancement of a video's picture by user shaders its player runs as it plays. */
interface VideoEnhancementFeature {
    /**
     * The shader files to hand the player, in order: those of the upscaling [preset] (empty for off) when it runs here
     * and its models are downloaded, then each of [after], shader texts such as a scaling filter and sharpening.
     */
    suspend fun shaderFiles(preset: String, after: List<String>): List<String>
}
