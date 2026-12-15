package app.katari.model.engine.ncnn

internal object NcnnNative {
    init {
        loadNcnnLibrary()
    }

    @JvmStatic
    external fun createNet(
        graph: String,
        graphOffset: Long,
        weights: String,
        weightsOffset: Long,
        threads: Int,
        halfPrecision: Boolean,
        gpu: Boolean,
    ): Long

    @JvmStatic
    external fun destroyNet(net: Long)

    /** A [GpuCheck] ordinal. */
    @JvmStatic
    external fun checkGpu(threads: Int): Int

    /** The default GPU's name and identity, or null without a usable GPU. */
    @JvmStatic
    external fun gpuDevice(): Array<String>?

    /** [cacheAllocator] is 0 for a net without KV caches. */
    @JvmStatic
    external fun createExtractor(net: Long, cacheAllocator: Long): Long

    @JvmStatic
    external fun destroyExtractor(extractor: Long)

    @JvmStatic
    external fun inputFloats(extractor: Long, name: String, data: FloatArray, shape: IntArray)

    @JvmStatic
    external fun inputInts(extractor: Long, name: String, data: IntArray, shape: IntArray)

    /** [tensor] 0 feeds an empty tensor. */
    @JvmStatic
    external fun inputTensor(extractor: Long, name: String, tensor: Long)

    @JvmStatic
    external fun extract(extractor: Long, name: String, keepLayout: Boolean): Long

    @JvmStatic
    external fun tensorShape(tensor: Long): IntArray

    @JvmStatic
    external fun tensorFloats(tensor: Long): FloatArray

    @JvmStatic
    external fun copyTensor(tensor: Long, allocator: Long): Long

    @JvmStatic
    external fun destroyTensor(tensor: Long)

    @JvmStatic
    external fun createCacheAllocator(): Long

    @JvmStatic
    external fun destroyCacheAllocator(allocator: Long)
}
