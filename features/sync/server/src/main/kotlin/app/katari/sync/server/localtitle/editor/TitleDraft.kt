package app.katari.sync.server.localtitle.editor

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.localtitle.TitleContent
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.Serializable

/** The title that is added or edited, as the web page has it: its files are sorted by it again after every change. */
@Serializable
internal class TitleDraft(
    /** Of the title being edited ([app.katari.sync.server.localtitle.StoredLocalTitle.key]); null for a new one. */
    val key: String? = null,
    /** Null until it is chosen, which leaves it to the files. */
    val type: EntryType? = null,
    val files: List<DraftFile> = emptyList(),
    /** What the title's `details.json` is to say; every other field is left to what the files say. */
    val details: LocalTitleDetails = LocalTitleDetails(),
    /** A `details.json` that came with the files, which says it all in place of [details]. */
    val detailsText: String? = null,
)

/** Until it was put in order once, each picture of a chapter that is a folder of them is a file of its own. */
@Serializable
internal class DraftFile(
    override val path: String,
    override val isPictureFolder: Boolean = false,
    override val sha256: String? = null,
) : TitleContent

/** The files the account has of the title. */
internal fun StoredLocalTitle.draftFiles(): List<DraftFile> =
    files.map { DraftFile(it.path, it.content.value.isPictureFolder, it.content.value.file.sha256) }

/** What the server makes of a [TitleDraft]. */
@Serializable
internal class TitleArrangement(
    /** The one chosen, or else what the files are; null when they don't tell. */
    val type: EntryType?,
    /** The folders of pictures that are a comic's chapters. */
    val pictureFolders: Set<String>,
    /** The files a system leaves in folders for itself, which are no part of the title. */
    val systemFiles: Set<String>,
    /** What the files say about the title inside. */
    val found: LocalTitleDetails,
    /** The chapters by their files alone, in the order their names give, each with all that is shown of it. */
    val named: List<LocalTitleDetails.Chapter>,
    /** The chapters the draft lists, with those shown beside them in their places; null when it lists none. */
    val listed: List<LocalTitleDetails.Chapter>?,
    /** The files left out of those the names give, for the draft to say so once more files may come. */
    val leftOut: List<String>,
    val cover: String?,
    val background: String?,
    /** The cover in the first chapter, by its content; null where the title has one of its own, or none. */
    val chapterCover: String?,
    val unplaced: List<UnplacedFile>,
    /** What [TitleDraft.detailsText] says; null without one, or with one that can't be read. */
    val written: LocalTitleDetails?,
    /** What is wrong with [TitleDraft.detailsText]. */
    val writtenProblem: String?,
    /** The title the account has under the name of this new one, which can't be added then. */
    val existing: ExistingTitle?,
)

@Serializable
internal class ExistingTitle(val key: String, val name: String)

/** A file of a title that isn't shown anywhere in it. */
@Serializable
internal class UnplacedFile(val path: String, val kind: Kind) {
    enum class Kind { CHAPTER, SUBTITLES, AUDIO, PICTURE, OTHER }
}
