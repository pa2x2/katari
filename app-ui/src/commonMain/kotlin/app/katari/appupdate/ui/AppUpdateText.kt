package app.katari.appupdate.ui

import androidx.compose.runtime.Composable
import app.katari.appupdate.AppUpdateError
import app.katari.appupdate.AppUpdateStatus
import app.katari.appupdate.check.AvailableUpdate
import app.katari.appupdate.check.shownVersion
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.shortFileSize
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun AppUpdateError.message(): String = when (this) {
    AppUpdateError.GithubUnreachable -> stringResource(MR.strings.app_update_error_github_unreachable)
    AppUpdateError.GithubRateLimited -> stringResource(MR.strings.app_update_error_github_rate_limited)
    is AppUpdateError.GithubStatus -> stringResource(MR.strings.app_update_error_github_status, code)
    AppUpdateError.GithubUnexpected -> stringResource(MR.strings.app_update_error_github_unexpected)
    is AppUpdateError.DownloadFailed -> detail?.let { stringResource(MR.strings.app_update_error_download_detail, it) }
        ?: stringResource(MR.strings.app_update_error_download)
    AppUpdateError.Damaged -> stringResource(MR.strings.app_update_error_damaged)
    AppUpdateError.SignatureMismatch -> stringResource(MR.strings.app_update_error_signature)
    AppUpdateError.NotNewer -> stringResource(MR.strings.app_update_error_not_newer)
    AppUpdateError.InsufficientStorage -> stringResource(MR.strings.app_update_error_storage)
    AppUpdateError.Incompatible -> stringResource(MR.strings.app_update_error_incompatible)
    is AppUpdateError.InstallFailed -> detail?.let { stringResource(MR.strings.app_update_error_install_detail, it) }
        ?: stringResource(MR.strings.app_update_error_install)
    is AppUpdateError.NotReplaceable -> stringResource(MR.strings.app_update_error_not_replaceable, path)
    AppUpdateError.Unsigned -> stringResource(MR.strings.app_update_error_unsigned)
}

/**
 * "Version 1.13.0 · 61.6 MB", with "Nightly" for one and [extra] last, such as the download of what the update
 * brings along.
 */
@Composable
internal fun AvailableUpdate.summary(extra: String?): String = listOfNotNull(
    stringResource(MR.strings.app_update_version, shownVersion(version)),
    shortFileSize(asset.size),
    stringResource(MR.strings.app_update_channel_nightly).takeIf { prerelease },
    extra,
).joinToString(" · ")

@Composable
fun downloadingText(progress: Float?): String =
    progress?.let { stringResource(MR.strings.downloading_with_progress, (it * 100).toInt()) }
        ?: stringResource(MR.strings.download_state_downloading)

@Composable
internal fun preparingText(progress: Float?): String =
    progress?.let { stringResource(MR.strings.app_update_preparing_with_progress, (it * 100).toInt()) }
        ?: stringResource(MR.strings.app_update_preparing)

/** The Check for updates row's subtitle; null when there is nothing to say yet. */
@Composable
internal fun AppUpdateStatus.subtitle(update: AvailableUpdate?, lastCheckedAt: Long): String? = when (this) {
    AppUpdateStatus.Checking -> stringResource(MR.strings.checking)
    AppUpdateStatus.UpToDate -> stringResource(MR.strings.app_update_up_to_date, checkedTime(lastCheckedAt))
    AppUpdateStatus.Available -> update?.let {
        stringResource(MR.strings.app_update_version_available, shownVersion(it.version))
    }
    is AppUpdateStatus.Downloading -> downloadingText(progress)
    AppUpdateStatus.NeedsPermission -> stringResource(MR.strings.app_update_waiting_permission)
    AppUpdateStatus.Installing -> stringResource(MR.strings.app_update_installing)
    is AppUpdateStatus.Preparing -> preparingText(progress)
    AppUpdateStatus.ReadyToRestart -> update?.let {
        stringResource(MR.strings.update_restart_needed, shownVersion(it.version))
    }
    is AppUpdateStatus.Failed -> error.message()
    AppUpdateStatus.Idle -> lastCheckedAt.takeIf { it > 0 }
        ?.let { stringResource(MR.strings.app_update_last_checked, checkedTime(it)) }
}
