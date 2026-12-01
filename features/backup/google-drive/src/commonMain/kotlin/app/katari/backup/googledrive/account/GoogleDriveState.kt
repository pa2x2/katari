package app.katari.backup.googledrive.account

/** How this device stands with Google Drive. */
sealed interface GoogleDriveState {
    data object SignedOut : GoogleDriveState

    /** Google stopped taking the sign-in of [account], such as after the person removed Katari's access. */
    data class AccessRemoved(val account: String) : GoogleDriveState

    /**
     * Backups go to [deviceFolderName] in the Katari folder [folderName] of [account]'s My Drive. [deviceFolderId] is
     * Drive's id of that folder, empty until the first backup makes it.
     */
    data class SignedIn(
        val account: String,
        val folderName: String,
        val deviceFolderName: String,
        val deviceFolderId: String,
    ) : GoogleDriveState
}
