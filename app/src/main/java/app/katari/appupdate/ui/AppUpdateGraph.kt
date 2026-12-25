package app.katari.appupdate.ui

import app.katari.appupdate.AndroidAppUpdatePlatform
import app.katari.appupdate.AppUpdateController
import app.katari.appupdate.mpvaddon.MpvAddonController
import app.katari.appupdate.push.ReleaseNotification
import app.katari.appupdate.push.ReleasePush
import app.katari.appupdate.push.ReleasePushGraph
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Multibinds

/** Graph entry points of the update prompt and the release push, which have no view model to inject them. */
interface AppUpdateGraph : ReleasePushGraph {
    val appUpdateServices: AppUpdateServices
    val releaseNotification: ReleaseNotification

    @Multibinds(allowEmpty = true)
    fun releasePushContributions(): Set<ReleasePush>
}

/** Public so the public app graph can return it, while the update feature's Android types stay internal to the app. */
@Inject
class AppUpdateServices internal constructor(
    internal val controller: AppUpdateController,
    internal val platform: AndroidAppUpdatePlatform,
    internal val mpvAddonController: MpvAddonController,
)
