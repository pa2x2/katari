package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.content.LogoSize
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.list.SettingsRow
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.text.joinToLine

/**
 * The row of a source in every list of them: its icon, name, language and store, the entry types it supplies and any
 * [action]s. Where a source is only named, such as under a title, [SourceDisplayInfo][tachiyomi.domain.source.model.SourceDisplayInfo]
 * has the name to show.
 *
 * [detail] follows the language and store with what the list is about, such as how many titles the source has. [below]
 * adds a line under the subtitle, such as a warning. [state] ends the subtitle with what keeps the source from being
 * used. [opensPage] and [role] are the row's, as in [SettingsRow].
 */
@Composable
fun BaseSourceItem(
    source: Source,
    modifier: Modifier = Modifier,
    title: String = source.name,
    showLanguageInContent: Boolean = true,
    detail: String? = null,
    state: TonedSpan? = null,
    role: Role? = null,
    opensPage: Boolean = false,
    onClickItem: (() -> Unit)? = null,
    onLongClickItem: (() -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
    action: @Composable () -> Unit = {},
) {
    val sourceRows = LocalAppUiGraph.current.sourceRows
    val sourceLangString = LocaleHelper.getSourceDisplayName(source.lang, currentPlatformContext()).takeIf {
        showLanguageInContent && source.lang.isNotEmpty()
    }
    SettingsRow(
        title = title,
        modifier = modifier,
        subtitle = listOfNotNull(sourceOrigin(sourceLangString, source.id), detail)
            .joinToLine()
            .ifEmpty { null },
        subtitleState = state,
        leading = { sourceRows.Icon(source = source, size = LogoSize.Row, modifier = Modifier) },
        trailing = {
            SourceEntryTypeIndicators(source.supportedEntryTypes)
            action()
        },
        role = role,
        onClick = onClickItem,
        onLongClick = onLongClickItem,
        below = below,
        opensPage = opensPage,
    )
}
