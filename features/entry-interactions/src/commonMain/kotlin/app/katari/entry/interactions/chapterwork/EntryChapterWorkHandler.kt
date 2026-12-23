package app.katari.entry.interactions.chapterwork

import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/**
 * What one kind of background chapter work brings to the shared queue, contributed into a set so the queue, its worker
 * and its rules serve every kind alike. Setups are encoded by the kind and stay opaque to the queue.
 */
internal interface EntryChapterWorkHandler {
    val kind: EntryChapterWorkKind

    /** The entry types this kind can work on. */
    val types: Set<EntryType>

    val preferences: EntryChapterWorkPreferences

    /** Emits when results were written or deleted. */
    val changes: Flow<Unit>

    /**
     * Whether [entry] has this kind turned off by a setting of its own, such as enhancement while its upscaling is off;
     * its choice about new chapters can't be changed until that setting turns it on.
     */
    fun turnedOff(entry: Entry): Flow<Boolean>

    /** What [entry]'s chapters that state [chapterLanguage] would be worked on with now. */
    suspend fun currentSetup(entry: Entry, chapterLanguage: String?): EntryChapterWorkSetup

    /** Whether work with [setup] sends data over the network, which the Wi-Fi rule holds. */
    suspend fun usesNetwork(setup: String): Boolean

    /** Those of [chapters] that have a result. */
    suspend fun doneChapters(entry: Entry, chapters: List<EntryChapter>): Set<Long>

    /**
     * Works on the downloaded [chapter] with [setup] and stores the result, reporting progress as it goes. Nothing is
     * stored unless it succeeds; cancellation stores nothing either.
     */
    suspend fun process(
        entry: Entry,
        chapter: EntryChapter,
        setup: String,
        onProgress: (EntryChapterWorkProgress) -> Unit,
    ): EntryChapterWorkResult

    /** Deletes what an unfinished [process] of [chapters] kept, now that they are no longer to be worked on. */
    suspend fun discardUnfinished(entry: Entry, chapters: List<EntryChapter>)

    suspend fun deleteResults(entry: Entry, chapters: List<EntryChapter>)
}

internal sealed interface EntryChapterWorkSetup {
    data class Ready(val setup: String) : EntryChapterWorkSetup

    /** The work needs the user to resolve something first, such as downloading a model; [failure] is what they are told. */
    data class NeedsUser(val failure: EntryChapterWorkFailure) : EntryChapterWorkSetup

    /** The series has this work turned off. */
    data object Off : EntryChapterWorkSetup
}
