package app.katari.sync.client.kind.entrychoice

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.idOr
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.capture.CaptureTrigger.Event
import app.katari.sync.client.capture.CaptureTrigger.Field
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.records.RecordKeys
import tachiyomi.data.Database
import tachiyomi.domain.entry.model.Entry

/**
 * How an entry's chapter list is filtered, sorted and shown. The column is the entry's own, but the choice syncs as the
 * others made for one title do, which the entry's record ([app.katari.sync.client.kind.entry.EntryKind]) always does.
 * An entry whose list was never changed from [Entry.DEFAULT_CHAPTER_FLAGS] makes no record.
 *
 * Local ref: `[entries._id]`.
 */
object ChapterViewKind : SyncedKind<ChapterViewPayload>(
    "entry.chapter-view",
    1,
    ChapterViewPayload.serializer(),
    Absence.KEEP,
) {
    private const val CHANGED_IN_LIBRARY = "NEW.favorite = 1 AND NEW.chapter_flags != ${Entry.DEFAULT_CHAPTER_FLAGS}"

    override val dataGroup = DataGroup.TITLE_CHOICES

    override val capture = listOf(
        CaptureTrigger("entries", Event.INSERT, listOf("NEW._id"), condition = CHANGED_IN_LIBRARY),
        // Joined the library with a list changed before that, which no edit now touched
        CaptureTrigger(
            "entries",
            Event.UPDATE,
            listOf("NEW._id"),
            fields = listOf(Field(Field.EVERY, "favorite")),
            condition = CHANGED_IN_LIBRARY,
            personsEdit = false,
        ),
        CaptureTrigger(
            "entries",
            Event.UPDATE,
            listOf("NEW._id"),
            // A move to another profile gives the entry a new key, and so this record one too
            fields = listOf(Field(2, "chapter_flags"), Field(Field.EVERY, "profile_id")),
        ),
    )

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<ChapterViewPayload> {
        val flags = reads.database.sync_local_rowsQueries.chapterFlagsOf(ref.long(0)).awaitAsOneOrNull()
            ?.takeIf { it != Entry.DEFAULT_CHAPTER_FLAGS || isRecorded(reads, ref) }
        return entryChoice(reads, ref.long(0), flags) { entryKey, row, previous, stamps ->
            ChapterViewPayload(entryKey, stamps.field(2, row, previous?.flags))
        }
    }

    override fun merge(local: ChapterViewPayload, incoming: ChapterViewPayload) =
        local.copy(flags = latest(local.flags, incoming.flags))

    override suspend fun apply(writes: LocalWrites, key: String, payload: ChapterViewPayload): ApplyOutcome {
        val entryId = writes.entryId(payload.entryKey).idOr { return it }
        writes.database.sync_applyQueries.setChapterFlags(payload.flags.value, entryId)
        return ApplyOutcome.Applied(LocalRef.of(entryId))
    }

    override fun entryKeyOf(payload: ChapterViewPayload) = payload.entryKey
}

/** The chapter list flags the record of the entry [entryKey] holds, for a row made for the entry anew. */
internal suspend fun Database.recordedChapterFlags(entryKey: String): Long? =
    sync_recordsQueries.getByKey(RecordKeys.derive(ChapterViewKind.name, entryKey)).awaitAsOneOrNull()
        ?.takeUnless { it.deleted }
        ?.let { ChapterViewKind.decode(it.payload).flags.value }
