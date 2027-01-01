package eu.kanade.tachiyomi.source.entry

import kotlinx.serialization.json.JsonObject

/**
 * Source-level representation of a content item.
 *
 * Sources may return items of any [EntryType] in the same list.
 */
interface SEntry {

    /** Stable entry identity within this source. */
    var url: String

    /** User-visible entry title. */
    var title: String

    /**
     * Other names the entry is known by, such as official translations, romanizations and its names in other regions;
     * empty when the source gives none. The host leaves out blank names, repeats and [title] itself. A details refresh
     * replaces the names the host has, so one that leaves this empty clears them.
     *
     * Entries implemented before SDK 5.2 have nowhere to keep them, so by default it stays empty.
     */
    var alternativeTitles: List<String>
        get() = emptyList()
        set(_) {}

    /**
     * The language the entry can be read or watched in here, as a BCP 47 tag such as `"en"`, `"pt-BR"` or `"zh-Hant"`.
     * Null when the source doesn't say or the entry has several, which each [SEntryChapter.language] then tells apart;
     * a chapter that says none is in this language. A details refresh that leaves it null clears it.
     *
     * Entries implemented before SDK 5.2 have nowhere to keep it, so by default it stays `null`.
     */
    var language: String?
        get() = null
        set(_) {}

    /**
     * The language the entry was first published in, as a BCP 47 tag; null when the source doesn't know. A details
     * refresh that leaves it null clears it.
     *
     * Entries implemented before SDK 5.2 have nowhere to keep it, so by default it stays `null`.
     */
    var originalLanguage: String?
        get() = null
        set(_) {}

    /** Artist or illustrator name, when known. */
    var artist: String?

    /** Author or creator name, when known. */
    var author: String?

    /** User-visible entry description, when known. */
    var description: String?

    /** User-visible genres or tags, when known. */
    var genre: List<String>?

    /** Publication status represented by one of the companion status constants. */
    var status: Int

    /** Cover or catalogue thumbnail URL, when available. */
    var thumbnailUrl: String?

    /**
     * Wide background art URL (a key visual or fan art), when available. A details refresh that leaves it
     * null or blank keeps the art the host already has.
     */
    var backgroundUrl: String?

    /**
     * The age the entry is meant for, `null` when the source doesn't know. A details refresh that leaves it null
     * keeps the rating the host already has.
     *
     * Entries implemented before SDK 5.2 have nowhere to keep it, so by default it stays `null`.
     */
    var contentRating: EntryContentRating?
        get() = null
        set(_) {}

    /**
     * How the source says the entry's pages are read, `null` when it doesn't know or the entry mixes modes. The host's
     * comic and book readers open an entry in it while the person hasn't picked a mode for that entry. A details
     * refresh that leaves it null keeps the mode the host already has.
     *
     * Entries implemented before SDK 5.2 have nowhere to keep it, so by default it stays `null`.
     */
    var readingMode: EntryReadingMode?
        get() = null
        set(_) {}

    /**
     * What the source's users think of the entry, `null` when it has no rating. A details refresh that leaves it null
     * clears it.
     *
     * Entries implemented before SDK 5.2 have nowhere to keep it, so by default it stays `null`.
     */
    var rating: EntryRating?
        get() = null
        set(_) {}

    /**
     * How many people read, like and follow the entry at the source. A details refresh replaces every count the host
     * has, so one that leaves a count out clears it.
     *
     * Entries implemented before SDK 5.2 have nowhere to keep them, so by default it stays empty.
     */
    var counts: EntryCounts
        get() = EntryCounts()
        set(_) {}

    /**
     * Whatever else the source says about the entry, such as its publisher, in the order it is shown; empty when there
     * is nothing. Author, artist and [originalLanguage] have properties of their own, which the host shows beside
     * these. The host leaves out facts without a label or a value. A details refresh replaces the facts the host has.
     *
     * Entries implemented before SDK 5.2 have nowhere to keep them, so by default it stays empty.
     */
    var facts: List<EntryFact>
        get() = emptyList()
        set(_) {}

    /**
     * Pages about the entry elsewhere on the web, in the order they are shown; empty when there are none. The host
     * leaves out links without a label and those that aren't web addresses. A details refresh replaces the links the
     * host has.
     *
     * Entries implemented before SDK 5.2 have nowhere to keep them, so by default it stays empty.
     */
    var links: List<EntryLink>
        get() = emptyList()
        set(_) {}

    /** Optional strategy controlling future library metadata updates. */
    var updateStrategy: EntryUpdateStrategy?

    /** Whether the details request has initialized this entry. */
    var initialized: Boolean

    /**
     * Extra metadata associated with the entry.
     *
     * The JSON object is not visible to users and is intended for internal or
     * source-specific purposes. Apps may define their own namespaced keys
     * (e.g. `"katari.*"`) for sources to populate.
     */
    var memo: JsonObject

    /** Content type that determines the applicable Katari interactions and renderer. */
    var type: EntryType

    /**
     * Whether this entry is a merged entry: a title made of other titles of this source, listed by
     * [MergedEntrySource.getMergedEntries], with no chapters of its own.
     *
     * The host keeps it as a merge whose members follow the source. Once the host has stored the
     * entry's chapters or members, it stops applying changes to this flag.
     */
    var merged: Boolean

    /**
     * Whether this entry is always one chapter, such as a film, a gallery or a book, and never gets another. Leave it
     * `false` for a series that has one chapter so far.
     *
     * The host presents such an entry as one thing instead of a list of chapters: opening it opens its content, and
     * the chapter's name isn't shown. The source still returns that one chapter. An entry that turns out to have more
     * chapters is presented as a series.
     *
     * An implementation of this interface that doesn't override it has nowhere to keep it, so it stays `false`.
     */
    var singleChapter: Boolean
        get() = false
        set(_) {}

    /**
     * How long the content of a [singleChapter] entry is, shown on its cover in lists; `null` when the source doesn't
     * know. A details refresh that leaves it null keeps the length the host already has.
     *
     * An implementation of this interface that doesn't override it has nowhere to keep it, so it stays `null`.
     */
    var length: EntryLength?
        get() = null
        set(_) {}

    /** Creates a detached mutable copy preserving all current fields. */
    fun copy() = create().also {
        it.url = url
        it.title = title
        it.alternativeTitles = alternativeTitles.toList()
        it.language = language
        it.originalLanguage = originalLanguage
        it.artist = artist
        it.author = author
        it.description = description
        it.genre = genre?.toList()
        it.status = status
        it.thumbnailUrl = thumbnailUrl
        it.backgroundUrl = backgroundUrl
        it.contentRating = contentRating
        it.readingMode = readingMode
        it.rating = rating
        it.counts = counts
        it.facts = facts.toList()
        it.links = links.toList()
        it.updateStrategy = updateStrategy
        it.initialized = initialized
        it.memo = memo
        it.type = type
        it.merged = merged
        it.singleChapter = singleChapter
        it.length = length
    }

    /** Factory and publication-status constants for [SEntry]. */
    companion object {
        /** Publication status is unknown. */
        const val UNKNOWN = 0

        /** Entry is currently being published. */
        const val ONGOING = 1

        /** Entry has completed publication. */
        const val COMPLETED = 2

        /** Entry is licensed and may no longer be available from the source. */
        const val LICENSED = 3

        /** Publication finished without another more specific status. */
        const val PUBLISHING_FINISHED = 4

        /** Entry publication was cancelled. */
        const val CANCELLED = 5

        /** Entry publication is temporarily on hiatus. */
        const val ON_HIATUS = 6

        /** Entry is announced, with nothing released yet. */
        const val UPCOMING = 7

        /** The source stopped releasing the entry, while its publication goes on elsewhere. */
        const val DROPPED = 8

        /** Creates an empty mutable source entry. */
        fun create(): SEntry = SEntryImpl()
    }
}
