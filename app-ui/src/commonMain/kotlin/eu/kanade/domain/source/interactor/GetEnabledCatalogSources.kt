package eu.kanade.domain.source.interactor

import eu.kanade.domain.source.language.SourceLanguages
import eu.kanade.domain.source.service.ProfileSourcePreferences
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Pins
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.repository.SourceRepository

class GetEnabledCatalogSources(
    private val repository: SourceRepository,
    private val preferences: SourcePreferences,
    private val profilePreferences: ProfileSourcePreferences? = null,
) {

    fun subscribe(): Flow<List<Source>> {
        return subscribe(preferences)
    }

    fun subscribe(profileId: Long): Flow<List<Source>> {
        return subscribe(profilePreferences?.forProfile(profileId) ?: preferences)
    }

    /** The installed catalogue sources [subscribe] leaves out, with what turned each off. */
    fun subscribeTurnedOff(profileId: Long): Flow<List<TurnedOffSource>> {
        val preferences = profilePreferences?.forProfile(profileId) ?: preferences
        return combine(
            preferences.enabledLanguages.changes(),
            preferences.disabledSources.changes(),
            repository.getSources(),
        ) { enabledLanguages, disabledSources, sources ->
            val languages = SourceLanguages(enabledLanguages)
            sources
                .filter { it.catalogue != null }
                .mapNotNull { source -> turnedOff(source, languages, disabledSources) }
        }
            .distinctUntilChanged()
    }

    private fun subscribe(preferences: SourcePreferences): Flow<List<Source>> {
        return combine(
            preferences.pinnedSources.changes(),
            preferences.enabledLanguages.changes(),
            preferences.disabledSources.changes(),
            preferences.lastUsedSource.changes(),
            repository.getSources(),
        ) { pinnedSourceIds, enabledLanguages, disabledSources, lastUsedSource, sources ->
            val languages = SourceLanguages(enabledLanguages)
            sources
                .filter { it.catalogue != null }
                .filter { turnedOff(it, languages, disabledSources) == null }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .flatMap { source ->
                    val pin = if (source.id.toString() in pinnedSourceIds) {
                        Pins.pinned
                    } else {
                        Pins.unpinned
                    }
                    val isUsedLast = source.id == lastUsedSource
                    val domainSource = source.copy(pin = pin)
                    val toFlatten = mutableListOf(domainSource)
                    if (isUsedLast) {
                        toFlatten.add(domainSource.copy(isUsedLast = true, pin = pin - Pin.Actual))
                    }
                    toFlatten
                }
        }
            .distinctUntilChanged()
    }

    private fun turnedOff(source: Source, languages: SourceLanguages, disabledSources: Set<String>): TurnedOffSource? {
        val sourceOff = source.id.toString() in disabledSources
        val languageOff = source.lang !in languages && source.id != LOCAL_SOURCE_ID
        return if (sourceOff || languageOff) TurnedOffSource(source, sourceOff, languageOff) else null
    }
}

/** A catalogue source left out of the enabled ones: turned off itself ([sourceOff]), with its language, or both. */
data class TurnedOffSource(
    val source: Source,
    val sourceOff: Boolean,
    val languageOff: Boolean,
)
