package app.katari.sync.records.localtitle

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.RecordFormat
import app.katari.sync.records.RecordKeys

/** The records of the account's local titles. */
object LocalTitleRecords {
    /** A title, keyed by type and folder. */
    val TITLE = RecordFormat("local.title", 1, LocalTitlePayload.serializer())

    /** One of its files, keyed by title and path. */
    val FILE = RecordFormat("local.file", 1, LocalFilePayload.serializer())

    /** What one device has of it, keyed by title and device. */
    val HOLDING = RecordFormat("local.holding", 1, LocalHoldingPayload.serializer())

    fun titleKey(title: LocalTitleId): String = RecordKeys.derive(TITLE.name, title.type, title.folder)

    fun fileKey(title: LocalTitleId, path: String): String =
        RecordKeys.derive(FILE.name, title.type, title.folder, path)

    fun holdingKey(title: LocalTitleId, device: DeviceId): String =
        RecordKeys.derive(HOLDING.name, title.type, title.folder, device.value.toString())
}
