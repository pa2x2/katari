package eu.kanade.tachiyomi.ui.download.notification

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadEntryIdentity
import app.katari.entry.interactions.download.EntryDownloadFailure
import app.katari.entry.interactions.download.EntryDownloadFailureNotification
import app.katari.entry.interactions.download.EntryDownloadProgressNotification
import app.katari.profiles.core.ProfileManager
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class PostedEntryDownloadNotificationsTest {

    @Test
    fun `a download names nothing where its own profile hides notification content`() = runTest {
        val poster = RecordingPoster()
        val notifications = PostedEntryDownloadNotifications(
            context = object : PlatformContext() {},
            notifications = poster,
            profileManager = profileManager(hidingProfileId = 7L),
            failureMessages = mockk(),
            websiteLinks = mockk(),
            scope = CoroutineScope(Job()),
        )

        notifications.showProgress(
            EntryDownloadProgressNotification(
                destination = EntryDownloadEntryIdentity(7L, EntryType.BOOK, 42L),
                title = "Private entry",
                text = "Private child",
                maximum = 100,
                current = 25,
            ),
        )
        notifications.showFailures(
            listOf(
                EntryDownloadFailureNotification(
                    destination = EntryDownloadEntryIdentity(7L, EntryType.BOOK, 42L),
                    title = "Private entry",
                    child = "Private child",
                    failure = EntryDownloadFailure.Raised(IllegalStateException("Private failure"), sourceId = 1L),
                ),
            ),
        )

        val posted = poster.posted.values.map { it.title to it.body }
        posted shouldBe listOf("Downloader" to null, "Downloader" to "Could not download item due to unexpected error")
    }

    @Test
    fun `progress that came too soon after the last still shows once the interval is over`() = runTest {
        val poster = RecordingPoster()
        val notifications = notifications(poster, backgroundScope)

        notifications.showProgress(progress(current = 9))
        notifications.showProgress(progress(current = 10))
        poster.posted[PostedEntryDownloadNotifications.PROGRESS]?.progress?.done shouldBe 9

        delay(PAST_INTERVAL)
        poster.posted[PostedEntryDownloadNotifications.PROGRESS]?.progress?.done shouldBe 10
    }

    @Test
    fun `progress held back when the queue pauses never replaces the paused notification`() = runTest {
        val poster = RecordingPoster()
        val notifications = notifications(poster, backgroundScope)

        notifications.showProgress(progress(current = 9))
        notifications.showProgress(progress(current = 10))
        notifications.showPaused(setOf(7L))
        delay(PAST_INTERVAL)

        poster.posted.values.map { it.title } shouldBe listOf("Paused")
    }

    private fun notifications(poster: RecordingPoster, scope: CoroutineScope) = PostedEntryDownloadNotifications(
        context = object : PlatformContext() {},
        notifications = poster,
        profileManager = profileManager(hidingProfileId = null),
        failureMessages = mockk(),
        websiteLinks = mockk(),
        scope = scope,
    )

    private fun profileManager(hidingProfileId: Long?) = mockk<ProfileManager> {
        every { hidesNotificationContent(any()) } answers { firstArg<Long>() == hidingProfileId }
        every { activeProfileId } returns 7L
        coEvery { notificationLabel(any()) } returns null
    }

    private fun progress(current: Int) = EntryDownloadProgressNotification(
        destination = EntryDownloadEntryIdentity(7L, EntryType.BOOK, 42L),
        title = "Entry",
        text = "Chapter",
        maximum = 10,
        current = current,
    )

    private companion object {
        // Longer than the notifier waits between progress updates
        val PAST_INTERVAL = 1.seconds
    }

    private class RecordingPoster : NotificationPoster {
        override val showsImages = false
        val posted = linkedMapOf<NotificationKey, AppNotification>()

        override fun post(key: NotificationKey, notification: AppNotification) {
            posted[key] = notification
        }

        override fun postGroup(
            key: NotificationKey,
            summary: AppNotification,
            members: Map<NotificationKey, AppNotification>,
        ) {
            posted[key] = summary
            posted += members
        }

        override fun withdraw(key: NotificationKey) {
            posted -= key
        }
    }
}
