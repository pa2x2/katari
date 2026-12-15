package app.katari.model.builder.architectures

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.graph.Projection
import app.katari.model.builder.tensor.Tensor

internal class CheckpointWeights(private val tensors: Map<String, Tensor>) {
    val names: Set<String> get() = tensors.keys

    operator fun get(name: String): Tensor =
        tensors[name] ?: throw UnsupportedModelException("checkpoint without $name")

    operator fun contains(name: String): Boolean = name in tensors

    fun projection(name: String): Projection = Projection(get("$name.weight"), get("$name.bias"))
}
