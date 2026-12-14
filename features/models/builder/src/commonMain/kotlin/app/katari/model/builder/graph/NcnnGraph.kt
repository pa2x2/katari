package app.katari.model.builder.graph

import app.katari.model.builder.tensor.Tensor

/** Layers in execution order: a layer comes after the producers of its inputs. Blobs are named by their producer. */
internal class NcnnGraph {
    val layers: MutableList<NcnnLayer> = mutableListOf()
    private var blobCount = 0

    fun blob(): String = "b${++blobCount}"

    @IgnorableReturnValue
    fun add(
        type: String,
        inputs: List<String>,
        params: NcnnParams = params(),
        weights: List<NcnnWeight> = emptyList(),
        outputs: List<String> = listOf(blob()),
    ): NcnnLayer = NcnnLayer(type, inputs, outputs, params, weights).also(layers::add)

    fun layer(
        type: String,
        inputs: List<String>,
        params: NcnnParams = params(),
        weights: List<NcnnWeight> = emptyList(),
    ): String = add(type, inputs, params, weights).outputs.single()

    fun input(vararg names: String) {
        add("Input", emptyList(), outputs = names.toList())
    }

    fun memory(tensor: Tensor, name: String = blob()): String =
        add("MemoryData", emptyList(), shapeParams(tensor.shape), listOf(NcnnWeight(tensor, false)), listOf(name))
            .outputs.single()

    fun consumers(blob: String): List<NcnnLayer> = layers.filter { blob in it.inputs }
}
