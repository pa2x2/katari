package app.katari.image.enhancement.runtime.feature

import app.katari.core.image.encode.writePng
import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.image.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.image.enhancement.api.preparation.ImageEnhancementRequirement
import app.katari.image.enhancement.api.preparation.ReadyImageEnhancement
import app.katari.image.enhancement.api.preset.ImageColouring
import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider
import app.katari.image.enhancement.api.request.ImageEnhancementRequest
import app.katari.image.enhancement.api.result.ImageEnhancementExecution
import app.katari.image.enhancement.api.step.ImageEnhancementStepId
import app.katari.image.enhancement.runtime.cache.EnhancedImageCache
import app.katari.image.enhancement.runtime.cache.EnhancementCacheKey
import app.katari.image.enhancement.runtime.colouring.colouring
import app.katari.image.enhancement.runtime.registry.ImageEnhancementRegistry
import app.katari.image.enhancement.runtime.tiling.StepChain
import app.katari.image.enhancement.runtime.tiling.bands
import app.katari.image.enhancement.runtime.tiling.paste
import app.katari.image.enhancement.runtime.tiling.tiles
import app.katari.image.enhancement.runtime.tiling.toGrey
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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.time.TimeSource

/**
 * Serves enhanced images from the cache and otherwise enhances one image at a time: model inference saturates the
 * processor and holds large buffers, so concurrent runs would only compete.
 */
internal class DefaultImageEnhancementFeature(
    private val registry: ImageEnhancementRegistry,
    private val modelStore: ModelArtifactStore,
    private val cache: EnhancedImageCache,
    private val ioDispatcher: CoroutineDispatcher,
    private val inferenceDispatcher: CoroutineDispatcher,
) : ImageEnhancementFeature {
    private val turn = Mutex()

    override val providers: List<KnownImageEnhancementProvider> get() = registry.providers

    override val presets: List<ImageEnhancementPreset> get() = registry.presets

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

    override suspend fun enhance(ready: ReadyImageEnhancement): ImageEnhancementExecution {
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
            cached(key, image) ?: turn.withLock {
                cached(key, image) ?: run(key, image, colouring, StepChain(chain), InstalledModelArtifacts(installed))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            ImageEnhancementExecution.Failed(error.message)
        }
    }

    private suspend fun cached(key: EnhancementCacheKey, image: ModelImage): ImageEnhancementExecution.Success? =
        withContext(ioDispatcher) { cache.read(key, image.key) }
            ?.let { ImageEnhancementExecution.Success(it, took = null) }

    private suspend fun run(
        key: EnhancementCacheKey,
        image: ModelImage,
        colouring: ImageColouring,
        chain: StepChain,
        models: InstalledModelArtifacts,
    ): ImageEnhancementExecution {
        val started = TimeSource.Monotonic.markNow()
        val scale = chain.scale
        val bands = withContext(inferenceDispatcher) {
            bands(image.size, scale).map { band ->
                val width = band.width * scale
                val pixels = IntArray(width * band.height * scale)
                band.tiles().forEach { tile ->
                    // A tile's inference can't be interrupted, so a page that is no longer wanted stops between tiles
                    ensureActive()
                    val enhanced = chain.enhance(image.decodeWithMargin(tile, chain.margin), models)
                    pixels.paste(width, enhanced, (tile.left - band.left) * scale, (tile.top - band.top) * scale)
                }
                if (colouring == ImageColouring.Grey) pixels.toGrey()
                val png = ByteArrayOutputStream().also { writePng(width, band.height * scale, pixels, it) }
                band.top * scale until band.bottom * scale to png.toByteArray()
            }
        }
        val took = started.elapsedNow()
        val stored = withContext(ioDispatcher) {
            val written = cache.write(key, image.size.width * scale, image.size.height * scale, scale, bands)
            if (written) cache.read(key, image.key) else null
        }
        return stored?.let { ImageEnhancementExecution.Success(it, took) }
            ?: ImageEnhancementExecution.Failed("The enhanced image could not be stored")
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
