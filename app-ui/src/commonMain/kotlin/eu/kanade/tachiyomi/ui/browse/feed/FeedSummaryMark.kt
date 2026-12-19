package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.content.NotificationBadge
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.domain.source.model.SourceFeedSummary
import eu.kanade.presentation.util.relativeTimeSpanString
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource

/**
 * The end of a feed's row in a list of feeds: how many new items wait in it, or else when this device last loaded it;
 * null when it has neither. Without [showsTime], where the row has no room for a time, such as in the sidebar, only the
 * count shows.
 */
internal fun feedSummaryMark(summary: SourceFeedSummary?, showsTime: Boolean = true): (@Composable () -> Unit)? {
    val count = summary?.newItemCount ?: 0
    val refreshedAt = summary?.refreshedAt
    return when {
        count > 0 -> {
            {
                val description = pluralStringResource(MR.plurals.browse_feed_new_items, count, count)
                NotificationBadge(modifier = Modifier.semantics { contentDescription = description }, count = count)
            }
        }
        showsTime && refreshedAt != null -> {
            {
                Text(
                    text = relativeTimeSpanString(refreshedAt, abbreviated = true),
                    role = TextRole.Supporting,
                    tone = ContentTone.Secondary,
                    maxLines = 1,
                )
            }
        }
        else -> null
    }
}
