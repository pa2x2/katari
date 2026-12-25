package eu.kanade.tachiyomi.ui.reader.model

import app.katari.entry.interactions.runtime.usage.SourceWait
import app.katari.entry.interactions.source.EntrySignInPage
import eu.kanade.domain.chapter.model.toDbChapter
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.ui.reader.loader.PageLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import kotlin.time.TimeSource

internal data class ReaderChapter(
    val chapter: Chapter,
    val manga: Entry? = null,
    /** Null when the chapter is in none of its entry's groups, or the entry has none. */
    val group: ReaderChapterGroup? = null,
    /** The clock its and its pages' waits on the source run on: the reader session's opening time, when it has one. */
    val openingTime: TimeSource,
    /** The chapters locked at their source between this one and the next the reader opens, which it skips. */
    var lockedAfter: List<EntryChapter> = emptyList(),
    /** Null when its source doesn't say. */
    val language: String? = null,
    /** Set while the series' chapters are in several languages, so each says its own. */
    val showsLanguage: Boolean = false,
) {

    val shownLanguage: String?
        get() = language.takeIf { showsLanguage }

    val stateFlow = MutableStateFlow<State>(State.Wait)
    var state: State
        get() = stateFlow.value
        set(value) {
            stateFlow.value = value
        }

    private val readState = MutableStateFlow(chapter.read)
    val read: StateFlow<Boolean> = readState.asStateFlow()

    fun markRead() {
        chapter.read = true
        readState.value = true
    }

    val pages: List<ReaderPage>?
        get() = (state as? State.Loaded)?.pages

    var pageLoader: PageLoader? = null

    /** The time spent asking the source for the chapter's page list. */
    val pageListWait = SourceWait(openingTime)

    /** The page the chapter opens at. */
    var requestedPage: Int = 0

    /** Its place as last saved, a page index: 0 when it has none or is finished. */
    var savedPage: Int = 0

    var firstPagesPreloaded: Boolean = false

    private var references = 0

    constructor(
        chapter: tachiyomi.domain.chapter.model.Chapter,
        manga: Entry? = null,
        group: ReaderChapterGroup? = null,
        openingTime: TimeSource = TimeSource.Monotonic,
        lockedAfter: List<EntryChapter> = emptyList(),
        showsLanguage: Boolean = false,
    ) : this(chapter.toDbChapter(), manga, group, openingTime, lockedAfter, chapter.language, showsLanguage)

    fun ref() {
        references++
    }

    fun unref() {
        references--
        if (references == 0) {
            if (pageLoader != null) {
                logcat { "Recycling chapter ${chapter.name}" }
            }
            pageLoader?.recycle()
            pageLoader = null
            firstPagesPreloaded = false
            state = State.Wait
        }
    }

    sealed interface State {
        data object Wait : State
        data object Loading : State

        /** [signIn] is the sign-in page of a source that answers only once the person signs in. */
        data class Error(val error: Throwable, val signIn: EntrySignInPage? = null) : State
        data class Loaded(val pages: List<ReaderPage>) : State
    }
}
