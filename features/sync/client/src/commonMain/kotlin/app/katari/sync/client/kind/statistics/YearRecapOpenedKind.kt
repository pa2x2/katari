package app.katari.sync.client.kind.statistics

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.idOr
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.capture.CaptureTrigger.Event
import app.katari.sync.client.capture.CaptureTrigger.Field
import app.katari.sync.client.identity.RecordKeys
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.RecordRef
import app.katari.sync.client.record.SyncedKind

/**
 * The year recap a profile's person last opened, keyed by profile uuid, so opening it on one device clears its marks
 * and notification on the others. Local ref: `[profile_id]`.
 */
object YearRecapOpenedKind : SyncedKind<YearRecapOpenedPayload>(
    "statistics.year-recap-opened",
    1,
    YearRecapOpenedPayload.serializer(),
    Absence.KEEP,
) {
    override val dataGroup = DataGroup.STATISTICS

    override fun profileOf(payload: YearRecapOpenedPayload) = payload.profileUuid

    override val capture = listOf(
        CaptureTrigger("year_recaps_opened", Event.INSERT, listOf("NEW.profile_id")),
        CaptureTrigger(
            "year_recaps_opened",
            Event.UPDATE,
            listOf("NEW.profile_id"),
            fields = listOf(Field(2, "edition")),
        ),
    )

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<YearRecapOpenedPayload> {
        val row = reads.database.sync_local_rowsQueries.yearRecapOpenedRow(ref.long(0)).awaitAsOneOrNull()
            ?: return LocalRead.Missing
        val profileUuid = reads.profileUuid(row.profile_id) ?: return LocalRead.Missing
        return LocalRead.Found(
            key = RecordKeys.derive(name, profileUuid),
            parents = listOf(RecordRef(ProfileKind, ProfileKind.ref(profileUuid))),
        ) { previous, stamps ->
            YearRecapOpenedPayload(
                profileUuid = profileUuid,
                edition = stamps.field(2, row.edition, previous?.edition),
            )
        }
    }

    override fun merge(local: YearRecapOpenedPayload, incoming: YearRecapOpenedPayload) =
        local.copy(edition = latest(local.edition, incoming.edition))

    override suspend fun apply(writes: LocalWrites, key: String, payload: YearRecapOpenedPayload): ApplyOutcome {
        val profileId = writes.profileId(payload.profileUuid).idOr { return it }
        writes.database.sync_applyQueries.upsertYearRecapOpened(profileId = profileId, edition = payload.edition.value)
        return ApplyOutcome.Applied(LocalRef.of(profileId))
    }
}
