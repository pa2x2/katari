package app.katari.model.engine.ncnn

import java.io.File

/** [halfPrecision] stores and computes in fp16 on the CPU. */
data class NcnnModel(val graph: File, val weights: File, val halfPrecision: Boolean)
