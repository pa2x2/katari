package eu.kanade.tachiyomi.ui.main

import android.app.ActivityManager
import android.app.assist.AssistContent
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import app.katari.android.di.appGraph
import app.katari.android.lock.AppLockAware
import app.katari.appupdate.ui.AppUpdatePrompt
import app.katari.appupdate.ui.MpvAddonPrompts
import app.katari.appupdate.ui.mpvAddonWith
import app.katari.presentation.kit.feedback.AppMessagesHost
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.ui.host.HomeHost
import app.katari.ui.host.HomeLaunchState
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.tachiyomi.data.notification.AndroidNotificationPoster
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.base.delegate.registerSecureScreen
import eu.kanade.tachiyomi.util.system.isBenchmarkBuildType
import eu.kanade.tachiyomi.util.system.isNavigationBarNeedsScrim
import eu.kanade.tachiyomi.util.view.setComposeContent
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.i18n.locale.replaceRemovedPick

class MainActivity : BaseActivity(), AppLockAware {

    private val homeDestinations by lazy { appGraph.homeDestinations }

    // To be checked by splash screen. If true then splash screen will be removed.
    private var ready = false

    private var homeLaunch = HomeLaunchState()

    private var navigator: Navigator? = null

    /** Not over the profile picker, nor while another profile than the locked one may be about to open. */
    override val allowsAppUnlock: Boolean
        get() = homeLaunch.isProfileOpen.value && !homeDestinations.isChoosingProfile.value

    override fun onCreate(savedInstanceState: Bundle?) {
        val isFreshLaunch = savedInstanceState == null
        // Prevent splash screen showing up on configuration changes.
        // Install it before resolving any lazy dependencies that can open the database.
        val splashScreen = if (isFreshLaunch) installSplashScreen() else null
        val splashStartTime = SystemClock.uptimeMillis()

        homeLaunch = HomeLaunchState(
            isCompleted = savedInstanceState?.getBoolean(STATE_STARTUP_COMPLETED) == true,
        )

        super.onCreate(savedInstanceState)
        registerSecureScreen()

        // Do not let the launcher create a new activity http://stackoverflow.com/questions/16283079
        if (!isTaskRoot) {
            openInOwnWindow()
            finish()
            return
        }

        // AppCompat only knows the pick once an activity is created, so an upgrade migration couldn't replace it
        if (isFreshLaunch) appGraph.appLocaleStore.replaceRemovedPick()

        if (!homeLaunch.isCompleted) {
            // What an earlier launch asked for and never got to show isn't what this one is for
            homeDestinations.forgetWaiting()
            openFrom(intent)
        }
        lifecycleScope.launch {
            combine(homeLaunch.isProfileOpen, homeDestinations.isChoosingProfile) { open, choosing ->
                open && !choosing
            }.collect { if (it) appGraph.appLockPrompt.ask() }
        }

        setComposeContent {
            // Around the profile gate too, as on desktop, so a message waits for a screen to show it on
            AppMessagesHost(appGraph.appMessages) {
                HomeHost(
                    launchState = homeLaunch,
                    launchScope = lifecycleScope,
                    onReady = { ready = true },
                    onNavigator = { navigator = it },
                    systemBars = { MainSystemBars(it) },
                    overlay = {
                        // Draw navigation bar scrim when needed
                        if (remember { isNavigationBarNeedsScrim() }) {
                            Spacer(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .windowInsetsBottomHeight(WindowInsets.navigationBars)
                                    .background(SurfaceContainer.Chrome),
                            )
                        }
                    },
                    navigatorContent = { navigator ->
                        if (!isBenchmarkBuildType) {
                            val updates = remember { appGraph.appUpdateServices }
                            AppUpdatePrompt(navigator, broughtAlong = { updates.mpvAddonWith(it) })
                            MpvAddonPrompts(updates)
                        }
                    },
                    offersOnboarding = !isBenchmarkBuildType,
                )
            }
        }

        splashScreen?.setKeepOnScreenCondition {
            val elapsed = SystemClock.uptimeMillis() - splashStartTime
            !ready && elapsed <= SPLASH_MAX_DURATION
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_STARTUP_COMPLETED, homeLaunch.isCompleted)
    }

    override fun onProvideAssistContent(outContent: AssistContent) {
        super.onProvideAssistContent(outContent)
        when (val screen = navigator?.lastItem) {
            is AssistContentScreen -> {
                screen.onProvideAssistUrl()?.let { outContent.webUri = it.toUri() }
            }
        }
    }

    override fun reportFullyDrawn() {
        try {
            super.reportFullyDrawn()
        } catch (e: SecurityException) {
            // Some Samsung Android 9 to 11 builds deny the platform's fully drawn broadcast
            // and the report only feeds startup metrics, so it shouldn't crash the app
            logcat(LogPriority.WARN, e)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openFrom(intent)
    }

    private fun openFrom(intent: Intent) {
        val poster = appGraph.notificationPoster
        if (intent.action == AndroidNotificationPoster.ACTION_ANSWER) {
            poster.answer(intent)
            return
        }
        poster.withdrawAnswered(intent)
        homeDestinationOf(intent)?.let(homeDestinations::open)
    }

    /**
     * Without a window of its own the app opens in the one another of its screens started, such as inside the small
     * window of a video left playing in picture-in-picture.
     */
    private fun openInOwnWindow() {
        val windows = getSystemService<ActivityManager>()?.appTasks.orEmpty()
            .filter { it.taskInfo?.baseIntent?.component == componentName }
        if (windows.any { it.taskInfo?.baseActivity != null }) return
        // Left in Recents by a window closed with Back, beside which this one would be a second
        windows.forEach(ActivityManager.AppTask::finishAndRemoveTask)
        startActivity(
            Intent(intent).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
        )
    }

    companion object {
        const val INTENT_SEARCH = "eu.kanade.tachiyomi.SEARCH"
        const val INTENT_SEARCH_QUERY = "query"
        const val INTENT_SEARCH_FILTER = "filter"
        private const val STATE_STARTUP_COMPLETED = "startup_completed"
    }
}

// Splash screen
private const val SPLASH_MAX_DURATION = 5000 // ms
