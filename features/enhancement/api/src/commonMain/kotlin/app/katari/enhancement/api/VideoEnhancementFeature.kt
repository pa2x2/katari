package app.katari.enhancement.api

/** Enhancement of a video's picture by user shaders its player runs as it plays. */
interface VideoEnhancementFeature {
    /**
     * The shader files of the upscaling [preset] (empty for off), in the order the player runs them, when it runs here
     * and its models are downloaded; otherwise none.
     */
    suspend fun shaderFiles(preset: String): List<String>

    /** A file holding the shader [text], such as a scaling filter's or sharpening's, to hand the player. */
    suspend fun shaderFile(text: String): String
}
