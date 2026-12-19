package app.katari.core.image.draw

/**
 * A video player's user shader: its [text], and values for the parameters it declares (`//!PARAM`), by name, in place
 * of their defaults.
 */
data class VideoShader(val text: String, val parameters: Map<String, Float> = emptyMap())
