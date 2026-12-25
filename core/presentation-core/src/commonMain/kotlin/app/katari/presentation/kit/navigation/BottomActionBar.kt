package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.TrailingControlsLayout
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout

/**
 * A bar raised from the bottom edge above the navigation bar, holding a prompt and its actions in a row, such as
 * saving or discarding unsaved changes. The on-screen keyboard lifts it, so a form can be sent while a field of it is
 * still being typed in. Its fill runs under the whole window while its contents line up with the
 * screen's frame; in a short window it keeps less room around them. A screen's main actions aren't put here by hand:
 * the [Scaffold] places its `actions`.
 */
@Composable
fun BottomActionBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val spacing = KatariTheme.spacing
    Surface(
        modifier = modifier,
        container = SurfaceContainer.High,
        shape = KatariTheme.shapes.extraLargeTop,
        shadow = true,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    AppBarInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).union(WindowInsets.ime),
                )
                .padding(
                    horizontal = spacing.l,
                    vertical = if (currentWindowLayout().isShort) spacing.xs else spacing.s,
                ),
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * A [BottomActionBar] that says what its [actions] are about, such as changes that aren't saved yet beside Discard and
 * Save, the main action last. The buttons move under the [message] where they would squeeze it.
 */
@Composable
fun BottomActionBar(message: String, actions: List<ScreenAction>, modifier: Modifier = Modifier) {
    BottomActionBar(modifier) {
        TrailingControlsLayout(
            leading = {},
            words = { Text(text = message, role = TextRole.ItemTitle) },
            trailing = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s, Alignment.End)) {
                    actions.forEach { action ->
                        Button(
                            label = action.label,
                            onClick = action.onClick,
                            style = action.style,
                            enabled = action.enabled,
                            loading = action.loading,
                        )
                    }
                }
            },
            leadingGap = KatariTheme.sizes.none,
            trailingGap = KatariTheme.spacing.s,
            stackedGap = KatariTheme.sizes.none,
        )
    }
}
