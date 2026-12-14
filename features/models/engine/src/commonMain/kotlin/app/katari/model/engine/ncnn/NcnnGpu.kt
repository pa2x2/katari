package app.katari.model.engine.ncnn

import app.katari.model.engine.gpu.GpuCheck
import app.katari.model.engine.gpu.GpuDevice

internal object NcnnGpu {
    fun device(): GpuDevice? = NcnnNative.gpuDevice()?.let { (name, identity) -> GpuDevice(name, identity) }

    fun check(threads: Int): GpuCheck = GpuCheck.entries[NcnnNative.checkGpu(threads)]
}
