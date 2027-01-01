package eu.kanade.tachiyomi.extension

import app.katari.core.platform.PlatformContext
import app.katari.notification.AppNotificationKind
import app.katari.notification.NotificationKind
import app.katari.presentation.kit.feedback.AppMessages
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationResponse
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.extension.platform.ExtensionNotices
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import tachiyomi.i18n.MR
import tachiyomi.i18n.extension_api_error
import tachiyomi.i18n.extension_auto_update_notification_updated
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.restore_extensions_installed
import tachiyomi.i18n.restore_extensions_missed
import tachiyomi.i18n.text.joinToNames
import tachiyomi.i18n.update_check_notification_ext_updates

/**
 * An app message when the stores can't be reached, and notifications for updates and a backup's reinstalled
 * extensions, which open the extensions page. Extension names stay out of them where the profile hides notification
 * content.
 */
@Inject
@ContributesBinding(AppScope::class)
class PostedExtensionNotices(
    private val context: PlatformContext,
    private val messages: AppMessages,
    private val poster: NotificationPoster,
    private val securityPreferences: SecurityPreferences,
) : ExtensionNotices {

    override fun storesUnreachable() {
        messages.show(context.stringResource(MR.strings.extension_api_error))
    }

    override fun autoUpdated(names: List<String>) {
        if (names.isEmpty()) {
            poster.withdraw(AUTO_UPDATED)
            return
        }
        poster.post(
            AUTO_UPDATED,
            extensionsNotification(
                AppNotificationKind.EXTENSION_UPDATES,
                context.pluralStringResource(
                    MR.plurals.extension_auto_update_notification_updated,
                    names.size,
                    names.size,
                ),
                names.joinToNames().takeUnless { securityPreferences.hideNotificationContent.get() },
            ),
        )
    }

    override fun promptUpdates(names: List<String>) {
        if (names.isEmpty()) {
            poster.withdraw(UPDATES)
            return
        }
        poster.post(
            UPDATES,
            extensionsNotification(
                AppNotificationKind.EXTENSION_UPDATES,
                context.pluralStringResource(MR.plurals.update_check_notification_ext_updates, names.size, names.size),
                names.joinToNames().takeUnless { securityPreferences.hideNotificationContent.get() },
            ),
        )
    }

    override fun dismissUpdates() {
        poster.withdraw(UPDATES)
        poster.withdraw(AUTO_UPDATED)
    }

    override fun backupExtensionsInstalled(installed: List<String>, missed: List<String>) {
        poster.post(
            BACKUP_EXTENSIONS,
            extensionsNotification(
                AppNotificationKind.BACKUP_RESTORE_COMPLETE,
                context.pluralStringResource(MR.plurals.restore_extensions_installed, installed.size, installed.size),
                missed.takeIf { it.isNotEmpty() && !securityPreferences.hideNotificationContent.get() }
                    ?.let { context.stringResource(MR.strings.restore_extensions_missed, it.joinToNames()) },
            ),
        )
    }

    private fun extensionsNotification(kind: NotificationKind, title: String, body: String?) = AppNotification(
        kind = kind,
        title = title,
        body = body,
        onClick = NotificationResponse.Open(HomeDestination.Extensions),
    )

    private companion object {
        val UPDATES = NotificationKey("extension-updates")
        val AUTO_UPDATED = NotificationKey("extensions-auto-updated")
        val BACKUP_EXTENSIONS = NotificationKey("backup-extensions")
    }
}
