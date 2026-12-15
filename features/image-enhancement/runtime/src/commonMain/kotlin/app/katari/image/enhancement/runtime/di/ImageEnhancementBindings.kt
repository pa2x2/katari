package app.katari.image.enhancement.runtime.di

import app.katari.core.image.encode.writeLossy
import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.image.enhancement.runtime.cache.EnhancedImageCache
import app.katari.image.enhancement.runtime.feature.DefaultImageEnhancementFeature
import app.katari.image.enhancement.runtime.registry.ImageEnhancementRegistry
import app.katari.image.enhancement.spi.contribution.ImageEnhancementProviderContribution
import app.katari.model.artifacts.api.ModelArtifactStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import java.io.ByteArrayOutputStream
import java.io.File

@ContributesTo(AppScope::class)
interface ImageEnhancementProviderMultibindings {
    /** Providers come from provider modules, and a build may include none. */
    @Multibinds(allowEmpty = true)
    fun imageEnhancementProviders(): Set<ImageEnhancementProviderContribution>
}

@ContributesTo(AppScope::class)
@BindingContainer
object ImageEnhancementBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun feature(
        directories: AppPrivateDirectories,
        providers: Set<ImageEnhancementProviderContribution>,
        modelStore: ModelArtifactStore,
    ): ImageEnhancementFeature = DefaultImageEnhancementFeature(
        registry = ImageEnhancementRegistry(providers.toList()),
        modelStore = modelStore,
        cache = EnhancedImageCache(
            directory = { File(directories.cache, CACHE_DIRECTORY) },
            maximumBytes = CACHE_MAXIMUM_BYTES,
        ),
        ioDispatcher = Dispatchers.IO,
        inferenceDispatcher = Dispatchers.Default,
        encodeBand = { width, height, argb ->
            ByteArrayOutputStream().also { writeLossy(width, height, argb, KEPT_QUALITY, it) }.toByteArray()
        },
    )
}

private const val CACHE_DIRECTORY = "image-enhancement"

/** A manga page enhanced ×2 takes 100–200 KB, so this keeps the chapters around the one being read and more. */
private const val CACHE_MAXIMUM_BYTES = 512L * 1024 * 1024

// Measured on ×2 pages: a tenth of the PNG's size, at about 40 dB against it
private const val KEPT_QUALITY = 90
