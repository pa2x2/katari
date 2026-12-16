package app.katari.model.engine.nets

import app.katari.model.engine.compute.ModelComputePolicy
import app.katari.model.engine.ncnn.NcnnModel
import app.katari.model.engine.ncnn.NcnnNet

/**
 * Loading a model takes far longer than one run, so nets stay loaded once used until [releaseAll]. A different model
 * for the same slot (a new revision), its files rewritten in place since it loaded (an added model sync replaced), or a
 * move between the CPU and the GPU replaces the previous net. A replaced or released net closes once the last run
 * leasing it has finished.
 *
 * [onInUseChanged] hears when the first lease is taken and when the last one is returned, under the nets' lock.
 */
class NcnnNets(
    private val compute: ModelComputePolicy,
    private val onInUseChanged: (inUse: Boolean) -> Unit = {},
) {
    private val nets = mutableMapOf<String, LoadedNet>()
    private var leased = 0

    @Synchronized
    fun lease(slot: String, model: NcnnModel): Lease {
        val gpu = compute.gpuRuns()
        val written = model.written()
        val loaded = nets[slot]?.takeIf { it.model == model && it.written == written && it.onGpu == (gpu != null) }
            ?: LoadedNet(model, written, gpu != null, NcnnNet.load(model, INFERENCE_THREADS, gpu))
                .also { nets.put(slot, it)?.retire() }
        loaded.leases++
        if (leased++ == 0) onInUseChanged(true)
        return Lease(loaded)
    }

    @Synchronized
    fun releaseAll() {
        nets.values.forEach(LoadedNet::retire)
        nets.clear()
    }

    inner class Lease internal constructor(private val loaded: LoadedNet) : AutoCloseable {
        val net: NcnnNet get() = loaded.net
        private var closed = false

        override fun close() {
            synchronized(this@NcnnNets) {
                if (closed) return
                closed = true
                loaded.leases--
                loaded.closeIfDone()
                if (--leased == 0) onInUseChanged(false)
            }
        }
    }

    private fun NcnnModel.written() = listOf(graph.file.lastModified(), weights.file.lastModified())

    internal class LoadedNet(val model: NcnnModel, val written: List<Long>, val onGpu: Boolean, val net: NcnnNet) {
        var leases = 0
        private var retired = false

        fun retire() {
            retired = true
            closeIfDone()
        }

        fun closeIfDone() {
            if (retired && leases == 0) net.close()
        }
    }

    internal companion object {
        /** Leaves cores free for decoding and rendering the page being read. */
        val INFERENCE_THREADS = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
    }
}
