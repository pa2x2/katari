package eu.kanade.presentation.filter

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Explore
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** "6 more hidden, their sources are off · Show sources": ends a list that leaves out what turned-off sources hide. */
@Composable
fun MoreHiddenBySourcesLine(count: Int, onShowSources: () -> Unit, modifier: Modifier = Modifier) {
    HiddenBySourcesLine(pluralStringResource(MR.plurals.more_hidden_by_sources, count, count), onShowSources, modifier)
}

/** [text] says what a list leaves out because its sources are off; pressing it opens the list that turns them on. */
@Composable
fun HiddenBySourcesLine(text: String, onShowSources: () -> Unit, modifier: Modifier = Modifier) {
    HiddenItemsLine(
        text = text,
        actionLabel = stringResource(MR.strings.action_show_sources),
        onAction = onShowSources,
        modifier = modifier,
    )
}

/** A list that only looks empty, as [message] says: all [count] things in it are from sources that are turned off. */
@Composable
fun HiddenBySourcesScreen(
    count: Int,
    onShowSources: () -> Unit,
    modifier: Modifier = Modifier,
    message: String = pluralStringResource(MR.plurals.are_hidden, count, count),
) {
    EmptyScreen(
        message = message,
        modifier = modifier,
    ) {
        Text(
            text = pluralStringResource(MR.plurals.titles_sources_turned_off, count),
            modifier = Modifier.padding(top = KatariTheme.spacing.s),
            role = TextRole.Supporting,
            textAlign = TextAlign.Center,
        )
        ShowSourcesButton(onShowSources, Modifier.padding(top = KatariTheme.spacing.xl))
    }
}

/** Opens the list in which hidden titles' sources are turned on again. */
@Composable
fun ShowSourcesButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        label = stringResource(MR.strings.action_show_sources),
        onClick = onClick,
        modifier = modifier.firstKeyLandsHere(),
        icon = MaterialSymbols.Rounded.Explore,
    )
}
