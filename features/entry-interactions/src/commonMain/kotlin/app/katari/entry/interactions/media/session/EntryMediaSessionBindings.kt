package app.katari.entry.interactions.media.session

import app.katari.entry.interactions.chapterwork.EntryChapterWorkHandler
import app.katari.entry.interactions.chapterwork.ahead.EntryChapterWorkAhead
import app.katari.entry.interactions.download.EntryDownloadLifecycleFeature
import app.katari.entry.interactions.download.EntryDownloadProcessor
import app.katari.entry.interactions.history.EntryHistoryFeature
import app.katari.entry.interactions.media.EntryMediaSessionProcessor
import app.katari.entry.interactions.state.EntryProgressFeature
import app.katari.entry.interactions.state.EntryProgressProcessor
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.repository.EntryRepository

@ContributesTo(AppScope::class)
@BindingContainer
object EntryMediaSessionBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun eventSink(feature: () -> EntryMediaSessionFeature): EntryMediaSessionEventSink =
        EntryMediaSessionEventSink { event ->
            feature().onEvent(event)
        }

    @Provides
    @SingleIn(AppScope::class)
    internal fun feature(
        mediaSessionProcessors: Map<EntryType, EntryMediaSessionProcessor>,
        progressProcessors: Map<EntryType, EntryProgressProcessor>,
        downloadProcessors: Map<EntryType, EntryDownloadProcessor>,
        workHandlers: Set<EntryChapterWorkHandler>,
        incognitoState: EntryMediaSessionIncognitoState,
        entryRepository: () -> EntryRepository,
        progress: () -> EntryProgressFeature,
        downloads: () -> EntryDownloadLifecycleFeature,
        history: () -> EntryHistoryFeature,
        workAhead: () -> EntryChapterWorkAhead,
        settledListeners: () -> Set<EntryMediaSessionSettledListener>,
    ): EntryMediaSessionFeature = DefaultEntryMediaSessionFeature(
        types = EntryMediaSessionTypes(
            mediaSession = mediaSessionProcessors.keys,
            progress = progressProcessors.keys,
            download = downloadProcessors.keys,
            workAhead = workHandlers.flatMapTo(HashSet()) { it.types } intersect downloadProcessors.keys,
        ),
        incognitoState = incognitoState,
        entryRepository = entryRepository,
        progress = progress,
        downloads = downloads,
        history = history,
        workAhead = workAhead,
        settledListeners = settledListeners,
    )
}

/** Features that act when media is put down contribute their listeners; a graph may have none. */
@ContributesTo(AppScope::class)
interface EntryMediaSessionSettledBindings {
    @Multibinds(allowEmpty = true)
    fun settledListeners(): Set<EntryMediaSessionSettledListener>
}
