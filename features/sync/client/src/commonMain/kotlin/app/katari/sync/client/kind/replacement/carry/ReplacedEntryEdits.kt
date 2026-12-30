package app.katari.sync.client.kind.replacement.carry

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.kind.SyncKinds
import app.katari.sync.client.kind.category.CategoryMembershipKind
import app.katari.sync.client.kind.category.CategoryMembershipPayload
import app.katari.sync.client.kind.chapter.ChapterKind
import app.katari.sync.client.kind.chapter.ChapterPayload
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.entry.EntryPayload
import app.katari.sync.client.kind.entrychoice.ChapterViewKind
import app.katari.sync.client.kind.entrychoice.DownloadPreferencesKind
import app.katari.sync.client.kind.entrychoice.EntryLanguageChoiceKind
import app.katari.sync.client.kind.entrychoice.EntryNewChapterModeKind
import app.katari.sync.client.kind.entrychoice.EntryUpdateModeKind
import app.katari.sync.client.kind.entrychoice.ExcludedScanlatorKind
import app.katari.sync.client.kind.entrychoice.IntroTimesPickKind
import app.katari.sync.client.kind.entrychoice.MediaMatchPickKind
import app.katari.sync.client.kind.entrychoice.PlaybackPreferencesKind
import app.katari.sync.client.kind.entrychoice.PlayerQualityKind
import app.katari.sync.client.kind.entrychoice.SubtitleLookKind
import app.katari.sync.client.kind.entrychoice.TranslationLanguagesKind
import app.katari.sync.client.kind.entrychoice.ViewerSettingKind
import app.katari.sync.client.kind.history.HistoryKind
import app.katari.sync.client.kind.history.HistoryPayload
import app.katari.sync.client.kind.progress.ProgressKind
import app.katari.sync.client.kind.progress.ProgressPayload
import app.katari.sync.client.kind.replacement.EntryReplacementKind
import app.katari.sync.client.kind.replacement.StandingReplacement
import app.katari.sync.client.kind.replacement.movedTo
import app.katari.sync.client.kind.replacement.standingReplacement
import app.katari.sync.client.kind.subtitletiming.SubtitleTimingKind
import app.katari.sync.client.kind.subtitletiming.SubtitleTimingPayload
import app.katari.sync.client.part.OffParts
import app.katari.sync.client.record.RecordGroups
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.record.fillRecordGroups
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.payload.editsOf

/**
 * Carries edits made to an entry that was replaced over to the entry that replaced it (D018): a device that hadn't
 * seen the replacement yet edits the old entry, and the edit lands on the new one on every device.
 *
 * Only what the replacement itself carried goes over. Of a migration, only the edits stamped after it, as it took the
 * earlier ones along, and those it can't have: an edit a device hadn't sent yet as it heard of the migration, and one
 * that reached the device that migrated only after it did. That device is the one to carry it. A migration
 * carries what the app's own migration does, by its rules and the options the person chose ([CarriedLibraryState],
 * [CarriedChapterState], [CarriedEntryChoices]); its history and activity stay with the old entry, as they do when
 * migrating here. A season folding into the entry its merged entry migrated to carries only its chapter state, as the
 * new entry's place in the library and the choices about it are the merged entry's. A move to another profile is the
 * same entry in a new place, so everything follows it whenever it was edited, but its category links, which a local
 * move drops too: the device that moved it carries it all as it records the move ([ProfileMoveCarrying]). Each device
 * carries the same edits to the same records, so the changes it pushes merge into one. Nothing carries once the person
 * brought the old entry back ([StandingReplacement]); an edit a device carried before it heard of that stays carried. Nor
 * does it into a profile this device doesn't sync, where the replacement is this device's own.
 */
internal class ReplacedEntryEdits(private val writes: LocalWrites, private val parts: OffParts) {
    /** The edits a migration can't have taken along, of those these writes found ([ReplacementCarry]). */
    private val unseen = HashSet<HybridTimestamp>()

    /** Carries the record [key] of [kind], just applied, over when its entry was replaced; [before] is what it was. */
    suspend fun <P : Any> carry(kind: SyncedKind<P>, key: String, payload: P, before: P? = null) {
        val from = if (kind === EntryKind) key else kind.entryKeyOf(payload) ?: return
        val standing = carriedReplacement(from) ?: return
        if (before != null && standing.payload.replacement.at.device == writes.device) {
            unseen += editsOf(kind.serializer, payload) - editsOf(kind.serializer, before)
        }
        carry(ReplacementCarry(writes, standing.payload, unseen), key, payload)
    }

    /**
     * Whether [payload] belongs to an entry that moved to another profile, whose rows now belong to the records of the
     * entry it became: the record writes none of them, and what it changed after the move carries over instead.
     */
    suspend fun <P : Any> movedAway(kind: SyncedKind<P>, payload: P): Boolean {
        if (kind === EntryKind || (kind !== ChapterKind && kind !in CARRIED)) return false
        val entryKey = kind.entryKeyOf(payload) ?: return false
        return writes.database.movedTo(entryKey) != null
    }

    /**
     * Carries over every record of the entry [from] this device holds, once its replacement arrived: the records in
     * its group ([RecordGroups.entry]), the entry's own among them. Those of a moved entry that waited, such as for a
     * profile deleted since, have no row to wait for any more.
     */
    suspend fun carryAll(from: String) {
        val carry = carryFor(from) ?: return
        val _ = writes.database.fillRecordGroups()
        writes.database.sync_recordsQueries.unsentInGroup(RecordGroups.entry(from)).awaitAsList()
            .forEach { SyncKinds.named(it.kind)?.let { kind -> noteUnsent(kind, it.payload, it.base_payload) } }
        CarriedChapterState(carry).chapterMarks()
        CARRIED.forEach { kind ->
            writes.database.sync_recordsQueries.liveOfKindInGroup(RecordGroups.entry(from), kind.name).awaitAsList()
                .forEach { record -> carry(carry, record.record_key, kind.decode(record.payload)) }
        }
        if (carry.isMove) {
            writes.database.sync_pendingQueries.waitingInGroup(RecordGroups.entry(from)).awaitAsList()
                .forEach { writes.reapply(it) }
        }
    }

    private fun <P : Any> noteUnsent(kind: SyncedKind<P>, payload: ByteArray, sent: ByteArray?) {
        val known = sent?.let { editsOf(kind.serializer, kind.decode(it)) }.orEmpty()
        unseen += editsOf(kind.serializer, kind.decode(payload)) - known
    }

    /** Carries [payload], the record [key], over the replacement [carry]. */
    private suspend fun carry(carry: ReplacementCarry, key: String, payload: Any) {
        when (payload) {
            // The marks are decided from all of the old entry's chapters, so the chapters arriving together, as
            // marking a whole entry read sends them, decide them once
            is ChapterPayload -> if (carry.after(payload.read) != null || carry.after(payload.bookmark) != null) {
                writes.afterRecords(CHAPTER_MARKS_OF + carry.from, cause = key) {
                    carryFor(carry.from)?.let { CarriedChapterState(it).chapterMarks() }
                }
            }
            is ProgressPayload -> CarriedChapterState(carry).progress(payload)
            is HistoryPayload -> CarriedChapterState(carry).history(payload)
            is SubtitleTimingPayload -> CarriedChapterState(carry).subtitleTiming(payload)
            else -> if (!carry.chapterStateOnly) carryEntryState(carry, payload)
        }
    }

    /** Carries [payload], a record of the entry's place in the library or of the person's choices about it. */
    private suspend fun carryEntryState(carry: ReplacementCarry, payload: Any) {
        when (payload) {
            is EntryPayload -> CarriedLibraryState(carry).entry(payload)
            is CategoryMembershipPayload -> CarriedLibraryState(carry).membership(payload)
            else -> CarriedEntryChoices(carry).choice(payload)
        }
    }

    /** The replacement of [from] while it holds: once the entry is back, its edits are its own again. */
    private suspend fun carryFor(from: String): ReplacementCarry? =
        carriedReplacement(from)?.let { ReplacementCarry(writes, it.payload, unseen) }

    private suspend fun carriedReplacement(from: String): StandingReplacement? =
        writes.database.standingReplacement(from)
            ?.takeIf { it.holds && !parts.isOff(EntryReplacementKind, it.payload) }

    private companion object {
        const val CHAPTER_MARKS_OF = "chapter-marks:"

        /**
         * Each kind whose records belong to an entry and may carry over, parents before what refers to them. Chapter
         * marks aren't among them: they are carried for the whole entry at once, since migrating decides each from all
         * of them.
         */
        val CARRIED: List<SyncedKind<*>> = listOf(
            EntryKind,
            ProgressKind,
            SubtitleTimingKind,
            HistoryKind,
            CategoryMembershipKind,
            ViewerSettingKind,
            PlaybackPreferencesKind,
            SubtitleLookKind,
            PlayerQualityKind,
            ChapterViewKind,
            TranslationLanguagesKind,
            EntryUpdateModeKind,
            EntryNewChapterModeKind,
            ExcludedScanlatorKind,
            EntryLanguageChoiceKind,
            DownloadPreferencesKind,
            IntroTimesPickKind,
            MediaMatchPickKind,
        )
    }
}
