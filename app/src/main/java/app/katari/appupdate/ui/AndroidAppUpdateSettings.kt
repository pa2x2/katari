package app.katari.appupdate.ui

import androidx.compose.runtime.Composable
import app.katari.appupdate.AppUpdateBuild
import app.katari.appupdate.AppUpdateController
import app.katari.appupdate.AppUpdatePreferences
import app.katari.appupdate.push.ReleaseNotification
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.screen.about.AppUpdateSettings
import tachiyomi.i18n.*

/** The updater that installs Katari's APKs from its GitHub releases; builds that can't update themselves have none. */
@Inject
class AndroidAppUpdateSettings(
    private val controller: AppUpdateController,
    private val preferences: AppUpdatePreferences,
    private val releaseNotification: ReleaseNotification,
) : AppUpdateSettings {
    @Composable
    override fun aboutRows(): List<@Composable () -> Unit> =
        if (AppUpdateBuild.isSupported) {
            appUpdateAboutRows(
                controller,
                preferences,
                automaticSummary = if (releaseNotification.push == null) {
                    MR.strings.app_update_check_automatically_summary
                } else {
                    PlatformStrings.app_update_check_automatically_push_summary
                },
            )
        } else {
            emptyList()
        }

    override fun checkRow(): (@Composable () -> Unit)? =
        if (AppUpdateBuild.isSupported) ({ AppUpdateCheckRow(controller, preferences) }) else null
}
