package app.katari.sync.records.localtitle

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.RecordFormat
import app.katari.sync.records.RecordKeys

/** The records of the account's local titles. Those of one title share a group, which its own key names. */
object LocalTitleRecords {
    /** A title, keyed by type and folder. */
    val TITLE =
        RecordFormat("local.title", 1, LocalTitlePayload.serializer()) { titleKey(LocalTitleId(it.type, it.folder)) }

    /** One of its files, keyed by title and path. */
    val FILE =
        RecordFormat("local.file", 1, LocalFilePayload.serializer()) { titleKey(LocalTitleId(it.type, it.folder)) }

    /** What one device has of it, keyed by title and device. */
    val HOLDING = RecordFormat("local.holding", 1, LocalHoldingPayload.serializer()) {
        titleKey(LocalTitleId(it.type, it.folder))
    }

    /** What one device is asked to do with it, keyed by title and device. */
    val LIBRARY_REQUEST = RecordFormat("local.library-request", 1, LibraryRequestPayload.serializer()) {
        titleKey(LocalTitleId(it.type, it.folder))
    }

    /** The files the record of a title lists in its envelope. */
    fun filesOf(title: LocalTitlePayload): List<FileReference> =
        listOfNotNull(title.cover.value?.reference(FileCategory.LOCAL_TITLE))

    /** The file the record of one lists in its envelope, once the server has it. */
    fun filesOf(file: LocalFilePayload): List<FileReference> = file.content.value.takeIf { it.sender == null }
        ?.let { listOf(it.file.reference(FileCategory.LOCAL_TITLE)) }
        .orEmpty()

    fun titleKey(title: LocalTitleId): String = RecordKeys.derive(TITLE.name, title.type, title.folder)

    fun fileKey(title: LocalTitleId, path: String): String =
        RecordKeys.derive(FILE.name, title.type, title.folder, path)

    fun holdingKey(title: LocalTitleId, device: DeviceId): String =
        RecordKeys.derive(HOLDING.name, title.type, title.folder, device.value.toString())

    fun libraryRequestKey(title: LocalTitleId, device: DeviceId): String =
        RecordKeys.derive(LIBRARY_REQUEST.name, title.type, title.folder, device.value.toString())
}
