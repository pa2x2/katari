package app.katari.enhancement.runtime.di

import app.katari.core.image.encode.writeLossy
import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.ImageEnhancementFeature
import app.katari.enhancement.api.VideoEnhancementFeature
import app.katari.enhancement.runtime.cache.EnhancedImageCache
import app.katari.enhancement.runtime.catalog.DefaultEnhancementCatalog
import app.katari.enhancement.runtime.feature.DefaultImageEnhancementFeature
import app.katari.enhancement.runtime.registry.EnhancementRegistry
import app.katari.enhancement.runtime.video.DefaultVideoEnhancementFeature
import app.katari.enhancement.spi.contribution.EnhancementProviderContribution
import app.katari.enhancement.spi.contribution.EnhancementProviderSource
import app.katari.model.artifacts.api.ModelArtifactStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.io.ByteArrayOutputStream
import java.io.File

@ContributesTo(AppScope::class)
interface EnhancementProviderMultibindings {
    /** Providers come from provider modules, and a build may include none. */
    @Multibinds(allowEmpty = true)
    fun enhancementProviders(): Set<EnhancementProviderSource>
}

@ContributesTo(AppScope::class)
@BindingContainer
object EnhancementBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun defaultCatalog(
        providers: Set<EnhancementProviderSource>,
        @AppCoroutineScope scope: CoroutineScope,
    ): DefaultEnhancementCatalog = DefaultEnhancementCatalog(
        registries(
            providers.map {
                it.contribution
            },
            scope,
        ),
        scope,
    )

    @Provides
    internal fun catalog(catalog: DefaultEnhancementCatalog): EnhancementCatalog = catalog

    @Provides
    @SingleIn(AppScope::class)
    internal fun videoFeature(
        directories: AppPrivateDirectories,
        catalog: DefaultEnhancementCatalog,
        modelStore: ModelArtifactStore,
    ): VideoEnhancementFeature = DefaultVideoEnhancementFeature(
        catalog = catalog,
        modelStore = modelStore,
        directory = { File(directories.cache.toFile(), VIDEO_SHADERS_DIRECTORY) },
        ioDispatcher = Dispatchers.IO,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun feature(
        directories: AppPrivateDirectories,
        catalog: DefaultEnhancementCatalog,
        modelStore: ModelArtifactStore,
    ): ImageEnhancementFeature = DefaultImageEnhancementFeature(
        catalog = catalog.registries,
        modelStore = modelStore,
        cache = EnhancedImageCache(
            directory = { File(directories.cache.toFile(), CACHE_DIRECTORY) },
            maximumBytes = CACHE_MAXIMUM_BYTES,
        ),
        ioDispatcher = Dispatchers.IO,
        inferenceDispatcher = Dispatchers.Default,
        encodeBand = { width, height, argb ->
            ByteArrayOutputStream().also { writeLossy(width, height, argb, KEPT_QUALITY, it) }.toByteArray()
        },
    )
}

/** The providers' contributions as they are now, read again whenever one changes. */
private fun registries(
    contributions: List<StateFlow<EnhancementProviderContribution>>,
    scope: CoroutineScope,
): StateFlow<EnhancementRegistry> {
    val now = EnhancementRegistry(contributions.map { it.value })
    if (contributions.isEmpty()) return MutableStateFlow(now)
    return combine(contributions) { EnhancementRegistry(it.toList()) }.stateIn(scope, SharingStarted.Eagerly, now)
}

private const val CACHE_DIRECTORY = "image-enhancement"

private const val VIDEO_SHADERS_DIRECTORY = "video-shaders"

/** A manga page enhanced ×2 takes 100–200 KB, so this keeps the chapters around the one being read and more. */
private const val CACHE_MAXIMUM_BYTES = 512L * 1024 * 1024

// Measured on ×2 pages: a tenth of the PNG's size, at about 40 dB against it
private const val KEPT_QUALITY = 90
