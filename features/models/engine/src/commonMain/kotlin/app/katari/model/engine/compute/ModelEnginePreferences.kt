package app.katari.model.engine.compute

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

class ModelEnginePreferences(preferenceStore: PreferenceStore) {
    val computeDevice: Preference<ModelComputeDevice> =
        preferenceStore.getEnum(COMPUTE_DEVICE_KEY, ModelComputeDevice.Automatic)

    /** What Automatic learned about this device's GPU, as [GpuVerdict.encode] writes it; empty before it learned. */
    internal val gpuVerdict: Preference<String> = preferenceStore.getString(Preference.appStateKey(GPU_VERDICT_KEY), "")

    companion object {
        const val COMPUTE_DEVICE_KEY = "model_compute_device"
        private const val GPU_VERDICT_KEY = "model_gpu_verdict"
    }
}
