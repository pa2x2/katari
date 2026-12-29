package app.katari.sync.client.kind.chapter

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.core.common.extensions.EMPTY
import app.katari.localtitle.chapter.chapterPlace
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.idOr
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.capture.CaptureTrigger.Event
import app.katari.sync.client.capture.CaptureTrigger.Field
import app.katari.sync.client.capture.CaptureTrigger.Owner
import app.katari.sync.client.capture.CaptureTrigger.Rows
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.merge.RowPlace
import app.katari.sync.client.merge.fieldOfNewer
import app.katari.sync.client.merge.latest
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.RecordRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.data.ChapterRow
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.RecordKeys
import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.json.JsonObject
import tachiyomi.domain.entry.model.ChapterNumber
import tachiyomi.domain.entry.model.joinedScanlators

/**
 * Chapters, keyed by their entry's key and URL. Local ref: `[chapters._id]`.
 *
 * Every chapter of an entry in the Library syncs, so each device holds the list as the devices that refreshed the entry
 * found it, with when each chapter was first found: a device that refreshes it for the first time takes as new releases
 * only the chapters none of them found, and a device that never refreshed it shows the same list, and the same Updates,
 * without refreshing. Rows come from source refreshes, which are no change but for what they find: read and bookmark
 * are captured, as is a new row of an entry in the Library or one that arrives already marked (a restore, a migration),
 * and the rows an entry held before it joined the Library or moved to another profile in it. A refresh that lists a
 * chapter holding stand-ins for the source's details (`chapters_placeholder_details`) has its record read again, as no
 * edit. A chapter the source dropped keeps its record, since a refresh never deletes anything on other devices. A
 * chapter a refresh moved to another URL takes its record's marks to the record under its new key, which names the URL
 * it had ([ChapterPayload.renamedFrom]); the record under its old key is deleted in favour of it, so no device makes
 * the chapter again at that URL, and records naming the old key apply to the new one.
 *
 * A chapter of the local source has a row where its file is on the device or the account keeps it, which may be made
 * after its record came, as [EntryKind]'s: marks no edit here touched are the record's until the row takes them in.
 */
object ChapterKind : SyncedKind<ChapterPayload>(LocalReads.CHAPTER, 1, ChapterPayload.serializer(), Absence.KEEP) {
    override val capture = listOf(
        CaptureTrigger("chapters", Event.INSERT, listOf("NEW._id"), condition = "NEW.read = 1 OR NEW.bookmark = 1"),
        // Unmarked, as a refresh brings it: whether it is read stays whatever any device made it
        CaptureTrigger(
            "chapters",
            Event.INSERT,
            listOf("NEW._id"),
            condition = "NEW.read = 0 AND NEW.bookmark = 0 AND " +
                "EXISTS (SELECT 1 FROM main.entries WHERE _id = NEW.entry_id AND favorite = 1)",
            personsEdit = false,
        ),
        // The entry joined the Library, or moved to another profile, which keys its chapters anew: the chapters it
        // lists are recorded as a refresh brings them
        CaptureTrigger(
            "entries",
            Event.UPDATE,
            listOf("CHAPTER._id"),
            fields = listOf(Field(Field.EVERY, "favorite", "profile_id")),
            condition = "NEW.favorite = 1",
            personsEdit = false,
            rows = Rows("chapters", "CHAPTER", "CHAPTER.entry_id = NEW._id"),
        ),
        CaptureTrigger(
            "chapters",
            Event.UPDATE,
            listOf("NEW._id"),
            fields = listOf(Field(3, "read"), Field(4, "bookmark")),
        ),
        // A refresh moved the chapter to another URL: a record of it follows it there ([renamedFrom]), while one never
        // marked stays without one, as every device's refresh moves it alike
        CaptureTrigger(
            "chapters",
            Event.UPDATE,
            listOf("NEW._id"),
            fields = listOf(Field(2, "url")),
            condition = "EXISTS (SELECT 1 FROM main.sync_records " +
                "WHERE kind = '${LocalReads.CHAPTER}' AND local_ref = json_array(NEW._id))",
        ),
        // Marking a chapter read notes it right after writing the read, which a drain may already have taken
        CaptureTrigger("chapters_marked_read", Event.INSERT, listOf("NEW.chapter_id"), personsEdit = false),
        // The source listed a chapter that held stand-ins for its details, so devices that create it get the source's
        CaptureTrigger(
            "chapters_placeholder_details",
            Event.DELETE,
            listOf("OLD.chapter_id"),
            owners = listOf(Owner.chapter()),
            personsEdit = false,
        ),
    )

    fun ref(chapterId: Long): LocalRef = LocalRef.of(chapterId)

    override suspend fun key(reads: LocalReads, ref: LocalRef): String? = reads.chapterKey(ref.long(0))

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<ChapterPayload> {
        val row = reads.database.sync_local_rowsQueries.chapterRow(ref.long(0)).awaitAsOneOrNull()
            ?: return LocalRead.Missing
        val entryKey = reads.entryKey(row.entry_id) ?: return LocalRead.NotSynced
        val key = reads.chapterKey(entryKey, row.url)
        val isLocal = reads.isLocal(row.entry_id)
        val renamed = renamedFrom(reads, ref, key, entryKey)
        return LocalRead.Found(
            key = key,
            parents = listOf(RecordRef(EntryKind, EntryKind.ref(row.entry_id))),
            replaces = renamed?.key,
        ) { previous, stamps ->
            fun field(number: Int, value: Boolean, held: Stamped<Boolean>?) =
                if (isLocal) stamps.editedField(number, value, held) else stamps.field(number, value, held)

            val before = previous ?: renamed?.payload
            val payload = payload(
                row = row,
                entryKey = entryKey,
                read = field(3, row.read, before?.read),
                bookmark = field(4, row.bookmark, before?.bookmark),
                previousDetails = before?.details,
                previousHasMusic = before?.hasMusic,
                previousPreviewShape = before?.previewShape,
                previousAvailability = before?.availability,
                renamedFrom = previous?.renamedFrom ?: renamed?.payload?.url,
                moves = maxOf(previous?.moves ?: 0, renamed?.payload?.moves?.plus(1) ?: 0),
            )
            if (isLocal) payload.ofLocalSource(row, before) else payload
        }
    }

    /**
     * A chapter the source dropped and lists again, or whose entry was removed as cache and is back, has a new row
     * nobody marked, while its record keeps the marks of the one before: the row takes them.
     */
    override suspend fun rejoin(reads: LocalReads, ref: LocalRef) {
        val records = reads.database.sync_recordsQueries
        val key = key(reads, ref) ?: return
        val record = records.getByKey(key).awaitAsOneOrNull() ?: return
        if (record.deleted || record.local_ref == null || record.local_ref == ref.json) return
        if (records.getByLocalRef(name, ref.json).awaitAsOneOrNull() != null) return
        val held = decode(record.payload)
        val queries = reads.database.sync_applyQueries
        queries.addChapterMarks(read = held.read.value, bookmark = held.bookmark.value, chapterId = ref.long(0))
        if (held.isMarkedRead) queries.markChapterRead(ref.long(0))
    }

    /**
     * This record of the chapter [row] of the local source, without where this device keeps the chapter's still. When
     * the chapter was found and that it was marked read stay as [previous] has them where the row, made since, doesn't
     * know them yet.
     */
    private fun ChapterPayload.ofLocalSource(row: ChapterRow, previous: ChapterPayload?) = copy(
        dateFetch = previous?.dateFetch?.takeIf { it > 0 } ?: dateFetch,
        markedReadAt = if (read.value && !row.read) previous?.markedReadAt else markedReadAt,
        details = details?.copy(previewUrl = null),
    )

    /**
     * The record that holds the row [ref] under another URL of the same entry, [key] being the row's now: a refresh
     * moved the chapter there, so that record's marks, with the times they were made, are the chapter's, and the
     * record is deleted in favour of the one under [key].
     */
    private suspend fun renamedFrom(reads: LocalReads, ref: LocalRef, key: String, entryKey: String) =
        heldBeforeMove(reads, ref, key)?.takeIf { it.payload.entryKey == entryKey }

    /**
     * The record of the chapter [row] of [entryKey], with its marks as [read] and [bookmark]. Details the row holds
     * only stand-ins for are [previousDetails], [previousHasMusic], [previousPreviewShape] and [previousAvailability]:
     * stand-ins would replace the source's details on every device that creates the chapter from the record.
     */
    internal fun payload(
        row: ChapterRow,
        entryKey: String,
        read: Stamped<Boolean>,
        bookmark: Stamped<Boolean>,
        previousDetails: ChapterDetails?,
        previousHasMusic: Boolean?,
        previousPreviewShape: ChapterPreviewShape?,
        previousAvailability: ChapterAvailability?,
        renamedFrom: String?,
        moves: Int,
    ) = ChapterPayload(
        entryKey = entryKey,
        url = row.url,
        read = read,
        bookmark = bookmark,
        metadata = ChapterMetadata(
            name = row.name,
            number = row.chapter_number,
            scanlator = row.scanlators.joinedScanlators(),
            dateUpload = row.date_upload,
        ),
        dateFetch = row.date_fetch,
        sourceOrder = row.source_order,
        markedReadAt = read.at.takeIf { row.read && row.marked_read },
        details = if (row.placeholder_details) {
            previousDetails
        } else {
            ChapterDetails(
                memo = row.memo,
                summary = row.summary,
                previewUrl = row.preview_url,
                kind = row.kind,
                group = row.group_key?.let { key ->
                    ChapterGroup(key = key, title = row.group_title!!, position = row.group_position!!)
                },
                dateText = row.date_text,
            )
        },
        renamedFrom = renamedFrom,
        moves = moves,
        hasMusic = if (row.placeholder_details) previousHasMusic else row.has_music,
        scanlators = ChapterScanlators(row.scanlators),
        previewShape = if (row.placeholder_details) {
            previousPreviewShape
        } else {
            ChapterPreviewShape(row.preview_aspect_ratio)
        },
        availability = if (row.placeholder_details) {
            previousAvailability
        } else {
            ChapterAvailability(access = row.access, unlockAt = row.unlock_at, note = row.note)
        },
        numberText = row.number_text,
        language = row.language,
    )

    /**
     * A chapter two devices found at different times was found at the later one: a release either device shows in
     * Updates is shown by both, while back catalogue listed by both stays before its entry joined the Library.
     */
    override fun merge(local: ChapterPayload, incoming: ChapterPayload): ChapterPayload {
        val read = latest(local.read, incoming.read)
        return local.copy(
            read = read,
            markedReadAt = read.at.takeIf { it == local.markedReadAt || it == incoming.markedReadAt },
            bookmark = latest(local.bookmark, incoming.bookmark),
            metadata = fieldOfNewer(serializer, local, incoming) { it.metadata },
            dateFetch = maxOf(local.dateFetch, incoming.dateFetch),
            // A copy from a device that doesn't know the place or the details, or holds only stand-ins for the details,
            // never takes them away
            sourceOrder = fieldOfNewer(serializer, local, incoming) { it.sourceOrder }
                ?: local.sourceOrder
                ?: incoming.sourceOrder,
            details = fieldOfNewer(serializer, local, incoming) { it.details } ?: local.details ?: incoming.details,
            renamedFrom = fieldOfNewer(serializer, local, incoming) { it.renamedFrom }
                ?: local.renamedFrom
                ?: incoming.renamedFrom,
            hasMusic = fieldOfNewer(serializer, local, incoming) { it.hasMusic } ?: local.hasMusic ?: incoming.hasMusic,
            scanlators = fieldOfNewer(serializer, local, incoming) { it.scanlators }
                ?: local.scanlators
                ?: incoming.scanlators,
            previewShape = fieldOfNewer(serializer, local, incoming) { it.previewShape }
                ?: local.previewShape
                ?: incoming.previewShape,
            availability = fieldOfNewer(serializer, local, incoming) { it.availability }
                ?: local.availability
                ?: incoming.availability,
            numberText = fieldOfNewer(serializer, local, incoming) { it.numberText }
                ?: local.numberText
                ?: incoming.numberText,
            language = fieldOfNewer(serializer, local, incoming) { it.language } ?: local.language ?: incoming.language,
            moves = maxOf(local.moves, incoming.moves),
        )
    }

    // Marks made at the chapter's old URL by a device that hadn't heard of the move yet are marks at the new one
    override val moveInto: ((ChapterPayload, ChapterPayload) -> ChapterPayload) = { edits, replacement ->
        edits.copy(
            entryKey = replacement.entryKey,
            url = replacement.url,
            renamedFrom = replacement.renamedFrom,
            moves = replacement.moves,
        )
    }

    override fun editedAt(payload: ChapterPayload, at: HybridTimestamp) = if (payload.read.at > payload.bookmark.at) {
        payload.copy(
            read = payload.read.copy(at = at),
            markedReadAt = at.takeIf { payload.isMarkedRead },
        )
    } else {
        payload.copy(bookmark = payload.bookmark.copy(at = at))
    }

    override fun placeOf(payload: ChapterPayload) = RowPlace(
        moves = payload.moves,
        movedFrom = payload.renamedFrom?.let { RecordKeys.derive(LocalReads.CHAPTER, payload.entryKey, it) },
    )

    /**
     * Creates the row, and its group when this device lists none of that key, from the record's metadata and details
     * when the entry wasn't refreshed here, where the record's device has it in the list; a refresh overrides all but
     * when it was found, which every device takes from the record. A row that holds stand-ins a record without details
     * left (`chapters_placeholder_details`) takes the details of the first record that carries them. A row still at
     * the URL the chapter was renamed from takes the new one, as this device's own refresh would give it, keeping
     * what hangs off it here, and its reading position goes along unless one is kept at the new URL already.
     */
    override suspend fun apply(writes: LocalWrites, key: String, payload: ChapterPayload): ApplyOutcome {
        val entryId = writes.entryId(payload.entryKey).idOr { return it }
        val queries = writes.database.sync_applyQueries
        val metadata = payload.metadata
        val details = payload.details
        val existing = queries.chapterId(entryId, payload.url).awaitAsOneOrNull()
            ?: payload.renamedFrom?.let { renamedFrom ->
                queries.chapterId(entryId, renamedFrom).awaitAsOneOrNull()?.also { chapterId ->
                    queries.renameChapter(url = payload.url, chapterId = chapterId)
                    queries.moveChapterProgress(entryId = entryId, oldUrl = renamedFrom, newUrl = payload.url)
                }
            }
        if (existing == null && !writes.hasFileOf(entryId, payload.url)) return ApplyOutcome.Applied(null)
        val written = details?.takeIf {
            existing == null || queries.chapterHoldsPlaceholderDetails(existing).awaitAsOne()
        }
        written?.group?.let { queries.addChapterGroup(entryId, it.key, it.title, it.position) }
        val chapterId = if (existing == null) {
            val place = payload.sourceOrder
            val number = ChapterNumber.of(metadata.number, payload.numberText)
            if (place != null && queries.chapterHoldsPlace(entryId, place).awaitAsOne()) {
                queries.freeChapterPlace(entryId, place).await()
            }
            queries.insertChapter(
                entryId = entryId,
                url = payload.url,
                name = metadata.name,
                read = payload.read.value,
                bookmark = payload.bookmark.value,
                chapterNumber = number.decimal,
                scanlators = payload.scanlators?.names
                    ?: listOfNotNull(metadata.scanlator?.takeIf(String::isNotBlank)),
                dateUpload = metadata.dateUpload,
                dateFetch = payload.dateFetch,
                sourceOrder = place ?: queries.placeAfterChapters(entryId).awaitAsOne(),
                memo = details?.memo ?: JsonObject.EMPTY,
                summary = details?.summary,
                previewUrl = details?.previewUrl,
                previewAspectRatio = payload.previewShape?.aspectRatio,
                kind = details?.kind ?: 0,
                groupKey = details?.group?.key,
                dateText = details?.dateText,
                hasMusic = payload.hasMusic ?: false,
                access = payload.availability?.access ?: 0,
                unlockAt = payload.availability?.unlockAt,
                note = payload.availability?.note,
                numberText = number.text,
                language = payload.language,
            ).awaitAsOne().also { if (details == null) queries.notePlaceholderChapterDetails(it) }
        } else {
            written?.let {
                queries.fillChapterDetails(
                    memo = it.memo,
                    summary = it.summary,
                    previewUrl = it.previewUrl,
                    previewAspectRatio = payload.previewShape?.aspectRatio,
                    kind = it.kind,
                    groupKey = it.group?.key,
                    dateText = it.dateText,
                    hasMusic = payload.hasMusic ?: false,
                    access = payload.availability?.access ?: 0,
                    unlockAt = payload.availability?.unlockAt,
                    note = payload.availability?.note,
                    chapterId = existing,
                ).await()
            }
            if (written == null) {
                payload.availability?.let {
                    queries.updateChapterAccess(
                        access = it.access,
                        unlockAt = it.unlockAt,
                        note = it.note,
                        chapterId = existing,
                    )
                }
            }
            val wasRead = queries.chapterRead(existing).awaitAsOne()
            queries.updateChapterMarks(
                read = payload.read.value,
                bookmark = payload.bookmark.value,
                dateFetch = payload.dateFetch,
                chapterId = existing,
            )
            if (payload.read.value && !wasRead) writes.chapterRead(entryId, existing, payload.isMarkedRead)
            existing
        }
        if (payload.isMarkedRead) queries.markChapterRead(chapterId) else queries.unmarkChapterRead(chapterId)
        queries.noteNewChapter(dateFetch = payload.dateFetch, entryId = entryId)
        return ApplyOutcome.Applied(ref(chapterId))
    }

    /** Whether the chapter at [url] can be read here: always, but for one of a local title the account doesn't keep. */
    private suspend fun LocalWrites.hasFileOf(entryId: Long, url: String): Boolean {
        val title = localTitle(entryId) ?: return true
        val path = title.entryType?.let { chapterPlace(it, url) }?.path ?: return false
        return database.sync_local_sourceQueries.fileExists(title.type, title.folder, path).awaitAsOne()
    }

    override fun entryKeyOf(payload: ChapterPayload) = payload.entryKey
}
