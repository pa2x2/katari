package eu.kanade.presentation.entry.about

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.OpenInNew
import app.katari.icons.materialsymbols.rounded.ContentCopy
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.source.entry.EntryLink
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** An entry's pages on other sites, each with the language it is in; holding or right-clicking one copies its address. */
@Composable
internal fun EntryLinks(links: List<EntryLink>, onCopy: (String) -> Unit) {
    RowGroup {
        links.forEach { link -> row { EntryLinkRow(link, onCopy) } }
    }
}

@Composable
private fun EntryLinkRow(link: EntryLink, onCopy: (String) -> Unit) {
    val uriHandler = LocalUriHandler.current
    val language = link.language?.let { LocaleHelper.getSourceDisplayName(it, currentPlatformContext()) }
    ContextMenuBox(
        menu = { close ->
            DropdownMenuItem(
                label = stringResource(MR.strings.action_copy_link),
                onClick = {
                    onCopy(link.url)
                    close()
                },
                icon = MaterialSymbols.Rounded.ContentCopy,
            )
        },
    ) {
        SettingsRow(
            title = link.label,
            icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
            trailing = language?.let {
                { Text(text = it, role = TextRole.Body, tone = ContentTone.Secondary) }
            },
            onClick = { uriHandler.openUri(link.url) },
            onLongClick = { onCopy(link.url) },
        )
    }
}
