package tachiyomi.domain.entry.model

import androidx.compose.runtime.Immutable
import app.katari.core.common.extensions.EMPTY
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import eu.kanade.tachiyomi.source.entry.EntryCounts
import eu.kanade.tachiyomi.source.entry.EntryFact
import eu.kanade.tachiyomi.source.entry.EntryLength
import eu.kanade.tachiyomi.source.entry.EntryLink
import eu.kanade.tachiyomi.source.entry.EntryRating
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.EntryUpdateStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entry.adapter.otherThan
import java.io.ObjectStreamException
import kotlin.time.Instant
import java.io.Serializable as JavaSerializable

@Suppress("UnsafeOptInUsageError")
@Serializable
@Immutable
data class Entry(
    val id: Long,
    val source: Long,
    val favorite: Boolean,
    val libraryPinned: Boolean = false,
    val lastUpdate: Long,
    val nextUpdate: Long,
    val fetchInterval: Int,
    val dateAdded: Long,
    val viewerFlags: Long,
    val chapterFlags: Long,
    val coverLastModified: Long,
    val url: String,
    val title: String,
    val displayName: String?,
    val artist: String?,
    val author: String?,
    val description: String?,
    val genre: List<String>?,
    val status: EntryStatus,
    val thumbnailUrl: String?,
    val updateStrategy: EntryUpdateStrategy,
    val initialized: Boolean,
    val notes: String,
    val memo: JsonObject,
    val type: EntryType,
    val profileId: Long,
    /** A title its source made of other titles of that source; it holds no chapters itself. */
    val mergedBySource: Boolean = false,
    /** The name the downloads are stored under instead of [title], such as a merged entry's member; null for [title]. */
    val downloadTitle: String? = null,
    /** Wide art from the source; a refresh that sends none keeps it. */
    val backgroundUrl: String? = null,
    /** The age the source says the title is meant for, null when unknown; a refresh that sends none keeps it. */
    val contentRating: EntryContentRating? = null,
    /** How the source says the title is read, null when unknown or mixed; a refresh that sends none keeps it. */
    val suggestedReadingMode: EntryReadingMode? = null,
    /** The other names the source gives the title, never blank, repeated or [title] itself; each refresh replaces them. */
    val alternativeTitles: List<String> = emptyList(),
    /**
     * The language the source says the title is in, as a [eu.kanade.domain.source.language.sourceLanguageKey]; null
     * when it doesn't say or the title is in several. Each refresh replaces it, and [originalLanguage] too.
     */
    val language: String? = null,
    /** The language the title was first published in; null when unknown. */
    val originalLanguage: String? = null,
    /** The source says the title is always one chapter; one stored with more is a series all the same. */
    val singleChapter: Boolean = false,
    /** How long the source says a [singleChapter] title is; a refresh that sends none keeps it. */
    val length: EntryLength? = null,
    /** What the source's users think of the title, its score within 0 to 100; null when it has none. */
    val rating: EntryRating? = null,
    /** How many people read, like and follow the title at its source. Each refresh replaces them. */
    val counts: EntryCounts = EntryCounts(),
    /** What else its source says about the title, none of it blank; each refresh replaces them. */
    val facts: List<EntryFact> = emptyList(),
    /** Its pages on other sites, all web addresses with a label; each refresh replaces them. */
    val links: List<EntryLink> = emptyList(),
) : JavaSerializable {

    val displayTitle: String
        get() = displayName?.takeIf { it.isNotBlank() } ?: title

    /** Every name the title goes by: the source's, its alternatives and the person's own. */
    val allTitles: List<String>
        get() = listOf(title) + alternativeTitles + listOfNotNull(displayName)

    /**
     * The names a source that gives alternatives has for the entry, beside the one it's shown under: its own title is
     * among them once the person named the entry themselves.
     */
    val otherNames: List<String>
        get() = if (alternativeTitles.isEmpty()) {
            emptyList()
        } else {
            (
                listOf(
                    title,
                ) + alternativeTitles
                ).otherThan(displayTitle)
        }

    /** The name the download folder is made from; unlike [title], it doesn't change once [downloadTitle] is set. */
    val downloadFolderTitle: String
        get() = downloadTitle ?: title

    val expectedNextUpdate: Instant?
        get() = nextUpdate
            // A finished title, one with nothing released and one its source stopped releasing have no schedule to predict
            .takeIf {
                status != EntryStatus.COMPLETED && status != EntryStatus.UPCOMING && status != EntryStatus.DROPPED
            }
            ?.let { Instant.fromEpochMilliseconds(it) }

    val sorting: Long
        get() = chapterFlags and CHAPTER_SORTING_MASK

    val displayMode: Long
        get() = chapterFlags and CHAPTER_DISPLAY_MASK

    val unreadFilterRaw: Long
        get() = chapterFlags and CHAPTER_UNREAD_MASK

    val downloadedFilterRaw: Long
        get() = chapterFlags and CHAPTER_DOWNLOADED_MASK

    val bookmarkedFilterRaw: Long
        get() = chapterFlags and CHAPTER_BOOKMARKED_MASK

    val fillerFilterRaw: Long
        get() = chapterFlags and CHAPTER_FILLER_MASK

    val lockedFilterRaw: Long
        get() = chapterFlags and CHAPTER_LOCKED_MASK

    val showsChapterPreviews: Boolean
        get() = showsChapterPreviews(chapterFlags)

    val unreadFilter: TriState
        get() = chapterFilter(unreadFilterRaw, show = CHAPTER_SHOW_UNREAD, hide = CHAPTER_SHOW_READ)

    val downloadedFilter: TriState
        get() = chapterFilter(downloadedFilterRaw, show = CHAPTER_SHOW_DOWNLOADED, hide = CHAPTER_SHOW_NOT_DOWNLOADED)

    val bookmarkedFilter: TriState
        get() = chapterFilter(bookmarkedFilterRaw, show = CHAPTER_SHOW_BOOKMARKED, hide = CHAPTER_SHOW_NOT_BOOKMARKED)

    val fillerFilter: TriState
        get() = chapterFilter(fillerFilterRaw, show = CHAPTER_SHOW_FILLER, hide = CHAPTER_SHOW_NOT_FILLER)

    val lockedFilter: TriState
        get() = chapterFilter(lockedFilterRaw, show = CHAPTER_SHOW_LOCKED, hide = CHAPTER_SHOW_NOT_LOCKED)

    fun sortDescending(): Boolean {
        return chapterFlags and CHAPTER_SORT_DIR_MASK == CHAPTER_SORT_DESC
    }

    /** Whether lists limited to [highest] show this entry. One whose source gave no rating is shown. */
    fun isRatedWithin(highest: EntryContentRating): Boolean = contentRating == null || contentRating <= highest

    companion object {
        // Generic filter that does not filter anything
        const val SHOW_ALL = 0x00000000L

        const val CHAPTER_SORT_DESC = 0x00000000L
        const val CHAPTER_SORT_ASC = 0x00000001L
        const val CHAPTER_SORT_DIR_MASK = 0x00000001L

        const val CHAPTER_SHOW_UNREAD = 0x00000002L
        const val CHAPTER_SHOW_READ = 0x00000004L
        const val CHAPTER_UNREAD_MASK = 0x00000006L

        const val CHAPTER_SHOW_DOWNLOADED = 0x00000008L
        const val CHAPTER_SHOW_NOT_DOWNLOADED = 0x00000010L
        const val CHAPTER_DOWNLOADED_MASK = 0x00000018L

        const val CHAPTER_SHOW_BOOKMARKED = 0x00000020L
        const val CHAPTER_SHOW_NOT_BOOKMARKED = 0x00000040L
        const val CHAPTER_BOOKMARKED_MASK = 0x00000060L

        const val CHAPTER_SORTING_SOURCE = 0x00000000L
        const val CHAPTER_SORTING_NUMBER = 0x00000100L
        const val CHAPTER_SORTING_UPLOAD_DATE = 0x00000200L
        const val CHAPTER_SORTING_ALPHABET = 0x00000300L
        const val CHAPTER_SORTING_MASK = 0x00000300L

        const val CHAPTER_SHOW_FILLER = 0x00000400L
        const val CHAPTER_SHOW_NOT_FILLER = 0x00000800L
        const val CHAPTER_FILLER_MASK = 0x00000C00L

        // Set hides the stills and summaries in chapter rows, so entries stored before it existed show them
        const val CHAPTER_HIDE_PREVIEWS = 0x00001000L

        fun showsChapterPreviews(chapterFlags: Long): Boolean = chapterFlags and CHAPTER_HIDE_PREVIEWS == 0L

        const val CHAPTER_SHOW_LOCKED = 0x00002000L
        const val CHAPTER_SHOW_NOT_LOCKED = 0x00004000L
        const val CHAPTER_LOCKED_MASK = 0x00006000L

        const val CHAPTER_DISPLAY_NAME = 0x00000000L
        const val CHAPTER_DISPLAY_NUMBER = 0x00100000L
        const val CHAPTER_DISPLAY_MASK = 0x00100000L

        // Set on a merge's main title when the user picked how its titles relate; neither set leaves it to the guess
        const val CHAPTER_MERGE_VERSIONS = 0x00200000L
        const val CHAPTER_MERGE_PARTS = 0x00400000L
        const val CHAPTER_MERGE_KIND_MASK = 0x00600000L

        const val DEFAULT_CHAPTER_FLAGS = CHAPTER_SORTING_NUMBER

        /** A chapter filter's state from [flags], [show] and [hide] being the filter's two flags. */
        fun chapterFilter(flags: Long, show: Long, hide: Long): TriState = when (flags and (show or hide)) {
            show -> TriState.ENABLED_IS
            hide -> TriState.ENABLED_NOT
            else -> TriState.DISABLED
        }

        fun create() = Entry(
            id = -1L,
            url = "",
            title = "",
            displayName = null,
            source = -1L,
            favorite = false,
            libraryPinned = false,
            lastUpdate = 0L,
            nextUpdate = 0L,
            fetchInterval = 0,
            dateAdded = 0L,
            viewerFlags = 0L,
            chapterFlags = DEFAULT_CHAPTER_FLAGS,
            coverLastModified = 0L,
            artist = null,
            author = null,
            description = null,
            genre = null,
            status = EntryStatus.UNKNOWN,
            thumbnailUrl = null,
            updateStrategy = EntryUpdateStrategy.ALWAYS_UPDATE,
            initialized = false,
            notes = "",
            memo = JsonObject.EMPTY,
            type = EntryType.MANGA,
            profileId = 0L,
        )
    }

    @Throws(ObjectStreamException::class)
    private fun writeReplace(): Any {
        return JavaToKotlinXSerializable(Json.encodeToString<Entry>(this))
    }

    class JavaToKotlinXSerializable(private val data: String) : JavaSerializable {

        @Throws(ObjectStreamException::class)
        private fun readResolve(): Any {
            return Json.decodeFromString<Entry>(data)
        }
    }
}
