package app.katari.sync.client.kind.addedsubtitle

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.idOr
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.capture.CaptureTrigger.Event
import app.katari.sync.client.capture.CaptureTrigger.Owner
import app.katari.sync.client.file.local.FileOwner
import app.katari.sync.client.file.local.want
import app.katari.sync.client.file.local.wanted
import app.katari.sync.client.kind.chapter.ChapterKind
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.RecordRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.RecordKeys
import app.katari.sync.records.payload.Stamped

/**
 * A subtitle added to an episode, keyed by its chapter's key and the service's file. Local ref:
 * `[episode_added_subtitles._id]` ([FileOwner.AddedSubtitle]). Triggers capture the row being added and removed; its
 * file is heard from the app's file store ([app.katari.sync.client.file.capture.FileCapture]), which writes it after
 * the row, so the record may first go out without it. Removing the subtitle deletes the record, which releases its file
 * on the server.
 */
object AddedSubtitleKind : SyncedKind<AddedSubtitlePayload>(
    "episode.added-subtitle",
    1,
    AddedSubtitlePayload.serializer(),
    Absence.TOMBSTONE,
) {
    override val dataGroup = DataGroup.TITLE_CHOICES

    /** `sync_outbox.fields` for a change of the file alone. */
    internal const val FILE_FIELDS: Long = 1L shl 9

    override val capture = listOf(
        CaptureTrigger("episode_added_subtitles", Event.INSERT, listOf("NEW._id")),
        CaptureTrigger(
            "episode_added_subtitles",
            Event.DELETE,
            listOf("OLD._id"),
            owners = listOf(Owner.chapter()),
        ),
    )

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<AddedSubtitlePayload> {
        val owner = FileOwner.of(FileCategory.SUBTITLE, ref)
        val row = reads.database.sync_local_rowsQueries.addedSubtitleRow(ref.long(0)).awaitAsOneOrNull()
            ?: return LocalRead.Missing
        val entryKey = reads.entryKey(row.entry_id) ?: return LocalRead.NotSynced
        val chapterKey = reads.chapterKey(row.chapter_id) ?: return LocalRead.NotSynced
        val file = reads.database.wanted(owner)
        return LocalRead.Found(
            key = RecordKeys.derive(name, chapterKey, row.service, row.service_file_id),
            parents = listOf(RecordRef(ChapterKind, ChapterKind.ref(row.chapter_id))),
        ) { previous, stamps ->
            AddedSubtitlePayload(
                entryKey = entryKey,
                chapterKey = chapterKey,
                service = row.service,
                serviceFileId = row.service_file_id,
                release = row.release,
                language = row.language,
                format = row.format,
                addedAt = row.added_at,
                // A file sync hasn't heard of yet leaves the record's, or none
                file = file?.let { stamps.field(9, it.file, previous?.file) }
                    ?: previous?.file
                    ?: Stamped(null, Stamped.UNKNOWN_EDIT),
            )
        }
    }

    override fun merge(local: AddedSubtitlePayload, incoming: AddedSubtitlePayload) =
        local.copy(file = latest(local.file, incoming.file))

    override val deletionTakesData = true

    override fun fileSetAt(payload: AddedSubtitlePayload) = payload.file.at

    override val files: (AddedSubtitlePayload) -> List<FileReference> = { payload ->
        listOfNotNull(payload.file.value?.reference(FileCategory.SUBTITLE))
    }

    /** Adds the subtitle to the episode, or finds it added; its file is put in place after the transaction. */
    override suspend fun apply(writes: LocalWrites, key: String, payload: AddedSubtitlePayload): ApplyOutcome {
        val chapterId = writes.chapterId(payload.chapterKey).idOr { return it }
        val subtitles = writes.database.episode_added_subtitlesQueries
        subtitles.insert(
            chapterId = chapterId,
            service = payload.service,
            serviceFileId = payload.serviceFileId,
            release = payload.release,
            language = payload.language,
            format = payload.format,
            addedAt = payload.addedAt,
        )
        val owner = FileOwner.AddedSubtitle(
            subtitles.idOf(chapterId, payload.service, payload.serviceFileId).awaitAsOne(),
        )
        writes.database.want(owner, payload.file.value)
        return ApplyOutcome.Applied(owner.ref)
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        ref?.let {
            writes.database.episode_added_subtitlesQueries.delete(it.long(0))
            writes.database.want(FileOwner.of(FileCategory.SUBTITLE, it), null)
        }
        return ApplyOutcome.Applied(null)
    }

    override fun entryKeyOf(payload: AddedSubtitlePayload) = payload.entryKey
}
