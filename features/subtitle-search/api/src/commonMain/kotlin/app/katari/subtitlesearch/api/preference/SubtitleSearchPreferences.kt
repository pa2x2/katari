package app.katari.subtitlesearch.api.preference

import app.katari.language.api.preference.getLanguageTags
import app.katari.language.api.tag.LanguageTag
import app.katari.subtitlesearch.api.service.SubtitleServiceId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.minusAssign
import tachiyomi.core.common.preference.plusAssign

/** A profile's online subtitle search. */
class SubtitleSearchPreferences(preferenceStore: PreferenceStore) {
    /** Whether the player offers to find subtitles online at all. */
    val findOnline: Preference<Boolean> = preferenceStore.getBoolean("subtitle_search_find_online", true)

    /** The ids of the services the profile turned off, so a service added later starts on. */
    val turnedOffServices: Preference<Set<String>> = preferenceStore.getStringSet("subtitle_search_turned_off_services")

    /** The languages searched in, in the order results list them; empty before any was picked. */
    val languages: Preference<List<LanguageTag>> = preferenceStore.getLanguageTags("subtitle_search_languages")

    val machineTranslated: Preference<Boolean> =
        preferenceStore.getBoolean("subtitle_search_machine_translated", false)

    /** Whether the profile searches with [service], as a switch over [turnedOffServices]. */
    fun searchesWith(service: SubtitleServiceId): Preference<Boolean> = ServiceSwitch(turnedOffServices, service.value)

    private class ServiceSwitch(private val turnedOff: Preference<Set<String>>, private val id: String) :
        Preference<Boolean> {
        override fun key(): String = turnedOff.key()

        override fun get(): Boolean = id !in turnedOff.get()

        override fun set(value: Boolean) {
            if (value) turnedOff -= id else turnedOff += id
        }

        override fun isSet(): Boolean = id in turnedOff.get()

        override fun delete() {
            turnedOff -= id
        }

        override fun defaultValue(): Boolean = true

        override fun changes(): Flow<Boolean> = turnedOff.changes().map { id !in it }.distinctUntilChanged()

        override fun stateIn(scope: CoroutineScope): StateFlow<Boolean> =
            changes().stateIn(scope, SharingStarted.Eagerly, get())
    }
}
