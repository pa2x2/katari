package app.katari.appupdate

/**
 * Why a check, download or install failed, in the terms the user is told about it. The check and download fail the same
 * way on every platform; each platform's install fails in its own ways, such as Android refusing an APK.
 */
sealed interface AppUpdateError {
    data object GithubUnreachable : AppUpdateError

    /**
     * GitHub answered with something other than what was asked for: over its limit of 60 anonymous API calls an hour per
     * IP address, during trouble of its own, or with a list the app can't read, which has no [httpStatus].
     */
    data class GithubUnexpected(val httpStatus: Int? = null) : AppUpdateError

    data class DownloadFailed(val detail: String?) : AppUpdateError

    /** The download doesn't match its digest or isn't a readable APK; it is deleted, so a retry starts afresh. */
    data object Damaged : AppUpdateError

    /** The desktop release isn't signed by a key the app trusts, so anyone able to publish releases may have made it. */
    data object Unsigned : AppUpdateError

    /** Android refuses to install an APK signed with another key over the installed app. */
    data object SignatureMismatch : AppUpdateError

    /** The APK is for another package or isn't a higher versionCode than the installed app. */
    data object NotNewer : AppUpdateError
    data object InsufficientStorage : AppUpdateError
    data object Incompatible : AppUpdateError
    data class InstallFailed(val detail: String?) : AppUpdateError

    /** The desktop app can't write the new AppImage over the running one at [path]. */
    data class NotReplaceable(val path: String) : AppUpdateError
}

class AppUpdateException(val error: AppUpdateError) : Exception(error.toString())
