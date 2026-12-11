package app.katari.desktop.di

import app.katari.desktop.notification.DesktopNotifications
import app.katari.ui.notification.NotificationPoster
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface NotificationBindings {
    @Binds
    val DesktopNotifications.notificationPoster: NotificationPoster
}
