package app.katari.sync.server.web.page.localsource.editor

import app.katari.sync.server.file.UnnamedUploadOutcome
import app.katari.sync.server.localtitle.download.PreparedZip
import app.katari.sync.server.localtitle.editor.SaveOutcome
import app.katari.sync.server.localtitle.lookup.FoundTitle
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.byteSizeText
import app.katari.sync.server.web.page.localsource.localTitlePath
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.Serializable

/** What became of a file's part the page's script sent. */
@Serializable
internal class UploadAnswer(
    /** How many of the file's bytes the server has, from its start; null once it has them all, or won't take them. */
    val received: Long? = null,
    /** What the file is called by its content, once all of it came. */
    val sha256: String? = null,
    val size: Long? = null,
    /** Why the server doesn't take the file. */
    val problem: String? = null,
) {
    companion object {
        /** For pictures of a chapter whose others the server doesn't have. */
        val LACKS_CHAPTER = UploadAnswer(
            problem = "The rest of this chapter isn't on the server yet. Add these pictures once it is.",
        )

        fun of(outcome: UnnamedUploadOutcome, maxFileBytes: Long): UploadAnswer = when (outcome) {
            is UnnamedUploadOutcome.Received -> UploadAnswer(received = outcome.bytes)
            is UnnamedUploadOutcome.Stored -> UploadAnswer(sha256 = outcome.sha256, size = outcome.size)
            UnnamedUploadOutcome.TooLarge ->
                UploadAnswer(problem = "Too large. This server takes files up to ${byteSizeText(maxFileBytes)}.")
            UnnamedUploadOutcome.StorageFull -> UploadAnswer(problem = "Your storage on this server is full.")
            UnnamedUploadOutcome.DiskFull -> UploadAnswer(problem = "The server's disk is full.")
        }
    }
}

/** A picture on another site that the person has the title take. */
@Serializable
internal class LinkedPicture(val address: String)

/** The [words] the person looks a title of [type] up by. */
@Serializable
internal class LookUp(val type: EntryType, val words: String)

@Serializable
internal class LookUpAnswer(
    /** Null when the site didn't say. */
    val found: List<FoundTitle>?,
)

/** The title of [type] that the site calls [id] ([FoundTitle.describedBy]). */
@Serializable
internal class DescriptionLookUp(val type: EntryType, val id: String)

@Serializable
internal class DescriptionAnswer(val description: String?)

/** The files of a title that the person downloads at once. */
@Serializable
internal class ZipRequest(
    /** Null for all the title has. */
    val paths: Set<String>? = null,
    /** Files the page is still sending, of which the server may have an older version. */
    val without: Set<String> = emptySet(),
)

@Serializable
internal class ZipAnswer(
    /** Where the browser gets the zip from; null when the server has none of the files. */
    val address: String?,
    /** How many of the files the server doesn't have, which the zip goes without. */
    val leftOut: Int,
) {
    companion object {
        fun of(zip: PreparedZip) = ZipAnswer(zip.id?.let { "$TITLE_ZIPS_PATH/$it" }, zip.leftOut)
    }
}

/** What became of the changes the page's script sent. */
@Serializable
internal class SaveAnswer(val saved: SavedTitle? = null, val problem: SaveProblem? = null) {
    companion object {
        fun of(outcome: SaveOutcome): SaveAnswer = when (outcome) {
            is SaveOutcome.Saved -> SaveAnswer(saved = SavedTitle(outcome.key, outcome.detailsFile))
            else -> SaveAnswer(problem = SaveProblem.of(outcome))
        }
    }
}

/** What the page goes on from once its changes were saved. */
@Serializable
internal class SavedTitle(
    val key: String,
    /** The content of its `details.json` now, as [app.katari.sync.server.localtitle.editor.TitleChanges.detailsBefore]. */
    val detailsBefore: String?,
)

/** Why a title wasn't saved, and where on the page that is about. */
@Serializable
internal class SaveProblem(
    val message: String,
    /** Whether [message] is about the title's name, which it then stands under. */
    val isAboutName: Boolean = false,
    /** Where a page that helps is, and what the link to it says. */
    val link: String? = null,
    val linkText: String? = null,
    /** New files the server has no more, to be sent again. */
    val filesGone: List<String> = emptyList(),
    /** The file of the chapter whose number [message] is about. */
    val chapter: String? = null,
    /** Whether a device or another page changed the title since, which the person can save over. */
    val isChangedMeanwhile: Boolean = false,
) {
    companion object {
        fun of(outcome: SaveOutcome): SaveProblem? = when (outcome) {
            is SaveOutcome.Saved -> null
            SaveOutcome.NoName -> SaveProblem("Give the title a name.", isAboutName = true)
            SaveOutcome.NoChapters -> SaveProblem("Add at least one file to read or watch.")
            is SaveOutcome.SameName -> SaveProblem(
                "You already have a title with this name.",
                isAboutName = true,
                link = localTitlePath(outcome.title.key),
                linkText = "Open it",
            )
            is SaveOutcome.FilesGone ->
                SaveProblem("Some files have to be sent again.", filesGone = outcome.paths)
            is SaveOutcome.NotANumber -> SaveProblem("Write a number, such as 12, 12.5 or 12a.", chapter = outcome.path)
            SaveOutcome.ChangedMeanwhile -> SaveProblem(
                "A device or another page changed this title since you opened it.",
                isChangedMeanwhile = true,
            )
            SaveOutcome.MadeByNewerApp ->
                SaveProblem("A newer version of Katari changed this title. Update this server to edit it.")
            SaveOutcome.StorageFull -> SaveProblem("Your storage on this server is full.")
            SaveOutcome.UnreadableDetails ->
                SaveProblem("Its details.json can't be read. Open the title to see what is wrong with it.")
            SaveOutcome.TitleGone -> SaveProblem(
                "This title was deleted from the server since you opened it.",
                link = LOCAL_SOURCE_PATH,
                linkText = "Back to your titles",
            )
        }
    }
}
