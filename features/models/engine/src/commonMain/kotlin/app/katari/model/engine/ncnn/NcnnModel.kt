package app.katari.model.engine.ncnn

import java.io.File

/** Where a net's graph or its weights are kept: in [file] from [offset] on, as when other data comes before them. */
data class NcnnFileSection(val file: File, val offset: Long = 0)

/** [halfPrecision] stores and computes in fp16 on the CPU. */
data class NcnnModel(val graph: NcnnFileSection, val weights: NcnnFileSection, val halfPrecision: Boolean) {
    constructor(graph: File, weights: File, halfPrecision: Boolean) :
        this(NcnnFileSection(graph), NcnnFileSection(weights), halfPrecision)
}
