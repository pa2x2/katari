package eu.kanade.presentation.library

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

/** A library that only looks empty: all of its [count] titles are from sources that are turned off. */
@Composable
internal fun HiddenLibraryScreen(
    count: Int,
    onShowSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyScreen(
        message = pluralStringResource(MR.plurals.titles_are_hidden, count, count),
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
internal fun ShowSourcesButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        label = stringResource(MR.strings.action_show_sources),
        onClick = onClick,
        modifier = modifier.firstKeyLandsHere(),
        icon = MaterialSymbols.Rounded.Explore,
    )
}
