package app.katari.sync.client.part

import app.katari.sync.client.apply.ApplySession
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.file.capture.FileCapture
import app.katari.sync.client.file.local.dataGroup
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.protocol.file.FileCategory
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Brings the records here in line with what this device chose to sync ([ApplySession.followChoices]). A choice is saved
 * before they can follow it, so it stays noted ([SyncPreferences.choicesFollowed]) until they have: cut off in between,
 * as by the app closing, the device would otherwise hold back for good what it says it syncs. The next run goes on with
 * it ([finish]).
 */
@Inject
@SingleIn(AppScope::class)
class ChoiceFollowing(
    private val preferences: SyncPreferences,
    private val writing: SyncWriting,
    private val fileCapture: FileCapture,
) {
    /** Keeps a run that starts meanwhile from noting a choice as followed that was saved after it read them. */
    private val following = Mutex()

    /** Saves a choice with [save] and has the records follow it, with [before] and [after] in the same write. */
    internal suspend fun change(
        before: suspend (ApplySession) -> Unit,
        after: suspend (ApplySession) -> Unit,
        then: suspend () -> Unit,
        save: () -> Unit,
    ) = following.withLock {
        preferences.choicesFollowed.set(false)
        writing.recordEdits()
        save()
        writing.writeHoldingFailures(arriving = false) { session ->
            before(session)
            session.followChoices()
            after(session)
        }
        then()
        preferences.choicesFollowed.set(true)
    }

    /** Follows the choices whose change was cut off, or was made with nothing to follow it, as in a first sync. */
    internal suspend fun finish() = following.withLock {
        if (preferences.choicesFollowed.get()) return@withLock
        val choices = preferences.choices()
        writing.writeHoldingFailures(arriving = false) { session ->
            session.followChoices()
            if (choices.syncs(DataGroup.LOCAL_SOURCE)) sync_local_sourceQueries.touchAll()
        }
        FileCategory.entries.filter { choices.syncs(it.dataGroup) }.forEach { fileCapture.rescan(it) }
        preferences.choicesFollowed.set(true)
    }
}
