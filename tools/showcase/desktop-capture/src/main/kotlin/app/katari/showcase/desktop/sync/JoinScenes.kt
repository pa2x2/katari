package app.katari.showcase.desktop.sync

import app.katari.showcase.desktop.DesktopScene
import app.katari.showcase.desktop.SceneContext
import app.katari.showcase.desktop.chooseStorageFolder
import app.katari.showcase.desktop.driver.Desktop
import app.katari.showcase.desktop.driver.Selector
import app.katari.showcase.desktop.nextGuideStep
import app.katari.showcase.desktop.nextGuideStepToSync
import app.katari.showcase.desktop.trustShowcaseExtension
import tachiyomi.i18n.*

/**
 * Sets the app up as the sync group's desktop scenes expect it: through its first-run guide as a newcomer, keeping
 * downloads in the `storage` folder and signing in to the phone's account (the `syncServer`, `syncUsername` and
 * `syncPassword` arguments), which brings the phone's library in. Then it trusts the showcase extension.
 */
internal class JoinScenes : DesktopScene {
    override fun run(scene: SceneContext) {
        // The guide starts with "I'm new to Katari" picked.
        nextGuideStep(awaiting = MR.strings.pref_category_appearance)
        nextGuideStep(awaiting = MR.strings.pref_storage)
        chooseStorageFolder(scene.argument("storage"))
        nextGuideStepToSync()
        Desktop.click(Selector.text(MR.strings.sync_action_sign_in_with_address))
        Desktop.enterText(Selector.field(MR.strings.sync_server_address), scene.argument("syncServer"))
        Desktop.enterText(Selector.field(MR.strings.username), scene.argument("syncUsername"))
        Desktop.enterText(Selector.field(MR.strings.password), scene.argument("syncPassword"))
        Desktop.click(Selector.button(MR.strings.action_sign_in))
        // An account the desktop never synced with asks whether it syncs there or only keeps backups; syncing is picked.
        Desktop.find(Selector.text(MR.strings.sync_use_title))
        Desktop.click(Selector.button(MR.strings.action_continue))
        Desktop.find(Selector.text(MR.strings.onboarding_sync_linked_heading), SIGN_IN_TIMEOUT_MS)
        nextGuideStep(awaiting = MR.strings.onboarding_finish_heading)
        Desktop.click(Selector.text(MR.strings.onboarding_action_finish))
        trustShowcaseExtension()
    }

    private companion object {
        // The first sync takes in the account's library; a CI runner is slow at it.
        const val SIGN_IN_TIMEOUT_MS = 3 * 60_000L
    }
}
