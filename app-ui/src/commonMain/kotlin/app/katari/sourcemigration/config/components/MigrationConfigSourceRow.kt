package app.katari.sourcemigration.config.components

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.ReorderableRowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.dragsWithMouse
import app.katari.sourcemigration.config.MigrationSource
import eu.kanade.presentation.browse.components.BaseSourceItem
import sh.calvin.reorderable.ReorderableLazyListState

/**
 * A source the migration may search, tapped to move it between the selected and available lists. Selected sources
 * are searched in order, so with [reorder] the row carries a handle to reorder it.
 */
@Composable
internal fun LazyItemScope.MigrationConfigSourceRow(
    source: MigrationSource,
    position: RowGroupPosition,
    showLanguage: Boolean,
    reorder: ReorderPosition?,
    state: ReorderableLazyListState,
    key: Any,
    onClick: () -> Unit,
) {
    ReorderableRowGroupItem(
        state = state,
        key = key,
        position = position,
        reorder = reorder,
        enabled = reorder != null,
    ) {
        BaseSourceItem(
            source = source.source,
            modifier = Modifier.dragsWithMouse(this, enabled = reorder != null),
            showLanguageInContent = showLanguage,
            onClickItem = onClick,
            action = {
                if (reorder != null) {
                    ReorderHandle(Modifier.draggableHandle())
                }
            },
        )
    }
}
