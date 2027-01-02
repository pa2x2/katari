package app.katari.desktop.di

import app.katari.desktop.system.DesktopSystem
import app.katari.desktop.translation.WindowEntryTranslateSettingsScreens
import app.katari.desktop.translation.server.WindowServerSetupDestination
import app.katari.entry.translation.ui.setup.host.EntryTranslateSettingsScreens
import app.katari.translation.api.host.TranslationSettingsDestination
import app.katari.translation.provider.server.FileServerConnectionPreferenceStores
import app.katari.translation.provider.server.SecretStore
import app.katari.translation.provider.server.ServerConnectionPreferenceStores
import app.katari.translation.provider.server.setup.ServerSetupDestination
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@BindingContainer
interface TranslationBindings {
    @Binds
    val WindowEntryTranslateSettingsScreens.entryTranslateSettingsScreens: EntryTranslateSettingsScreens

    @Binds
    val WindowEntryTranslateSettingsScreens.translationSettingsDestination: TranslationSettingsDestination

    @Binds
    val FileServerConnectionPreferenceStores.serverConnectionPreferenceStores: ServerConnectionPreferenceStores

    @Binds
    val WindowServerSetupDestination.serverSetupDestination: ServerSetupDestination

    companion object {
        @Provides
        @SingleIn(AppScope::class)
        fun secretStore(system: DesktopSystem): SecretStore = system.secretStore()
    }
}
