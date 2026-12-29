package app.katari.sync.client.apply

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.arrival.ArrivalNotes
import app.katari.sync.client.firstsync.SettingsWinner
import app.katari.sync.client.kind.SyncKinds
import app.katari.sync.client.kind.activity.ActivitySessionKind
import app.katari.sync.client.kind.category.CategoryKind
import app.katari.sync.client.kind.category.returnTitles
import app.katari.sync.client.kind.chapter.ChapterKind
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.profile.LocalProfileDeletion
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.kind.profile.accountProfile
import app.katari.sync.client.kind.question.QuestionDetection
import app.katari.sync.client.kind.question.QuestionKind
import app.katari.sync.client.kind.question.deletionInQuestion
import app.katari.sync.client.kind.replacement.carry.MigrationCarryRules
import app.katari.sync.client.kind.replacement.carry.ReplacedEntryEdits
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.merge.merge
import app.katari.sync.client.outbox.EditStamper
import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.part.OffParts
import app.katari.sync.client.payload.SourceReference
import app.katari.sync.client.readelsewhere.ChaptersReadElsewhere
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.RecordFiles
import app.katari.sync.client.record.RecordGroups
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.record.newChangeId
import app.katari.sync.client.setting.apply.SettingWrites
import app.katari.sync.client.setting.read.SettingReads
import app.katari.sync.client.setting.scope.SettingsArea
import app.katari.sync.data.Sync_pending
import app.katari.sync.protocol.clock.HybridLogicalClock
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.protocol.record.RecordEnvelope
import app.katari.sync.protocol.record.SequencedRecord
import app.katari.sync.records.RecordKeys
import app.katari.sync.records.library.ProfilePayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.payload.Tombstone
import app.katari.sync.records.payload.newestEdit
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.protobuf.ProtoBuf
import tachiyomi.data.Database
import tachiyomi.domain.source.identity.SourceIdScheme

/**
 * Applies pulled records inside one transaction: merges each with the copy this device stores (which holds its own
 * edits not pushed yet), writes the result to the local rows, and stores it as the record's new copy.
 *
 * A record is stored as merged even when its rows can't be written yet, so the device's copy always holds every edit
 * it has seen. Its rows wait in `sync_pending` for what they need: the record they refer to ([HoldReason.PARENT],
 * retried as soon as that record is applied), or a reason that passes by itself, retried with each sync. A record of
 * a kind or kind version this app can't read is held as received and not merged at all, and while it waits this
 * device's own changes to that record are not pushed, so its older format never replaces the newer one.
 *
 * The merged copy is pushed back only when it holds edits the incoming copy lacks; a record this device had no
 * unpushed edits of is stored exactly as received and produces nothing to push.
 *
 * Applying a record that throws fails as [RecordApplyFailure], naming that record even when it was written on behalf of
 * another, as a parent is when its child resolves it. The transaction then runs again with the record in [failing],
 * which holds it aside ([HoldReason.FAILED]) as far as the failure got, and every other record applies (D067).
 *
 * A record of a part of the account this device chose not to sync ([OffParts]) is held as received
 * ([HoldReason.TURNED_OFF]) and not merged: its local row isn't written, and merging into the stored copy alone would
 * pair the row's values with the account's edit times the next time the row is drained. [followChoices] takes it in
 * once the part is synced again.
 */
internal class ApplySession(
    override val database: Database,
    override val settings: SettingWrites,
    private val profileDeletion: LocalProfileDeletion,
    override val migrationRules: MigrationCarryRules,
    override val activeProfileId: Long,
    private val parts: OffParts,
    override val device: DeviceId,
    private val appVersion: String,
    private val failing: Map<String, FailedStage>,
    private val settingReads: SettingReads,
    /** Where a change from another device is noted; null in a session that applies no arrivals, such as a choice's. */
    private val arrivals: ArrivalNotes?,
    private val now: () -> Long,
) : LocalWrites {
    override val isArriving get() = arrivals != null
    private val resolving = HashSet<String>()
    private val questions = QuestionDetection(this)
    override val replacedEntries = ReplacedEntryEdits(this, parts)
    private val movedEdits = MovedRecordEdits(this, parts)
    private val afterRecords = LinkedHashMap<String, AfterRecords>()
    private val readHere = LinkedHashMap<Long, LinkedHashSet<Long>>()
    private val markedHere = LinkedHashMap<Long, LinkedHashSet<Long>>()
    private val localTitles = HashMap<Long, LocalTitleId?>()

    /** The profiles deleted here, each with what deletes its files and settings once the transaction has committed. */
    val deletedProfiles = LinkedHashMap<Long, suspend () -> Unit>()

    /** The records whose removal of something here goes ahead. */
    private val removing = HashSet<String>()

    /** The newest edit taken in, which this device's later edits must be stamped after. */
    var newestSeen: HybridTimestamp? = null
        private set

    suspend fun receive(record: SequencedRecord) {
        val envelope = record.record
        if (failing[envelope.key] == FailedStage.STORING) return hold(record, HoldReason.FAILED)
        val kind = SyncKinds.named(envelope.kind)
        if (kind == null || !kind.reads(envelope.kindVersion)) return hold(record, HoldReason.UNREADABLE)
        receive(kind, record)
    }

    /** Takes in [record], held because it removes something here ([HoldReason.REMOVAL]), which now goes. */
    suspend fun receiveRemoval(record: SequencedRecord) {
        removing += record.record.key
        receive(record)
    }

    /**
     * Keeps what [record], held as [receiveRemoval]'s is, would remove here, and brings it back on every device: this
     * device's copy counts as edited now, after the removal, which is then merged under it.
     */
    suspend fun keepRemoved(record: SequencedRecord) {
        val envelope = record.record
        val kind = SyncKinds.named(envelope.kind) ?: return
        val stored = database.sync_recordsQueries.getByKey(envelope.key).awaitAsOneOrNull()
            ?.takeUnless { it.deleted } ?: return
        kind.newestEdit(RecordState.of(envelope.deleted, envelope.payload))?.let(::see)
        keep(kind, envelope.key, stored.payload)
        receive(record)
    }

    private suspend fun <P : Any> keep(kind: SyncedKind<P>, key: String, payload: ByteArray) =
        change(kind, key, kind.kept(kind.decode(payload), newEdit()))

    /**
     * Applies again what waits for a reason that may have passed: an update, the clock, a reference, a profile. A
     * record whose copy here already holds what was received is written from that copy, which keeps the edits it has
     * waiting to be pushed and the server copy it is based on: a record held after it was merged, or one this device
     * pushed an edit of since, would otherwise be based on the older copy held again, and its next push refused as
     * stale. A newer one received is merged first.
     */
    suspend fun retryHeld() {
        database.sync_pendingQueries.retryable(appVersion).awaitAsList().forEach { held -> retry(held) }
    }

    /**
     * Tries [held] again: writes the stored copy it was held after storing, or receives it whole when it was held
     * before this device stored it, as a deletion waiting for the record its edits move to ([MovedRecordEdits]).
     */
    private suspend fun retry(held: Sync_pending) {
        database.sync_pendingQueries.release(held.record_key)
        val record = ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), held.record)
        val stored = database.sync_recordsQueries.getByKey(held.record_key).awaitAsOneOrNull()
        if (stored != null && stored.based_on >= record.sequence) {
            val _ = reapply(held.record_key, held)
        } else {
            receive(record)
        }
    }

    private suspend fun <P : Any> receive(kind: SyncedKind<P>, record: SequencedRecord) {
        val envelope = record.record
        var stage = FailedStage.STORING
        try {
            val incoming = RecordState.of(envelope.deleted, envelope.payload)
            // Decoded once for every check and write below, which a first sync does for each of a library's records
            val received = (incoming as? RecordState.Live)?.let { kind.decode(it.bytes) }
            val off = when (incoming) {
                is RecordState.Live -> parts.isOff(kind, checkNotNull(received))
                is RecordState.Deleted -> parts.isOff(kind, envelope.key, incoming)
            }
            if (off) return hold(record, HoldReason.TURNED_OFF)
            val edited = if (received != null) newestEdit(kind.serializer, received) else kind.newestEdit(incoming)
            if (edited != null && edited.physicalMillis - now() > HybridLogicalClock.MAX_AHEAD.inWholeMilliseconds) {
                return hold(record, HoldReason.AHEAD)
            }
            edited?.let(::see)
            database.sync_pendingQueries.release(envelope.key)

            val earlier = database.sync_recordsQueries.getByKey(envelope.key).awaitAsOneOrNull()
            val earlierState = earlier?.let { RecordState.of(it.deleted, it.payload) }
            movedEdits.waitsFor(kind, envelope.key, earlierState, incoming)?.let { replacement ->
                return hold(record, HoldReason.PARENT, waitsFor = replacement)
            }
            questions.detect(kind, envelope.key, earlier, incoming)
            val stored = database.sync_recordsQueries.getByKey(envelope.key).awaitAsOneOrNull()
            val local = stored?.let { RecordState.of(it.deleted, it.payload) }
            val merged = movedEdits.settled(kind, local, incoming, local?.let { kind.merge(it, incoming) } ?: incoming)
            if (stored?.local_ref != null && envelope.key !in removing && removes(kind, received, local, merged)) {
                return hold(record, HoldReason.REMOVAL)
            }
            // A record new here is the incoming copy itself
            val holdsLocalEdits = merged !== incoming && !kind.sameRecord(merged, incoming)
            val payload = if (holdsLocalEdits) merged.bytes else envelope.payload
            val mergedPayload = if (merged ===
                incoming
            ) {
                received
            } else {
                (merged as? RecordState.Live)?.let { kind.decode(it.bytes) }
            }
            val group = if (mergedPayload != null) {
                RecordGroups.of(kind, envelope.key, mergedPayload)
            } else {
                RecordGroups.of(kind.name, envelope.key, merged.deleted, payload)
            }
            database.sync_recordsQueries.storeMerged(
                recordKey = envelope.key,
                kind = kind.name,
                localRef = stored?.local_ref,
                kindVersion = kind.version.toLong(),
                payload = payload,
                deleted = merged.deleted,
                basedOn = record.sequence,
                changeId = if (holdsLocalEdits) newChangeId() else null,
                basePayload = envelope.payload,
                recordGroup = group,
            )
            stage = FailedStage.WRITING
            val outcome = when {
                envelope.key in failing -> ApplyOutcome.Held(HoldReason.FAILED)
                mergedPayload != null -> writeLive(kind, envelope.key, mergedPayload)
                else -> write(kind, envelope.key, merged, stored?.local_ref)
            }
            settle(kind, envelope.key, outcome, stored?.local_ref, record)
            if (outcome is ApplyOutcome.Applied && mergedPayload != null) {
                val before = (local as? RecordState.Live)?.let { kind.decode(it.bytes) }
                replacedEntries.carry(kind, envelope.key, mergedPayload, before)
            }
            movedEdits.carry(kind, local, incoming, merged)
        } catch (e: Exception) {
            throw failure(envelope.key, stage, e)
        }
    }

    /**
     * Whether [merged], with [received] merged into [local], takes away something here: a title out of the library or
     * out of a merge, or a whole profile.
     */
    private suspend fun <P : Any> removes(
        kind: SyncedKind<P>,
        received: P?,
        local: RecordState?,
        merged: RecordState,
    ): Boolean = when {
        local !is RecordState.Live -> false
        // One changed here since is asked about by its question, and stays meanwhile
        kind === ProfileKind ->
            merged is RecordState.Deleted &&
                !database.deletionInQuestion(ProfileKind.decode(local.bytes).uuid)
        merged !is RecordState.Live || received == null -> false
        else ->
            kind.isRemoved(received) && kind.isRemoved(kind.decode(merged.bytes)) &&
                !kind.isRemoved(kind.decode(local.bytes))
    }

    private suspend fun <P : Any> carry(kind: SyncedKind<P>, key: String, state: RecordState.Live) {
        replacedEntries.carry(kind, key, kind.decode(state.bytes))
    }

    override suspend fun reapply(key: String) {
        val _ = reapply(key, database.sync_pendingQueries.get(key).awaitAsOneOrNull())
    }

    /** Writes the record [key] as this device stores it again, once what it waited for is here. */
    private suspend fun reapply(key: String, held: Sync_pending?): ApplyOutcome? {
        val stored = database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull() ?: return null
        val kind = SyncKinds.named(stored.kind) ?: return null
        try {
            val state = RecordState.of(stored.deleted, stored.payload)
            if (parts.isOff(kind, stored.deleted, stored.payload)) {
                if (held != null) {
                    hold(ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), held.record), HoldReason.TURNED_OFF)
                } else if (stored.local_ref == null) {
                    // Of a profile back on this device, whose rows of this part are written once the part syncs
                    hold(storedCopy(key), HoldReason.TURNED_OFF)
                }
                return null
            }
            val outcome = if (key in failing) {
                ApplyOutcome.Held(HoldReason.FAILED)
            } else {
                write(kind, key, state, stored.local_ref)
            }
            val record = held?.let { ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), it.record) }
            settle(kind, key, outcome, stored.local_ref, record)
            if (outcome is ApplyOutcome.Applied && state is RecordState.Live) carry(kind, key, state)
            return outcome
        } catch (e: Exception) {
            throw failure(key, FailedStage.WRITING, e)
        }
    }

    override suspend fun reapplyProfile(uuid: String) {
        val live = ArrayList<Pair<Int, String>>()
        forEachRecordOf(uuid) { kind, key, state ->
            if (state is RecordState.Live) live += SyncKinds.rank(kind.name) to key
        }
        live.sortBy { (rank, _) -> rank }
        live.forEach { (_, key) -> reapply(key) }
    }

    override suspend fun newestEditIn(uuid: String): HybridTimestamp? {
        var newest: HybridTimestamp? = null
        forEachRecordOf(uuid) { kind, _, state ->
            if (kind === ProfileKind || state !is RecordState.Live) return@forEachRecordOf
            newest = listOfNotNull(newest, kind.newestEdit(state)).maxOrNull()
        }
        return newest
    }

    override suspend fun insertProfile(payload: ProfilePayload) {
        database.sync_applyQueries.insertProfile(
            // The settings of a profile deleted in this transaction go by its ID after it
            above = deletedProfiles.keys.maxOrNull() ?: 0,
            uuid = payload.uuid,
            name = payload.name.value,
            colorSeed = payload.colorSeed.value,
            position = payload.position.value,
            isArchived = payload.archived.value,
        )
    }

    override suspend fun deleteProfile(profileId: Long) {
        database.sync_filesQueries.releaseProfile(fontOwnerPrefix = "[$profileId,%", profileId = profileId)
        deletedProfiles[profileId] = profileDeletion.deleteRows(profileId)
    }

    override suspend fun <P : Any> profileOf(kind: SyncedKind<P>, payload: P): String? = parts.profileOf(kind, payload)

    override fun afterRecords(id: String, cause: String, action: suspend () -> Unit) {
        afterRecords.putIfAbsent(id, AfterRecords(cause, action))
    }

    override fun chapterRead(entryId: Long, chapterId: Long, marked: Boolean) {
        (if (marked) markedHere else readHere).getOrPut(entryId, ::LinkedHashSet) += chapterId
    }

    override suspend fun localTitleChanged(title: LocalTitleId, newFile: String?) {
        if (arrivals == null) return
        database.sync_local_sourceQueries.noteNews(title.type, title.folder, newFile.orEmpty(), isNew = newFile != null)
    }

    override suspend fun settingArriving(profileId: Long?, key: String, value: Any?, at: HybridTimestamp) {
        val notes = arrivals ?: return
        if (at.device == device) return
        val previous = when (profileId) {
            null -> settingReads.sharedValue(key)
            else -> settingReads.profileValue(profileId, key)
        }
        if (previous != value) notes.note(profileId, key, previous, value, at)
    }

    /** What [chapterRead] noted, by entry. */
    val chaptersRead: List<ChaptersReadElsewhere>
        get() = (readHere.keys + markedHere.keys).map { entryId ->
            ChaptersReadElsewhere(
                entryId = entryId,
                readIds = readHere[entryId].orEmpty(),
                markedIds = markedHere[entryId].orEmpty(),
            )
        }

    /** Runs the work records asked for [afterRecords], including what that work asks for in turn. */
    suspend fun finish() {
        while (afterRecords.isNotEmpty()) {
            val id = afterRecords.keys.first()
            val work = checkNotNull(afterRecords.remove(id))
            try {
                work.action()
            } catch (e: Exception) {
                throw failure(work.cause, FailedStage.WRITING, e)
            }
        }
    }

    private class AfterRecords(val cause: String, val action: suspend () -> Unit)

    /** [e] as the failure of the record [key], unless it already is a record's own, or a cancellation. */
    private fun failure(key: String, stage: FailedStage, e: Exception): Exception = when (e) {
        is RecordApplyFailure, is CancellationException -> e
        else -> RecordApplyFailure(key, stage, e)
    }

    private suspend fun settle(
        kind: SyncedKind<*>,
        key: String,
        outcome: ApplyOutcome,
        previousRef: String?,
        record: SequencedRecord?,
    ) {
        when (outcome) {
            is ApplyOutcome.Applied -> {
                outcome.ref?.let { movedEdits.takeOver(kind, key, it.json) }
                link(kind, key, outcome.ref?.json)
                releaseStored(key)
                retryWaitingFor(key)
            }
            is ApplyOutcome.Superseded -> {
                val tombstone = RecordState.Deleted(outcome.tombstone).bytes
                database.sync_recordsQueries.storeLocalChange(
                    recordKey = key,
                    kind = kind.name,
                    localRef = null,
                    kindVersion = kind.version.toLong(),
                    payload = tombstone,
                    deleted = true,
                    changeId = newChangeId(),
                    recordGroup = RecordGroups.of(kind.name, key, deleted = true, tombstone),
                )
                link(kind, key, null)
                releaseStored(key)
                retryWaitingFor(key)
            }
            is ApplyOutcome.WaitsFor -> {
                link(kind, key, previousRef)
                record?.let { hold(it, HoldReason.PARENT, waitsFor = outcome.key) }
            }
            is ApplyOutcome.Held -> {
                link(kind, key, previousRef)
                hold(record ?: storedCopy(key), outcome.reason)
            }
        }
    }

    /**
     * Releases what is held for the record [key] unless it is newer than the copy stored here, which was written
     * without it: a title the first of its chapters brings, or a setting taken back, still has that one to take in.
     */
    private suspend fun releaseStored(key: String) {
        val held = database.sync_pendingQueries.get(key).awaitAsOneOrNull() ?: return
        val stored = database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
        val sequence = ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), held.record).sequence
        if (stored == null || stored.based_on >= sequence) database.sync_pendingQueries.release(key)
    }

    private suspend fun link(kind: SyncedKind<*>, key: String, ref: String?) {
        if (ref != null) database.sync_recordsQueries.detachLocalRef(kind.name, ref, key)
        database.sync_recordsQueries.setLocalRef(localRef = ref, recordKey = key)
    }

    private suspend fun retryWaitingFor(key: String) {
        database.sync_pendingQueries.waitingFor(key, ::Sync_pending).awaitAsList().forEach { held -> retry(held) }
    }

    /**
     * The record [key] as this device stores it, for holding aside one that couldn't be written for another record:
     * as stored, at the server copy it is based on, so trying it again writes it from the store.
     */
    private suspend fun storedCopy(key: String): SequencedRecord {
        val stored = database.sync_recordsQueries.getByKey(key).awaitAsOne()
        return SequencedRecord(
            sequence = stored.based_on,
            record = RecordEnvelope(
                key = key,
                kind = stored.kind,
                kindVersion = stored.kind_version.toInt(),
                basedOn = stored.based_on,
                changeId = stored.change_id.orEmpty(),
                device = device,
                deleted = stored.deleted,
                payload = stored.payload,
            ),
        )
    }

    private suspend fun <P : Any> write(
        kind: SyncedKind<P>,
        key: String,
        state: RecordState,
        storedRef: String?,
    ): ApplyOutcome {
        return when (state) {
            is RecordState.Live -> writeLive(kind, key, kind.decode(state.bytes))
            is RecordState.Deleted -> {
                val last = state.tombstone.last.takeIf { it.isNotEmpty() }?.let(kind::decode)
                if (last != null && replacedEntries.movedAway(kind, last)) {
                    ApplyOutcome.Applied(null)
                } else {
                    kind.applyDeletion(this, key, storedRef?.let(::LocalRef))
                }
            }
        }
    }

    private suspend fun <P : Any> writeLive(kind: SyncedKind<P>, key: String, payload: P): ApplyOutcome =
        if (replacedEntries.movedAway(kind, payload)) {
            ApplyOutcome.Applied(null)
        } else {
            kind.apply(this, key, payload)
        }

    private suspend fun hold(
        record: SequencedRecord,
        reason: HoldReason,
        waitsFor: String? = null,
    ) {
        database.sync_pendingQueries.hold(
            recordKey = record.record.key,
            record = ProtoBuf.encodeToByteArray(SequencedRecord.serializer(), record),
            reason = reason.stored,
            waitsFor = waitsFor,
            receivedAt = now(),
            kind = record.record.kind,
            heldOn = appVersion.takeIf { reason.waitsForUpdate },
        )
    }

    private fun see(timestamp: HybridTimestamp) {
        if (newestSeen.let { it == null || timestamp > it }) newestSeen = timestamp
    }

    override suspend fun profileId(uuid: String): Resolved {
        database.sync_applyQueries.profileId(uuid).awaitAsOneOrNull()?.let { return Resolved.Found(it) }
        return resolve(ProfileKind.key(uuid)) { ref ->
            database.sync_applyQueries.profileId(ref.text(0)).awaitAsOneOrNull()
        }
    }

    override suspend fun entryId(entryKey: String): Resolved = resolve(entryKey) { ref ->
        ref.long(0).takeIf { database.sync_applyQueries.entryExists(it).awaitAsOne() }
    }

    override suspend fun chapterId(chapterKey: String): Resolved = resolve(chapterKey) { ref ->
        ref.long(0).takeIf { database.sync_applyQueries.chapterExists(it).awaitAsOne() }
    }

    override suspend fun categoryId(categoryKey: String, profileUuid: String): Resolved {
        // The default category is no record's row
        val defaultCategory = RecordKeys.derive(LocalReads.DEFAULT_CATEGORY, profileUuid)
        if (categoryKey == defaultCategory) return Resolved.Found(0)
        val resolved = resolve(categoryKey) { ref ->
            ref.long(0).takeIf { database.sync_applyQueries.categoryExists(it).awaitAsOne() }
        }
        return if (resolved is Resolved.Missing && resolved.key == defaultCategory) Resolved.Found(0) else resolved
    }

    override suspend fun activitySession(sessionId: String): Resolved {
        if (database.sync_applyQueries.activitySessionExists(sessionId).awaitAsOne()) return Resolved.Found(0)
        return resolve(RecordKeys.derive(ActivitySessionKind.name, sessionId)) { ref ->
            0L.takeIf { database.sync_applyQueries.activitySessionExists(ref.text(0)).awaitAsOne() }
        }
    }

    /** Registers like [tachiyomi.data.source.identity.SourceIdentityRepositoryImpl], inside this transaction. */
    override suspend fun sourceKey(source: SourceReference): Long {
        val queries = database.source_identitiesQueries
        suspend fun find() = queries.findByIdentity(source.idScheme, source.externalId).awaitAsOneOrNull()?.local_key
        find()?.let { return it }
        if (SourceIdScheme(source.idScheme).externalIdIsLocalKey) {
            queries.insertKeepingExternalId(externalId = source.externalId, idScheme = source.idScheme)
            find()?.let { return it }
        }
        queries.insertAllocatingKey(idScheme = source.idScheme, externalId = source.externalId)
        return checkNotNull(find())
    }

    override suspend fun newEdit(): HybridTimestamp {
        val clock = database.sync_clockQueries.get().awaitAsOne()
        val seen = listOfNotNull(newestSeen, HybridTimestamp(clock.seen_physical, clock.seen_counter.toInt(), device))
            .max()
        val stamper = EditStamper(device, clock.issued_physical, clock.issued_counter.toInt())
        val stamp = stamper.stamp(now(), seen.physicalMillis, seen.counter)
        database.sync_clockQueries.setIssued(stamper.issuedPhysical, stamper.issuedCounter.toLong())
        return stamp
    }

    override suspend fun <P : Any> change(kind: SyncedKind<P>, key: String, payload: P) {
        val stored = database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
        val changed = RecordState.Live(kind.encode(payload, stored?.payload))
        val merged = stored?.let { kind.merge(RecordState.of(it.deleted, it.payload), changed) } ?: changed
        if (stored != null && kind.sameRecord(merged, RecordState.of(stored.deleted, stored.payload))) return
        database.sync_recordsQueries.storeLocalChange(
            recordKey = key,
            kind = kind.name,
            localRef = stored?.local_ref,
            kindVersion = kind.version.toLong(),
            payload = merged.bytes,
            deleted = merged.deleted,
            changeId = newChangeId(),
            recordGroup = RecordGroups.of(kind.name, key, merged.deleted, merged.bytes),
        )
        holdBackIfOff(kind, key, merged)
        settle(kind, key, write(kind, key, merged, stored?.local_ref), stored?.local_ref, record = null)
    }

    override suspend fun <P : Any> delete(kind: SyncedKind<P>, key: String) {
        val stored = database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()?.takeUnless { it.deleted } ?: return
        val _ = kind.applyDeletion(this, key, stored.local_ref?.let(::LocalRef))
        val tombstone = Tombstone(newEdit(), last = stored.payload)
        settle(kind, key, ApplyOutcome.Superseded(tombstone), previousRef = null, record = null)
        holdBackIfOff(kind, key, RecordState.Deleted(tombstone))
    }

    override suspend fun takeIn(entryKey: String) {
        reapply(entryKey)
        if (entryId(entryKey) !is Resolved.Found) return
        database.sync_recordsQueries.inGroup(RecordGroups.entry(entryKey)).awaitAsList()
            // The drain links a chapter's new row to its record before the row has the record's marks
            .filter { !it.deleted && (it.local_ref == null || it.kind == ChapterKind.name) }
            .sortedBy { SyncKinds.rank(it.kind) }
            .forEach { reapply(it.record_key) }
    }

    override suspend fun localTitle(entryId: Long): LocalTitleId? = localTitles.getOrPut(entryId) {
        database.sync_applyQueries.localTitle(entryId, ::LocalTitleId).awaitAsOneOrNull()
    }

    /**
     * Merges [restored], the record [key] as a restore left its row at [localRef], into this device's copy, and writes
     * the result back to the row: what changed elsewhere since the backup stays, and what the backup brings that is
     * newer than this device's copy is pushed.
     */
    suspend fun <P : Any> restored(kind: SyncedKind<P>, key: String, localRef: String?, restored: RecordState) {
        val stored = database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
        val storedState = stored?.let { RecordState.of(it.deleted, it.payload) }
        val merged = storedState?.let { kind.merge(it, restored) } ?: restored
        val changed = storedState == null || !kind.sameRecord(merged, storedState)
        val ref = stored?.local_ref ?: localRef
        // A profile taken off this device let go of its rows, so even a record the restore doesn't change takes its row
        val takesRow = ref != null && stored?.local_ref == null
        if (!changed && !takesRow && kind.sameRecord(merged, restored)) return
        if (changed) {
            // A row is held by one record at most: the record it held before, such as a deleted profile's whose id a
            // new profile took, lets it go
            if (takesRow) database.sync_recordsQueries.detachLocalRef(kind.name, checkNotNull(ref), key)
            database.sync_recordsQueries.storeLocalChange(
                recordKey = key,
                kind = kind.name,
                localRef = ref,
                kindVersion = kind.version.toLong(),
                payload = merged.bytes,
                deleted = merged.deleted,
                changeId = newChangeId(),
                recordGroup = RecordGroups.of(kind.name, key, merged.deleted, merged.bytes),
            )
            holdBackIfOff(kind, key, merged)
        }
        settle(kind, key, write(kind, key, merged, ref), ref, record = null)
    }

    private suspend fun holdBackIfOff(kind: SyncedKind<*>, key: String, state: RecordState) {
        if (parts.isOff(kind, state.deleted, state.bytes)) database.sync_recordsQueries.holdBack(key)
    }

    /**
     * Brings the records here in line with what this device chose to sync: the changes of parts it stopped syncing
     * are held back from pushing, those of parts it syncs again are let go, and the records that arrived for those
     * parts while they were off are taken in, merged by edit time like any others. What the person had in a part and
     * deleted here while it was off goes on in the account, so it comes back here ([SyncedKind.deletionTakesData]).
     */
    suspend fun followChoices() {
        holdBackOffChanges()
        val records = database.sync_recordsQueries
        val undone = ArrayList<Undone>()
        records.heldBack().awaitAsList().forEach { held ->
            val kind = SyncKinds.named(held.kind)
            if (kind != null && parts.isOff(kind, held.deleted, held.payload)) return@forEach
            records.letGo(held.record_key)
            if (kind != null && held.synced) {
                undoDeletion(kind, held.record_key, held.deleted, held.payload)?.let(undone::add)
            }
        }
        // A title before its chapters, which would bring it back as it was before what is held for it
        database.sync_pendingQueries.turnedOff().awaitAsList().sortedBy { SyncKinds.rank(it.kind) }.forEach { held ->
            val record = ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), held.record)
            val kind = SyncKinds.named(record.record.kind)
            if (kind != null && parts.isOff(kind, record.record.deleted, record.record.payload)) return@forEach
            retry(held)
        }
        undone.sortedBy { SyncKinds.rank(it.kind.name) }.forEach { reapply(it.key) }
        val categories = undone.filter { it.kind === CategoryKind }.associate { it.key to it.deletedAt }
        if (categories.isNotEmpty()) returnTitles(categories)
    }

    /**
     * Makes the record [key] what it was before this device deleted it, for a kind whose deletion takes something the
     * person had; null for any other, and for a deletion that only moved the row to another record.
     */
    private suspend fun <P : Any> undoDeletion(
        kind: SyncedKind<P>,
        key: String,
        deleted: Boolean,
        bytes: ByteArray,
    ): Undone? {
        val tombstone = (RecordState.of(deleted, bytes) as? RecordState.Deleted)?.tombstone ?: return null
        if (!kind.deletionTakesData || tombstone.replacedBy != null || tombstone.last.isEmpty()) return null
        database.sync_recordsQueries.storeLocalChange(
            recordKey = key,
            kind = kind.name,
            localRef = null,
            kindVersion = kind.version.toLong(),
            payload = tombstone.last,
            deleted = false,
            changeId = newChangeId(),
            recordGroup = RecordGroups.of(kind, key, kind.decode(tombstone.last)),
        )
        return Undone(kind, key, tombstone.deletedAt)
    }

    /** Holds back the changes waiting to be pushed that belong to parts this device doesn't sync. */
    suspend fun holdBackOffChanges() {
        val records = database.sync_recordsQueries
        records.pushable().awaitAsList().forEach { change ->
            val kind = SyncKinds.named(change.kind) ?: return@forEach
            if (parts.isOff(kind, change.deleted, change.payload)) records.holdBack(change.record_key)
        }
    }

    /**
     * Removes the profile [uuid], which this device stopped syncing, from this device as deleting it here does, but
     * with no deletion to push: the rows go inside this write, whose capture is dropped, and the profile's records
     * stay, let go of their rows, so [takeInProfile] can write them again. One the account doesn't have stays, as it
     * would be gone for good.
     */
    suspend fun removeProfile(uuid: String) {
        val profileId = database.sync_applyQueries.profileId(uuid).awaitAsOneOrNull() ?: return
        if (database.accountProfile(uuid) == null) return
        check(profileId != activeProfileId) { "The open profile can't leave this device" }
        forEachRecordOf(uuid) { _, key, _ ->
            database.sync_recordsQueries.setLocalRef(localRef = null, recordKey = key)
        }
        deleteProfile(profileId)
    }

    /** What was changed in the profile [uuid] here that the server doesn't have. */
    suspend fun unsentOf(uuid: String): UnsentOfProfile {
        var changes = 0
        val files = LinkedHashSet<FileReference>()
        database.sync_recordsQueries.unsentChanges().awaitAsList().forEach { change ->
            val kind = SyncKinds.named(change.kind) ?: return@forEach
            if (parts.profileOf(kind, change.deleted, change.payload) != uuid) return@forEach
            changes++
            val sent = change.base_payload?.let { RecordFiles.of(change.kind, deleted = false, it) }.orEmpty()
            files += RecordFiles.of(change.kind, change.deleted, change.payload) - sent.toSet()
        }
        return UnsentOfProfile(changes, files)
    }

    /**
     * Takes in what the account has of the profile [uuid], which this device syncs from now on: one that stayed here
     * merges with it as any records do, and one that was taken off this device ([removeProfile]) is written again
     * [whole], from the records it left. One that was deleted on another device meanwhile is asked about, rather than
     * deleted here by being switched on.
     */
    suspend fun takeInProfile(uuid: String, whole: Boolean) {
        val key = ProfileKind.key(uuid)
        val isHere = database.sync_applyQueries.profileId(uuid).awaitAsOneOrNull() != null
        val stored = database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
        parts.admit(uuid)
        if (isHere) heldDeletion(key)?.let { questions.profileSwitchedOn(uuid, it.deletedAt) }
        followChoices()
        if (stored != null && whole) {
            reapply(key)
            reapplyProfile(uuid)
        }
    }

    /** The deletion of the record [key] that arrived while this device didn't sync its part of the account. */
    private suspend fun heldDeletion(key: String): Tombstone? {
        val held = database.sync_pendingQueries.get(key).awaitAsOneOrNull() ?: return null
        val record = ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), held.record).record
        return (RecordState.of(record.deleted, record.payload) as? RecordState.Deleted)?.tombstone
    }

    /**
     * Calls [action] with every record of the profile [uuid], questions about it aside: those it holds outside its titles, then each of its
     * titles followed by the records in the title's group. Titles' groups hold most of an account's records, so reading
     * only this profile's spares decoding every other profile's chapters and progress.
     */
    private suspend fun forEachRecordOf(
        uuid: String,
        action: suspend (kind: SyncedKind<*>, key: String, state: RecordState) -> Unit,
    ) {
        val records = database.sync_recordsQueries
        suspend fun visit(key: String, kindName: String, deleted: Boolean, payload: ByteArray) {
            val kind = SyncKinds.named(kindName)?.takeUnless { it is QuestionKind } ?: return
            if (parts.profileOf(kind, deleted, payload) == uuid) action(kind, key, RecordState.of(deleted, payload))
        }
        var after = ""
        while (true) {
            val page = records.outsideTitlesAfter(RecordGroups.PROFILES, EntryKind.name, after, PAGE).awaitAsList()
            page.forEach { visit(it.record_key, it.kind, it.deleted, it.payload) }
            after = page.lastOrNull()?.record_key ?: break
        }
        var afterRow = 0L
        while (true) {
            val page = records.kindPageAfter(EntryKind.name, afterRow, PAGE).awaitAsList()
            page.forEach { title ->
                if (parts.profileOf(EntryKind, title.deleted, title.payload) != uuid) return@forEach
                action(EntryKind, title.record_key, RecordState.of(title.deleted, title.payload))
                records.inGroup(RecordGroups.entry(title.record_key)).awaitAsList()
                    .filter { it.record_key != title.record_key }
                    .forEach { visit(it.record_key, it.kind, it.deleted, it.payload) }
            }
            afterRow = page.lastOrNull()?.row ?: break
        }
    }

    /**
     * Settles, for [area]'s settings this device syncs again, whose win where it changed them meanwhile: [keep]'s. The
     * account's are those the records held for the area bring when [followChoices] takes them in.
     */
    suspend fun keepSettings(keep: SettingsWinner, area: SettingsArea) = keepSettings(keep) { it.settingsArea == area }

    /** [keepSettings] for the preferences [keys], in every profile. */
    suspend fun keepSettings(keep: SettingsWinner, keys: Set<String>) = keepSettings(keep) { it.key in keys }

    private suspend fun keepSettings(keep: SettingsWinner, matching: (Setting) -> Boolean) = when (keep) {
        SettingsWinner.ACCOUNT -> keepAccountSettings(matching)
        SettingsWinner.DEVICE -> keepDeviceSettings(matching)
    }

    /**
     * Drops the changes held back of the settings [matching] picks that this device syncs now. A setting the account
     * had no copy of keeps this device's value, unless one arrived meanwhile.
     */
    private suspend fun keepAccountSettings(matching: (Setting) -> Boolean) {
        val records = database.sync_recordsQueries
        records.heldBack().awaitAsList().forEach { held ->
            val kind = SyncKinds.named(held.kind) ?: return@forEach
            val setting = kind.settingOf(held.deleted, held.payload)
            if (setting == null || !matching(setting) || parts.isOff(kind, held.deleted, held.payload)) return@forEach
            when {
                held.base_payload != null -> {
                    records.takeBase(held.record_key)
                    reapply(held.record_key)
                }
                database.sync_pendingQueries.get(held.record_key).awaitAsOneOrNull() != null ->
                    records.forget(held.record_key)
            }
        }
    }

    /** Counts the changes held back of the settings [matching] picks that this device syncs now as made now. */
    private suspend fun keepDeviceSettings(matching: (Setting) -> Boolean) {
        database.sync_recordsQueries.heldBack().awaitAsList().forEach { held ->
            val kind = SyncKinds.named(held.kind) ?: return@forEach
            val setting = kind.settingOf(held.deleted, held.payload)
            if (held.change_id == null || setting == null || !matching(setting)) return@forEach
            if (parts.isOff(kind, held.deleted, held.payload)) return@forEach
            database.sync_pendingQueries.get(held.record_key).awaitAsOneOrNull()?.let { pending ->
                val account = ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), pending.record).record
                kind.newestEdit(RecordState.of(account.deleted, account.payload))?.let(::see)
            }
            keep(kind, held.record_key, held.payload)
        }
    }

    /**
     * Whether this device changed settings it doesn't sync now that the choices [turnOn] makes would sync, such as an
     * area's or one setting's switched back on, while the account has values of its own for them, which it then asks
     * about. A setting the account has no value for keeps this device's either way ([keepAccountSettings]).
     */
    suspend fun changedWhileOff(turnOn: (ChoiceSet) -> ChoiceSet): Boolean {
        val turnedOn = OffParts(turnOn(parts.choices), database, parts.viewerSettings)
        return database.sync_recordsQueries.heldBack().awaitAsList().any { held ->
            val kind = SyncKinds.named(held.kind) ?: return@any false
            held.change_id != null &&
                kind.settingOf(held.deleted, held.payload) != null &&
                !turnedOn.isOff(kind, held.deleted, held.payload) &&
                accountHasValue(held.record_key, held.base_payload)
        }
    }

    /**
     * Whether the account has its own copy of the held record [key]: the copy this device last took in ([basePayload]),
     * or one that arrived while it held the record back.
     */
    private suspend fun accountHasValue(key: String, basePayload: ByteArray?): Boolean =
        basePayload != null || database.sync_pendingQueries.get(key).awaitAsOneOrNull() != null

    /**
     * The local ID of the record [key], or of the one it stands for ([standing]): of the row it is stored as holding,
     * or else of the row written from the stored record now. Missing when no record is stored, or when the record
     * itself waits for its own parent.
     */
    private suspend fun resolve(key: String, idOf: suspend (LocalRef) -> Long?): Resolved =
        when (val standing = database.standing(key)) {
            is Standing.Live -> resolveLive(standing.key, standing.record.local_ref, idOf)
            is Standing.Missing -> Resolved.Missing(standing.key)
            Standing.Gone -> Resolved.Gone
        }

    private suspend fun resolveLive(key: String, localRef: String?, idOf: suspend (LocalRef) -> Long?): Resolved {
        localRef?.let { idOf(LocalRef(it)) }?.let { return Resolved.Found(it) }
        if (!resolving.add(key)) return Resolved.Missing(key)
        try {
            return when (val outcome = reapply(key, database.sync_pendingQueries.get(key).awaitAsOneOrNull())) {
                is ApplyOutcome.Applied -> outcome.ref?.let { idOf(it) }?.let(Resolved::Found) ?: Resolved.Gone
                is ApplyOutcome.WaitsFor -> Resolved.Missing(outcome.key)
                is ApplyOutcome.Held, null -> Resolved.Missing(key)
                is ApplyOutcome.Superseded -> Resolved.Gone
            }
        } finally {
            resolving -= key
        }
    }

    private companion object {
        const val PAGE = 500L
    }
}

private fun <P : Any> SyncedKind<P>.newestEdit(state: RecordState): HybridTimestamp? = when (state) {
    is RecordState.Live -> newestEdit(serializer, decode(state.bytes))
    is RecordState.Deleted -> state.tombstone.deletedAt
}

/** How many [changes] made in a profile the server doesn't have, and the [files] they name that it may lack. */
internal class UnsentOfProfile(val changes: Int, val files: Set<FileReference>)

/** The record [key] this device deleted at [deletedAt], live again. */
private class Undone(val kind: SyncedKind<*>, val key: String, val deletedAt: HybridTimestamp)

/** Which setting a record is: its Settings area, and the preference key for an app preference. */
private class Setting(val settingsArea: SettingsArea, val key: String?)

private fun <P : Any> SyncedKind<P>.settingOf(deleted: Boolean, bytes: ByteArray): Setting? {
    val live = RecordState.of(deleted, bytes) as? RecordState.Live ?: return null
    val payload = decode(live.bytes)
    return settingsArea(payload)?.let { Setting(it, settingKey(payload)) }
}

private fun <P : Any> SyncedKind<P>.sameRecord(a: RecordState, b: RecordState): Boolean = when {
    a is RecordState.Live && b is RecordState.Live -> decode(a.bytes) == decode(b.bytes)
    a is RecordState.Deleted && b is RecordState.Deleted -> a.tombstone == b.tombstone
    else -> false
}
