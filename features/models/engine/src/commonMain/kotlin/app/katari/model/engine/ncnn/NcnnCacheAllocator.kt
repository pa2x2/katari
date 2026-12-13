package app.katari.model.engine.ncnn

/**
 * The memory a sequence's KV caches grow in. ncnn grows a fed-back cache in place only within the allocator that made
 * it. Close it after every tensor made in it, and use it from one thread at a time.
 */
class NcnnCacheAllocator : AutoCloseable {
    internal val handle: Long = NcnnNative.createCacheAllocator()

    override fun close() {
        NcnnNative.destroyCacheAllocator(handle)
    }
}
