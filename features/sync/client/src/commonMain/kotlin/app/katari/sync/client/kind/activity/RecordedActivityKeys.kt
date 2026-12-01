package app.katari.sync.client.kind.activity

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.Standing
import app.katari.sync.client.apply.standing
import app.katari.sync.client.kind.replacement.chapterFollowingMove
import app.katari.sync.client.kind.replacement.entryFollowingReplacement
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import tachiyomi.data.Database

/*
 * Activity keeps the entry and chapter it was recorded on. Applying its record follows a replacement of that entry and
 * a move of that chapter to the row they lead to, and moving the rows along there changes no record. A row read again,
 * as recording a device's rows does ([app.katari.sync.client.firstsync.ExistingRows]), would name where it is now: a
 * session would differ from its record only by its entry, and a completion or segment, whose keys are computed from
 * these, would become a second record of the same activity, counted again on every device. So a row keeps the key its
 * record holds while that key still leads to where the row is.
 */

/** The stored copy of the record the row [ref] of [kind] is synced as, if any. */
internal suspend fun <P : Any> LocalReads.recorded(kind: SyncedKind<P>, ref: LocalRef): P? =
    database.sync_recordsQueries.getByLocalRef(kind.name, ref.json).awaitAsOneOrNull()
        ?.takeUnless { it.deleted }
        ?.let { kind.decode(it.payload) }

/** The key to record activity on the entry [current] at [atMillis] (epoch milliseconds) under, [recorded] its record's. */
internal suspend fun Database.recordedEntryKey(current: String, recorded: String?, atMillis: Long): String =
    recorded?.takeIf { leadsTo(entryFollowingReplacement(it, atMillis), current) } ?: current

/** The key to record activity on the chapter [current] under, [recorded] its record's. */
internal suspend fun Database.recordedChapterKey(current: String, recorded: String?): String =
    recorded?.takeIf { leadsTo(chapterFollowingMove(it), current) } ?: current

private suspend fun Database.leadsTo(key: String, current: String): Boolean =
    key == current || (standing(key) as? Standing.Live)?.key == current
