package app.katari.model.builder.tensor

/**
 * A float tensor whose values are produced only when asked for, so a build reads or computes one weight at a time
 * instead of holding a whole checkpoint. Shapes are outermost first, values row-major.
 */
internal class Tensor(val shape: List<Int>, private val produce: () -> FloatArray) {
    val size: Int = shape.fold(1, Int::times)

    fun values(): FloatArray {
        val values = produce()
        check(values.size == size) { "tensor of shape $shape produced ${values.size} values" }
        return values
    }

    companion object {
        fun of(shape: List<Int>, values: FloatArray): Tensor = Tensor(shape) { values }

        fun zeros(vararg shape: Int): Tensor = Tensor(shape.toList()) { FloatArray(shape.fold(1, Int::times)) }
    }
}
