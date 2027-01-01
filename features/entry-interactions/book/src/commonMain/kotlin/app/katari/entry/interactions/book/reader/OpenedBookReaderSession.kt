package app.katari.entry.interactions.book.reader

import app.katari.entry.interactions.book.content.BookContentSession
import app.katari.entry.interactions.book.document.model.isSameDocumentLocation
import app.katari.entry.interactions.book.document.rules.covering
import app.katari.entry.interactions.book.preparation.PreparedBookPublication
import app.katari.entry.interactions.book.publication.BookLocator
import app.katari.entry.interactions.book.state.BookProgressIdentity
import app.katari.entry.interactions.book.state.BookProgressLocatorCodec
import app.katari.entry.interactions.media.EntryMediaSessionProcessor
import app.katari.entry.interactions.media.session.EntryMediaSessionActivitySession
import app.katari.entry.interactions.media.session.EntryMediaSessionEvent
import app.katari.entry.interactions.reader.settings.BookTextRule
import app.katari.entry.viewer.settings.shared.ReaderCapabilityId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState

internal class OpenedBookReaderSession(
    val entry: Entry,
    val owner: Entry,
    val chapter: EntryChapter,
    private val progressIdentity: BookProgressIdentity,
    contentSession: BookContentSession,
    val preparedPublication: PreparedBookPublication,
    val initialLocator: BookLocator?,
    private val mediaSession: EntryMediaSessionProcessor,
    private val now: () -> Long,
    val readerSettingsSurfaceId: String? = null,
    val readerCapabilities: Set<ReaderCapabilityId> = emptySet(),
    /** The name of the source the chapter comes from; null when that source isn't installed. */
    val sourceName: String? = null,
    /** Whether the chapter opened from its download rather than from the source. */
    val downloaded: Boolean = false,
    private var downloadDamaged: Boolean = false,
    /** The reader's text rules the chapter opened with. */
    private val textRules: List<BookTextRule> = emptyList(),
) : AutoCloseable {
    private val defaultActivitySession = EntryMediaSessionActivitySession()
    private val closeStack = BookSessionCloseStack().apply {
        own(contentSession)
        own(preparedPublication)
    }

    /** The place the reader opened at, or last saved. */
    @Volatile
    private var savedLocator: BookLocator? = initialLocator

    /** Whether the chapter, opened again now that the reader's rules are [rules], would read the same. */
    fun followsTextRules(rules: List<BookTextRule>): Boolean = rules.covering(owner) == textRules

    /** Whether the chapter's download was too damaged to open; true only the first time, as the person is told once. */
    fun takeDamagedDownload(): Boolean = downloadDamaged.also { downloadDamaged = false }

    suspend fun saveLocation(locator: BookLocator, completed: Boolean = false) {
        // Coming back to the place it opened at, or saving it again on leaving, isn't reading: saved now, it would
        // pass for the newest reading and win over reading done on another device since.
        if (!completed && savedLocator?.isSameDocumentLocation(locator) == true) return
        savedLocator = locator
        val publicationProgression = preparedPublication.progression(locator)
        val publicationLocator = locator.copy(totalProgression = publicationProgression)
        val timestamp = now()
        val shouldBeCompleted = chapter.read || completed
        val progress = EntryProgressState(
            entryId = chapter.entryId,
            chapterId = chapter.id,
            contentKey = progressIdentity.contentKey,
            resourceKey = progressIdentity.resourceKey,
            resourceRevision = progressIdentity.resourceRevision,
            locator = BookProgressLocatorCodec.encode(
                publicationLocator,
                publicationProgression = publicationProgression,
            ),
            locatorUpdatedAt = timestamp,
            completed = shouldBeCompleted,
            completionUpdatedAt = if (shouldBeCompleted) timestamp else 0L,
        )
        val _ = mediaSession.onEvent(
            EntryMediaSessionEvent.Progressed(
                visibleEntry = entry,
                child = chapter,
                progress = progress,
                fraction = publicationProgression,
                preserveLocatorExtensions = true,
            ),
        )
    }

    suspend fun recordHistory(
        sessionReadDuration: Long,
        activitySession: EntryMediaSessionActivitySession = defaultActivitySession,
    ) {
        if (sessionReadDuration <= 0L) return
        val _ = mediaSession.onEvent(
            EntryMediaSessionEvent.ActivityRecorded(
                visibleEntry = entry,
                child = chapter,
                activity = activitySession.record(
                    recordedAtEpochMillis = now(),
                    durationMillis = sessionReadDuration,
                ),
            ),
        )
    }

    override fun close() = closeStack.close()
}
