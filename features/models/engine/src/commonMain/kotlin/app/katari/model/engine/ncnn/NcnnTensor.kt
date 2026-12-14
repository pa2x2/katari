package app.katari.model.engine.ncnn

class NcnnTensor internal constructor(internal val handle: Long) : AutoCloseable {

    val shape: IntArray get() = NcnnNative.tensorShape(handle)

    fun floats(): FloatArray = NcnnNative.tensorFloats(handle)

    /** A copy in [cache], for a KV cache that two beams grow apart from here. */
    fun copy(cache: NcnnCacheAllocator): NcnnTensor = NcnnTensor(NcnnNative.copyTensor(handle, cache.handle))

    override fun close() {
        NcnnNative.destroyTensor(handle)
    }
}
