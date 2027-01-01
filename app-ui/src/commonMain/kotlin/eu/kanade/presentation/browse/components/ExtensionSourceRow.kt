package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.list.ToggleRow
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionDetailsSourceUiModel
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/**
 * One of an extension's sources, which the row opens and its switch turns on and off, with a shortcut to its settings
 * when it has any. One with no catalogue to open is only switched.
 */
@Composable
internal fun ExtensionSourceRow(
    source: ExtensionDetailsSourceUiModel,
    onClickSourcePreferences: (sourceId: Long) -> Unit,
    onOpenSource: (sourceId: Long) -> Unit,
    onToggleSource: (sourceId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocaleHelper.getSourceDisplayName(source.lang, currentPlatformContext())
    ToggleRow(
        title = if (source.labelAsName) source.name else language,
        checked = source.enabled,
        onCheckedChange = { onToggleSource(source.id) },
        modifier = modifier,
        subtitle = listOfNotNull(
            language.takeIf { source.labelAsName && source.sharesName },
            hiddenTitlesText(source.hiddenTitles),
        ).joinToLine().ifEmpty { null },
        onOpen = { onOpenSource(source.id) }.takeIf { source.hasCatalogue },
        preview = {
            SourceEntryTypeIndicators(source.supportedEntryTypes)
            if (source.hasSettings) {
                IconButton(
                    icon = MaterialSymbols.Rounded.Settings,
                    contentDescription = stringResource(MR.strings.label_settings),
                    onClick = { onClickSourcePreferences(source.id) },
                )
            }
        },
    )
}
