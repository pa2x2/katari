package app.katari.image.enhancement.runtime.feature

import app.katari.core.common.concurrency.WorkTurns
import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.image.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.image.enhancement.api.preparation.ImageEnhancementRequirement
import app.katari.image.enhancement.api.preparation.ReadyImageEnhancement
import app.katari.image.enhancement.api.preset.ImageColouring
import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.ImageEnhancementDisclosure
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider
import app.katari.image.enhancement.api.request.ImageEnhancementRequest
import app.katari.image.enhancement.api.result.EnhancedImage
import app.katari.image.enhancement.api.result.ImageEnhancementExecution
import app.katari.image.enhancement.api.result.KeptEnhancedImages
import app.katari.image.enhancement.api.server.ImageEnhancementServer
import app.katari.image.enhancement.api.server.ImageEnhancementServerUpscaler
import app.katari.image.enhancement.api.step.ImageEnhancementStepId
import app.katari.image.enhancement.runtime.cache.EnhancedImageCache
import app.katari.image.enhancement.runtime.cache.EnhancementCacheKey
import app.katari.image.enhancement.runtime.colouring.colouring
import app.katari.image.enhancement.runtime.registry.ImageEnhancementRegistry
import app.katari.image.enhancement.runtime.stored.StoredEnhancedImageFormat
import app.katari.image.enhancement.runtime.tiling.StepChain
import app.katari.image.enhancement.runtime.tiling.bands
import app.katari.image.enhancement.runtime.tiling.paste
import app.katari.image.enhancement.runtime.tiling.tiles
import app.katari.image.enhancement.runtime.tiling.toGrey
import app.katari.image.enhancement.spi.server.ImageEnhancementServerUnreachable
import app.katari.image.enhancement.spi.step.ImageEnhancementStep
import app.katari.image.enhancement.spi.step.ImageEnhancementStepAvailability
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.InstalledModelArtifact
import app.katari.model.artifacts.api.state.InstalledModelArtifacts
import app.katari.model.image.ArgbPixels
import app.katari.model.image.ImageRect
import app.katari.model.image.ModelImage
import app.katari.model.image.extended
import app.katari.model.image.readPixels
import app.katari.model.image.release
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * Serves enhanced images from where they were kept or from the cache, and otherwise enhances one image at a time, by
 * [WorkTurns]: an image on screen goes before the others waiting. [encodeBand] encodes the opaque pixels of a band of
 * rows into what is kept.
 */
internal class DefaultImageEnhancementFeature(
    private val catalog: StateFlow<ImageEnhancementRegistry>,
    scope: CoroutineScope,
    private val modelStore: ModelArtifactStore,
    private val cache: EnhancedImageCache,
    private val ioDispatcher: CoroutineDispatcher,
    private val inferenceDispatcher: CoroutineDispatcher,
    private val encodeBand: (width: Int, height: Int, argb: IntArray) -> ByteArray,
) : ImageEnhancementFeature {
    private val turns = WorkTurns()

    private val registry: ImageEnhancementRegistry get() = catalog.value

    override val providers: List<KnownImageEnhancementProvider> get() = registry.providers

    override val presets: StateFlow<List<ImageEnhancementPreset>> =
        catalog.map { it.presets }.stateIn(scope, SharingStarted.Eagerly, registry.presets)

    @OptIn(ExperimentalCoroutinesApi::class)
    override val servers: Flow<List<ImageEnhancementServer>> = catalog.flatMapLatest { registry ->
        if (registry.servers.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(
                registry.servers.map { (provider, setup) ->
                    setup.connection.map { ImageEnhancementServer(provider, it) }
                },
            ) { it.toList() }
        }
    }

    override suspend fun openServerSetup(provider: ImageEnhancementProviderId) {
        registry.servers.firstOrNull { (known, _) -> known.id == provider }?.second?.open()
    }

    override suspend fun acknowledge(disclosure: ImageEnhancementDisclosure) {
        registry.servers.firstOrNull { (known, _) -> known.id == disclosure.provider }?.second?.acknowledge()
    }

    override fun serverUpscaler(preset: ImageEnhancementPresetId): ImageEnhancementServerUpscaler? =
        registry.servers.firstNotNullOfOrNull { (provider, setup) ->
            setup.upscalerName(preset)?.let { ImageEnhancementServerUpscaler(provider, it) }
        }

    override suspend fun refreshServers() = coroutineScope {
        registry.servers.forEach { (_, setup) -> launch { setup.refresh() } }
    }

    override fun models(preset: ImageEnhancementPresetId): List<ModelArtifactDescriptor> {
        val known = registry.preset(preset) ?: return emptyList()
        return (known.greySteps + known.colourSteps).distinct()
            .flatMap { registry.step(it)?.models.orEmpty() }
            .distinct()
    }

    override suspend fun prepare(request: ImageEnhancementRequest): ImageEnhancementPreparation {
        val preset = registry.preset(request.preset)
            ?: return ImageEnhancementPreparation.PresetUnavailable(request.preset)
        val shown = request.shownSize
        if (shown != null && request.image.size.width >= shown.width && request.image.size.height >= shown.height) {
            return ImageEnhancementPreparation.NotNeeded
        }
        val steps = (preset.greySteps + preset.colourSteps).distinct().associateWith { id ->
            registry.step(id) ?: return ImageEnhancementPreparation.PresetUnavailable(preset.id)
        }
        steps.values.forEach { step -> requirement(step)?.let { return it } }
        val missing = steps.values.flatMap { it.models }.distinct().filter { modelStore.installed(it) == null }
        if (missing.isNotEmpty()) return ImageEnhancementPreparation.ModelsRequired(preset, missing)
        return ImageEnhancementPreparation.Ready(PreparedEnhancement(request, preset, steps), preset)
    }

    private suspend fun requirement(step: ImageEnhancementStep): ImageEnhancementRequirement? =
        when (val availability = step.inspectDevice()) {
            ImageEnhancementStepAvailability.Available -> null
            is ImageEnhancementStepAvailability.Unavailable ->
                ImageEnhancementPreparation.StepUnavailable(step.catalogEntry.id, availability.reason)
            is ImageEnhancementStepAvailability.ConfigurationRequired ->
                ImageEnhancementPreparation.ConfigurationRequired(step.catalogEntry.provider, availability.reason)
            is ImageEnhancementStepAvailability.DisclosureRequired ->
                ImageEnhancementPreparation.DisclosureRequired(availability.disclosure)
        }

    override suspend fun enhance(
        ready: ReadyImageEnhancement,
        kept: KeptEnhancedImages?,
        onScreen: () -> Boolean,
    ): ImageEnhancementExecution =
        withRun(ready) { key, image, run ->
            stored(key, image, kept) ?: turns.withTurn(onScreen) {
                stored(key, image, kept) ?: run(this).let { (bands, took) ->
                    val written = withContext(ioDispatcher) { cache.write(key, bands::writeTo) }
                    succeeded(took) { if (written) cache.read(key, image.key) else null }
                }
            }
        }

    override suspend fun keep(ready: ReadyImageEnhancement, kept: KeptEnhancedImages): ImageEnhancementExecution =
        withRun(ready) { key, image, run ->
            keptImage(key, image, kept) ?: turns.withTurn(onScreen = { false }) {
                keptImage(key, image, kept) ?: fromCache(key, image, kept) ?: run(this).let { (bands, took) ->
                    succeeded(took) {
                        kept.write(key.digest, bands::writeTo)
                        keptImage(key, image, kept)?.image
                    }
                }
            }
        }

    /**
     * Resolves the run [ready] stands for and hands its key, its image and a way to enhance it in a turn to [block],
     * which decides where the result is read from and kept.
     */
    private suspend fun withRun(
        ready: ReadyImageEnhancement,
        block: suspend (EnhancementCacheKey, ModelImage, suspend (WorkTurns.Turn) -> Pair<EnhancedBands, Duration>) ->
        ImageEnhancementExecution,
    ): ImageEnhancementExecution {
        val prepared = ready as? PreparedEnhancement
            ?: return ImageEnhancementExecution.Failed("Enhancement was not prepared by this feature")
        val installed = mutableListOf<InstalledModelArtifact>()
        prepared.steps.values.flatMap { it.models }.distinct().forEach { model ->
            installed += modelStore.installed(model)
                ?: return ImageEnhancementExecution.PreparationChanged(prepare(prepared.request))
        }
        val image = prepared.request.image
        return try {
            val colouring = withContext(inferenceDispatcher) { image.colouring() }
            val chain = prepared.preset.steps(colouring).map(prepared.steps::getValue)
            val key = cacheKey(image, prepared.preset, colouring, chain, installed)
            block(key, image) { turn ->
                run(turn, image, colouring, StepChain(chain), InstalledModelArtifacts(installed))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: ImageEnhancementServerUnreachable) {
            ImageEnhancementExecution.Unreachable(prepared.preset.provider)
        } catch (error: Exception) {
            ImageEnhancementExecution.Failed(error.message)
        }
    }

    private suspend fun stored(
        key: EnhancementCacheKey,
        image: ModelImage,
        kept: KeptEnhancedImages?,
    ): ImageEnhancementExecution.Success? = kept?.let { keptImage(key, image, it) } ?: withContext(ioDispatcher) {
        cache.read(key, image.key)
    }?.let { ImageEnhancementExecution.Success(it, took = null) }

    private suspend fun keptImage(
        key: EnhancementCacheKey,
        image: ModelImage,
        kept: KeptEnhancedImages,
    ): ImageEnhancementExecution.Success? = withContext(ioDispatcher) {
        StoredEnhancedImageFormat.read(image.key) { kept.open(key.digest) }
    }?.let { ImageEnhancementExecution.Success(it, took = null) }

    /** Copies the image from the shared cache into [kept], when the cache has it. */
    private suspend fun fromCache(
        key: EnhancementCacheKey,
        image: ModelImage,
        kept: KeptEnhancedImages,
    ): ImageEnhancementExecution.Success? {
        val copied = withContext(ioDispatcher) {
            cache.open(key)?.use { input -> kept.write(key.digest) { input.copyTo(it) } } != null
        }
        return if (copied) keptImage(key, image, kept) else null
    }

    private suspend fun succeeded(took: Duration, read: suspend () -> EnhancedImage?): ImageEnhancementExecution =
        withContext(ioDispatcher) { read() }?.let { ImageEnhancementExecution.Success(it, took) }
            ?: ImageEnhancementExecution.Failed("The enhanced image could not be stored")

    private suspend fun run(
        turn: WorkTurns.Turn,
        image: ModelImage,
        colouring: ImageColouring,
        chain: StepChain,
        models: InstalledModelArtifacts,
    ): Pair<EnhancedBands, Duration> {
        val started = TimeSource.Monotonic.markNow()
        val scale = chain.scale
        val bands = withContext(inferenceDispatcher) {
            bands(image.size, scale).map { band ->
                val width = band.width * scale
                val pixels = IntArray(width * band.height * scale)
                band.tiles(scale).forEach { tile ->
                    // A tile's inference can't be interrupted, so a page that is no longer wanted stops between tiles,
                    // and one off screen lets one on screen go first
                    ensureActive()
                    turn.yieldToScreen()
                    val enhanced = chain.enhance(image.decodeWithMargin(tile, chain.margin), models)
                    pixels.paste(width, enhanced, (tile.left - band.left) * scale, (tile.top - band.top) * scale)
                }
                if (colouring == ImageColouring.Grey) pixels.toGrey()
                band.top * scale until band.bottom * scale to encodeBand(width, band.height * scale, pixels)
            }
        }
        return EnhancedBands(image.size.width * scale, image.size.height * scale, scale, bands) to started.elapsedNow()
    }

    private fun cacheKey(
        image: ModelImage,
        preset: ImageEnhancementPreset,
        colouring: ImageColouring,
        chain: List<ImageEnhancementStep>,
        installed: List<InstalledModelArtifact>,
    ) = EnhancementCacheKey(
        buildList {
            add(CACHE_FORMAT)
            add(image.key.value)
            add(preset.id.value)
            add(colouring.name)
            chain.forEach { add("${it.catalogEntry.id.value}#${it.processingRevision}") }
            installed.sortedBy { it.descriptor.id.value }.forEach { model ->
                add("${model.descriptor.id.value}@${model.descriptor.revision}")
            }
        },
    )

    /** A run's result before it is kept: [bands] of encoded rows of the [width] by [height] image. */
    private class EnhancedBands(
        val width: Int,
        val height: Int,
        val scale: Int,
        val bands: List<Pair<IntRange, ByteArray>>,
    ) {
        fun writeTo(output: OutputStream) = StoredEnhancedImageFormat.write(output, width, height, scale, bands)
    }

    private class PreparedEnhancement(
        val request: ImageEnhancementRequest,
        val preset: ImageEnhancementPreset,
        val steps: Map<ImageEnhancementStepId, ImageEnhancementStep>,
    ) : ReadyImageEnhancement

    private companion object {
        /** Bump when the runtime's own processing changes in a way that invalidates stored results. */
        const val CACHE_FORMAT = "image-enhancement-1"
    }
}

/** [tile] with [margin] pixels around it, the image's edge pixels repeated where the margin runs past the image. */
private suspend fun ModelImage.decodeWithMargin(tile: ImageRect, margin: Int): ArgbPixels {
    val region = ImageRect(
        maxOf(tile.left - margin, 0),
        maxOf(tile.top - margin, 0),
        minOf(tile.right + margin, size.width),
        minOf(tile.bottom + margin, size.height),
    )
    val bitmap = decodeRegion(region, sampleSize = 1)
    val pixels = try {
        bitmap.readPixels()
    } finally {
        bitmap.release()
    }
    return pixels.extended(
        left = region.left - (tile.left - margin),
        top = region.top - (tile.top - margin),
        right = tile.right + margin - region.right,
        bottom = tile.bottom + margin - region.bottom,
    )
}
