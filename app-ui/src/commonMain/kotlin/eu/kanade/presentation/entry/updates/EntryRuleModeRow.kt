package eu.kanade.presentation.entry.updates

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.newchapters.choiceDescription
import app.katari.entry.interactions.newchapters.choiceLabel
import app.katari.presentation.kit.control.SegmentedButtons
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.theme.ContentTone
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.presentation.core.i18n.stringResource

/**
 * An entry's choice between the library's rule, always and never for one thing done automatically, such as downloading
 * its new chapters. [mode] is null for entries that differ, which picks none.
 */
@Composable
internal fun EntryRuleModeRow(
    title: String,
    mode: EntryRuleMode?,
    onSelect: (EntryRuleMode) -> Unit,
    supportingText: String? = null,
    supportingTone: ContentTone = ContentTone.Secondary,
    enabled: Boolean = true,
) {
    ControlRow(title = title, supportingText = supportingText, supportingTone = supportingTone) {
        SegmentedButtons<EntryRuleMode?>(
            options = EntryRuleMode.entries,
            selected = mode,
            onSelect = { it?.let(onSelect) },
            label = { option -> option?.let { stringResource(it.choiceLabel) }.orEmpty() },
            description = { option -> option?.let { stringResource(it.choiceDescription) }.orEmpty() },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        )
    }
}
