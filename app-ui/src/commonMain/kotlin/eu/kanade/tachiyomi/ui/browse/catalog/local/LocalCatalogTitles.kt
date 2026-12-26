package eu.kanade.tachiyomi.ui.browse.catalog.local

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.GlobalSourcePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.domain.entry.model.Entry
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.server.LocalTitlePlaces
import kotlin.time.Clock

/** What Local source's list shows while the sync server has titles too. */
@Inject
class LocalCatalogTitles(private val places: LocalTitlePlaces, private val preferences: GlobalSourcePreferences) {
    private val chosen = MutableStateFlow(LocalTitlesShown.ALL)

    /** Null while the server has no titles, which leaves nothing to choose between. */
    val shown: Flow<LocalTitlesShown?> = combine(places.changes, chosen) { titles, shown ->
        shown.takeIf { titles.isNotEmpty() }
    }.distinctUntilChanged()

    /** Emits when a title the list may still show was deleted from the server and from this device. */
    val gone: Flow<Unit> get() = places.gone

    fun show(shown: LocalTitlesShown) {
        chosen.value = shown
    }

    fun shows(entry: Entry, shown: LocalTitlesShown): Boolean =
        shown.includes(places.titles[LocalTitleKey(entry.type, entry.url)])

    /** The titles the server has now were seen, so only later ones are marked as new. */
    fun markSeen() = preferences.localTitlesSeenAt.set(Clock.System.now().toEpochMilliseconds())
}
