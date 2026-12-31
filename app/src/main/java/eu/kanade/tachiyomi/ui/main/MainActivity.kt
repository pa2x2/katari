package eu.kanade.tachiyomi.ui.main

import android.app.ActivityManager
import android.app.assist.AssistContent
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import app.katari.android.di.appGraph
import app.katari.android.lock.AppLockAware
import app.katari.appupdate.ui.AppUpdatePrompt
import app.katari.presentation.kit.feedback.AppMessagesHost
import app.katari.presentation.kit.feedback.isLight
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.surface.isLight
import app.katari.profiles.core.Profile
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.work.SourceMigrationNavigation
import app.katari.ui.host.HomeHost
import app.katari.ui.host.HomeLaunchState
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.components.DownloadedOnlyBannerTone
import eu.kanade.presentation.components.IncognitoModeBannerTone
import eu.kanade.presentation.components.IndexingBannerTone
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.tachiyomi.data.notification.AndroidNotificationPoster
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.base.delegate.registerSecureScreen
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import eu.kanade.tachiyomi.ui.main.destination.openHomeDestination
import eu.kanade.tachiyomi.ui.security.BiometricAuthentication.authenticate
import eu.kanade.tachiyomi.util.system.isBenchmarkBuildType
import eu.kanade.tachiyomi.util.system.isNavigationBarNeedsScrim
import eu.kanade.tachiyomi.util.view.setComposeContent
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.Constants
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource
import tachiyomi.i18n.locale.replaceRemovedPick
import tachiyomi.presentation.core.i18n.stringResource

class MainActivity : BaseActivity(), AppLockAware {

    private val securityPreferences by lazy { appGraph.securityPreferences }
    private val profileManager by lazy { appGraph.profileManager }
    private val profilePendingIntent by lazy { appGraph.profilePendingIntent }
    private val sourceMigrationSessionStore by lazy { appGraph.sourceMigrationSessionStore }

    private val activeProfileLock by lazy { appGraph.activeProfileLock }

    // To be checked by splash screen. If true then splash screen will be removed.
    private var ready = false

    private var homeLaunch = HomeLaunchState()

    private var navigator: Navigator? = null
    private var newIntentHandling: Job? = null
    override var allowsAppUnlock = true
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        val isFreshLaunch = savedInstanceState == null
        // Prevent splash screen showing up on configuration changes.
        // Install it before resolving any lazy dependencies that can open the database.
        val splashScreen = if (isFreshLaunch) installSplashScreen() else null
        val splashStartTime = SystemClock.uptimeMillis()

        val savedStartupCompleted = savedInstanceState?.getBoolean(STATE_STARTUP_COMPLETED) == true
        val savedAllowAppUnlockPrompt = savedInstanceState
            ?.takeIf { it.containsKey(STATE_ALLOW_APP_UNLOCK_PROMPT) }
            ?.getBoolean(STATE_ALLOW_APP_UNLOCK_PROMPT)
        val hasUnresolvedStartupDecision = !savedStartupCompleted && savedAllowAppUnlockPrompt == null
        val startupRestorationDecision = resolveStartupRestorationDecision(
            startupCompleted = savedStartupCompleted,
            restoredAllowAppUnlockPrompt = savedAllowAppUnlockPrompt,
            // Suppress lifecycle app-lock routing until the asynchronous gate knows
            // whether the profile picker must be shown first.
            shouldShowPickerOnLaunch = hasUnresolvedStartupDecision,
        )
        homeLaunch = HomeLaunchState(isCompleted = savedStartupCompleted)
        allowsAppUnlock = startupRestorationDecision.allowAppUnlockPrompt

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

        setComposeContent {
            // Around the profile gate too, as on desktop, so a message waits for a screen to show it on
            AppMessagesHost(appGraph.appMessages) {
                HomeHost(
                    launchState = homeLaunch,
                    launchScope = lifecycleScope,
                    onReady = { ready = true },
                    profileGate = { banners, home -> ProfileStartupGate(startupRestorationDecision, banners, home) },
                    onNavigator = ::onHomeNavigator,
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
                    navigatorContent = {
                        if (!isBenchmarkBuildType) AppUpdatePrompt()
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

    /**
     * The profile picker or unlock at start, as [startupRestorationDecision] resumes it, then [home] once a profile is
     * open; the status bar follows [banners].
     */
    @Composable
    private fun ProfileStartupGate(
        startupRestorationDecision: StartupRestorationDecision,
        banners: AppStateBannerState,
        home: @Composable () -> Unit,
    ) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val activity = context as MainActivity

        val visibleProfiles by profileManager.visibleProfiles.collectAsState()
        val activeProfile by profileManager.activeProfile.collectAsState()
        var startupProfiles by remember { mutableStateOf(emptyList<Profile>()) }
        val gateProfiles = visibleProfiles.ifEmpty { startupProfiles }
        var startupGateState by rememberSaveable {
            mutableStateOf<ProfileStartupGateState>(
                if (startupRestorationDecision.shouldResumeStartup) {
                    ProfileStartupGateState.Loading
                } else {
                    ProfileStartupGateState.Ready
                },
            )
        }
        var pendingAuthProfileId by rememberSaveable { mutableStateOf<Long?>(null) }
        var pendingSelectedProfileId by rememberSaveable { mutableStateOf<Long?>(null) }
        val pendingAuthProfile = remember(pendingAuthProfileId, activeProfile, gateProfiles) {
            when {
                pendingAuthProfileId == null -> null
                activeProfile?.id == pendingAuthProfileId -> activeProfile
                else -> gateProfiles.firstOrNull { it.id == pendingAuthProfileId }
            }
        }

        suspend fun completeStartupProfileSelection(profileId: Long) {
            allowsAppUnlock = true
            profileManager.setActiveProfile(profileId)
            activeProfileLock.release()
            activity.intent = Intent(activity.intent).apply {
                action = Intent.ACTION_MAIN
                data = null
                replaceExtras(Bundle())
            }
        }

        val isSystemInDarkTheme = isSystemInDarkTheme()
        val statusBarStrip = when {
            banners.indexing -> IndexingBannerTone
            banners.downloadedOnly -> DownloadedOnlyBannerTone
            banners.incognito -> IncognitoModeBannerTone
            else -> null
        }
        val lightStatusBar = statusBarStrip?.isLight() ?: SurfaceContainer.Surface.isLight()
        LaunchedEffect(isSystemInDarkTheme, lightStatusBar) {
            applyMainSystemBarStyle(
                lightStatusBar = lightStatusBar,
                darkTheme = isSystemInDarkTheme,
            )
        }

        LaunchedEffect(startupRestorationDecision.shouldResumeStartup, startupGateState) {
            if (!startupRestorationDecision.shouldResumeStartup ||
                startupGateState != ProfileStartupGateState.Loading
            ) {
                return@LaunchedEffect
            }

            profilePendingIntent.store(intent)
            val startupSnapshot = profileManager.loadStartupSnapshot()
            val initialProfile = startupSnapshot.initialProfile
            startupProfiles = startupSnapshot.visibleProfiles

            val requiresProfileUnlock = initialProfile?.let { activeProfileLock.requiresUnlock(it.id) } == true
            val shouldSkipProfileAuth = shouldSkipStartupProfileAuth()
            val startupDecision = resolveInitialStartupGateDecision(
                shouldShowPicker = startupSnapshot.shouldShowPicker,
                initialProfile = initialProfile,
                requiresProfileUnlock = requiresProfileUnlock,
                shouldSkipProfileAuth = shouldSkipProfileAuth,
            )
            allowsAppUnlock = startupDecision.allowAppUnlockPrompt
            pendingAuthProfileId = startupDecision.pendingAuthProfile?.id
            startupGateState = startupDecision.state
            if (
                !startupSnapshot.shouldShowPicker &&
                initialProfile != null &&
                requiresProfileUnlock &&
                shouldSkipProfileAuth
            ) {
                appGraph.appLockPrompt.ask()
            }
        }

        LaunchedEffect(startupGateState, gateProfiles, activeProfile?.id) {
            if (
                startupGateState == ProfileStartupGateState.Picker &&
                gateProfiles.size == 1
            ) {
                val profile = activeProfile ?: gateProfiles.firstOrNull()
                val requiresProfileUnlock = profile?.let { activeProfileLock.requiresUnlock(it.id) } == true
                val shouldSkipProfileAuth = shouldSkipStartupProfileAuth()
                val startupDecision = resolvePickerCollapseStartupGateDecision(
                    profile = profile,
                    requiresProfileUnlock = requiresProfileUnlock,
                    shouldSkipProfileAuth = shouldSkipProfileAuth,
                )
                allowsAppUnlock = startupDecision.allowAppUnlockPrompt
                pendingAuthProfileId = startupDecision.pendingAuthProfile?.id
                startupGateState = startupDecision.state
                if (profile != null && requiresProfileUnlock && shouldSkipProfileAuth) {
                    appGraph.appLockPrompt.ask()
                }
            }
        }

        LaunchedEffect(startupGateState, pendingAuthProfileId, pendingAuthProfile?.id) {
            if (startupGateState != ProfileStartupGateState.Authenticating) return@LaunchedEffect

            if (pendingAuthProfileId == null) {
                startupGateState = ProfileStartupGateState.Ready
                return@LaunchedEffect
            }
            val profile = pendingAuthProfile ?: return@LaunchedEffect

            if (authenticateProfile(profile)) {
                activeProfileLock.unlocked(profile.id)
                val selectedProfileId = pendingSelectedProfileId
                if (selectedProfileId != null) {
                    completeStartupProfileSelection(selectedProfileId)
                } else {
                    allowsAppUnlock = true
                }
                pendingAuthProfileId = null
                pendingSelectedProfileId = null
                startupGateState = ProfileStartupGateState.Ready
            } else if (pendingSelectedProfileId != null) {
                pendingAuthProfileId = null
                pendingSelectedProfileId = null
                startupGateState = ProfileStartupGateState.Picker
            } else {
                finishAffinity()
            }
        }

        LaunchedEffect(startupGateState) {
            if (
                startupGateState == ProfileStartupGateState.Picker ||
                startupGateState == ProfileStartupGateState.Authenticating
            ) {
                ready = true
            }
            // Nothing asks for the unlock of a profile without one, so opening it is what lets it go
            if (startupGateState == ProfileStartupGateState.Ready &&
                !profileManager.profileRequiresUnlock(profileManager.activeProfileId)
            ) {
                activeProfileLock.release()
            }
        }

        if (startupGateState == ProfileStartupGateState.Ready) {
            home()
        } else {
            ProfileGateContent(
                state = startupGateState,
                profiles = gateProfiles,
                activeProfileId = activeProfile?.id,
                isLocked = { profileManager.profileRequiresUnlock(it.id) },
                authProfileName = pendingAuthProfile?.name,
                onProfileSelected = { profile ->
                    if (activeProfileLock.requiresUnlock(profile.id)) {
                        pendingSelectedProfileId = profile.id
                        pendingAuthProfileId = profile.id
                        startupGateState = ProfileStartupGateState.Authenticating
                    } else {
                        scope.launch {
                            completeStartupProfileSelection(profile.id)
                            pendingAuthProfileId = null
                            pendingSelectedProfileId = null
                            startupGateState = ProfileStartupGateState.Ready
                        }
                    }
                },
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_STARTUP_COMPLETED, homeLaunch.isCompleted)
        outState.putBoolean(STATE_ALLOW_APP_UNLOCK_PROMPT, allowsAppUnlock)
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
        // An activity recreated after process death gets the intent before its first frame has composed a
        // navigator, so the intent waits for the home launch instead of being dropped.
        profilePendingIntent.store(intent)
        val navigator = navigator ?: return
        if (homeLaunch.isCompleted) {
            val previousHandling = newIntentHandling
            previousHandling?.cancel()
            // The intent may be for another profile, which asks for its own unlock instead of the open one's
            allowsAppUnlock = false
            newIntentHandling = lifecycleScope.launch {
                previousHandling?.join()
                allowsAppUnlock = false
                try {
                    profilePendingIntent.consume()?.let { val _ = handleIntentAction(it, navigator, isLaunch = false) }
                } finally {
                    allowAppUnlock()
                }
            }
        }
    }

    private suspend fun handleIntentAction(intent: Intent, navigator: Navigator, isLaunch: Boolean): Boolean {
        if (intent.action == AndroidNotificationPoster.ACTION_ANSWER) {
            appGraph.notificationPoster.answer(intent)
            return true
        }
        if (intent.action == SourceMigrationNavigation.ACTION_OPEN_SESSION) {
            val sessionId = intent.getStringExtra(SourceMigrationNavigation.EXTRA_SESSION_ID)
                ?.takeIf(String::isNotBlank)
                ?.let(::SourceMigrationSessionId)
                ?: return false
            val session = sourceMigrationSessionStore.get(sessionId) ?: return false
            if (!session.opensReview) return false
            intent.putExtra(Constants.PROFILE_EXTRA, session.profileId)
        }
        when (routeIntentToProfile(intent)) {
            IntentProfileRouting.READY -> Unit
            IntentProfileRouting.SWITCHED -> return true
            IntentProfileRouting.REJECTED -> return false
        }
        appGraph.notificationPoster.withdrawAnswered(intent)
        val destination = homeDestinationOf(intent, profileManager.activeProfileId) ?: return false
        if (destination !is HomeDestination.Chapter) {
            openHomeDestination(navigator, destination)
            return true
        }
        // The chapter opens in a screen of its own, which would come up over the unlock and end it
        allowAppUnlock()
        activeProfileLock.awaitOpen()
        // An app started only to open a chapter would leave its viewer for the Library; it leaves for the chapter's
        // entry instead. An app already open keeps the screen the viewer opens over.
        if (isLaunch) openHomeDestination(navigator, destination)
        openChapter(destination)
        return true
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

    private fun allowAppUnlock() {
        allowsAppUnlock = true
        appGraph.appLockPrompt.ask()
    }

    // A search waits for the profile's unlock, which the launch's remaining work doesn't wait for
    private fun openHomeDestination(navigator: Navigator, destination: HomeDestination) {
        lifecycleScope.launch {
            // A link can open its chapter by itself
            if (destination is HomeDestination.Search) activeProfileLock.awaitOpen()
            navigator.openHomeDestination(destination)
        }
    }

    private fun openChapter(chapter: HomeDestination.Chapter) {
        lifecycleScope.launch {
            // From this activity, so the viewer joins its task and not the one a playing picture-in-picture video has
            if (!appGraph.homeChapterOpener.open(this@MainActivity, chapter)) {
                appGraph.appMessages.show(stringResource(MR.strings.error))
            }
        }
    }

    private suspend fun routeIntentToProfile(intent: Intent): IntentProfileRouting {
        val profileId = intent.getLongExtra(Constants.PROFILE_EXTRA, -1L)
        if (profileId <= -1L) return IntentProfileRouting.READY
        if (profileId == profileManager.activeProfileId) {
            return IntentProfileRouting.READY
        }
        val profile = profileManager.visibleProfiles.value.firstOrNull { it.id == profileId }
            ?: return IntentProfileRouting.REJECTED
        if (profileManager.profileRequiresAuthNow(profileId)) {
            if (!authenticateProfile(profile)) return IntentProfileRouting.REJECTED
            profileManager.markProfileAuthenticated(profileId)
        }
        profilePendingIntent.store(intent)
        profileManager.setActiveProfile(profileId)
        activeProfileLock.release()
        return IntentProfileRouting.SWITCHED
    }

    private suspend fun onHomeNavigator(navigator: Navigator, isLaunch: Boolean) {
        this.navigator = navigator
        if (isLaunch) {
            val launchIntent = profilePendingIntent.consume() ?: intent
            navigator.popUntilRoot()
            val _ = handleIntentAction(launchIntent, navigator, isLaunch = true)
        } else {
            profilePendingIntent.consume()?.let { val _ = handleIntentAction(it, navigator, isLaunch = false) }
        }
    }

    private suspend fun authenticateProfile(profile: Profile): Boolean {
        return authenticate(
            title = this.stringResource(MR.strings.unlock_app_title, profile.name),
            subtitle = null,
        )
    }

    private fun shouldSkipStartupProfileAuth(): Boolean {
        return securityPreferences.useAuthenticator.get() && activeProfileLock.isHeld.value
    }

    companion object {
        const val INTENT_SEARCH = "eu.kanade.tachiyomi.SEARCH"
        const val INTENT_SEARCH_QUERY = "query"
        const val INTENT_SEARCH_FILTER = "filter"
        private const val STATE_STARTUP_COMPLETED = "startup_completed"
        private const val STATE_ALLOW_APP_UNLOCK_PROMPT = "allow_app_unlock_prompt"
    }
}

private enum class IntentProfileRouting {
    READY,
    SWITCHED,
    REJECTED,
}

// Splash screen
private const val SPLASH_MAX_DURATION = 5000 // ms
