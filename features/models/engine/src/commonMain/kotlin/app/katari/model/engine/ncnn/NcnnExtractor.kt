package app.katari.model.engine.ncnn

/** Shapes run outermost first, as PyTorch's do. */
class NcnnExtractor internal constructor(private val handle: Long) : AutoCloseable {

    fun input(name: String, data: FloatArray, shape: IntArray) {
        NcnnNative.inputFloats(handle, name, data, shape)
    }

    /** Feeds the ints' bits unchanged, as ncnn's `Embed` reads its token ids. */
    fun input(name: String, data: IntArray, shape: IntArray) {
        NcnnNative.inputInts(handle, name, data, shape)
    }

    /** A null [tensor] feeds an empty one, as a KV cache before the first step. */
    fun input(name: String, tensor: NcnnTensor?) {
        NcnnNative.inputTensor(handle, name, tensor?.handle ?: 0L)
    }

    fun extract(name: String): NcnnTensor = NcnnTensor(NcnnNative.extract(handle, name, keepLayout = false))

    /** Keeps ncnn's own layout, which a KV cache needs to be fed back; its floats can't be read. */
    fun extractCache(name: String): NcnnTensor = NcnnTensor(NcnnNative.extract(handle, name, keepLayout = true))

    override fun close() {
        NcnnNative.destroyExtractor(handle)
    }
}
