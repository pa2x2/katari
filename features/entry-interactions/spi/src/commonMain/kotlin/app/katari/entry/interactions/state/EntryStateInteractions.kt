package app.katari.entry.interactions.state

import app.katari.entry.interactions.media.EntryPlaybackPreferencesSnapshot
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState

interface EntryConsumptionInteraction {
    suspend fun setConsumed(
        entry: Entry,
        chapters: List<EntryChapter>,
        consumed: Boolean,
    ): List<EntryChapter>

    fun hasPlace(entry: Entry, progress: EntryProgressState): Boolean
}

interface EntryBookmarkInteraction {
    suspend fun setBookmarked(entry: Entry, chapters: List<EntryChapter>, bookmarked: Boolean)
}

interface EntryProgressInteraction {
    suspend fun snapshot(entry: Entry): EntryProgressSnapshot

    suspend fun restore(entry: Entry, snapshot: EntryProgressSnapshot)

    suspend fun copy(
        sourceEntry: Entry,
        targetEntry: Entry,
        resourceMappings: List<EntryProgressResourceMapping>,
    )

    suspend fun prepareMigration(
        sourceEntry: Entry,
        targetEntry: Entry,
        resourceMappings: List<EntryProgressResourceMapping>,
    ): EntryProgressSnapshot
}

interface EntryPlaybackPreferencesInteraction {
    suspend fun snapshot(entry: Entry): EntryPlaybackPreferencesSnapshot?
    suspend fun restore(entry: Entry, snapshot: EntryPlaybackPreferencesSnapshot)
    suspend fun copy(sourceEntry: Entry, targetEntry: Entry): Boolean
}
