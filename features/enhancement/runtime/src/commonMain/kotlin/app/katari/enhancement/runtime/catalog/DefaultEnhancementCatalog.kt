package app.katari.enhancement.runtime.catalog

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.enhancement.api.provider.EnhancementDisclosure
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.provider.runs
import app.katari.enhancement.api.server.ImageEnhancementServer
import app.katari.enhancement.api.server.ImageEnhancementServerUpscaler
import app.katari.enhancement.runtime.registry.EnhancementRegistry
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class DefaultEnhancementCatalog(
    val registries: StateFlow<EnhancementRegistry>,
    scope: CoroutineScope,
) : EnhancementCatalog {
    val registry: EnhancementRegistry get() = registries.value

    override val providers: List<KnownEnhancementProvider> get() = registry.providers

    override val presets: StateFlow<List<EnhancementPreset>> =
        registries.map { it.presets }.stateIn(scope, SharingStarted.Eagerly, registry.presets)

    @OptIn(ExperimentalCoroutinesApi::class)
    override val servers: Flow<List<ImageEnhancementServer>> = registries.flatMapLatest { registry ->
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

    override suspend fun openServerSetup(provider: EnhancementProviderId) {
        registry.servers.firstOrNull { (known, _) -> known.id == provider }?.second?.open()
    }

    override suspend fun acknowledge(disclosure: EnhancementDisclosure) {
        registry.servers.firstOrNull { (known, _) -> known.id == disclosure.provider }?.second?.acknowledge()
    }

    override fun serverUpscaler(preset: EnhancementPresetId): ImageEnhancementServerUpscaler? =
        registry.servers.firstNotNullOfOrNull { (provider, setup) ->
            setup.upscalerName(preset)?.let { ImageEnhancementServerUpscaler(provider, it) }
        }

    override suspend fun refreshServers() = coroutineScope {
        registry.servers.forEach { (_, setup) -> launch { setup.refresh() } }
    }

    override fun models(preset: EnhancementPresetId): List<ModelArtifactDescriptor> {
        val known = registry.preset(preset) ?: return emptyList()
        return when (val work = known.work) {
            is ImageSteps -> work.all.flatMap { registry.step(it)?.models.orEmpty() }.distinct()
            is PlayerShaders -> if (runs(known)) work.models else emptyList()
        }
    }
}
