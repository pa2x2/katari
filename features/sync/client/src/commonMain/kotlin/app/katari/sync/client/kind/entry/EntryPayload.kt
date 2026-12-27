package app.katari.sync.client.kind.entry

import app.katari.sync.client.payload.SourceMemo
import app.katari.sync.client.payload.SourceReference
import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.SyncedFile
import eu.kanade.tachiyomi.source.entry.EntryFact
import eu.kanade.tachiyomi.source.entry.EntryLink
import eu.kanade.tachiyomi.source.entry.EntryRating
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * A title in a profile: what the person chose about it, and the source's own description of it, so another device
 * can show it before it refreshes the entry, even without the source installed. A device that refreshes the entry
 * itself keeps its own metadata.
 */
@Serializable
data class EntryPayload(
    @ProtoNumber(1) val profileUuid: String,
    @ProtoNumber(2) val source: SourceReference,
    @ProtoNumber(3) val url: String,
    @ProtoNumber(4) val type: String,
    @ProtoNumber(5) val favorite: Stamped<Boolean>,
    /** Epoch milliseconds. */
    @ProtoNumber(6) val dateAdded: Stamped<Long>,
    @ProtoNumber(7) val displayName: Stamped<String?>,
    @ProtoNumber(8) val notes: Stamped<String>,
    @ProtoNumber(9) val libraryPinned: Stamped<Boolean>,
    @ProtoNumber(10) val viewerFlags: Stamped<Long>,
    /**
     * What the record held before [app.katari.sync.client.kind.entrychoice.ChapterViewKind] took it over, passed on
     * unread: apps from before that need the field to read an entry at all.
     */
    @ProtoNumber(11) val chapterFlags: Stamped<Long>,
    @ProtoNumber(12) val metadata: EntryMetadata,
    /** The cover the person set for the entry; null for none, the source's own cover. */
    @ProtoNumber(13) val customCover: Stamped<SyncedFile?> = Stamped(null, Stamped.UNKNOWN_EDIT),
    /**
     * The source's name, so a device that never had its extension can name it; null when no device that wrote
     * the record knew it.
     */
    @ProtoNumber(14) val sourceName: String? = null,
    /** Null when the device that wrote the record carried none. */
    @ProtoNumber(15) val details: EntryDetails? = null,
    /**
     * Stamped when the person brought the entry back as itself after another replaced it: added it to the library
     * again, as migrating back to it does, or moved it back to this profile. A replacement made before that no
     * longer holds ([app.katari.sync.client.kind.replacement.EntryReplacementPayload.returnedAt]).
     */
    @ProtoNumber(16) val returned: Stamped<Boolean> = Stamped(false, Stamped.UNKNOWN_EDIT),
    /** Set when the source makes the entry of other titles of its own; null for any other entry. */
    @ProtoNumber(17) val sourceMerge: EntrySourceMerge? = null,
    /**
     * The source's content rating, by `EntryContentRating`'s order (0 Everyone to 3 Adults). Outside [metadata], which
     * devices that don't know it rewrite without it; null when unknown or when the device that wrote the record didn't
     * know ratings.
     */
    @ProtoNumber(18) val contentRating: Int? = null,
    /**
     * The source's suggested reading mode, by `EntryReadingMode`'s order (0 right to left, 1 left to right, 2 long
     * strip). Outside [metadata] for the same reason as [contentRating]; null when unknown or when the writing device
     * didn't know suggestions.
     */
    @ProtoNumber(19) val suggestedReadingMode: Int? = null,
    /**
     * The other names the source gives the entry. Outside [metadata] for the same reason as [contentRating]; empty when
     * it gives none or when the writing device didn't know them.
     */
    @ProtoNumber(20) val alternativeTitles: List<String> = emptyList(),
    /**
     * The language the source says the entry is in, and the one it was first published in, as tags. Outside [metadata]
     * for the same reason as [contentRating]; null when unknown or when the writing device didn't know languages.
     */
    @ProtoNumber(21) val language: String? = null,
    @ProtoNumber(22) val originalLanguage: String? = null,
    /**
     * What the source's users think of the entry, what else the source says about it and its pages on other sites, whose
     * fields are numbered in the order the SDK declares them. Outside [metadata] for the same reason as [contentRating];
     * null or empty when there are none or when the writing device didn't know them. The source's counts of its readers
     * don't travel, since they change by the hour and every refresh brings them.
     */
    @ProtoNumber(23) val rating: EntryRating? = null,
    @ProtoNumber(24) val facts: List<EntryFact> = emptyList(),
    @ProtoNumber(25) val links: List<EntryLink> = emptyList(),
    /**
     * Whether the source says the entry is always one chapter; null when the writing device didn't know such entries.
     * Outside [metadata], where a device that doesn't know the field would drop it.
     */
    @ProtoNumber(30) val singleChapter: Boolean? = null,
    /** The source's length as `entries.length` stores it, such as `888000ms` or `9p`; null when unknown. */
    @ProtoNumber(31) val length: String? = null,
)

/**
 * The titles a merged entry's source listed last, so a device that hasn't refreshed the entry yet shows them inside it
 * rather than beside it. Each device's own refresh decides after that.
 */
@Serializable
data class EntrySourceMerge(
    /** The listed titles' entry keys, in the source's order. */
    @ProtoNumber(1) val listing: List<String> = emptyList(),
)

/** The source's description of the entry as this device last fetched it. */
@Serializable
data class EntryMetadata(
    @ProtoNumber(1) val title: String,
    @ProtoNumber(2) val author: String? = null,
    @ProtoNumber(3) val artist: String? = null,
    @ProtoNumber(4) val description: String? = null,
    @ProtoNumber(5) val genres: List<String> = emptyList(),
    @ProtoNumber(6) val status: Long = 0,
    @ProtoNumber(7) val thumbnailUrl: String? = null,
    @ProtoNumber(8) val backgroundUrl: String? = null,
)

/**
 * The rest of the source's description of the entry, which came after [EntryMetadata] was released: a device on that
 * release rewrites the metadata message without fields it doesn't know, so these travel as one of their own.
 */
@Serializable
data class EntryDetails(
    /** What the source's extension stored with the entry and needs back to list its chapters. */
    @ProtoNumber(1) val memo: SourceMemo,
    /** The `entries.update_strategy` column's value: whether library updates refresh the entry or leave it. */
    @ProtoNumber(2) val updateStrategy: Long = 0,
)
