package eu.kanade.tachiyomi.ui.main

import android.animation.ValueAnimator
import android.app.assist.AssistContent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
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
import androidx.core.animation.doOnEnd
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.interpolator.view.animation.LinearOutSlowInInterpolator
import androidx.lifecycle.lifecycleScope
import app.katari.android.di.appGraph
import app.katari.appupdate.ui.AppUpdatePrompt
import app.katari.presentation.kit.feedback.AppMessagesHost
import app.katari.presentation.kit.feedback.isLight
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.surface.isLight
import app.katari.profiles.core.Profile
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.sourcemigration.work.SourceMigrationNotifier
import app.katari.ui.host.HomeHost
import app.katari.ui.host.HomeLaunchState
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import eu.kanade.presentation.components.DownloadedOnlyBannerTone
import eu.kanade.presentation.components.IncognitoModeBannerTone
import eu.kanade.presentation.components.IndexingBannerTone
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.tachiyomi.data.notification.AndroidNotificationPoster
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.base.delegate.SecureActivityDelegate
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import eu.kanade.tachiyomi.ui.main.destination.openHomeDestination
import eu.kanade.tachiyomi.ui.security.BiometricAuthentication.authenticate
import eu.kanade.tachiyomi.util.system.dpToPx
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
import tachiyomi.presentation.core.i18n.stringResource

class MainActivity : BaseActivity() {

    private val uiPreferences by lazy { appGraph.uiPreferences }
    private val securityPreferences by lazy { appGraph.securityPreferences }
    private val profileManager by lazy { appGraph.profileManager }
    private val profilePendingIntent by lazy { appGraph.profilePendingIntent }
    private val sourceMigrationSessionStore by lazy { appGraph.sourceMigrationSessionStore }

    private val entryMergeNavigationFeature by lazy { appGraph.entryMergeNavigationFeature }

    // To be checked by splash screen. If true then splash screen will be removed.
    private var ready = false

    private var homeLaunch = HomeLaunchState()

    private var navigator: Navigator? = null
    private var newIntentHandling: Job? = null
    private var allowAppUnlockPrompt = true

    init {
        registerSecureActivity(this) { allowAppUnlockPrompt }
    }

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
        allowAppUnlockPrompt = startupRestorationDecision.allowAppUnlockPrompt

        super.onCreate(savedInstanceState)

        // Do not let the launcher create a new activity http://stackoverflow.com/questions/16283079
        if (!isTaskRoot) {
            finish()
            return
        }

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
        setSplashScreenExitAnimation(splashScreen)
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
            allowAppUnlockPrompt = true
            profileManager.setActiveProfile(profileId)
            setAppCompatDelegateThemeMode(uiPreferences.themeMode.get())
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
            setAppCompatDelegateThemeMode(uiPreferences.themeMode.get())

            val requiresProfileUnlock = initialProfile?.let { startupProfileRequiresAuthNow(it.id) } == true
            val shouldSkipProfileAuth = shouldSkipStartupProfileAuth()
            val startupDecision = resolveInitialStartupGateDecision(
                shouldShowPicker = startupSnapshot.shouldShowPicker,
                initialProfile = initialProfile,
                requiresProfileUnlock = requiresProfileUnlock,
                shouldSkipProfileAuth = shouldSkipProfileAuth,
            )
            allowAppUnlockPrompt = startupDecision.allowAppUnlockPrompt
            pendingAuthProfileId = startupDecision.pendingAuthProfile?.id
            startupGateState = startupDecision.state
            if (
                !startupSnapshot.shouldShowPicker &&
                initialProfile != null &&
                requiresProfileUnlock &&
                shouldSkipProfileAuth
            ) {
                activity.requestAppUnlock()
            }
        }

        LaunchedEffect(startupGateState, gateProfiles, activeProfile?.id) {
            if (
                startupGateState == ProfileStartupGateState.Picker &&
                gateProfiles.size == 1
            ) {
                val profile = activeProfile ?: gateProfiles.firstOrNull()
                val requiresProfileUnlock = profile?.let { startupProfileRequiresAuthNow(it.id) } == true
                val shouldSkipProfileAuth = shouldSkipStartupProfileAuth()
                val startupDecision = resolvePickerCollapseStartupGateDecision(
                    profile = profile,
                    requiresProfileUnlock = requiresProfileUnlock,
                    shouldSkipProfileAuth = shouldSkipProfileAuth,
                )
                allowAppUnlockPrompt = startupDecision.allowAppUnlockPrompt
                pendingAuthProfileId = startupDecision.pendingAuthProfile?.id
                if (startupDecision.state == ProfileStartupGateState.Ready) {
                    setAppCompatDelegateThemeMode(uiPreferences.themeMode.get())
                }
                startupGateState = startupDecision.state
                if (profile != null && requiresProfileUnlock && shouldSkipProfileAuth) {
                    activity.requestAppUnlock()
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
                profileManager.markProfileAuthenticated(profile.id)
                SecureActivityDelegate.unlock()
                val selectedProfileId = pendingSelectedProfileId
                if (selectedProfileId != null) {
                    completeStartupProfileSelection(selectedProfileId)
                } else {
                    allowAppUnlockPrompt = true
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
                    if (startupProfileRequiresAuthNow(profile.id)) {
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
        outState.putBoolean(STATE_ALLOW_APP_UNLOCK_PROMPT, allowAppUnlockPrompt)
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
            newIntentHandling?.cancel()
            newIntentHandling = lifecycleScope.launch {
                profilePendingIntent.consume()?.let { val _ = handleIntentAction(it, navigator, isLaunch = false) }
            }
        }
    }

    /**
     * Sets custom splash screen exit animation on devices prior to Android 12.
     *
     * When custom animation is used, status and navigation bar color will be set to transparent and will be restored
     * after the animation is finished.
     */
    private fun setSplashScreenExitAnimation(splashScreen: SplashScreen?) {
        val root = findViewById<View>(android.R.id.content)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && splashScreen != null) {
            window.clearSystemBarColors()

            splashScreen.setOnExitAnimationListener { splashProvider ->
                // For some reason the SplashScreen applies (incorrect) Y translation to the iconView
                splashProvider.iconView.translationY = 0F

                val activityAnim = ValueAnimator.ofFloat(1F, 0F).apply {
                    interpolator = LinearOutSlowInInterpolator()
                    duration = SPLASH_EXIT_ANIM_DURATION
                    addUpdateListener { va ->
                        val value = va.animatedValue as Float
                        root.translationY = value * 16.dpToPx
                    }
                }

                val splashAnim = ValueAnimator.ofFloat(1F, 0F).apply {
                    interpolator = FastOutSlowInInterpolator()
                    duration = SPLASH_EXIT_ANIM_DURATION
                    addUpdateListener { va ->
                        val value = va.animatedValue as Float
                        splashProvider.view.alpha = value
                    }
                    doOnEnd {
                        splashProvider.remove()
                    }
                }

                activityAnim.start()
                splashAnim.start()
            }
        }
    }

    private suspend fun handleIntentAction(intent: Intent, navigator: Navigator, isLaunch: Boolean): Boolean {
        if (intent.action == AndroidNotificationPoster.ACTION_ANSWER) {
            appGraph.notificationPoster.answer(intent)
            return true
        }
        if (intent.action == SourceMigrationNotifier.ACTION_OPEN_SOURCE_MIGRATION_SESSION) {
            val sessionId = intent.getStringExtra(SourceMigrationNotifier.EXTRA_SOURCE_MIGRATION_SESSION_ID)
                ?.takeIf(String::isNotBlank)
                ?.let(::SourceMigrationSessionId)
                ?: return false
            val session = sourceMigrationSessionStore.get(sessionId) ?: return false
            if (session.stage.isTerminal) return false
            intent.putExtra(Constants.PROFILE_EXTRA, session.profileId)
        }
        when (routeIntentToProfile(intent)) {
            IntentProfileRouting.READY -> Unit
            IntentProfileRouting.SWITCHED -> return true
            IntentProfileRouting.REJECTED -> return false
        }
        val notificationId = intent.getIntExtra("notificationId", -1)
        if (notificationId > -1) {
            NotificationReceiver.dismissNotification(
                applicationContext,
                notificationId,
                intent.getIntExtra("groupId", 0),
            )
        }
        if (NotificationReceiver.dispatchProfileNotificationIntent(this, intent)) {
            // An app started only to open a notification's chapter would leave its viewer for the Library; it leaves
            // for the chapter's entry instead. An app already open keeps the screen the viewer opened over.
            if (isLaunch) {
                NotificationReceiver.routedChildEntryId(intent)?.let { entryId ->
                    openHomeDestination(navigator, HomeDestination.Entry(profileManager.activeProfileId, entryId))
                }
            }
            return true
        }
        val destination = homeDestinationOf(intent, profileManager.activeProfileId) ?: return false
        openHomeDestination(navigator, destination)
        return true
    }

    // A tab opens only once the home's screen takes it, which the launch's remaining work doesn't wait for
    private fun openHomeDestination(navigator: Navigator, destination: HomeDestination) {
        lifecycleScope.launch { navigator.openHomeDestination(destination) }
    }

    private suspend fun routeIntentToProfile(intent: Intent): IntentProfileRouting {
        val explicitProfileId = intent.getLongExtra(Constants.PROFILE_EXTRA, -1L)
        val profileId = if (explicitProfileId > -1L) {
            explicitProfileId
        } else {
            val legacyNotificationEntryId = intent.extras
                ?.takeIf { intent.getIntExtra("notificationId", -1) > -1 && it.containsKey(Constants.ENTRY_EXTRA) }
                ?.getLong(Constants.ENTRY_EXTRA)
                ?: return IntentProfileRouting.READY
            entryMergeNavigationFeature.resolveLegacyNotification(legacyNotificationEntryId)
                ?.requestedSubject
                ?.profileId
                ?: return IntentProfileRouting.REJECTED
        }
        if (profileId == profileManager.activeProfileId) {
            return IntentProfileRouting.READY
        }
        val profile = profileManager.visibleProfiles.value.firstOrNull { it.id == profileId }
            ?: return IntentProfileRouting.REJECTED
        if (profileManager.profileRequiresAuthNow(profileId)) {
            if (!authenticateProfile(profile)) return IntentProfileRouting.REJECTED
            profileManager.markProfileAuthenticated(profileId)
            SecureActivityDelegate.unlock()
        }
        profilePendingIntent.store(intent)
        profileManager.setActiveProfile(profileId)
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

    /**
     * Whether opening [profileId] at start must authenticate now, decided as the in-app profile switch decides it: the
     * open profile while the app lock holds it, any other once its own "Lock when idle" delay has run out.
     */
    private fun startupProfileRequiresAuthNow(profileId: Long): Boolean {
        return if (profileId == profileManager.activeProfileId) {
            profileManager.profileRequiresUnlock(profileId) && SecureActivityDelegate.requireUnlock
        } else {
            profileManager.profileRequiresAuthNow(profileId)
        }
    }

    private fun shouldSkipStartupProfileAuth(): Boolean {
        return securityPreferences.useAuthenticator.get() && SecureActivityDelegate.requireUnlock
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
private const val SPLASH_EXIT_ANIM_DURATION = 400L // ms
