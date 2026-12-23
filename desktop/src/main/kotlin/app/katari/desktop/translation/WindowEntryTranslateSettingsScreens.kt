package app.katari.desktop.translation

import app.katari.core.platform.PlatformContext
import app.katari.desktop.window.WindowPlatformContext
import app.katari.entry.translation.ui.setup.host.EntryTranslateSettingsScreens
import app.katari.language.api.tag.LanguageTag
import cafe.adriel.voyager.core.screen.Screen
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.screen.textrecognition.languages.TextRecognitionOverridePipelineScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen

/**
 * Opens the settings screens on the navigator of the window the call comes from, over the screen the sheet is on, so
 * leaving them returns to it. A call from no window opens nothing, as there is nowhere to show the screen.
 */
@Inject
class WindowEntryTranslateSettingsScreens : EntryTranslateSettingsScreens {
    override fun openPipelineChoice(context: PlatformContext, language: LanguageTag) =
        context.push(TextRecognitionOverridePipelineScreen(language.value, storeOnConfirm = true))

    override fun openTranslationSettings(context: PlatformContext) =
        context.push(SettingsScreen(SettingsScreen.Destination.Translation))

    private fun PlatformContext.push(screen: Screen) {
        (this as? WindowPlatformContext)?.navigator?.push(screen)
    }
}
