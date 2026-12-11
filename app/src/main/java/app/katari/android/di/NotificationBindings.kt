package app.katari.android.di

import app.katari.ui.notification.NotificationPoster
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import eu.kanade.tachiyomi.data.notification.AndroidNotificationPoster

@BindingContainer
interface NotificationBindings {
    @Binds
    val AndroidNotificationPoster.notificationPoster: NotificationPoster
}
