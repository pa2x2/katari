package app.katari.model.engine.ncnn

import app.katari.model.engine.gpu.GpuRuns

class NcnnNet private constructor(private val handle: Long, private val gpu: GpuRuns?) : AutoCloseable {

    /** A net with KV caches needs the [cache] its fed-back tensors came from. */
    fun <T> extract(cache: NcnnCacheAllocator? = null, block: (NcnnExtractor) -> T): T {
        val run = { NcnnExtractor(NcnnNative.createExtractor(handle, cache?.handle ?: 0L)).use(block) }
        return if (gpu == null) run() else gpu.around(run)
    }

    override fun close() {
        val destroy = { NcnnNative.destroyNet(handle) }
        if (gpu == null) destroy() else gpu.around(destroy)
    }

    companion object {
        /** With [gpu], the net runs on Vulkan, in fp32, and its loads and runs count as GPU runs; else on the CPU. */
        fun load(model: NcnnModel, threads: Int, gpu: GpuRuns?): NcnnNet {
            val create = {
                NcnnNative.createNet(
                    graph = model.graph.file.absolutePath,
                    graphOffset = model.graph.offset,
                    weights = model.weights.file.absolutePath,
                    weightsOffset = model.weights.offset,
                    threads = threads,
                    halfPrecision = model.halfPrecision,
                    gpu = gpu != null,
                )
            }
            return NcnnNet(if (gpu == null) create() else gpu.around(create), gpu)
        }
    }
}
