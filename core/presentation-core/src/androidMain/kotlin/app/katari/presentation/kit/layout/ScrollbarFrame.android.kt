package app.katari.presentation.kit.layout

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Android windows are touch windows, which show a list's scroll indicator instead and never ask for a scrollbar

@Composable
internal actual fun ListScrollbar(
    state: LazyListState,
    interactionSource: MutableInteractionSource,
    modifier: Modifier,
) = Unit

@Composable
internal actual fun GridScrollbar(
    state: LazyGridState,
    interactionSource: MutableInteractionSource,
    modifier: Modifier,
) = Unit

@Composable
internal actual fun RowScrollbar(
    state: LazyListState,
    interactionSource: MutableInteractionSource,
    modifier: Modifier,
) = Unit

@Composable
internal actual fun RowScrollbar(
    state: ScrollState,
    interactionSource: MutableInteractionSource,
    modifier: Modifier,
) = Unit
