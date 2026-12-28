package app.katari.appupdate.push

import android.content.Context
import android.os.Build
import app.katari.appupdate.AppUpdateController
import app.katari.appupdate.AppUpdatePlatform
import app.katari.appupdate.AppUpdatePreferences
import app.katari.appupdate.AppUpdateStatus
import app.katari.appupdate.check.AppUpdateChannel
import app.katari.appupdate.check.isReleasedFor
import app.katari.appupdate.check.shownVersion
import app.katari.core.metro.AppCoroutineScope
import app.katari.notification.AppNotificationKind
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationResponse
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.base.OnboardingPreferences
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

/**
 * Tells of a release a [ReleasePush] heard of. The app checks for the update itself once it comes to the front, so its
 * prompt opens however the app was opened, and the notification goes once the prompt shows or there is nothing newer.
 *
 * The push is registered while automatic update checks are on, once onboarding is over, for nightlies only on Nightly.
 */
@Inject
@SingleIn(AppScope::class)
class ReleaseNotification(
    private val context: Context,
    // Lazy: a push is built on a background thread, as finding out whether there is one reads resources
    private val pushes: Lazy<Set<ReleasePush>>,
    private val controller: AppUpdateController,
    private val platform: AppUpdatePlatform,
    private val preferences: AppUpdatePreferences,
    private val onboardingPreferences: OnboardingPreferences,
    private val notifications: NotificationPoster,
    @AppCoroutineScope private val scope: CoroutineScope,
) : ReleasePushReceiver {
    @Volatile
    private var toldUnseen = false

    /** Null in builds without a push, and on devices no release is built for, which have no update to hear of. */
    val push: ReleasePush? by lazy {
        pushes.value.singleOrNull()?.takeIf { isReleasedFor(Build.SUPPORTED_ABIS.first()) }
    }

    fun start() {
        scope.launch {
            val push = push ?: return@launch
            launch { followSetting(push) }
            launch { withdrawOnceSeen() }
            launch { platform.foregrounds.collect { if (toldUnseen) controller.checkNow() } }
        }
    }

    override fun released(version: String, prerelease: Boolean) {
        if (!controller.isNews(version, prerelease)) return
        toldUnseen = true
        notifications.post(
            KEY,
            AppNotification(
                kind = AppNotificationKind.APP_UPDATES,
                title = context.stringResource(MR.strings.app_update_available),
                body = context.stringResource(MR.strings.app_update_version_available, shownVersion(version)),
                onClick = NotificationResponse.Open(HomeDestination.About),
            ),
        )
    }

    private suspend fun followSetting(push: ReleasePush) {
        onboardingPreferences.shownOnboardingFlow.changes().first { it }
        combine(preferences.checksAutomatically.changes(), preferences.channel.changes(), ::Pair)
            .collectLatest { (on, channel) ->
                try {
                    if (on) push.register(nightlies = channel == AppUpdateChannel.PRERELEASE) else push.unregister()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Such as without Play services or a network; the next start of the app tries again
                    logcat(LogPriority.WARN, e) { "Couldn't ${if (on) "register" else "unregister"} the release push" }
                }
            }
    }

    private suspend fun withdrawOnceSeen() {
        controller.state.collect {
            if (it.sheetOpen || it.status == AppUpdateStatus.UpToDate) {
                toldUnseen = false
                notifications.withdraw(KEY)
            }
        }
    }

    private companion object {
        val KEY = NotificationKey("app-update")
    }
}
