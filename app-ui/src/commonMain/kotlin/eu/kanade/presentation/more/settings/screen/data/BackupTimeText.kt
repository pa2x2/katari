package eu.kanade.presentation.more.settings.screen.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** When a backup was made, as a date and time; [createdAt] is epoch milliseconds, 0 or less when unknown. */
@Composable
internal fun rememberBackupTimeText(createdAt: Long): String {
    if (createdAt <= 0) return stringResource(MR.strings.sync_backup_time_unknown)
    val locale = LocalLocale.current.platformLocale
    return remember(createdAt, locale) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
            .format(Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault()))
    }
}
