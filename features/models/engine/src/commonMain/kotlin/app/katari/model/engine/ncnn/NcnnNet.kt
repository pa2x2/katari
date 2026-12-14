package app.katari.model.engine.ncnn

class NcnnNet private constructor(private val handle: Long) : AutoCloseable {

    /** A net with KV caches needs the [cache] its fed-back tensors came from. */
    fun <T> extract(cache: NcnnCacheAllocator? = null, block: (NcnnExtractor) -> T): T =
        NcnnExtractor(NcnnNative.createExtractor(handle, cache?.handle ?: 0L)).use(block)

    override fun close() {
        NcnnNative.destroyNet(handle)
    }

    companion object {
        /** [gpu] runs the net on Vulkan, in fp32, when the system has a device, and on the CPU otherwise. */
        fun load(model: NcnnModel, threads: Int, gpu: Boolean): NcnnNet = NcnnNet(
            NcnnNative.createNet(
                graph = model.graph.absolutePath,
                weights = model.weights.absolutePath,
                threads = threads,
                halfPrecision = model.halfPrecision,
                gpu = gpu,
            ),
        )
    }
}
