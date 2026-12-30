package app.katari.sync.client.kind.replacement.carry

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.kind.replacement.EntryReplacementPayload
import app.katari.sync.client.kind.replacement.MigratedChapters
import app.katari.sync.client.kind.replacement.PairedChapter
import app.katari.sync.client.kind.replacement.Replacement
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.payload.Stamped
import tachiyomi.domain.entry.migration.EntryMigrationOption

/** One replacement of the entry [from], and how its later edits carry over to the entry that replaced it. */
internal class ReplacementCarry(
    val writes: LocalWrites,
    payload: EntryReplacementPayload,
    /** The edits made before a migration that the device that migrated hadn't heard of, so didn't take along. */
    private val unseen: Set<HybridTimestamp>,
) {
    val from: String = payload.from
    private val replacement: Replacement = payload.replacement.value

    private val at: HybridTimestamp = payload.replacement.at
    val to: String = replacement.to
    val isMove: Boolean = replacement.cause == Replacement.Cause.PROFILE_MOVE
    private val options: Set<EntryMigrationOption> =
        replacement.options.mapNotNullTo(HashSet()) { name ->
            EntryMigrationOption.entries.firstOrNull { it.name == name }
        }

    /** The order a migration paired chapters in by position; empty when it paired them by number. */
    val chapterOrder: List<PairedChapter> = payload.migratedChapters?.inOrder.orEmpty()

    /** Whether the migration took only the old entry's chapter state ([MigratedChapters.chapterStateOnly]). */
    val chapterStateOnly: Boolean = payload.migratedChapters?.chapterStateOnly == true

    /** Whether the replacement carried what [option] stands for: a move carries everything. */
    fun carries(option: EntryMigrationOption): Boolean = isMove || option in options

    /** Whether the old entry's extension said the new one is what it became ([EntryMigrationOption.SAME_SERIES]). */
    val sameSeries: Boolean = EntryMigrationOption.SAME_SERIES in options

    /** Whether the old entry joined one that was in the library already, which keeps its own look. */
    val joins: Boolean = sameSeries && replacement.targetBefore?.favorite == true

    /** [field] where the replacement didn't take its last edit along; any of a moved entry's, whose records stay. */
    fun <T> after(field: Stamped<T>): Stamped<T>? = field.takeIf { isMove || it.at > at || it.at in unseen }

    /**
     * What the new entry has for a field that is [source] on the old one and [target] on it: for a migration [source]
     * where it carries ([after]), else [target], or [source] as never edited without one. For a move the later edit,
     * except that what the new entry had before it, as a copy the person replaced did, gives way to what moved there.
     */
    fun <T> pick(source: Stamped<T>, target: Stamped<T>?): Stamped<T> = when {
        !isMove -> after(source) ?: target ?: source.copy(at = Stamped.UNKNOWN_EDIT)
        target == null || source.at > target.at -> source
        source.value == target.value || target.at >= at -> target
        else -> Stamped(source.value, at)
    }

    /**
     * [value], which a migration rule derived from [source], where it changes [target] and [source] was edited after
     * the replacement; else [target].
     */
    fun <T> ruled(value: T, source: Stamped<*>, target: Stamped<T>): Stamped<T> =
        if (value == target.value) target else after(source)?.let { Stamped(value, it.at) } ?: target

    suspend fun <P : Any> stored(kind: SyncedKind<P>, key: String): P? =
        writes.database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
            ?.takeUnless { it.deleted }
            ?.let { kind.decode(it.payload) }

    /** The local ID of the entry [entryKey], when its row is here. */
    suspend fun localEntryId(entryKey: String): Long? {
        val ref = writes.database.sync_recordsQueries.getByKey(entryKey).awaitAsOneOrNull()?.local_ref ?: return null
        return LocalRef(ref).long(0).takeIf { writes.database.sync_applyQueries.entryExists(it).awaitAsOne() }
    }
}
