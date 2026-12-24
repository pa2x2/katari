package app.katari.desktop.home

import app.katari.desktop.window.OpenWindow
import app.katari.presentation.kit.feedback.AppMessages
import app.katari.profiles.core.ProfileManager
import app.katari.profiles.lock.ActiveProfileLock
import app.katari.profiles.ui.ProfileUnlock
import app.katari.profiles.ui.switcher.switchToProfile
import app.katari.sourcemigration.session.SourceMigrationSessionStore
import cafe.adriel.voyager.navigator.Navigator
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.ui.main.destination.HomeChapterOpener
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import eu.kanade.tachiyomi.ui.main.destination.openHomeDestination
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.error
import tachiyomi.i18n.localized.stringResource

/**
 * Opens [HomeDestination]s in the window's home, as Android's main activity carries out its notifications' and links'
 * intents. A destination in another profile switches to it first and opens once the home has started for it; one in
 * whichever profile the home shows opens in the profile the home starts with, picked at start or switched to. One
 * that comes before the home has started, or while it starts again for a profile switch, waits for it, and only the
 * last one waits, as Android keeps only the last intent. A destination in a locked profile asks for its unlock first,
 * as the profile switcher does, and doesn't open when the unlock doesn't happen. The navigator is the window's at the time the destination opens, not the one shown when a notification was
 * posted, so a notification still opens after a profile switch has replaced the home. Used on the window's thread.
 */
@Inject
@SingleIn(AppScope::class)
class HomeDestinations(
    private val openWindow: OpenWindow,
    private val profileManager: ProfileManager,
    private val profileUnlock: ProfileUnlock,
    private val lock: ActiveProfileLock,
    private val migrationSessions: SourceMigrationSessionStore,
    private val chapterOpener: HomeChapterOpener,
    private val messages: AppMessages,
) {
    private var waiting: Waiting? = null

    // The profile the window's home last started in; null until it has started
    private var homeProfileId: Long? = null

    suspend fun open(destination: HomeDestination) {
        val profileId = when (val profile = profileOf(destination) ?: return) {
            DestinationProfile.Any -> {
                openInHome(destination, profileId = null)
                return
            }
            is DestinationProfile.Of -> profile.id
        }
        if (profileId == profileManager.activeProfileId) {
            openInHome(destination, profileId)
            return
        }
        val profile = profileManager.visibleProfiles.value.firstOrNull { it.id == profileId }
        val context = openWindow.context
        when {
            profile == null -> logcat(LogPriority.INFO) { "Not opening $destination: its profile isn't shown" }
            context == null -> logcat(LogPriority.INFO) { "Not opening $destination: no window to switch profiles in" }
            else -> {
                val _ = switchToProfile(context, profileManager, profileUnlock, lock, profile) {
                    waiting = Waiting(profileId, destination)
                }
            }
        }
    }

    /** Called each time the window's home starts a navigator: at launch and after each profile switch. */
    suspend fun homeStarted(navigator: Navigator) {
        homeProfileId = profileManager.activeProfileId
        val destination = waiting ?: return
        waiting = null
        if (destination.profileId == null || destination.profileId == homeProfileId) {
            show(navigator, destination.destination)
        }
    }

    /**
     * Opens [destination] in the home now if it shows the active profile, or else once it has started for it.
     * [profileId] is the profile it opens in, or null for whichever the home starts with.
     */
    private suspend fun openInHome(destination: HomeDestination, profileId: Long?) {
        val navigator = openWindow.context?.navigator
        if (navigator != null && homeProfileId == profileManager.activeProfileId) {
            show(navigator, destination)
        } else {
            waiting = Waiting(profileId, destination)
        }
    }

    // A chapter opens in its viewer over the page the home shows for it
    private suspend fun show(navigator: Navigator, destination: HomeDestination) {
        navigator.openHomeDestination(destination)
        if (destination !is HomeDestination.Chapter) return
        val context = openWindow.context ?: return
        if (!chapterOpener.open(context, destination)) messages.show(stringResource(MR.strings.error))
    }

    /** The profile [destination] opens in, or null when it can't open. */
    private suspend fun profileOf(destination: HomeDestination): DestinationProfile? = when (destination) {
        is HomeDestination.Library -> DestinationProfile.Of(destination.profileId)
        is HomeDestination.Updates -> DestinationProfile.Of(destination.profileId)
        is HomeDestination.History -> DestinationProfile.Of(destination.profileId)
        is HomeDestination.LibraryUpdateReport -> DestinationProfile.Of(destination.profileId)
        is HomeDestination.LibraryUpdateSettings -> DestinationProfile.Of(destination.profileId)
        is HomeDestination.StatisticsRecap -> DestinationProfile.Of(destination.profileId)
        is HomeDestination.Entry -> DestinationProfile.Of(destination.profileId)
        is HomeDestination.Chapter -> DestinationProfile.Of(destination.profileId)
        is HomeDestination.ChapterWorkQueue ->
            destination.profileId?.let(DestinationProfile::Of) ?: DestinationProfile.Any
        is HomeDestination.SourceMigrationReview -> migrationSessions.get(destination.sessionId)
            ?.takeIf { it.opensReview }
            ?.let { DestinationProfile.Of(it.profileId) }
        HomeDestination.Extensions,
        HomeDestination.Sources,
        HomeDestination.Settings,
        HomeDestination.About,
        is HomeDestination.SourceSettings,
        is HomeDestination.ViewedEntry,
        is HomeDestination.RelatedEntry,
        HomeDestination.TranslationSettings,
        is HomeDestination.ViewerSettings,
        is HomeDestination.Translator,
        is HomeDestination.Search,
        is HomeDestination.GlobalSearch,
        HomeDestination.Queues,
        is HomeDestination.BackupDestination,
        HomeDestination.SyncPage,
        HomeDestination.SyncQuestions,
        is HomeDestination.Link,
        -> DestinationProfile.Any
    }

    private sealed interface DestinationProfile {
        data class Of(val id: Long) : DestinationProfile

        /** Whichever profile the home shows. */
        data object Any : DestinationProfile
    }

    private class Waiting(val profileId: Long?, val destination: HomeDestination)
}
