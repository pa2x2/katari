package app.katari.sync.server.web.page.localsource.editor

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.server.SyncServices
import app.katari.sync.server.localtitle.editor.DraftFile
import app.katari.sync.server.localtitle.editor.TitleArrangement
import app.katari.sync.server.localtitle.editor.TitleDraft
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.localsource.LOCAL_PICTURES_PATH
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.Serializable

/** What the script of the page starts from. */
@Serializable
internal class EditorData(
    val formToken: String,
    /** Null for a new title. */
    val title: EditedTitle?,
    val listPath: String,
    val arrangePath: String,
    val uploadsPath: String,
    val savePath: String,
    val picturesPath: String,
    /** How much of a file is sent at once. */
    val partBytes: Long,
) {
    constructor(formToken: String, title: EditedTitle?) : this(
        formToken = formToken,
        title = title,
        listPath = LOCAL_SOURCE_PATH,
        arrangePath = ARRANGE_TITLE_PATH,
        uploadsPath = TITLE_UPLOADS_PATH,
        savePath = SAVE_TITLE_PATH,
        picturesPath = LOCAL_PICTURES_PATH,
        partBytes = SyncHttp.MAX_PART_BYTES,
    )
}

/** A title as the account has it when the page is opened with it. */
@Serializable
internal class EditedTitle(
    val key: String,
    val type: EntryType,
    val name: String,
    /** The name of its folder on every device, which stays as the title's name changes. */
    val folder: String,
    val files: List<EditedFile>,
    /** What its `details.json` says; null as well for one that can't be read. */
    val details: LocalTitleDetails?,
    /** The content of its `details.json`, by which a change that a device made since is noticed. */
    val detailsBefore: String?,
    /** What is wrong with its `details.json`. */
    val detailsProblem: String?,
    val arrangement: TitleArrangement,
)

@Serializable
internal class EditedFile(
    val path: String,
    val isPictureFolder: Boolean,
    val sha256: String,
    val size: Long,
    val modifiedAt: Long,
    /** The name of the device that hasn't sent it yet. */
    val sender: String?,
)

/** The title [key] names, as the page shows it; null when the account has none. */
internal fun SyncServices.editedTitle(accountId: Long, key: String): EditedTitle? {
    val title = localTitles.find(accountId, key) ?: return null
    val devices = devices.list(accountId).devices.associate { it.id to it.description.name }
    val draft = TitleDraft(
        key = key,
        files = title.files.map { DraftFile(it.path, it.content.value.isPictureFolder, it.content.value.file.sha256) },
        details = title.details ?: LocalTitleDetails(),
    )
    return EditedTitle(
        key = key,
        type = title.type,
        name = title.name,
        folder = title.id.folder,
        files = title.files.map { file ->
            val content = file.content.value
            EditedFile(
                path = file.path,
                isPictureFolder = content.isPictureFolder,
                sha256 = content.file.sha256,
                size = content.file.size,
                modifiedAt = content.modifiedAt,
                sender = content.sender?.let { devices[it] ?: "Another device" },
            )
        },
        details = title.details,
        detailsBefore = title.detailsFile?.file?.sha256,
        detailsProblem = title.detailsProblem,
        arrangement = titleArranging.arrange(accountId, draft),
    )
}
