package app.katari.sync.client.kind.chapter

import app.katari.sync.client.payload.SourceMemo
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * A chapter or episode of an entry in the Library, or one the person marked. [metadata], [details] and [sourceOrder] let
 * another device create the row in its place, as its own refresh would list it, and show it as read, or in Updates,
 * before it refreshes the entry; its next refresh overrides them, but not [dateFetch].
 *
 * [dateFetch], [sourceOrder], [markedReadAt], [details], [renamedFrom], [hasMusic], [scanlators], [previewShape],
 * [availability], [numberText], [language] and [moves] came after the first release with sync, so they are top-level fields, which
 * an older device keeps as they are when it rewrites the record ([app.katari.sync.records.payload.UnknownFields]).
 */
@Serializable
data class ChapterPayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val url: String,
    @ProtoNumber(3) val read: Stamped<Boolean>,
    @ProtoNumber(4) val bookmark: Stamped<Boolean>,
    @ProtoNumber(5) val metadata: ChapterMetadata,
    /**
     * When a device first listed the chapter, in epoch milliseconds; 0 when unknown. Later than its entry joined the
     * Library, it is a new release, which Updates shows.
     */
    @ProtoNumber(6) val dateFetch: Long = 0,
    /** Its place in the source's list on the device that last wrote it, newest first; null when unknown. */
    @ProtoNumber(7) val sourceOrder: Long? = null,
    /**
     * When [read] holds the person marking the chapter read rather than reading it, its edit time. It counts only
     * while it is [read]'s: an older device that read the chapter again keeps this as it was, next to a newer [read].
     */
    @ProtoNumber(8) val markedReadAt: HybridTimestamp? = null,
    /** Null when the device that wrote the record carried none. */
    @ProtoNumber(9) val details: ChapterDetails? = null,
    /**
     * The URL a refresh found the chapter had before the source moved it to [url], so a device that still lists it
     * there renames its row rather than adding the chapter again; null for a chapter no refresh renamed.
     */
    @ProtoNumber(10) val renamedFrom: String? = null,
    /**
     * Whether some of the chapter's pages play music, as its source says; null when the device that wrote the record
     * didn't know, or held only stand-ins for [details]. Outside [details], which a device on an earlier release
     * rewrites without the fields it doesn't know.
     */
    @ProtoNumber(11) val hasMusic: Boolean? = null,
    /** Null when the device that wrote the record knew only [ChapterMetadata.scanlator], the names joined into one. */
    @ProtoNumber(12) val scanlators: ChapterScanlators? = null,
    /**
     * Null when the device that wrote the record didn't know still shapes, or held only stand-ins for [details], whose
     * [ChapterDetails.previewUrl] it is the shape of.
     */
    @ProtoNumber(13) val previewShape: ChapterPreviewShape? = null,
    /** Null when the device that wrote the record didn't know locked chapters, or held only stand-ins for [details]. */
    @ProtoNumber(14) val availability: ChapterAvailability? = null,
    /**
     * The chapter's number as its source writes it, where [ChapterMetadata.number] can't say it, such as 12a for 12.1;
     * null otherwise, or when the device that wrote the record didn't know it. It counts only while it stands for that
     * number, which an older device may have written since.
     */
    @ProtoNumber(15) val numberText: String? = null,
    /** The language the chapter is in, as a tag; null when unknown or when the writing device didn't know languages. */
    @ProtoNumber(16) val language: String? = null,
    /** How often refreshes moved the chapter to another URL, by devices that count it. */
    @ProtoNumber(17) val moves: Int = 0,
) {
    val isMarkedRead: Boolean
        get() = read.value && markedReadAt == read.at
}

@Serializable
data class ChapterMetadata(
    @ProtoNumber(1) val name: String,
    @ProtoNumber(2) val number: Double,
    /** [ChapterPayload.scanlators] joined into one name, for devices on releases that know only this. */
    @ProtoNumber(3) val scanlator: String? = null,
    /** Epoch milliseconds. */
    @ProtoNumber(4) val dateUpload: Long = 0,
)

/**
 * The rest of the source's description of the chapter, which came after [ChapterMetadata] was released: a device on
 * that release rewrites the metadata message without fields it doesn't know, so these travel as one of their own.
 */
@Serializable
data class ChapterDetails(
    /** What the source's extension stored with the chapter and needs back to open it. */
    @ProtoNumber(1) val memo: SourceMemo,
    @ProtoNumber(2) val summary: String? = null,
    @ProtoNumber(3) val previewUrl: String? = null,
    /** `eu.kanade.tachiyomi.source.entry.ChapterKind.code`, which reads as a regular chapter where it is unknown. */
    @ProtoNumber(4) val kind: Long = 0,
    /** The group the source lists the chapter in; null when it lists it in none. */
    @ProtoNumber(5) val group: ChapterGroup? = null,
    /** The release time as the source shows it, when it gave no date. */
    @ProtoNumber(6) val dateText: String? = null,
)

/** Each scanlator credited for a chapter, in its source's order; a message of its own so none can be told from unknown. */
@Serializable
data class ChapterScanlators(
    @ProtoNumber(1) val names: List<String> = emptyList(),
)

/** The shape of a chapter's still; a message of its own so a still of unknown shape can be told from an older device. */
@Serializable
data class ChapterPreviewShape(
    /** Width divided by height; null when the source didn't say. */
    @ProtoNumber(1) val aspectRatio: Float? = null,
)

/**
 * Whether a chapter can be read now, and the note its source shows with it, such as its price; a message of its own so
 * an open chapter without a note can be told from an older device.
 */
@Serializable
data class ChapterAvailability(
    /** `chapters.access`'s code: 0 open, 1 unlocked, 2 locked, 3 scheduled until [unlockAt]. */
    @ProtoNumber(1) val access: Long = 0,
    /** Epoch milliseconds. */
    @ProtoNumber(2) val unlockAt: Long? = null,
    @ProtoNumber(3) val note: String? = null,
)

/** One of an entry's groups of chapters, such as a season or volume, as the source lists them. */
@Serializable
data class ChapterGroup(
    @ProtoNumber(1) val key: String,
    @ProtoNumber(2) val title: String,
    /** Its place among the entry's groups. */
    @ProtoNumber(3) val position: Long,
)
