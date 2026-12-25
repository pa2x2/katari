package eu.kanade.presentation.more.settings.screen.notifications

import app.katari.android.launch.notificationSettingsIntent
import app.katari.android.launch.startActivityOrToast
import dev.zacsweers.metro.Inject

@Inject
class AndroidAppNotifications : AppNotifications {
    override val isOffered: Boolean = true

    override val choices = NotificationChoices.InSystemSettings { context ->
        context.startActivityOrToast(context.notificationSettingsIntent())
    }
}
