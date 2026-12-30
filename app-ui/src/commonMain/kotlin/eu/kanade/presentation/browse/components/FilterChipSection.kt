package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.chip.ChipRow
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A browse filter's group picked with chips, such as content types or extension stores: an "All" chip, selected while
 * [showsAll], followed by the group's own [chips].
 */
@Composable
fun FilterChipSection(
    title: String,
    showsAll: Boolean,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    chips: @Composable () -> Unit,
) {
    Column(modifier = modifier) {
        FilterSectionHeading(title = title, summary = summary)
        ChipRow(wrap = true, modifier = Modifier.padding(vertical = KatariTheme.spacing.s)) {
            FilterChip(label = stringResource(MR.strings.all), selected = showsAll, onClick = onShowAll)
            chips()
        }
    }
}
