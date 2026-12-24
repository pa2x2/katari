package app.katari.entry.interactions.host

import android.content.pm.ServiceInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.katari.android.di.appGraph
import app.katari.entry.interactions.chapterwork.work.EntryChapterWorkForeground
import app.katari.entry.interactions.download.EntryDownloadForeground
import app.katari.entry.interactions.runtime.EntryInteractionActivityTheme
import app.katari.entry.interactions.runtime.EntryInteractionCompositionRoot
import app.katari.ui.host.AppUiRoot
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.notification.AndroidNotificationPoster
import eu.kanade.tachiyomi.ui.base.delegate.ThemingDelegateImpl
import eu.kanade.tachiyomi.ui.download.notification.PostedChapterWorkNotifications
import eu.kanade.tachiyomi.ui.download.notification.PostedEntryDownloadNotifications
import eu.kanade.tachiyomi.util.view.TestTagsAsResourceIds

/**
 * The services Entry Features need from the Android app alone: its activity theme, the root of its viewers'
 * compositions, and the foreground notifications of the download and translation workers.
 */
@BindingContainer
object AndroidEntryHostBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun activityTheme(): EntryInteractionActivityTheme =
        EntryInteractionActivityTheme(ThemingDelegateImpl()::applyAppTheme)

    @Provides
    @SingleIn(AppScope::class)
    fun compositionRoot(): EntryInteractionCompositionRoot = object : EntryInteractionCompositionRoot {
        @Composable
        override fun Content(content: @Composable () -> Unit) {
            AppUiRoot(LocalContext.current.appGraph) { TestTagsAsResourceIds(content) }
        }
    }

    @Provides
    fun downloadForeground(
        poster: AndroidNotificationPoster,
        notifications: PostedEntryDownloadNotifications,
    ): EntryDownloadForeground = object : EntryDownloadForeground {
        override fun info() = poster.foreground(
            PostedEntryDownloadNotifications.PROGRESS,
            notifications.starting(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )

        override fun repost() = notifications.repostWork()
    }

    @Provides
    fun chapterWorkForeground(
        poster: AndroidNotificationPoster,
        notifications: PostedChapterWorkNotifications,
    ): EntryChapterWorkForeground = EntryChapterWorkForeground {
        poster.foreground(
            PostedChapterWorkNotifications.PROGRESS,
            notifications.starting(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }
}
