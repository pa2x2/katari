package eu.kanade.tachiyomi.ui.video.player.picture

import app.katari.core.image.draw.VideoShader
import app.katari.core.image.draw.sharpeningVideoShader
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.VideoEnhancementFeature
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.enhancement.api.provider.runs
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.enhancement.ui.preset.observePresetStatus
import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.interactions.settings.PictureEnhancementBindings
import app.katari.entry.interactions.settings.bind
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import app.katari.model.artifacts.api.observe
import app.katari.model.artifacts.api.state.ModelArtifactState
import app.katari.video.engine.spi.player.PictureShader
import app.katari.video.engine.spi.player.VideoPlayer
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.core.common.storage.StorageFileResolver

/**
 * A series' video enhancement in the player: its settings, where its upscaling stands, and what runs it as the episode
 * plays: the upscaling preset's shaders, then the scaling filter and sharpening. A preset whose models are still
 * downloading plays without upscaling until they arrive (D024). A series whose model isn't on this device adds it from
 * [files] through [userUpscalers]. An upscaling that keeps dropping frames here offers its provider's lighter one
 * (D025).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Inject
internal class VideoPictureEnhancement(
    private val binder: ViewerSettingBinder,
    private val preferences: AnimePlayerPreferences,
    private val devicePreferences: AnimePlayerDevicePreferences,
    val catalog: EnhancementCatalog,
    val userUpscalers: UserUpscalers,
    val files: StorageFileResolver,
    private val store: ModelArtifactStore,
    private val feature: VideoEnhancementFeature,
) {
    /** The series [entryId]'s settings, loaded with its own values. */
    suspend fun settings(entryId: Long): PictureEnhancementBindings =
        binder.initializeEntry(entryId).bind(preferences.pictureEnhancement)

    fun status(settings: PictureEnhancementBindings): Flow<EnhancementPresetStatus> =
        settings.preset.state.map { it.effectiveValue }.distinctUntilChanged()
            .flatMapLatest { catalog.observePresetStatus(store, userUpscalers, it) }

    fun download(approvals: List<ModelArtifactDownloadApproval>) = approvals.forEach(store::download)

    /** Keeps [player]'s shaders following [settings] until cancelled. */
    suspend fun run(settings: PictureEnhancementBindings, player: VideoPlayer) {
        if (!player.capabilities.pictureShaders) return
        combine(
            settings.preset.state.map { it.effectiveValue }.distinctUntilChanged().withModelsHere(),
            settings.scaling.state.map { it.effectiveValue },
            settings.sharpening.state.map { it.effectiveValue },
        ) { upscaling, scaling, sharpening ->
            Shaders(upscaling, listOfNotNull(scaling.videoShader, sharpeningVideoShader(sharpening / PERCENT)))
        }
            .distinctUntilChanged()
            .collectLatest { shaders ->
                val upscaling = feature.shaderFiles(shaders.upscaling.preset).map(::PictureShader)
                val after = shaders.after.map { PictureShader(feature.shaderFile(it.text), it.parameters) }
                player.setPictureShaders(upscaling + after)
            }
    }

    /**
     * Hands [onDropping] the series' upscaling and its provider's lighter preset once [player] keeps dropping frames
     * under it, when the lighter one runs here and the player hasn't said so for this upscaling on this device yet.
     * Holds until cancelled.
     */
    suspend fun offerLighter(
        settings: PictureEnhancementBindings,
        player: VideoPlayer,
        onDropping: (LighterUpscaling) -> Unit,
    ) {
        if (!player.capabilities.pictureShaders) return
        settings.preset.state.map { it.effectiveValue }.distinctUntilChanged().withModelsHere()
            .distinctUntilChanged()
            .collectLatest { upscaling ->
                if (!upscaling.modelsHere || upscaling.preset in devicePreferences.frameDropsShown.get()) {
                    return@collectLatest
                }
                val presets = catalog.presets.value
                val dropping = presets.firstOrNull { it.id.value == upscaling.preset } ?: return@collectLatest
                val lighter = (dropping.work as? PlayerShaders)?.lighter
                    ?.let { id -> presets.firstOrNull { it.id == id && catalog.runs(it) } }
                    ?: return@collectLatest
                player.awaitSteadyFrameDrops()
                devicePreferences.frameDropsShown += upscaling.preset
                onDropping(LighterUpscaling(dropping, lighter))
            }
    }

    // A download finishing while the episode plays brings its upscaling in then
    private fun Flow<String>.withModelsHere(): Flow<Upscaling> = flatMapLatest { preset ->
        val models = runCatching { EnhancementPresetId(preset) }.getOrNull()?.let(catalog::models).orEmpty()
        store.observe(models).map { states ->
            Upscaling(preset, states.values.all { it is ModelArtifactState.Installed })
        }
    }

    data class LighterUpscaling(val dropping: EnhancementPreset, val lighter: EnhancementPreset)

    private data class Upscaling(val preset: String, val modelsHere: Boolean)

    private data class Shaders(val upscaling: Upscaling, val after: List<VideoShader>)

    private companion object {
        const val PERCENT = 100f
    }
}
