package app.katari.video.engine.spi.player

/**
 * A user shader the player runs over the picture: its [file], and values for the parameters it declares, by name, in
 * place of their defaults. A player takes new values without reading the file again.
 */
data class PictureShader(val file: String, val parameters: Map<String, Float> = emptyMap())
