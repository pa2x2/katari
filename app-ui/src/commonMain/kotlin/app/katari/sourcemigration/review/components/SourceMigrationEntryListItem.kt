package app.katari.sourcemigration.review.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.domain.entry.model.EntryCover as DomainEntryCover

/**
 * An entry of a migration, a source entry or a replacement, as its cover, title and [supportingText]. [dimmed] marks a
 * member the migration leaves alone.
 */
@Composable
internal fun SourceMigrationEntryListItem(
    title: String,
    cover: DomainEntryCover?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    dimmed: Boolean = false,
    supportingText: String? = null,
    supportingTrailing: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    CoverRow(
        cover = { SourceMigrationEntryCover(cover, title) },
        modifier = modifier,
        onClick = onClick?.takeIf { enabled },
        trailing = trailingContent,
    ) {
        SourceMigrationEntryLines(title, dimmed, supportingText, supportingTrailing)
    }
}

/** A migration entry's cover, filling the slot it is given. */
@Composable
internal fun SourceMigrationEntryCover(cover: DomainEntryCover?, title: String) {
    EntryCover.Book(
        data = cover,
        title = title,
        modifier = Modifier.fillMaxSize(),
        frame = CoverFrame.Thumbnail,
    )
}

/** A migration entry's title over its [supportingText], beside or under its cover. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun ColumnScope.SourceMigrationEntryLines(
    title: String,
    dimmed: Boolean = false,
    supportingText: String? = null,
    supportingTrailing: (@Composable () -> Unit)? = null,
) {
    Text(
        text = title,
        role = TextRole.ItemTitle,
        tone = if (dimmed) ContentTone.Secondary else ContentTone.Inherit,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    if (supportingText != null || supportingTrailing != null) {
        // Wraps rather than squeezing the source name, as on a narrow card
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (supportingText != null) {
                Text(
                    text = supportingText,
                    role = TextRole.Body,
                    tone = ContentTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            supportingTrailing?.invoke()
        }
    }
}
