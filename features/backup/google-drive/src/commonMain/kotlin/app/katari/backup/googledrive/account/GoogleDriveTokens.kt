package app.katari.backup.googledrive.account

/**
 * Where this device keeps its Google Drive sign-in (the refresh token): the platform's store for secrets, never the
 * database, a backup or a synced record. Calls may block, such as on the desktop's keyring, so they run off the main
 * thread.
 */
interface GoogleDriveTokens {
    /** False where the platform has nowhere safe to keep it, such as a desktop without a keyring. */
    val isAvailable: Boolean

    /** The saved token, or null when none is saved. Throws [java.io.IOException] when the store can't be read now. */
    fun read(): String?

    /** Saves [token], or forgets the saved one when it is null. Throws when it can't. */
    fun write(token: String?)
}
