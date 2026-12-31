package app.katari.backup.googledrive.api

/** Why Drive turned a call down. A Drive that can't be reached is a plain [java.io.IOException] instead. */
sealed class DriveFailure(message: String) : Exception(message) {
    /** The file or folder isn't there, or Katari may no longer see it. */
    class NotFound(message: String) : DriveFailure(message)

    /** The person's Drive storage is used up. */
    class Full(message: String) : DriveFailure(message)

    /** Drive asked to slow down or had a problem of its own; trying later may work. */
    class Busy(message: String) : DriveFailure(message)

    /** The access token was turned down even after a fresh one. */
    class Unauthorized(message: String) : DriveFailure(message)

    /** Any other refusal, with Drive's own [message]. */
    class Refused(val status: Int, message: String) : DriveFailure(message)
}
