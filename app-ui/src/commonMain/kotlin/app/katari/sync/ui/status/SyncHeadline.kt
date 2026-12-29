package app.katari.sync.ui.status

import app.katari.sync.client.connection.SyncStop
import app.katari.sync.client.run.SyncStep
import app.katari.sync.client.status.SyncStatus

/**
 * The one thing the Sync rows say about sync (D028, D054), chosen from everything [SyncStatus] holds at once. What
 * needs the person comes before what sync is doing, lasting trouble before passing states, and doing before done; a
 * note on files rides along with being up to date.
 */
sealed interface SyncHeadline {
    data object NotSetUp : SyncHeadline

    /** Signed in to [server] without syncing (D017); [backsUp] when automatic backups go there. */
    data class NotSyncing(val server: String, val backsUp: Boolean) : SyncHeadline

    data class Removed(val server: String?) : SyncHeadline

    data class AccountDisabled(val server: String?) : SyncHeadline

    data object SignInAgain : SyncHeadline

    /** The server started over and its accounts are gone: one is made again there before signing in. */
    data object ServerReset : SyncHeadline

    data object AppTooOld : SyncHeadline

    data class ServerTooOld(val server: String) : SyncHeadline

    /** Everything [server] is new enough for is synced; the rest, such as local titles, waits for its update. */
    data class ServerIsBehind(val server: String) : SyncHeadline

    data object ChoicesWaiting : SyncHeadline

    /** The device's sign-in can't be read from the platform's store for secrets now, such as a locked keyring. */
    data object TokenUnreadable : SyncHeadline

    data class Questions(val count: Int) : SyncHeadline

    data class UnreachableLong(val server: String, val sinceMillis: Long) : SyncHeadline

    /** Records of kinds a newer app version syncs wait here until this app is updated (D031). */
    data class HeldKinds(val kinds: List<String>) : SyncHeadline

    /** [count] synced records failed to apply here and wait for an update while the rest sync. */
    data class HeldAside(val count: Long) : SyncHeadline

    /** [count] synced records wait because they are dated ahead of this device's clock: a device's clock is off. */
    data class HeldAhead(val count: Long) : SyncHeadline

    /** A first download or full resync; [percent] done, or null when unknown. */
    data class Downloading(val percent: Int?) : SyncHeadline

    /**
     * A full resync filling in a server that lost what it had, such as one restored from an older copy;
     * [percent] of the account taken so far, or null when unknown.
     */
    data class CatchingUp(val percent: Int?) : SyncHeadline

    /** A step of a long run, named with how far it got. */
    data class Step(val step: SyncStep) : SyncHeadline

    data object FirstDownloadWaitsForWifi : SyncHeadline

    /** The person paused syncing; [unsent] changes made here wait for it to resume. */
    data class Paused(val unsent: Long) : SyncHeadline

    /** Changes wait for Wi-Fi, as the person chose; [unsent] of them were made here. */
    data class ChangesWaitForWifi(val unsent: Long) : SyncHeadline

    data object Syncing : SyncHeadline

    /** [count] changes made here wait, because there is no connection or [server] doesn't answer. */
    data class Unsent(val count: Long, val unreachableServer: String?) : SyncHeadline

    data object Offline : SyncHeadline

    data class Unreachable(val server: String) : SyncHeadline

    /** [unsent] changes made here, possibly none, or files wait for a run that tries again by itself. */
    data class Unfinished(val unsent: Long) : SyncHeadline

    /** The last run failed on this device; [lastSyncedAtMillis] is null before the first sync finished. */
    data class Failed(val lastSyncedAtMillis: Long?) : SyncHeadline

    /** [atMillis] is null before the first sync finished; [files] notes covers and fonts that haven't moved. */
    data class UpToDate(val atMillis: Long?, val files: FilesNote?) : SyncHeadline

    sealed interface FilesNote {
        val count: Long

        /** Refused by the server, or a proxy in front of it, as too large. */
        data class TooLarge(override val count: Long) : FilesNote

        /** Not fitting in what the account can store on the server. */
        data class NoRoom(override val count: Long) : FilesNote

        data class WaitingForWifi(override val count: Long) : FilesNote

        /** Still to move, with nothing keeping them waiting. */
        data class ToMove(override val count: Long) : FilesNote

        data class MissingOnServer(override val count: Long) : FilesNote
    }

    /** Whether this is trouble the person should notice, which sync's status icon shows as a warning. */
    val needsAttention: Boolean
        get() = when (this) {
            is Removed, is AccountDisabled, SignInAgain, ServerReset, AppTooOld, is ServerTooOld, ChoicesWaiting,
            TokenUnreadable, is Questions, is UnreachableLong, is HeldKinds, is HeldAside, is HeldAhead,
            is Failed,
            -> true
            else -> false
        }
}

fun SyncStatus.headline(nowMillis: Long): SyncHeadline {
    val link = link
    when (link) {
        is SyncStatus.Link.NotSetUp -> return SyncHeadline.NotSetUp
        is SyncStatus.Link.Ended -> return when (link.reason) {
            SyncStop.ACCOUNT_DISABLED -> SyncHeadline.AccountDisabled(link.server?.host)
            else -> SyncHeadline.Removed(link.server?.host)
        }
        is SyncStatus.Link.NotSyncing -> return when (link.stopped) {
            SyncStop.SIGN_IN_AGAIN -> SyncHeadline.SignInAgain
            SyncStop.SERVER_RESET -> SyncHeadline.ServerReset
            SyncStop.ACCOUNT_DISABLED -> SyncHeadline.AccountDisabled(link.server.host)
            else -> SyncHeadline.NotSyncing(link.server.host, link.backsUp)
        }
        is SyncStatus.Link.Linked -> Unit
    }
    val server = link.server.host
    when (link.stopped) {
        SyncStop.SIGN_IN_AGAIN -> return SyncHeadline.SignInAgain
        SyncStop.SERVER_RESET -> return SyncHeadline.ServerReset
        SyncStop.APP_TOO_OLD -> return SyncHeadline.AppTooOld
        SyncStop.SERVER_TOO_OLD -> return SyncHeadline.ServerTooOld(server)
        SyncStop.REMOVED -> return SyncHeadline.Removed(server)
        SyncStop.ACCOUNT_DISABLED -> return SyncHeadline.AccountDisabled(server)
        null -> Unit
    }
    val activity = activity
    if (activity == SyncStatus.Activity.WaitingForChoices) return SyncHeadline.ChoicesWaiting
    if (activity == SyncStatus.Activity.TokenUnreadable) return SyncHeadline.TokenUnreadable
    if (questions.isNotEmpty()) return SyncHeadline.Questions(questions.size)
    if (activity is SyncStatus.Activity.Unreachable && activity.isLong(nowMillis)) {
        return SyncHeadline.UnreachableLong(server, activity.sinceMillis)
    }
    if (heldKinds.isNotEmpty()) return SyncHeadline.HeldKinds(heldKinds)
    if (heldAside > 0) return SyncHeadline.HeldAside(heldAside)
    if (heldAhead > 0) return SyncHeadline.HeldAhead(heldAhead)
    return when (activity) {
        is SyncStatus.Activity.Syncing -> when {
            activity.catchingUp -> SyncHeadline.CatchingUp(activity.percent)
            activity.percent != null -> SyncHeadline.Downloading(activity.percent)
            else -> activity.step?.let(SyncHeadline::Step) ?: SyncHeadline.Syncing
        }
        SyncStatus.Activity.WaitingForWifi -> SyncHeadline.FirstDownloadWaitsForWifi
        SyncStatus.Activity.ChangesWaitForWifi -> SyncHeadline.ChangesWaitForWifi(unsent)
        SyncStatus.Activity.Paused -> SyncHeadline.Paused(unsent)
        SyncStatus.Activity.Offline -> if (unsent > 0) SyncHeadline.Unsent(unsent, null) else SyncHeadline.Offline
        is SyncStatus.Activity.Unreachable -> if (unsent > 0) {
            SyncHeadline.Unsent(unsent, server)
        } else {
            SyncHeadline.Unreachable(server)
        }
        is SyncStatus.Activity.Failed -> SyncHeadline.Failed(activity.lastSyncedAtMillis)
        SyncStatus.Activity.Unfinished -> SyncHeadline.Unfinished(unsent)
        // A run that got through leaves changes behind only when they name files waiting for Wi-Fi; any other is a
        // run that ended before it could send them
        is SyncStatus.Activity.UpToDate -> when {
            serverIsBehind -> SyncHeadline.ServerIsBehind(server)
            unsent > 0 && files.waitingForWifi -> SyncHeadline.ChangesWaitForWifi(unsent)
            unsent > 0 -> SyncHeadline.Unfinished(unsent)
            else -> SyncHeadline.UpToDate(activity.atMillis, filesNote())
        }
        // Already handled above, or not linked
        SyncStatus.Activity.WaitingForChoices, SyncStatus.Activity.TokenUnreadable, SyncStatus.Activity.Idle ->
            SyncHeadline.UpToDate(null, filesNote())
    }
}

private fun SyncStatus.filesNote(): SyncHeadline.FilesNote? = when {
    files.refusedAsTooLarge > 0 -> SyncHeadline.FilesNote.TooLarge(files.refusedAsTooLarge)
    files.waitingForRoom > 0 -> SyncHeadline.FilesNote.NoRoom(files.waitingForRoom)
    files.waitingForWifi -> SyncHeadline.FilesNote.WaitingForWifi(files.toUpload + files.toDownload)
    files.toUpload + files.toDownload > 0 -> SyncHeadline.FilesNote.ToMove(files.toUpload + files.toDownload)
    files.missingOnServer > 0 -> SyncHeadline.FilesNote.MissingOnServer(files.missingOnServer)
    else -> null
}
