package app.katari.model.builder.graph

import app.katari.model.builder.tensor.Tensor

internal class NcnnLayer(
    val type: String,
    inputs: List<String>,
    var outputs: List<String>,
    val params: NcnnParams,
    var weights: List<NcnnWeight>,
) {
    val inputs: MutableList<String> = inputs.toMutableList()
}

/**
 * [storageFlagged] weights are those a layer loads with a leading storage-type word, so the writer may store them in
 * fp16. The others (biases of convolutions, norms, `MemoryData`) are always read as raw fp32.
 */
internal class NcnnWeight(val tensor: Tensor, val storageFlagged: Boolean)
