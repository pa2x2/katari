package app.katari.video.engine.mpv.install

import android.content.Context
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

/** Why looking up, downloading or installing the add-on failed, in the terms the user is told about it. */
sealed interface MpvAddonInstallError {
    /** GitHub couldn't be reached, which is usually being offline. */
    data object Unreachable : MpvAddonInstallError

    /** GitHub answered with something other than its releases; a list the app can't read has no [httpStatus]. */
    data class GithubUnexpected(val httpStatus: Int? = null) : MpvAddonInstallError

    /** No published add-on fits this Katari's glue level, version and ABI. */
    data object NoRelease : MpvAddonInstallError
    data class DownloadFailed(val detail: String?) : MpvAddonInstallError
    data object Damaged : MpvAddonInstallError

    /** The add-on isn't signed with Katari's key, as with GitHub's add-on on a locally built Katari. */
    data object SignatureMismatch : MpvAddonInstallError
    data object InsufficientStorage : MpvAddonInstallError
    data object Incompatible : MpvAddonInstallError
    data class InstallFailed(val detail: String?) : MpvAddonInstallError
}

fun MpvAddonInstallError.describe(context: Context): String = when (this) {
    MpvAddonInstallError.Unreachable -> context.stringResource(MR.strings.app_update_error_github_unreachable)
    is MpvAddonInstallError.GithubUnexpected -> listOfNotNull(
        context.stringResource(MR.strings.app_update_error_github_unexpected),
        httpStatus?.let { "HTTP $it" },
    ).joinToString(" ")
    MpvAddonInstallError.NoRelease -> context.stringResource(MR.strings.mpv_addon_error_no_release)
    is MpvAddonInstallError.DownloadFailed ->
        detail
            ?.let { context.stringResource(MR.strings.app_update_error_download_detail, it) }
            ?: context.stringResource(MR.strings.app_update_error_download)
    MpvAddonInstallError.Damaged -> context.stringResource(MR.strings.app_update_error_download)
    MpvAddonInstallError.SignatureMismatch -> context.stringResource(MR.strings.mpv_addon_foreign_signer)
    MpvAddonInstallError.InsufficientStorage -> context.stringResource(MR.strings.mpv_addon_error_storage)
    MpvAddonInstallError.Incompatible -> context.stringResource(MR.strings.mpv_addon_error_incompatible)
    is MpvAddonInstallError.InstallFailed ->
        listOfNotNull(context.stringResource(MR.strings.mpv_addon_error_install), detail).joinToString(" ")
}
