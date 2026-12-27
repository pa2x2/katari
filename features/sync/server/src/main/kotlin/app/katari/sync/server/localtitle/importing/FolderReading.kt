package app.katari.sync.server.localtitle.importing

import app.katari.core.common.chapter.ChapterNumberText
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.localtitle.editor.DraftFile
import app.katari.sync.server.localtitle.editor.TitleArrangement
import app.katari.sync.server.localtitle.editor.TitleArranging
import app.katari.sync.server.localtitle.editor.TitleDraft
import app.katari.sync.server.localtitle.editor.folderHolding
import app.katari.sync.server.localtitle.editor.titleIdFor
import app.katari.sync.server.localtitle.sharingFolder
import eu.kanade.tachiyomi.source.entry.EntryType
import java.io.IOException
import kotlin.io.path.readText

/** What is in the folder of a title that could be imported. */
internal sealed interface FolderContent {
    /** No file of it is one Katari opens. */
    data object NoTitle : FolderContent

    /** The server can't read it. */
    data object Unreadable : FolderContent

    /** The [problem] with its `details.json`. */
    class BrokenDetails(val problem: String) : FolderContent

    class Title(
        val id: LocalTitleId,
        val type: EntryType,
        /** What its `details.json` says, null without one. */
        val details: LocalTitleDetails?,
        val chapterCount: Int,
        val subtitleCount: Int,
        /** Those of its files the account doesn't have, all of them for a new title. */
        val newFiles: List<ImportFile>,
        /** The title as the account has it already. */
        val before: StoredLocalTitle?,
    ) : FolderContent {
        val size: Long get() = newFiles.sumOf { it.size }
    }
}

/** A file of a title, or the folder of pictures that is one of its chapters. */
internal class ImportFile(val path: String, val isPictureFolder: Boolean, val files: List<FolderFile>) {
    val size: Long get() = files.sumOf { it.size }
    val modifiedAt: Long get() = files.maxOf { it.modifiedAt }
}

/** Reads folders as titles, by the rules that files from a browser are sorted by. */
class FolderReading internal constructor(private val arranging: TitleArranging) {
    /** What [folder] holds for the account, whose [titles] tell what is there already. */
    internal fun read(accountId: Long, folder: ImportableFolder, titles: List<StoredLocalTitle>): FolderContent {
        val files: List<FolderFile>
        val detailsText: String?
        try {
            val (details, others) = folder.files().partition { it.path == LocalTitleDetailsFile.NAME }
            files = others
            detailsText = details.singleOrNull()?.source?.readText()
        } catch (_: IOException) {
            return FolderContent.Unreadable
        }
        val draft = TitleDraft(
            type = folder.type,
            files = files.map { DraftFile(it.path) },
            detailsText = detailsText,
        )
        val arrangement = arranging.arrange(accountId, draft)
        arrangement.writtenProblem?.let { return FolderContent.BrokenDetails(it) }
        arrangement.written?.wrongNumber()?.let {
            return FolderContent.BrokenDetails("The number of “${it.file}” isn't one.")
        }
        val type = arrangement.type ?: return FolderContent.NoTitle
        val inTitle = files.inTitle(arrangement)
        val paths = inTitle.mapTo(HashSet()) { it.path }
        val chapters = (arrangement.listed ?: arrangement.named).filter { it.file in paths }
        if (chapters.isEmpty()) return FolderContent.NoTitle
        val id = titleIdFor(type, folder.name)
        val before = titles.sharingFolder(id)
        val known = before?.files.orEmpty().mapTo(HashSet()) { it.path }
        val newFiles = inTitle.filterNot { it.path in known }
        // Adding to the title would write its details.json again, and what is wrong with it with that
        if (newFiles.isNotEmpty()) before?.detailsProblem?.let { return FolderContent.BrokenDetails(it) }
        return FolderContent.Title(
            id = before?.id ?: id,
            type = type,
            details = arrangement.written,
            chapterCount = chapters.size,
            subtitleCount = chapters.sumOf { it.subtitles.orEmpty().size },
            newFiles = newFiles,
            before = before,
        )
    }

    /** These files with the pictures of a chapter as one. */
    private fun List<FolderFile>.inTitle(arrangement: TitleArrangement): List<ImportFile> =
        groupBy { folderHolding(it.path, arrangement.pictureFolders) }
            .flatMap { (pictureFolder, files) ->
                if (pictureFolder == null) {
                    files.map { ImportFile(it.path, isPictureFolder = false, listOf(it)) }
                } else {
                    // Katari shows no pictures from folders inside a chapter's
                    val pictures = files.filter { it.path.substringBeforeLast('/') == pictureFolder }
                    listOf(ImportFile(pictureFolder, isPictureFolder = true, pictures))
                }
            }

    private fun LocalTitleDetails.wrongNumber(): LocalTitleDetails.Chapter? =
        chapters?.find { it.number != null && ChapterNumberText.normalize(it.number?.content) == null }
}
