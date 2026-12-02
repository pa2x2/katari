package app.katari.translation.ui.picker.language

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.language.api.name.LanguageName
import app.katari.language.api.name.displayName
import app.katari.language.api.name.matching
import app.katari.language.api.name.nativeNameAndTag
import app.katari.language.api.tag.LanguageTag
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.RowListHeader
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.translation.ui.presentation.language.TranslationDirectionText
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A row listed before the languages that follows a default instead of pinning a language, such as the profile's
 * target language or detecting the source.
 */
data class TranslationLanguageDefaultOption(
    val label: String,
    val supporting: String,
    val selected: Boolean,
)

/**
 * Languages listed after the selectable ones, disabled, because [engineName] cannot translate into them from
 * [source].
 */
data class TranslationUnpairableLanguages(
    val source: LanguageTag,
    val engineName: String,
    val options: List<LanguageName>,
)

@Composable
fun TranslationLanguagePickerList(
    options: List<LanguageName>,
    selected: LanguageTag?,
    onSelect: (LanguageTag) -> Unit,
    modifier: Modifier = Modifier,
    defaultOption: TranslationLanguageDefaultOption? = null,
    onSelectDefault: () -> Unit = {},
    shortcuts: List<LanguageName> = emptyList(),
    shortcutsTitle: String = stringResource(MR.strings.translation_recent_languages),
    unpairable: TranslationUnpairableLanguages? = null,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) { options.matching(query) }
    val filteredUnpairable = remember(unpairable, query) { unpairable?.options.orEmpty().matching(query) }
    Column(modifier = modifier) {
        RowListHeader {
            Column {
                if (shortcuts.isNotEmpty()) {
                    TranslationLanguageShortcutsRow(
                        title = shortcutsTitle,
                        shortcuts = shortcuts,
                        selected = selected,
                        onSelect = onSelect,
                    )
                }
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(MR.strings.translation_settings_language_search),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s),
                )
            }
        }
        RowList(contentPadding = PaddingValues(bottom = KatariTheme.spacing.m)) {
            // The default stands apart from the languages it can resolve to.
            if (defaultOption != null && query.isBlank()) {
                item(key = "default") {
                    RowGroupItem(position = RowGroupPosition.Alone) {
                        LanguageRow(
                            label = defaultOption.label,
                            supporting = defaultOption.supporting,
                            selected = defaultOption.selected,
                            enabled = true,
                            onClick = onSelectDefault,
                        )
                    }
                }
                item(key = "default-gap") { RowGroupGap() }
            }
            rowGroupItems(filtered, key = { it.tag.value }) { option ->
                LanguageRow(
                    label = option.name,
                    supporting = option.nativeNameAndTag(),
                    selected = option.tag == selected,
                    enabled = true,
                    onClick = { onSelect(option.tag) },
                )
            }
            if (unpairable != null && filteredUnpairable.isNotEmpty()) {
                if (filtered.isNotEmpty()) item(key = "unpairable-gap") { RowGroupGap() }
                item(key = "unpairable") {
                    RowGroupHeader(
                        stringResource(MR.strings.translation_languages_unpairable, unpairable.source.displayName()),
                    )
                }
                rowGroupItems(filteredUnpairable, key = { "unpairable:${it.tag.value}" }) { option ->
                    LanguageRow(
                        label = option.name,
                        supporting = stringResource(
                            MR.strings.translation_language_unpairable_reason,
                            unpairable.engineName,
                            unpairable.source.displayName(),
                            option.name,
                        ),
                        selected = false,
                        enabled = false,
                        onClick = {},
                    )
                }
            }
            if (filtered.isEmpty() && filteredUnpairable.isEmpty()) {
                item(key = "empty") {
                    NoResults()
                }
            }
        }
    }
}

// The supporting line goes below rather than as the row's subtitle so its direction arrows are drawn as icons.
@Composable
private fun LanguageRow(
    label: String,
    supporting: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    ChoiceRow(
        title = label,
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        below = { TranslationDirectionText(supporting, role = TextRole.Supporting) },
    )
}
