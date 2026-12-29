package app.katari.showcase.desktop

import app.katari.showcase.desktop.driver.Desktop
import app.katari.showcase.desktop.driver.FileDialog
import app.katari.showcase.desktop.driver.Selector
import tachiyomi.i18n.*
import tachiyomi.i18n.localized.stringResource

/**
 * Sets the app up as the scenes expect it, through its first-run guide: restores the seed backup (the `seed` argument),
 * keeps downloads in the `storage` folder, leaves sync for the scenes that show it, and trusts the showcase extension,
 * which the pipeline put where the app keeps installed extensions.
 */
internal class SeedRestore : DesktopScene {
    override fun run(scene: SceneContext) {
        Desktop.click(Selector.textStartsWith(stringResource(MR.strings.onboarding_start_backup)))
        nextGuideStep(awaiting = MR.strings.pref_restore_backup)
        Desktop.click(Selector.text(MR.strings.onboarding_restore_choose))
        // Restore offers the backups its destinations keep beside a file; none is set up yet.
        Desktop.click(Selector.text(MR.strings.restore_choose_file))
        FileDialog.choose(scene.argument("seed"))
        Desktop.click(Selector.text(MR.strings.action_restore))
        Desktop.find(Selector.textStartsWith(stringResource(MR.strings.restore_completed)), RESTORE_TIMEOUT_MS)
        nextGuideStep(awaiting = MR.strings.pref_category_appearance)
        nextGuideStep(awaiting = MR.strings.pref_storage)
        chooseStorageFolder(scene.argument("storage"))
        nextGuideStepToSync()
        Desktop.click(Selector.text(MR.strings.onboarding_action_skip))
        Desktop.find(Selector.text(MR.strings.onboarding_finish_heading))
        Desktop.click(Selector.text(MR.strings.onboarding_action_finish))
        trustShowcaseExtension()
    }

    private companion object {
        // The restore runs in the background and takes seconds on a laptop; a CI runner is slower.
        const val RESTORE_TIMEOUT_MS = 3 * 60_000L
    }
}
