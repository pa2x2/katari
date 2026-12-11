package eu.kanade.tachiyomi.data.notification

import app.katari.core.metro.AppCoroutineScope
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.ui.notification.NotificationCommandRunner
import eu.kanade.tachiyomi.ui.main.destination.HomeChapterOpener
import kotlinx.coroutines.CoroutineScope
import tachiyomi.domain.entry.repository.EntryChapterRepository

/** Graph entry points of the notification action receiver, which Android constructs, and of its pending intents. */
interface NotificationReceiverGraph {
    @AppCoroutineScope
    val appScope: CoroutineScope

    val entryMergeNavigationFeature: EntryMergeNavigationFeature
    val entryChapterRepository: EntryChapterRepository
    val homeChapterOpener: HomeChapterOpener
    val notificationCommandRunner: NotificationCommandRunner
    val notificationPoster: AndroidNotificationPoster
}
