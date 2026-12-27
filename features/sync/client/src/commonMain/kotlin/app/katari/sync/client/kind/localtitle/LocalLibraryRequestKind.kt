package app.katari.sync.client.kind.localtitle

import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.records.localtitle.LibraryRequestPayload
import app.katari.sync.records.localtitle.LocalTitleRecords

/**
 * What the server's page asked a device to do with a local title, one record per device and title. That device does it
 * and deletes the record ([app.katari.sync.client.localsource.request.LocalLibraryRequests]). They are made on the
 * server alone and live in their records.
 */
object LocalLibraryRequestKind :
    SyncedKind<LibraryRequestPayload>(LocalTitleRecords.LIBRARY_REQUEST, Absence.KEEP) {
    override val capture: List<CaptureTrigger> = emptyList()

    override val dataGroup get() = DataGroup.LOCAL_SOURCE

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<LibraryRequestPayload> = LocalRead.NotSynced

    override fun merge(local: LibraryRequestPayload, incoming: LibraryRequestPayload) =
        local.copy(request = latest(local.request, incoming.request))

    override suspend fun apply(writes: LocalWrites, key: String, payload: LibraryRequestPayload): ApplyOutcome =
        ApplyOutcome.Applied(null)
}
