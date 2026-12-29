package app.katari.sync.client.kind.activity

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.Resolved
import app.katari.sync.client.apply.idOr
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.capture.CaptureTrigger.Event
import app.katari.sync.client.capture.CaptureTrigger.Field
import app.katari.sync.client.kind.chapter.ChapterKind
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.replacement.chapterFollowingMove
import app.katari.sync.client.kind.replacement.entryFollowingReplacement
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.RecordOfKind
import app.katari.sync.client.record.RecordRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.records.RecordKeys

/** Reading and watching sessions, keyed by their random session id. Local ref: `[session_id]`. */
object ActivitySessionKind : SyncedKind<ActivitySessionPayload>(
    "activity.session",
    1,
    ActivitySessionPayload.serializer(),
    Absence.KEEP,
) {
    override val dataGroup = DataGroup.STATISTICS

    fun key(sessionId: String): String = RecordKeys.derive(name, sessionId)

    override val capture = listOf(
        CaptureTrigger("activity_sessions", Event.INSERT, listOf("NEW.session_id")),
        CaptureTrigger(
            "activity_sessions",
            Event.UPDATE,
            listOf("NEW.session_id"),
            fields = listOf(Field(3, "started_at"), Field(4, "ended_at"), Field(5, "duration")),
        ),
    )

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<ActivitySessionPayload> {
        val row = reads.database.sync_local_rowsQueries.activitySessionRow(ref.text(0)).awaitAsOneOrNull()
            ?: return LocalRead.Missing
        val current = reads.entryKey(row.entry_id) ?: return LocalRead.NotSynced
        val entryKey = reads.database.recordedEntryKey(current, reads.recorded(this, ref)?.entryKey, row.started_at)
        return LocalRead.Found(
            key = key(row.session_id),
            parents = listOf(RecordRef(EntryKind, EntryKind.ref(row.entry_id))),
        ) { _, _ ->
            ActivitySessionPayload(row.session_id, entryKey, row.started_at, row.ended_at, row.duration)
        }
    }

    /**
     * A session only grows while it lasts, so the copy that ends later holds all of the other. Copies that differ only
     * in their entry name the old entry and the one that replaced it, which lead to the same row everywhere
     * ([entryFollowingReplacement]); the entry key settles which of them every device keeps, as a device that kept its
     * own would send it back each time it heard of the other.
     */
    override fun merge(local: ActivitySessionPayload, incoming: ActivitySessionPayload) = maxOf(
        local,
        incoming,
        compareBy<ActivitySessionPayload>({ it.endedAt }, { it.duration }, { it.startedAt }, { it.entryKey }),
    )

    override suspend fun apply(writes: LocalWrites, key: String, payload: ActivitySessionPayload): ApplyOutcome {
        val entryId = writes.entryId(writes.database.entryFollowingReplacement(payload.entryKey, payload.startedAt))
            .idOr { return it }
        writes.database.sync_applyQueries.upsertActivitySession(
            sessionId = payload.sessionId,
            entryId = entryId,
            startedAt = payload.startedAt,
            endedAt = payload.endedAt,
            duration = payload.duration,
        )
        return ApplyOutcome.Applied(LocalRef.of(payload.sessionId))
    }

    override fun entryKeyOf(payload: ActivitySessionPayload) = payload.entryKey
}

/**
 * Session segments, keyed by session id, chapter key, local date and time zone. Local ref:
 * `[session_id, chapter_id, local_date, time_zone_id]`, with the chapter's URL for `chapter_id` once the chapter is gone,
 * and null for the time of chapters that went before their URL was kept.
 */
object ActivitySegmentKind : SyncedKind<ActivitySegmentPayload>(
    "activity.segment",
    1,
    ActivitySegmentPayload.serializer(),
    Absence.KEEP,
) {
    private val ref =
        listOf("NEW.session_id", "coalesce(NEW.chapter_id, NEW.chapter_url)", "NEW.local_date", "NEW.time_zone_id")

    override val dataGroup = DataGroup.STATISTICS

    override val capture = listOf(
        CaptureTrigger("activity_segments", Event.INSERT, ref),
        CaptureTrigger(
            "activity_segments",
            Event.UPDATE,
            ref,
            fields = listOf(Field(5, "started_at"), Field(6, "ended_at"), Field(7, "duration")),
            // A segment whose chapter goes changes only what it is named by here
            condition = "NEW.chapter_id IS NOT NULL",
        ),
    )

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<ActivitySegmentPayload> {
        val row = reads.database.sync_local_rowsQueries
            .activitySegmentRow(
                sessionId = ref.text(0),
                chapterId = ref.longOrNull(1),
                chapterUrl = ref.textOrNull(1).takeIf { ref.longOrNull(1) == null },
                localDate = ref.text(2),
                timeZoneId = ref.text(3),
            )
            .awaitAsOneOrNull()
            ?: return LocalRead.Missing
        val session = reads.database.sync_local_rowsQueries.activitySessionRow(row.session_id).awaitAsOneOrNull()
            ?: return LocalRead.Missing
        val entryKey = reads.entryKey(session.entry_id) ?: return LocalRead.NotSynced
        val recorded = reads.recorded(this, ref)
        val chapterKey = row.chapter_id
            ?.let { reads.chapterKey(it) }
            ?.let { reads.database.recordedChapterKey(it, recorded?.chapterKey) }
            ?: row.chapter_url?.let { recorded?.chapterKey ?: reads.chapterKey(entryKey, it) }
        return LocalRead.Found(
            key = RecordKeys.derive(name, row.session_id, chapterKey.orEmpty(), row.local_date, row.time_zone_id),
            parents = listOfNotNull(
                RecordRef(ActivitySessionKind, LocalRef.of(row.session_id)),
                row.chapter_id?.let { RecordRef(ChapterKind, ChapterKind.ref(it)) },
            ),
        ) { previous, _ ->
            ActivitySegmentPayload(
                sessionId = row.session_id,
                chapterKey = chapterKey,
                localDate = row.local_date,
                timeZoneId = row.time_zone_id,
                startedAt = row.started_at,
                endedAt = row.ended_at,
                duration = row.duration,
                chapterUrl = row.chapter_url ?: previous?.chapterUrl,
            )
        }
    }

    override fun merge(local: ActivitySegmentPayload, incoming: ActivitySegmentPayload) = maxOf(
        local,
        incoming,
        compareBy<ActivitySegmentPayload>(
            { it.endedAt },
            { it.duration },
            { it.startedAt },
            { it.chapterUrl.orEmpty() },
        ),
    )

    override suspend fun apply(writes: LocalWrites, key: String, payload: ActivitySegmentPayload): ApplyOutcome {
        val _ = writes.activitySession(payload.sessionId).idOr { return it }
        val chapterId = writes.chapterOfActivity(payload.chapterKey, payload.chapterUrl)?.idOr { return it }
        val chapterUrl = payload.chapterUrl.takeIf { chapterId == null }
        val queries = writes.database.sync_applyQueries
        queries.deleteActivitySegment(payload.sessionId, chapterId, chapterUrl, payload.localDate, payload.timeZoneId)
        queries.insertActivitySegment(
            sessionId = payload.sessionId,
            chapterId = chapterId,
            localDate = payload.localDate,
            timeZoneId = payload.timeZoneId,
            startedAt = payload.startedAt,
            endedAt = payload.endedAt,
            duration = payload.duration,
            chapterUrl = chapterUrl,
        )
        return ApplyOutcome.Applied(
            LocalRef.of(payload.sessionId, chapterId ?: chapterUrl, payload.localDate, payload.timeZoneId),
        )
    }

    override fun wholeOf(payload: ActivitySegmentPayload) =
        RecordOfKind(ActivitySessionKind, ActivitySessionKind.key(payload.sessionId))
}

/**
 * Completion events. The local event id is built from local row ids, which differ per device, so the key is built
 * again from the entry and chapter keys, the time and the cause. Local ref: `[event_id]`.
 */
object ActivityCompletionKind : SyncedKind<ActivityCompletionPayload>(
    "activity.completion",
    1,
    ActivityCompletionPayload.serializer(),
    Absence.KEEP,
) {
    override val dataGroup = DataGroup.STATISTICS

    override val capture = listOf(CaptureTrigger("activity_completion_events", Event.INSERT, listOf("NEW.event_id")))

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<ActivityCompletionPayload> {
        val row = reads.database.sync_local_rowsQueries.activityCompletionRow(ref.text(0)).awaitAsOneOrNull()
            ?: return LocalRead.Missing
        val current = reads.entryKey(row.entry_id) ?: return LocalRead.NotSynced
        val recorded = reads.recorded(this, ref)
        val entryKey = reads.database.recordedEntryKey(current, recorded?.entryKey, row.occurred_at)
        val chapterKey = row.chapter_id
            ?.let { reads.chapterKey(it) }
            ?.let { reads.database.recordedChapterKey(it, recorded?.chapterKey) }
            ?: row.chapter_url?.let { recorded?.chapterKey ?: reads.chapterKey(current, it) }
        return LocalRead.Found(
            key = RecordKeys.derive(name, entryKey, chapterKey.orEmpty(), row.occurred_at.toString(), row.cause),
            parents = listOfNotNull(
                RecordRef(EntryKind, EntryKind.ref(row.entry_id)),
                row.chapter_id?.let { RecordRef(ChapterKind, ChapterKind.ref(it)) },
                row.session_id?.let { RecordRef(ActivitySessionKind, LocalRef.of(it)) },
            ),
        ) { previous, _ ->
            ActivityCompletionPayload(
                entryKey = entryKey,
                chapterKey = chapterKey,
                sessionId = row.session_id,
                occurredAt = row.occurred_at,
                localDate = row.local_date,
                timeZoneId = row.time_zone_id,
                cause = row.cause,
                chapterUrl = row.chapter_url ?: previous?.chapterUrl,
            )
        }
    }

    /** An event never changes once it happened. */
    override fun merge(local: ActivityCompletionPayload, incoming: ActivityCompletionPayload) =
        local.copy(chapterUrl = local.chapterUrl ?: incoming.chapterUrl)

    /**
     * Stored under its record key, which is the same on every device, as this device's event ID for it. A completion
     * of the same chapter at the same moment is this one already, under another event ID: the one this device recorded
     * it from, or one written for another record of it, as a device that records its rows with no record to keep the
     * replaced entry's key by ([recordedEntryKey]) names the entry that replaced it. That row stays the only one, now
     * this record's.
     */
    override suspend fun apply(writes: LocalWrites, key: String, payload: ActivityCompletionPayload): ApplyOutcome {
        val entryId = writes.entryId(writes.database.entryFollowingReplacement(payload.entryKey, payload.occurredAt))
            .idOr { return it }
        val chapterId = writes.chapterOfActivity(payload.chapterKey, payload.chapterUrl)?.idOr { return it }
        val chapterUrl = payload.chapterUrl.takeIf { chapterId == null }
        val _ = payload.sessionId?.let { writes.activitySession(it).idOr { outcome -> return outcome } }
        val here = if (chapterId != null || chapterUrl != null) {
            writes.database.sync_applyQueries
                .activityCompletionAt(entryId, chapterId, chapterUrl, payload.occurredAt, payload.cause)
                .awaitAsOneOrNull()
        } else {
            null
        }
        if (here != null) return ApplyOutcome.Applied(LocalRef.of(here))
        writes.database.sync_applyQueries.insertActivityCompletion(
            eventId = key,
            entryId = entryId,
            chapterId = chapterId,
            sessionId = payload.sessionId,
            occurredAt = payload.occurredAt,
            localDate = payload.localDate,
            timeZoneId = payload.timeZoneId,
            cause = payload.cause,
            chapterUrl = chapterUrl,
        )
        return ApplyOutcome.Applied(LocalRef.of(key))
    }

    override fun entryKeyOf(payload: ActivityCompletionPayload) = payload.entryKey
}

/**
 * The chapter [key] of activity, null when it names none or, where the device that sent it knew only the chapter's
 * [url], when the account holds no record of that chapter.
 */
private suspend fun LocalWrites.chapterOfActivity(key: String?, url: String?): Resolved? = key
    ?.let { chapterId(database.chapterFollowingMove(it)) }
    ?.takeUnless { it is Resolved.Missing && url != null }
