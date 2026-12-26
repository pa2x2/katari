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
import app.katari.sync.records.localtitle.LocalHoldingPayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords

/**
 * What each device has of each local title the account keeps, one record per device and title, edited by that device
 * alone ([app.katari.sync.client.localsource.holding.LocalTitleHoldings]) and deleted with the title. The others read
 * from it who loses what as a title is deleted.
 */
object LocalHoldingKind : SyncedKind<LocalHoldingPayload>(LocalTitleRecords.HOLDING, Absence.KEEP) {
    override val capture: List<CaptureTrigger> = emptyList()

    override val dataGroup get() = DataGroup.LOCAL_SOURCE

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<LocalHoldingPayload> = LocalRead.NotSynced

    override fun merge(local: LocalHoldingPayload, incoming: LocalHoldingPayload) =
        local.copy(held = latest(local.held, incoming.held))

    override suspend fun apply(writes: LocalWrites, key: String, payload: LocalHoldingPayload): ApplyOutcome {
        val held = payload.held.value
        writes.database.sync_local_sourceQueries.putHolding(
            recordKey = key,
            type = payload.type,
            folder = payload.folder,
            device = payload.device.value,
            inLibrary = held.inLibrary,
            ownFiles = held.own.count.toLong(),
            ownBytes = held.own.bytes,
            downloadedFiles = held.downloaded.count.toLong(),
            downloadedBytes = held.downloaded.bytes,
        )
        return ApplyOutcome.Applied(null)
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        writes.database.sync_local_sourceQueries.deleteHolding(key)
        return ApplyOutcome.Applied(null)
    }
}
