package app.katari.sync.server.web.page.localsource.importing

import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.server.SyncServices
import app.katari.sync.server.localtitle.editor.LibraryChange
import app.katari.sync.server.localtitle.importing.FolderContent
import app.katari.sync.server.localtitle.importing.ImportProblem
import app.katari.sync.server.localtitle.importing.ImportState
import app.katari.sync.server.localtitle.importing.ImportableFolder
import app.katari.sync.server.localtitle.importing.TitleImport
import app.katari.sync.server.web.page.byteSizeText
import app.katari.sync.server.web.page.localsource.chapterCountText
import app.katari.sync.server.web.page.localsource.localTitlePath
import app.katari.sync.server.web.page.localsource.typeName
import app.katari.sync.server.web.page.plural
import kotlinx.serialization.Serializable

/** A folder on the page titles are imported on, as it is written there first and as the page's script shows it later. */
@Serializable
internal data class ImportRow(
    /** Where the folder lies in the one titles are imported from, by which it is asked for. */
    val place: String,
    val text: String,
    /** What importing it copies. */
    val bytes: Long = 0,
    /** How much of it is copied, from 0 to 1; null while it isn't its turn. */
    val copied: Double? = null,
    /** Where its title's page is, once it is on the server with all that is in the folder. */
    val link: String? = null,
    /** Whether it is asked for and hasn't ended yet. */
    val isGoing: Boolean = false,
    val canImport: Boolean = false,
    val isProblem: Boolean = false,
)

/** What the page's script asks for. */
@Serializable
internal class ImportRequest(val places: List<String>, val library: List<LibraryChange> = emptyList())

/** Where the titles stand that were asked for. The person has seen those that ended with this. */
internal fun SyncServices.importRows(accountId: Long): List<ImportRow> =
    titleImports.of(accountId).mapNotNull { import ->
        import.row()?.also { if (!it.isGoing) import.isSeen = true }
    }

/** Null for one that was stopped, of which what is in its folder tells all there is. */
private fun TitleImport.row(): ImportRow? = when (val state = state) {
    ImportState.Waiting -> ImportRow(place, "Waiting", isGoing = true)
    is ImportState.Copying -> ImportRow(
        place = place,
        // A slow disk is busy with the last of them for a while
        text = if (state.copied < state.size) {
            "${byteSizeText(state.copied)} of ${byteSizeText(state.size)} copied"
        } else {
            "Saving"
        },
        copied = state.copied.toDouble() / state.size,
        isGoing = true,
    )
    is ImportState.Done -> ImportRow(place, ON_SERVER, link = localTitlePath(LocalTitleRecords.titleKey(state.title)))
    is ImportState.Failed ->
        ImportRow(place, "Not imported. ${state.problem.text}", canImport = true, isProblem = true)
    ImportState.Stopped -> null
}

private val ImportProblem.text: String
    get() = when (this) {
        ImportProblem.StorageFull -> "It doesn't fit in your storage on this server."
        is ImportProblem.DiskFull -> "The server's disk has only ${byteSizeText(free)} left."
        ImportProblem.Unreadable -> "The server can't read its files."
        ImportProblem.Other -> "The server's log says why."
    }

internal fun rowOf(folder: ImportableFolder, content: FolderContent): ImportRow = when (content) {
    FolderContent.NoTitle -> ImportRow(folder.place, "Nothing Katari can read")
    FolderContent.Unreadable ->
        ImportRow(folder.place, "The server can't read this folder.", isProblem = true)
    is FolderContent.BrokenDetails ->
        ImportRow(folder.place, "Its details.json can't be read. ${content.problem}", isProblem = true)
    is FolderContent.Title -> when {
        content.before == null -> ImportRow(folder.place, summaryOf(content), content.size, canImport = true)
        content.newFiles.isEmpty() -> ImportRow(folder.place, ON_SERVER, link = localTitlePath(content.before.key))
        else -> ImportRow(folder.place, "$ON_SERVER · ${newFilesText(content)}", content.size, canImport = true)
    }
}

/** "Anime · 3 episodes, 6 subtitles · 412 MB". */
private fun summaryOf(title: FolderContent.Title): String {
    val chapters = chapterCountText(title.type, title.chapterCount)
    val subtitles = plural(title.subtitleCount.toLong(), "subtitle").takeIf { title.subtitleCount > 0 }
    return listOf(typeName(title.type), listOfNotNull(chapters, subtitles).joinToString(), byteSizeText(title.size))
        .joinToString(" · ")
}

/** "2 new files, 300 MB". */
private fun newFilesText(title: FolderContent.Title): String =
    "${plural(title.newFiles.size.toLong(), "new file")}, ${byteSizeText(title.size)}"

private const val ON_SERVER = "On the server"
