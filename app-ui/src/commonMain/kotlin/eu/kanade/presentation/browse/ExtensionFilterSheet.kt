package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.core.platform.currentPlatformContext
import app.katari.domain.extension.model.ExtensionStore
import app.katari.language.api.name.matches
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.layout.RowListScope
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.sheet.SheetSplitList
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.ui.choice.MenuSyncMark
import eu.kanade.presentation.browse.components.BrowseFilterSheet
import eu.kanade.presentation.browse.components.ContentTypeFilterSection
import eu.kanade.presentation.browse.components.FilterChipSection
import eu.kanade.presentation.browse.components.FilterSectionHeading
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionFilterState
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ExtensionFilterSheet(
    state: ExtensionFilterState,
    onDismissRequest: () -> Unit,
    onReset: () -> Unit,
    onShowAllContentTypes: () -> Unit,
    onToggleContentType: (EntryType) -> Unit,
    onToggleUnspecifiedContentType: () -> Unit,
    onShowAllStores: () -> Unit,
    onToggleStore: (ExtensionStore) -> Unit,
    onToggleLanguage: (String) -> Unit,
    onClearLanguages: () -> Unit,
) {
    val context = currentPlatformContext()
    var languageQuery by rememberSaveable { mutableStateOf("") }
    val languageNames = remember(state.languages, context) {
        state.languages.associateWith { LocaleHelper.getSourceLanguageName(it) }
    }
    val shownLanguages = remember(state.languages, languageNames, languageQuery, context) {
        state.languages.filter { language ->
            languageNames.getValue(language)?.matches(languageQuery)
                ?: LocaleHelper.getSourceDisplayName(
                    language,
                    context,
                ).contains(languageQuery.trim(), ignoreCase = true)
        }
    }
    // Each language stays in the group it had when the sheet opened, so a ticked row stays under the finger; it moves
    // to its new group the next time the sheet opens
    var chosenAtOpen by rememberSaveable { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(state.languages.isEmpty()) {
        if (chosenAtOpen == null && state.languages.isNotEmpty()) chosenAtOpen = state.enabledLanguages.toList()
    }
    val chosen = chosenAtOpen?.toSet() ?: state.enabledLanguages
    val (yourLanguages, otherLanguages) = shownLanguages.partition { it in chosen }
    val languageRow: @Composable (String) -> Unit = { language ->
        val name = languageNames.getValue(language)
        ToggleRow(
            title = name?.name ?: LocaleHelper.getSourceDisplayName(language, context),
            subtitle = name?.nativeName,
            checked = language in state.enabledLanguages,
            onCheckedChange = { onToggleLanguage(language) },
        )
    }
    BrowseFilterSheet(
        title = stringResource(MR.strings.extension_filter_title),
        onDismissRequest = onDismissRequest,
        onReset = onReset,
        resetEnabled = state.activeFilterCount > 0,
    ) { contentModifier ->
        SheetSplitList(
            modifier = contentModifier,
            start = {
                item(key = "content-types") {
                    ContentTypeFilterSection(
                        filter = state.contentTypes,
                        onShowAll = onShowAllContentTypes,
                        onToggleContentType = onToggleContentType,
                        onToggleUnspecified = onToggleUnspecifiedContentType,
                    )
                }

                if (state.stores.isPickable) {
                    item(key = "stores") {
                        FilterChipSection(
                            title = stringResource(MR.strings.extensionStores),
                            summary = stringResource(MR.strings.extension_filter_stores_summary),
                            showsAll = !state.stores.isActive,
                            onShowAll = onShowAllStores,
                        ) {
                            state.stores.stores.forEach { store ->
                                FilterChip(
                                    label = store.name,
                                    selected = state.stores.isActive && state.stores.isEnabled(store),
                                    onClick = { onToggleStore(store) },
                                )
                            }
                        }
                    }
                }
            },
            fastScroll = true,
            end = {
                item(key = "languages-heading") {
                    FilterSectionHeading(
                        title = stringResource(MR.strings.extension_filter_languages),
                        summary = stringResource(MR.strings.extension_filter_languages_summary),
                        trailing = { MenuSyncMark(MenuSettings.SOURCES) },
                    )
                }

                stickyRowGroupHeader(key = "languages-search") {
                    SearchField(
                        query = languageQuery,
                        onQueryChange = { languageQuery = it },
                        placeholder = stringResource(MR.strings.extension_filter_find_language),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s),
                    )
                }

                languageGroup(
                    key = "your-languages",
                    title = { stringResource(MR.strings.extension_filter_your_languages) },
                    languages = yourLanguages,
                    row = languageRow,
                    actions = {
                        Button(
                            label = stringResource(MR.strings.action_clear),
                            onClick = onClearLanguages,
                            style = ButtonStyle.Text,
                            enabled = state.enabledLanguageCount > 0,
                        )
                    },
                )
                languageGroup(
                    key = "other-languages",
                    title = { stringResource(MR.strings.extension_filter_other_languages) },
                    languages = otherLanguages,
                    row = languageRow,
                )
            },
        )
    }
}

private fun RowListScope.languageGroup(
    key: String,
    title: @Composable () -> String,
    languages: List<String>,
    row: @Composable (String) -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    if (languages.isEmpty()) return
    item(key = key) {
        RowGroupHeader(text = title(), actions = actions)
    }
    rowGroupItems(items = languages, key = { it }) { row(it) }
}
