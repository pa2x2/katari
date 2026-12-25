package eu.kanade.presentation.library.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Lightbulb
import app.katari.presentation.kit.chip.AssistChip
import app.katari.presentation.kit.content.InlineIcon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.surface.GroupCard
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Shown while the library search field is open and empty: the query language (fields, comparisons, negation and
 * alternatives) is otherwise invisible, so each token here starts a query when tapped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibrarySearchTips(
    onInsertToken: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupCard(modifier = modifier, raised = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KatariTheme.spacing.l),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            ) {
                InlineIcon(
                    imageVector = MaterialSymbols.Rounded.Lightbulb,
                    contentDescription = null,
                    role = TextRole.Label,
                    tone = ContentTone.Secondary,
                )
                Text(
                    text = stringResource(MR.strings.library_search_tips_title),
                    role = TextRole.Label,
                    tone = ContentTone.Secondary,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                SearchTokens.forEachIndexed { index, token ->
                    AssistChip(
                        onClick = { onInsertToken(token) },
                        modifier = if (index == 0) Modifier.firstKeyLandsHere() else Modifier,
                        label = { Text(token, role = TextRole.Code) },
                    )
                }
            }
            Text(
                text = stringResource(MR.strings.library_search_tips_examples),
                role = TextRole.Supporting,
            )
        }
    }
}

// Tokens of the library query language (see LibrarySearchField and LibrarySearchParser).
private val SearchTokens = listOf("author:", "genre:", "source:", "unread>0", "rating>8", "-genre:", "title:\"\"", "||")
