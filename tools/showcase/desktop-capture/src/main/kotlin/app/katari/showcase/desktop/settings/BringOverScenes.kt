package app.katari.showcase.desktop.settings

import app.katari.showcase.desktop.DesktopScene
import app.katari.showcase.desktop.SceneContext
import app.katari.showcase.desktop.chooseProfile
import app.katari.showcase.desktop.driver.Desktop
import app.katari.showcase.desktop.driver.FileDialog
import app.katari.showcase.desktop.driver.Selector
import app.katari.showcase.desktop.openSettings
import tachiyomi.i18n.*
import tachiyomi.i18n.localized.stringResource

/**
 * The docs' walkthrough of bringing a Mihon backup over (the `mihonBackup` argument), in the window: the file and the
 * app it was made by, what comes over, what the app settings leave behind, and restoring into a profile named after
 * Mihon. Nothing is restored.
 */
internal class BringOverScenes : DesktopScene {
    override fun run(scene: SceneContext) {
        chooseProfile("Personal")
        openSettings(MR.strings.label_data_storage)
        Desktop.click(Selector.text(MR.strings.backup_conversion_title))
        Desktop.click(Selector.text(MR.strings.backup_conversion_choose_file))
        FileDialog.choose(scene.argument("mihonBackup"))
        Desktop.find(Selector.text(MR.strings.backup_conversion_detected))
        scene.capture("desktop-bring-over-choose")

        Desktop.click(Selector.text(MR.strings.backup_conversion_convert))
        Desktop.find(Selector.text(MR.strings.backup_conversion_what_comes_over))
        scene.capture("desktop-bring-over-report")

        Desktop.click(APP_SETTINGS)
        Desktop.find(Selector.text(MR.strings.backup_conversion_left_behind))
        // Up to the App settings row, with what it leaves behind below it.
        Desktop.scrollToTop(APP_SETTINGS)
        scene.capture("desktop-bring-over-left")

        Desktop.click(Selector.text(MR.strings.action_restore))
        // The profile in use is the one picked first; the row opens the choice.
        Desktop.click(Selector.text("Personal"))
        Desktop.click(Selector.text(MR.strings.restore_into_new_profile))
        Desktop.find(Selector.text(stringResource(MR.strings.restore_into_new_profile_named, "Mihon")))
        scene.capture("desktop-bring-over-restore")
    }

    private companion object {
        val APP_SETTINGS = Selector.text(MR.strings.app_settings)
    }
}
