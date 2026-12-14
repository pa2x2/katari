package app.katari.model.builder.architectures.upscaler

/** What every upscaler preparer writes, whichever way its net arrives, so the engine loads them all alike. */
object UpscalerFiles {
    const val GRAPH = "model.param"
    const val WEIGHTS = "model.bin"
    const val FORMAT = "format.json"

    val all = listOf(GRAPH, WEIGHTS, FORMAT)
}
