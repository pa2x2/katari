package app.katari.sync.client.localsource.check

import app.katari.sync.records.payload.SyncedFile
import tachiyomi.source.local.title.LocalTitleFile

/** A [file] of a title on this device. */
internal class FileHere(
    val file: LocalTitleFile,
    val content: SyncedFile,
    /** The SHA-256 of the content this device and the server had both had last; null while they never did. */
    val agreed: String?,
) {
    val path: String get() = file.path
}

/** What the account has of a file. */
internal sealed interface FileThere {
    val sha256: String

    /** [isOwnChange] while it is as this device changed it, which the server hasn't taken yet. */
    class Kept(override val sha256: String, val isOwnChange: Boolean) : FileThere

    /** Deleted from the account, where it last was [sha256]. */
    class Deleted(override val sha256: String) : FileThere
}

/** How a file here differs from the account's, and so which of the two is to change. */
internal enum class FileDifference {
    NONE,

    /** The account never had it. */
    NEW_HERE,

    /** The account deleted another file at its path. */
    NEW_AFTER_DELETION,
    CHANGED_HERE,
    CHANGED_ELSEWHERE,

    /** The device was given or gave it, and it was deleted from the account since. What is here stays. */
    DELETED_ELSEWHERE,

    /** Two devices made files of their own at the same path: the account keeps the first, and each device its own. */
    SEPARATE,
}

internal fun FileHere.differenceFrom(there: FileThere?): FileDifference = when (there) {
    null -> FileDifference.NEW_HERE
    is FileThere.Deleted -> if (content.sha256 == there.sha256 && agreed == there.sha256) {
        FileDifference.DELETED_ELSEWHERE
    } else {
        FileDifference.NEW_AFTER_DELETION
    }
    is FileThere.Kept -> when {
        content.sha256 == there.sha256 -> FileDifference.NONE
        there.isOwnChange || agreed == there.sha256 -> FileDifference.CHANGED_HERE
        agreed == content.sha256 -> FileDifference.CHANGED_ELSEWHERE
        else -> FileDifference.SEPARATE
    }
}
