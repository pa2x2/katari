package app.katari.model.engine.compute

import app.katari.model.engine.compute.ModelComputeStatus.Checking
import app.katari.model.engine.compute.ModelComputeStatus.CpuReason
import app.katari.model.engine.compute.ModelComputeStatus.OnCpu
import app.katari.model.engine.compute.ModelComputeStatus.OnGpu
import app.katari.model.engine.gpu.GpuDevice
import app.katari.model.engine.gpu.GpuRuns
import app.katari.model.engine.ncnn.NcnnGpu
import app.katari.model.engine.nets.NcnnNets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.withContext

/**
 * Where nets run, from the choice made on this device. Automatic checks a GPU once for each GPU, driver and engine, and
 * uses it only when it gives the CPU's results faster than the CPU. It keeps to the CPU once a GPU run crashed the app,
 * until a choice is made again.
 */
class ModelComputePolicy(
    private val preferences: ModelEnginePreferences,
    private val runs: GpuRuns,
) {
    private val gpu: GpuDevice? by lazy { runs.around { NcnnGpu.device() } }
    private var crashSettled = false
    private var crashUntold = false

    val status: Flow<ModelComputeStatus> = merge(preferences.computeDevice.changes(), preferences.gpuVerdict.changes())
        .transform {
            val known = resolve(checkGpu = false)
            emit(known)
            if (known is Checking) emit(resolve(checkGpu = true))
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)

    /** The runs GPU work is recorded in when nets now load on the GPU; null when they load on the CPU. */
    fun gpuRuns(): GpuRuns? = runs.takeIf { resolve(checkGpu = true) is OnGpu }

    /** Makes [choice] and forgets what Automatic learned, so a GPU it gave up on gets another check. */
    fun choose(choice: ModelComputeDevice) {
        preferences.gpuVerdict.delete()
        preferences.computeDevice.set(choice)
    }

    /** True once after a GPU run crashed the app, when Automatic now keeps to the CPU because of it. */
    suspend fun takeCrashFallback(): Boolean = withContext(Dispatchers.IO) { takeCrash() }

    @Synchronized
    private fun takeCrash(): Boolean {
        settleCrash()
        val told = crashUntold && preferences.computeDevice.get() == ModelComputeDevice.Automatic
        crashUntold = false
        return told
    }

    /** Without [checkGpu], a GPU Automatic has yet to check is [Checking]. */
    @Synchronized
    private fun resolve(checkGpu: Boolean): ModelComputeStatus {
        settleCrash()
        val choice = preferences.computeDevice.get()
        if (choice == ModelComputeDevice.Cpu) return OnCpu(choice, CpuReason.Chosen, gpu = null)
        val verdict = GpuVerdict.decode(preferences.gpuVerdict.get())
        // Opening the GPU again, even to name it, could crash the app again
        if (verdict?.outcome == GpuVerdict.Outcome.Crashed) {
            return if (choice == ModelComputeDevice.Gpu) {
                OnGpu(choice, gpu = null)
            } else {
                OnCpu(choice, CpuReason.GpuCrashed, gpu = null)
            }
        }
        val gpu = gpu ?: return OnCpu(choice, CpuReason.NoGpu, gpu = null)
        if (choice == ModelComputeDevice.Gpu) return OnGpu(choice, gpu.name)
        val known = verdict?.takeIf { it.identity == gpu.identity }?.outcome
        if (known == null && !checkGpu) return Checking(choice, gpu.name)
        return when (known ?: check(gpu)) {
            GpuVerdict.Outcome.Passed -> OnGpu(choice, gpu.name)
            GpuVerdict.Outcome.Mismatched, GpuVerdict.Outcome.Failed -> OnCpu(
                choice,
                CpuReason.GpuCheckFailed,
                gpu.name,
            )
            GpuVerdict.Outcome.Slower -> OnCpu(choice, CpuReason.CpuFaster, gpu.name)
            GpuVerdict.Outcome.Crashed -> OnCpu(choice, CpuReason.GpuCrashed, gpu.name)
        }
    }

    private fun check(gpu: GpuDevice): GpuVerdict.Outcome {
        val verdict = GpuVerdict.of(gpu.identity, runs.around { NcnnGpu.check(NcnnNets.INFERENCE_THREADS) })
        preferences.gpuVerdict.set(verdict.encode())
        return verdict.outcome
    }

    private fun settleCrash() {
        if (crashSettled) return
        crashSettled = true
        if (!runs.crashedEarlier()) return
        preferences.gpuVerdict.set(GpuVerdict.Crashed.encode())
        crashUntold = true
    }
}
