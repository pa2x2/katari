package app.katari.sourcemigration.review.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sourcemigration.review.SourceMigrationReviewMapping

/**
 * What became of one series an extension moves: the series where it is now, under what it was before when the two
 * don't look the same.
 */
@Composable
internal fun SourceMigrationExtensionMove(
    mapping: SourceMigrationReviewMapping,
    onFormerClick: (entryId: Long) -> Unit,
    onSeriesClick: (entryId: Long) -> Unit,
) {
    val item = mapping.item
    val target = item.selectedTargetEntryId.takeIf { item.isMoved }
    val showsFormer = target == null || mapping.hasJoined ||
        item.sourceTitle != item.targetTitle || mapping.sourceName != mapping.targetSourceName

    val status: @Composable () -> Unit = { SourceMigrationExtensionMoveStatusPill(mapping) }

    Column(
        modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        if (showsFormer) {
            SourceMigrationEntryListItem(
                title = item.sourceTitle,
                thumbnailUrl = item.sourceThumbnailUrl,
                onClick = { onFormerClick(item.sourceEntryId) },
                supportingText = mapping.sourceName,
                trailingContent = status,
            )
        }
        if (target != null) {
            if (showsFormer) SourceMigrationMappingArrow()
            SourceMigrationEntryListItem(
                title = item.targetTitle.orEmpty(),
                thumbnailUrl = item.targetThumbnailUrl,
                onClick = { onSeriesClick(target) },
                supportingText = mapping.targetSourceName,
                trailingContent = status.takeUnless { showsFormer },
            )
        }
    }
}
