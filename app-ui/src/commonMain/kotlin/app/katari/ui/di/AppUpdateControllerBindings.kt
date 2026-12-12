package app.katari.ui.di

import app.katari.appupdate.AppUpdateController
import app.katari.appupdate.AppUpdatePlatform
import app.katari.appupdate.AppUpdatePreferences
import app.katari.appupdate.check.GithubReleaseSource
import app.katari.core.metro.AppCoroutineScope
import app.katari.core.metro.AutomaticCheck
import app.katari.core.metro.BasePreferenceStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.PreferenceStore

/** The app's own update flow, the same on every platform, which each platform's [AppUpdatePlatform] carries out. */
@ContributesTo(AppScope::class)
@BindingContainer
object AppUpdateControllerBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun appUpdatePreferences(@BasePreferenceStore store: PreferenceStore): AppUpdatePreferences =
        AppUpdatePreferences(store)

    @Provides
    @SingleIn(AppScope::class)
    fun githubReleaseSource(
        network: NetworkHelper,
        json: Json,
    ): GithubReleaseSource = GithubReleaseSource(network, json)

    @Provides
    @SingleIn(AppScope::class)
    fun appUpdateController(
        preferences: AppUpdatePreferences,
        source: GithubReleaseSource,
        platform: AppUpdatePlatform,
        @AppCoroutineScope scope: CoroutineScope,
    ): AppUpdateController = AppUpdateController(
        preferences = preferences,
        source = source,
        platform = platform,
        scope = scope,
    )

    @Provides
    @IntoSet
    fun appUpdateCheck(controller: AppUpdateController): AutomaticCheck =
        AutomaticCheck(controller::checkAutomatically)
}
