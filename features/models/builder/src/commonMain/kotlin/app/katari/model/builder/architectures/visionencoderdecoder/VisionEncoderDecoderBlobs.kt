package app.katari.model.builder.architectures.visionencoderdecoder

/**
 * The built encoder's and decoder step's inputs and outputs.
 *
 * The encoder reads [IMAGE], the normalized image (3 × image size²), and writes [ENCODED], one row of hidden size per
 * token, the class token first.
 *
 * The decoder step reads one token: [TOKEN] and [POSITION] (one int each); [ENCODED], read only while the
 * cross-attention caches are empty; and per layer the self-attention caches [selfKeys] and [selfValues] and the
 * cross-attention caches [crossKeys] and [crossValues], empty on the first step. It writes [LOGITS] over the vocabulary
 * and each cache grown by the token under its [grown] name, to feed into the next step.
 */
object VisionEncoderDecoderBlobs {
    const val IMAGE = "in0"
    const val ENCODED = "enc"
    const val TOKEN = "ids"
    const val POSITION = "pos"
    const val LOGITS = "logits"

    fun selfKeys(layer: Int): String = "sk$layer"

    fun selfValues(layer: Int): String = "sv$layer"

    fun crossKeys(layer: Int): String = "ck$layer"

    fun crossValues(layer: Int): String = "cv$layer"

    fun grown(cache: String): String = "${cache}_out"
}
