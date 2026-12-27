package app.katari.sync.server.localtitle.editor

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.LibraryRequest
import app.katari.sync.records.localtitle.LibraryRequestPayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.server.record.RecordEdits
import app.katari.sync.server.record.changedTo
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Whether a title is to be in the library of a device, as the web page has it. */
@Serializable
internal class LibraryChange(
    /** The device's id, which has more digits than a script's numbers hold. */
    private val device: String,
    val inLibrary: Boolean,
    /** Where the title joins, as [LibraryRequest] has it. */
    val profileUuid: String = "",
    val categoryKey: String = "",
) {
    @Transient
    val deviceId: DeviceId = DeviceId(device.toLong())
}

/**
 * Asks the device of [change] to do it for the title [id], and takes back what was asked before where the title already
 * [isThere], in the device's library, or isn't, just as [change] has it.
 */
internal fun RecordEdits.Editing.writeLibraryChange(id: LocalTitleId, change: LibraryChange, isThere: Boolean) {
    val key = LocalTitleRecords.libraryRequestKey(id, change.deviceId)
    if (isThere == change.inLibrary) {
        delete(LocalTitleRecords.LIBRARY_REQUEST, key)
        return
    }
    val request = LibraryRequest(change.inLibrary, change.profileUuid, change.categoryKey)
    put(LocalTitleRecords.LIBRARY_REQUEST, key, files = { emptyList() }) { last, now ->
        LibraryRequestPayload(id.type, id.folder, change.deviceId, last?.request.changedTo(request, now))
    }
}
