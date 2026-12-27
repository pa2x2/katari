package app.katari.sync.server.localtitle.editor

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.sync.server.localtitle.DetailsText
import app.katari.sync.server.localtitle.LocalTitles
import app.katari.sync.server.localtitle.StoredChapters
import app.katari.sync.server.localtitle.TitleInside
import eu.kanade.tachiyomi.source.entry.EntryType

/** Sorts the files of the title on the web page into chapters, tracks and pictures, as the apps would show them. */
class TitleArranging internal constructor(
    private val titles: LocalTitles,
    private val chapters: StoredChapters,
) {
    internal fun arrange(accountId: Long, draft: TitleDraft): TitleArrangement {
        val before = draft.key?.let { titles.find(accountId, it) }
        val written = draft.detailsText?.let(::DetailsText)
        val details = written?.details ?: draft.details
        val (systemFiles, files) = draft.files.partition { isSystemPath(it.path) }
        val type = before?.type ?: draft.type ?: typeOf(files)
        val pictureFolders = pictureFoldersIn(type, files.filterNot { it.isPictureFolder }.map { it.path })
        val whole = files.filter { folderHolding(it.path, pictureFolders) == null } +
            pictureFolders.map { DraftFile(it, isPictureFolder = true) }
        val title = type?.let {
            ArrangedTitle(
                name = before?.id?.folder ?: details.title.orEmpty(),
                type = it,
                files = whole,
                details = details,
                before = before,
                insides = AccountChapters(accountId, chapters),
            )
        }
        val inside = title?.inside ?: TitleInside.NOTHING
        return TitleArrangement(
            type = type,
            pictureFolders = pictureFolders,
            systemFiles = systemFiles.mapTo(HashSet()) { it.path },
            found = inside.details ?: LocalTitleDetails(),
            named = title?.named.orEmpty(),
            listed = title?.listed,
            leftOut = title?.leftOut.orEmpty(),
            cover = title?.cover,
            background = title?.background,
            chapterCover = inside.cover?.sha256,
            unplaced = title?.unplaced ?: whole.map { UnplacedFile(it.path, UnplacedFile.Kind.OTHER) },
            written = written?.details,
            writtenProblem = written?.problem,
            existing = if (type == null || before != null) null else existing(accountId, type, details.title),
        )
    }

    /** The title of the account that one called [name] would be the same as. */
    private fun existing(accountId: Long, type: EntryType, name: String?): ExistingTitle? =
        name?.takeIf(String::isNotBlank)
            ?.let { titles.folders(accountId).sharing(titleIdFor(type, it)) }
            ?.let { ExistingTitle(it.key, it.name) }
}
