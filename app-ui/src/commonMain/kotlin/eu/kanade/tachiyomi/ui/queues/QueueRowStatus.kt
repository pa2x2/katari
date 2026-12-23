package eu.kanade.tachiyomi.ui.queues

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole

/** What the queue says about a chapter, below its row's title. */
@Composable
internal fun QueueRowStatus(text: String, failed: Boolean) {
    Text(
        text = text,
        role = TextRole.Supporting,
        tone = if (failed) ContentTone.Error else ContentTone.Inherit,
        maxLines = if (failed) FAILURE_MAX_LINES else 2,
        overflow = TextOverflow.Ellipsis,
    )
}

// Room for a source's own words, which can be a whole page of text
private const val FAILURE_MAX_LINES = 6
