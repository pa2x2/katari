package app.katari.subtitlesearch.runtime

import app.katari.core.platform.locale.AppLocaleStore
import app.katari.language.api.tag.LanguageTag
import app.katari.subtitlesearch.api.SubtitleSearch
import app.katari.subtitlesearch.api.download.SubtitleDownloadResult
import app.katari.subtitlesearch.api.preference.SubtitleSearchPreferences
import app.katari.subtitlesearch.api.search.FoundSubtitle
import app.katari.subtitlesearch.api.search.SubtitleSearchQuery
import app.katari.subtitlesearch.api.search.SubtitleSearchResult
import app.katari.subtitlesearch.api.service.SubtitleService
import app.katari.subtitlesearch.runtime.language.closestOffered
import app.katari.subtitlesearch.runtime.registry.SubtitleProviderRegistry
import app.katari.subtitlesearch.spi.SubtitleProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale

internal class DefaultSubtitleSearch(
    private val registry: SubtitleProviderRegistry,
    override val preferences: SubtitleSearchPreferences,
    private val appLocale: AppLocaleStore,
) : SubtitleSearch {
    override val services: List<SubtitleService> = registry.providers

    override val searchedServices: Flow<List<SubtitleService>> = combine(
        preferences.findOnline.changes(),
        preferences.turnedOffServices.changes(),
    ) { findOnline, turnedOff -> searched(findOnline, turnedOff) }

    override val offeredLanguages: List<LanguageTag> = registry.providers.flatMap { it.languages }.distinct()

    override val languages: Flow<List<LanguageTag>> = preferences.languages.changes().map { picked ->
        picked.ifEmpty {
            listOfNotNull(appLocale.current?.let { closestOffered(Locale.forLanguageTag(it), offeredLanguages) })
        }
    }

    override suspend fun setLanguages(picked: Set<LanguageTag>) {
        if (picked.isEmpty()) return
        val current = languages.first()
        preferences.languages.set(current.filter { it in picked } + (picked - current.toSet()))
    }

    override suspend fun search(query: SubtitleSearchQuery): List<SubtitleSearchResult> = coroutineScope {
        searchedNow().map { provider -> async { provider.search(query) } }.awaitAll()
    }

    override suspend fun download(subtitle: FoundSubtitle): SubtitleDownloadResult {
        val provider = requireNotNull(registry.find(subtitle.service)) { "No provider ${subtitle.service.value}" }
        return provider.download(subtitle)
    }

    override suspend fun refreshDownloads() = coroutineScope {
        searchedNow().map { provider -> async { provider.refreshDownloads() } }.awaitAll()
        Unit
    }

    private fun searchedNow(): List<SubtitleProvider> =
        searched(preferences.findOnline.get(), preferences.turnedOffServices.get())

    private fun searched(findOnline: Boolean, turnedOff: Set<String>): List<SubtitleProvider> =
        if (findOnline) registry.providers.filterNot { it.id.value in turnedOff } else emptyList()
}
