package app.katari.desktop.di

import app.katari.core.platform.PlatformContext
import app.katari.desktop.application.ApplicationPlatformContext
import app.katari.desktop.application.DesktopAppVariant
import app.katari.desktop.application.DesktopBuildInfo
import app.katari.desktop.application.installation.AppInstallation
import app.katari.desktop.logging.DesktopLogDestinations
import app.katari.desktop.system.DesktopSystem
import app.katari.domain.app.AppIdentity
import app.katari.ui.automaticcheck.SleepCountingClock
import app.katari.ui.host.LogDestinations
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@BindingContainer
interface ApplicationBindings {
    @Binds
    val ApplicationPlatformContext.platformContext: PlatformContext

    @Binds
    val DesktopLogDestinations.logDestinations: LogDestinations

    companion object {
        @Provides
        @SingleIn(AppScope::class)
        fun appInstallation(system: DesktopSystem): AppInstallation = system.installation()

        @Provides
        fun sleepCountingClock(system: DesktopSystem): SleepCountingClock = system.sleepCountingClock()

        @Provides
        fun appIdentity(system: DesktopSystem): AppIdentity = AppIdentity(
            applicationId = DesktopAppVariant.current.applicationId,
            versionName = DesktopBuildInfo.VERSION_NAME,
            commitSha = DesktopBuildInfo.COMMIT_SHA,
            platformName = system.name,
        )
    }
}
