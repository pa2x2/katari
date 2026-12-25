package app.katari.presentation.kit.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected as selectedState

/** Whether the items around the content are being selected, as the enclosing [SelectableItems]' selection says. */
internal val LocalSelectingItems = compositionLocalOf { false }

/**
 * Tells a screen reader whether an item is [selected]. One that isn't says so only while its screen is selecting:
 * otherwise every item of a list would begin with "Not selected".
 */
@Composable
internal fun Modifier.selectionWords(selected: Boolean): Modifier =
    if (selected || LocalSelectingItems.current) semantics { selectedState = selected } else this
