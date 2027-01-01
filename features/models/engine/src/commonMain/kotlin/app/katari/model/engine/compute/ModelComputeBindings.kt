package app.katari.model.engine.compute

import app.katari.core.metro.BasePreferenceStore
import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.model.engine.gpu.GpuRuns
import app.katari.model.engine.gpu.ProcessEndings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.PreferenceStore
import java.io.File

@ContributesTo(AppScope::class)
@BindingContainer
object ModelComputeBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun preferences(@BasePreferenceStore store: PreferenceStore): ModelEnginePreferences = ModelEnginePreferences(store)

    @Provides
    @SingleIn(AppScope::class)
    fun policy(
        preferences: ModelEnginePreferences,
        directories: AppPrivateDirectories,
        endings: ProcessEndings,
    ): ModelComputePolicy = ModelComputePolicy(
        preferences,
        GpuRuns(File(directories.noBackupFiles.toFile(), GPU_RUN_MARKER), endings),
    )

    private const val GPU_RUN_MARKER = "ncnn-gpu-run"
}
