package app.katari.model.builder.architectures.rtdetr

/**
 * The built detector's inputs and outputs: [IMAGE], the RGB image scaled to 0..1 (3 × input size²); [CLASS_LOGITS],
 * one row of class logits per query; [BOXES], one row per query of centre x, centre y, width and height as fractions
 * of the image.
 */
object RtDetrV2Blobs {
    const val IMAGE = "in0"
    const val CLASS_LOGITS = "out0"
    const val BOXES = "out1"
}
