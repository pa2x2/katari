package app.katari.desktop.di

import app.katari.desktop.security.DesktopSettingChangeAuthentication
import app.katari.desktop.security.signin.SystemSignInCheck
import app.katari.desktop.system.DesktopSystem
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.ui.security.SettingChangeAuthentication

@BindingContainer
interface AuthenticationBindings {
    @Binds
    val DesktopSettingChangeAuthentication.settingChangeAuthentication: SettingChangeAuthentication

    companion object {
        @Provides
        fun signInCheck(system: DesktopSystem): SystemSignInCheck = system.signInCheck()
    }
}
