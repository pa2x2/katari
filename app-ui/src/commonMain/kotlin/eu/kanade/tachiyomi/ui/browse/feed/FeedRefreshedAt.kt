package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.util.relativeTimeSpanString

/** When this device last loaded the feed's newest items, at the end of the feed's row in a list of feeds. */
@Composable
internal fun FeedRefreshedAt(refreshedAt: Long) {
    Text(
        text = relativeTimeSpanString(refreshedAt, abbreviated = true),
        role = TextRole.Supporting,
        tone = ContentTone.Secondary,
        maxLines = 1,
    )
}
