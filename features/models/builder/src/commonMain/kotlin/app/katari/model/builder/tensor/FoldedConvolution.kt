package app.katari.model.builder.tensor

internal class FoldedConvolution(val weight: Tensor, val bias: Tensor)

/** A convolution or deconvolution whose weight is laid out output channel first, followed by a batch norm. */
internal fun foldBatchNorm(
    weight: Tensor,
    bias: Tensor?,
    gamma: Tensor,
    beta: Tensor,
    mean: Tensor,
    variance: Tensor,
    epsilon: Float,
): FoldedConvolution {
    val gammaValues = gamma.values()
    val varianceValues = variance.values()
    val scale = FloatArray(gammaValues.size) { gammaValues[it] / kotlin.math.sqrt(varianceValues[it] + epsilon) }
    val foldedBias = Tensor(beta.shape) {
        val shift = bias?.values() ?: FloatArray(scale.size)
        val meanValues = mean.values()
        val betaValues = beta.values()
        FloatArray(scale.size) { (shift[it] - meanValues[it]) * scale[it] + betaValues[it] }
    }
    return FoldedConvolution(weight.scaledRows(scale), foldedBias)
}
