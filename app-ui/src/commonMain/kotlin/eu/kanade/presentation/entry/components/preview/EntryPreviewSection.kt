package eu.kanade.presentation.entry.components.preview

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.roundedfilled.Image
import app.katari.icons.materialsymbols.roundedfilled.Warning
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.entry.components.expandCaretPainter
import eu.kanade.presentation.util.rememberSourceErrorPresentation
import eu.kanade.tachiyomi.ui.entry.preview.EntryPreviewState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The collapsible "Preview" section of an entry's details: a header that toggles a grid of the first pages. */
@Composable
fun SharedEntryPreviewSection(
    state: EntryPreviewState,
    size: PreviewSizeUi,
    onExpandedChange: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onPageLoad: (Int) -> Unit,
    onPageClick: ((Long, Int) -> Unit)?,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = KatariTheme.spacing.contentInset)
            .padding(bottom = KatariTheme.spacing.m)
            .fillMaxWidth()
            .animateContentSize(KatariTheme.motion.move()),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = KatariTheme.sizes.touchTarget)
                .pressable(onClick = { onExpandedChange(!state.isExpanded) }, edgeToEdge = true),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(MR.strings.entry_preview),
                role = TextRole.SectionTitle,
            )
            Icon(
                painter = expandCaretPainter(state.isExpanded),
                contentDescription = stringResource(
                    if (state.isExpanded) MR.strings.manga_info_collapse else MR.strings.manga_info_expand,
                ),
            )
        }

        if (state.isExpanded) {
            PreviewContent(
                state = state,
                size = size,
                onRetry = onRetry,
                onPageLoad = onPageLoad,
                onPageClick = onPageClick,
            )
        }
    }
}

/** The preview pages, or what stands in for them while they load, fail or turn out empty. */
@Composable
fun PreviewContent(
    state: EntryPreviewState,
    size: PreviewSizeUi,
    onRetry: () -> Unit,
    onPageLoad: (Int) -> Unit,
    onPageClick: ((Long, Int) -> Unit)?,
    modifier: Modifier = Modifier,
    centerStates: Boolean = false,
    loadingContent: @Composable BoxScope.() -> Unit = {
        PreviewMessage(
            icon = MaterialSymbols.RoundedFilled.Image,
            text = stringResource(MR.strings.transition_pages_loading),
            modifier = Modifier.align(Alignment.Center),
        )
    },
) {
    Box(modifier = modifier) {
        val stateModifier = if (centerStates) Modifier.align(Alignment.Center) else Modifier
        when {
            state.isLoading && state.pages.isEmpty() -> {
                loadingContent()
            }
            state.error != null -> {
                PreviewError(
                    error = state.error,
                    sourceId = state.errorSourceId,
                    onRetry = onRetry,
                    modifier = stateModifier,
                )
            }
            state.pages.isEmpty() -> {
                PreviewMessage(
                    icon = MaterialSymbols.RoundedFilled.Warning,
                    text = stringResource(MR.strings.manga_preview_empty),
                    modifier = stateModifier,
                )
            }
            else -> {
                PreviewGrid(
                    pages = state.pages,
                    size = size,
                    chapterId = state.chapterId,
                    onPageLoad = onPageLoad,
                    onPageClick = onPageClick,
                )
            }
        }
    }
}

@Composable
private fun PreviewError(
    error: Throwable,
    sourceId: Long?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val errors = rememberSourceErrorPresentation(sourceId, onFixed = onRetry)
    // The row has room for one button, and retrying before the fix would only fail again
    val action = errors.fixAction(error)
        ?: ProblemAction(stringResource(MR.strings.action_retry), onRetry, MaterialSymbols.Rounded.Refresh)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviewMessage(
            icon = MaterialSymbols.RoundedFilled.Warning,
            text = errors.message(error),
            modifier = Modifier.weight(1f),
        )
        Button(
            label = action.label,
            onClick = action.onClick,
            style = ButtonStyle.Text,
            icon = action.icon,
        )
    }
}

@Composable
private fun PreviewMessage(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null)
        Text(text = text, role = TextRole.Body)
    }
}
