package app.katari.desktop.di

import app.katari.core.metro.AppCoroutineScope
import app.katari.desktop.appearance.DesktopAppThemeHost
import app.katari.desktop.system.DesktopSystem
import app.katari.desktop.system.SystemAppearance
import app.katari.presentation.kit.theme.SystemAccentColor
import app.katari.presentation.kit.theme.SystemColorScheme
import app.katari.presentation.kit.theme.SystemInterfaceFont
import app.katari.presentation.kit.theme.SystemReducedMotion
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.presentation.more.settings.screen.appearance.AppThemeHost
import kotlinx.coroutines.CoroutineScope

@BindingContainer
interface ThemeBindings {
    @Binds
    val DesktopAppThemeHost.appThemeHost: AppThemeHost

    companion object {
        @Provides
        @SingleIn(AppScope::class)
        fun systemAppearance(system: DesktopSystem, @AppCoroutineScope scope: CoroutineScope): SystemAppearance =
            system.appearance(scope)

        @Provides
        fun systemColorScheme(appearance: SystemAppearance): SystemColorScheme = appearance.colorScheme

        @Provides
        fun systemAccentColor(appearance: SystemAppearance): SystemAccentColor = appearance.accentColor

        @Provides
        fun systemReducedMotion(appearance: SystemAppearance): SystemReducedMotion = appearance.reducedMotion

        @Provides
        fun systemInterfaceFont(appearance: SystemAppearance): SystemInterfaceFont = appearance.interfaceFont
    }
}
