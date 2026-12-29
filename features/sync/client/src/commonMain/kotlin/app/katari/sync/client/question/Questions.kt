package app.katari.sync.client.question

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplySession
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.entrychoice.ChapterViewKind
import app.katari.sync.client.kind.entrychoice.ChapterViewPayload
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.kind.question.MigrationQuestionKind
import app.katari.sync.client.kind.question.NotesQuestionKind
import app.katari.sync.client.kind.question.ProfileDeletionAnswer
import app.katari.sync.client.kind.question.ProfileDeletionQuestionKind
import app.katari.sync.client.kind.question.QuestionKind
import app.katari.sync.client.kind.replacement.EntryReplacementKind
import app.katari.sync.client.kind.replacement.answered
import app.katari.sync.client.kind.replacement.withMigrationKept
import app.katari.sync.client.kind.replacement.withoutMigration
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.removal.ArrivedRemovals
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.RecordKeys
import app.katari.sync.records.payload.Stamped
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.destination.BackupBeforeChange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.entry.model.Entry

/**
 * What sync leaves to the person: a conflict (D018), the same on every device until answered on any, or
 * [LargeRemoval], which each device that would lose something asks for itself.
 */
sealed interface Question {
    /** What it asks about: it stays the same one while devices add to it, such as another migration target. */
    val subject: Any

    /**
     * The entry [from] migrated to different entries on two devices. Until answered, every device follows
     * [provisional], the later migration.
     */
    data class Migration(val from: String, val targets: List<Made<String>>, val provisional: String) : Question {
        override val subject = this::class to from
    }

    /** Notes on [entryKey] written on two devices at once; until answered the later of [versions] is shown. */
    data class Notes(val entryKey: String, val versions: List<Made<String>>) : Question {
        override val subject = this::class to entryKey
    }

    /**
     * A profile deleted on one device while another device changed things in it; it stays until answered. [deleted]
     * and [changed] say where and when each happened.
     */
    data class ProfileDeletion(val profileUuid: String, val deleted: Made<Unit>, val changed: Made<Unit>) : Question {
        override val subject = this::class to profileUuid
    }

    /**
     * Another device took [titles] titles out of the library, or deleted the profile [profileUuid] with that many in
     * it, more than goes without asking ([ArrivedRemovals]); they stay here until answered. [removed] is the last of it.
     */
    data class LargeRemoval(val profileUuid: String?, val titles: Int, val removed: Made<Unit>) : Question {
        override val subject = this::class to profileUuid
    }

    /** [value] as one device made it, at [atMillis] (epoch milliseconds). */
    data class Made<T>(val value: T, val device: DeviceId, val atMillis: Long)
}

/**
 * The open questions, and the answers to them. Entries and profiles are named by their record keys and uuids, which
 * the screens resolve to what they show. An answer is a change of this device's like any edit, pushed with the next
 * sync, and settles the question on every device that receives it.
 */
@Inject
class Questions(
    private val handler: DatabaseHandler,
    private val writing: SyncWriting,
    private val removals: ArrivedRemovals,
    private val backupBeforeChange: BackupBeforeChange,
) {
    fun open(): Flow<List<Question>> = combine(
        handler.subscribeToList { sync_recordsQueries.byKinds(kinds.map { it.name }) },
        removals.asked(),
    ) { records, removals ->
        removals.map { Question.LargeRemoval(it.profileUuid, it.titles, it.removedAt.made(Unit)) } +
            records.mapNotNull { record -> question(record.kind, record.payload) }
    }

    /** Settles [removal]: undone on every device to [keep] what it takes away, or else going ahead here too. */
    suspend fun answerRemoval(removal: Question.LargeRemoval, keep: Boolean) {
        if (keep) {
            removals.keep(removal.profileUuid)
        } else {
            val _ = backupBeforeChange.make(removal.profileUuid)
            removals.removeHere(removal.profileUuid)
        }
    }

    /**
     * Keeps the migration of [from] to [target], one of the question's targets. Each other target is left in the
     * library as if its migration had never been made ([withoutMigration]), and the kept one as its migration left it
     * ([withMigrationKept]).
     *
     * Every write of the answer carries the answer's stamp, the replacement too when it already went to [target]: when
     * two devices answer differently before they sync, the later answer wins on each record, and
     * [app.katari.sync.client.kind.question.QuestionDetection] tells its writes from new conflicts.
     */
    suspend fun keepMigration(from: String, target: String) = writing.write { session ->
        val key = EntryReplacementKind.key(from)
        val stored = session.live(key)?.let(EntryReplacementKind::decode) ?: return@write
        val question = session.stored(MigrationQuestionKind, MigrationQuestionKind.key(from)) ?: return@write
        val kept = question.targets.value.firstOrNull { it.to == target }
        require(kept != null) { "Not one of the question's targets" }
        val at = session.newEdit()
        // How the migration carried chapters belongs to it, so it stays only when the kept one is the stored one
        val chapters = stored.migratedChapters?.takeIf { stored.replacement.value == kept.replacement() }
        session.change(
            EntryReplacementKind,
            key,
            stored.copy(replacement = Stamped(kept.replacement(), at), chapters = chapters?.let { Stamped(it, at) }),
        )
        question.targets.value.forEach { migration ->
            val before = migration.targetBefore ?: return@forEach
            val entry = session.live(migration.to)?.let(EntryKind::decode) ?: return@forEach
            val answered = if (migration.to == target) {
                entry.withMigrationKept(before, at)
            } else {
                entry.withoutMigration(before, at)
            }
            if (answered != entry) session.change(EntryKind, migration.to, answered)
            val viewKey = RecordKeys.derive(ChapterViewKind.name, migration.to)
            val view = session.live(viewKey)?.let(ChapterViewKind::decode)
                ?: ChapterViewPayload(migration.to, Stamped(Entry.DEFAULT_CHAPTER_FLAGS, Stamped.UNKNOWN_EDIT))
            view.answered(before, kept = migration.to == target, at)
                ?.let { session.change(ChapterViewKind, viewKey, it) }
        }
        session.change(
            MigrationQuestionKind,
            MigrationQuestionKind.key(from),
            question.copy(answer = Stamped(target, at)),
        )
    }

    /** Keeps [notes] on [entryKey], one of the question's versions or the person's own merge of them. */
    suspend fun keepNotes(entryKey: String, notes: String) = writing.write { session ->
        val entry = session.live(entryKey)?.let(EntryKind::decode) ?: return@write
        val questionKey = NotesQuestionKind.key(entryKey)
        val question = session.stored(NotesQuestionKind, questionKey) ?: return@write
        session.change(EntryKind, entryKey, entry.copy(notes = Stamped(notes, session.newEdit())))
        session.change(NotesQuestionKind, questionKey, question.copy(answer = Stamped(notes, session.newEdit())))
    }

    suspend fun answerProfileDeletion(profileUuid: String, answer: ProfileDeletionAnswer) {
        if (answer == ProfileDeletionAnswer.DELETE) {
            val _ = backupBeforeChange.make(profileUuid)
        }
        writing.write { it.answerProfileDeletion(profileUuid, answer) }
    }

    private suspend fun ApplySession.answerProfileDeletion(profileUuid: String, answer: ProfileDeletionAnswer) {
        val questionKey = ProfileDeletionQuestionKind.key(profileUuid)
        val question = stored(ProfileDeletionQuestionKind, questionKey) ?: return
        if (answer == ProfileDeletionAnswer.KEEP) {
            val key = ProfileKind.key(profileUuid)
            val profile = database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()?.let {
                when (val state = RecordState.of(it.deleted, it.payload)) {
                    is RecordState.Live -> state.bytes
                    is RecordState.Deleted -> state.tombstone.last.takeIf { last -> last.isNotEmpty() }
                }
            }
            profile?.let {
                change(ProfileKind, key, ProfileKind.kept(ProfileKind.decode(it), newEdit()))
            }
        }
        change(
            ProfileDeletionQuestionKind,
            questionKey,
            question.copy(answer = Stamped(answer, newEdit())),
        )
    }

    private suspend fun ApplySession.live(key: String): ByteArray? =
        database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()?.takeUnless { it.deleted }?.payload

    private suspend fun <P : Any> ApplySession.stored(kind: QuestionKind<P>, key: String): P? =
        live(key)?.let(kind::decode)

    private companion object {
        fun <T> HybridTimestamp.made(value: T) = Question.Made(value, device, physicalMillis)

        val kinds: List<QuestionKind<*>> = listOf(MigrationQuestionKind, NotesQuestionKind, ProfileDeletionQuestionKind)

        fun question(kind: String, payload: ByteArray): Question? = when (kind) {
            MigrationQuestionKind.name -> MigrationQuestionKind.decode(payload).takeIf(MigrationQuestionKind::isOpen)
                ?.let { question ->
                    val targets = question.targets.value.sortedBy { it.at }
                    Question.Migration(question.from, targets.map { it.at.made(it.to) }, targets.last().to)
                }
            NotesQuestionKind.name -> NotesQuestionKind.decode(payload).takeIf(NotesQuestionKind::isOpen)
                ?.let { question ->
                    Question.Notes(question.entryKey, question.versions.value.map { it.at.made(it.notes) })
                }
            ProfileDeletionQuestionKind.name -> ProfileDeletionQuestionKind.decode(payload)
                .takeIf(ProfileDeletionQuestionKind::isOpen)
                ?.let { question ->
                    val conflict = question.conflict.value
                    Question.ProfileDeletion(
                        question.profileUuid,
                        conflict.deletedAt.made(Unit),
                        conflict.editedAt.made(Unit),
                    )
                }
            else -> null
        }
    }
}
