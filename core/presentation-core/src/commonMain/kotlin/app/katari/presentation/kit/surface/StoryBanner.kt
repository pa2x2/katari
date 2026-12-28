package app.katari.presentation.kit.surface

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.list.rowGroupEdgeInset
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A banner in the accent's soft fill that opens a story, such as a year recap's entry on the statistics page or a year
 * on Recaps. It keeps the side margin of row group cards, so it lines up with the cards around it in a list without
 * side padding.
 */
@Composable
fun StoryBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.padding(horizontal = rowGroupEdgeInset()).fillMaxWidth(),
        container = SurfaceContainer.PrimaryContainer,
        shape = KatariTheme.shapes.large,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
            modifier = Modifier.padding(KatariTheme.spacing.l),
            content = content,
        )
    }
}
