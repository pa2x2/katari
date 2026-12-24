package eu.kanade.presentation.filter

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** [label] as a filter summary names it: "Downloaded", or "not Downloaded"; null while the filter is off. */
@Composable
fun filterStateLabel(state: TriState, label: String): String? = when (state) {
    TriState.ENABLED_IS -> label
    TriState.ENABLED_NOT -> stringResource(MR.strings.filter_not, label)
    TriState.DISABLED -> null
}

/** "9 hidden by filters · Clear", which brings them back when pressed. */
@Composable
fun HiddenByFiltersLine(
    count: Int,
    resetLabel: String,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HiddenItemsLine(
        text = pluralStringResource(MR.plurals.hidden_by_filters, count, count),
        actionLabel = resetLabel,
        onAction = onReset,
        modifier = modifier,
    )
}

/** Says in [text] what a list leaves out, and does what brings it back when pressed: "2 titles hidden · Show". */
@Composable
fun HiddenItemsLine(
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = listOf(text, actionLabel).joinToString(" · "),
        modifier = modifier
            .pressable(onClick = onAction, edgeToEdge = true)
            .padding(vertical = KatariTheme.spacing.xs),
        role = TextRole.Supporting,
        tone = ContentTone.Primary,
    )
}

/** "2 from hidden sources": what a list of titles leaves out because its source is turned off. */
@Composable
fun FromHiddenSourcesText(count: Int, modifier: Modifier = Modifier) {
    Text(
        text = pluralStringResource(MR.plurals.from_hidden_sources, count, count),
        modifier = modifier.padding(vertical = KatariTheme.spacing.xs),
        role = TextRole.Supporting,
    )
}
