package eu.kanade.tachiyomi.ui.download.notification

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadEntryIdentity
import app.katari.entry.interactions.download.EntryDownloadErrorNotification
import app.katari.entry.interactions.download.EntryDownloadProgressNotification
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class PostedEntryDownloadNotificationsTest {

    @Test
    fun `hidden notification content does not expose entry or child titles`() {
        val poster = RecordingPoster()
        val securityPreferences = SecurityPreferences(InMemoryPreferenceStore())
        securityPreferences.hideNotificationContent.set(true)
        val notifications = PostedEntryDownloadNotifications(
            context = object : PlatformContext() {},
            notifications = poster,
            securityPreferences = securityPreferences,
            downloads = lazy { error("No action is answered") },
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
        notifications.showError(
            EntryDownloadErrorNotification(
                destination = null,
                title = "Private entry",
                message = "Private failure",
            ),
        )

        val posted = poster.posted.values.map { it.title to it.body }
        posted shouldBe listOf("Downloader" to null, "Downloader" to "Could not download item due to unexpected error")
    }

    private class RecordingPoster : NotificationPoster {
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
