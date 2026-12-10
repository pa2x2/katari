package app.katari.subtitlesearch.runtime.registry

import app.katari.subtitlesearch.api.service.SubtitleServiceId
import app.katari.subtitlesearch.spi.SubtitleProvider
import app.katari.subtitlesearch.spi.SubtitleProviderContribution

/** The providers this build has, in their contributions' order. */
internal class SubtitleProviderRegistry(contributions: Set<SubtitleProviderContribution>) {
    val providers: List<SubtitleProvider> = contributions
        .sortedWith(compareBy(SubtitleProviderContribution::order, { it.provider.id.value }))
        .map(SubtitleProviderContribution::provider)

    private val byId = providers.associateBy(SubtitleProvider::id)

    init {
        require(byId.size == providers.size) { "Duplicate subtitle providers: ${providers.map { it.id.value }}" }
    }

    fun find(id: SubtitleServiceId): SubtitleProvider? = byId[id]
}
