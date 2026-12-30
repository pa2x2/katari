package app.katari.showcase.desktop

import app.katari.showcase.desktop.driver.Desktop
import app.katari.showcase.desktop.driver.FileDialog
import app.katari.showcase.desktop.driver.Selector
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.i18n.localized.stringResource

/** Moves the first-run guide on to the step titled [awaiting]. */
internal fun nextGuideStep(awaiting: StringResource) = nextGuideStep(Selector.text(awaiting))

/** Moves the first-run guide on to its offer of sync, whose title names the app. */
internal fun nextGuideStepToSync() = nextGuideStep(
    Selector.text(stringResource(MR.strings.onboarding_sync_heading, stringResource(MR.strings.app_name))),
)

private fun nextGuideStep(awaiting: Selector) {
    Desktop.click(Selector.text(MR.strings.action_next))
    Desktop.find(awaiting)
}

/** On the guide's Storage step, picks [folder] for downloads and backups. */
internal fun chooseStorageFolder(folder: String) {
    Desktop.click(Selector.text(MR.strings.onboarding_storage_action_select))
    FileDialog.choose(folder)
    Desktop.find(Selector.textStartsWith(stringResource(MR.strings.onboarding_storage_selected_folder, "")))
}
