package eu.kanade.presentation.browse

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.control.Checkbox
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.sheet.SheetSplitList
import app.katari.presentation.kit.theme.ContentTone
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.ui.choice.MenuSyncMark
import eu.kanade.domain.source.interactor.nameMatches
import eu.kanade.presentation.browse.components.BaseSourceItem
import eu.kanade.presentation.browse.components.BrowseFilterSheet
import eu.kanade.presentation.browse.components.ContentTypeFilterSection
import eu.kanade.presentation.browse.components.hiddenTitlesText
import eu.kanade.presentation.browse.components.rememberChosenAtOpen
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.browse.source.SourcesFilterState
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun SourcesFilterSheet(
    state: SourcesFilterState,
    onDismissRequest: () -> Unit,
    onClickLanguage: (String) -> Unit,
    onClickSource: (Source) -> Unit,
    onShowAllContentTypes: () -> Unit,
    onToggleContentType: (EntryType) -> Unit,
    onToggleUnspecifiedContentType: () -> Unit,
) {
    val context = currentPlatformContext()
    var query by rememberSaveable { mutableStateOf("") }
    val loaded = state.items.isNotEmpty()
    val languagesOnAtOpen = rememberChosenAtOpen(state.enabledLanguages, loaded)
    val sourcesOffAtOpen = rememberChosenAtOpen(state.disabledSources, loaded)
    val orderedItems = remember(state.items, languagesOnAtOpen, sourcesOffAtOpen) {
        state.items.entries
            .sortedBy { (language, _) -> language !in languagesOnAtOpen }
            .map { (language, sources) -> language to sources.sortedBy { "${it.id}" in sourcesOffAtOpen } }
    }
    // A language the query names keeps all its sources; any other keeps the sources whose names match
    val shownItems = remember(orderedItems, query, context) {
        orderedItems.mapNotNull { (language, sources) ->
            val shown = if (LocaleHelper.sourceLanguageMatches(language, query, context)) {
                sources
            } else {
                sources.filter { it.nameMatches(query) }
            }
            shown.takeIf { it.isNotEmpty() }?.let { language to it }
        }
    }
    val findSource = stringResource(MR.strings.source_find_hint)
    BrowseFilterSheet(
        title = stringResource(MR.strings.source_filter_title),
        onDismissRequest = onDismissRequest,
    ) { contentModifier ->
        SheetSplitList(
            modifier = contentModifier,
            fastScroll = true,
            start = {
                item(key = "content-types") {
                    ContentTypeFilterSection(
                        filter = state.contentTypeFilter,
                        onShowAll = onShowAllContentTypes,
                        onToggleContentType = onToggleContentType,
                        onToggleUnspecified = onToggleUnspecifiedContentType,
                    )
                }
            },
            end = {
                // The languages and the sources hidden under them sync or stay as one
                // Named like the content types beside it, so the two columns start level
                item(key = "sources-sync") {
                    RowGroupHeader(
                        text = stringResource(MR.strings.label_sources),
                        trailing = { MenuSyncMark(MenuSettings.SOURCES) },
                    )
                }
                stickySearchField(
                    key = "sources-search",
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = findSource,
                )
                // Each language is a card: its toggle first, then its sources while it is on.
                shownItems.forEach { (language, sources) ->
                    val enabled = language in state.enabledLanguages
                    val rowCount = if (enabled) sources.size + 1 else 1
                    item(key = "source-filter-gap-$language") {
                        RowGroupGap()
                    }
                    item(
                        key = language,
                        contentType = "source-filter-header",
                    ) {
                        RowGroupItem(
                            position = RowGroupPosition.of(0, rowCount),
                            modifier = itemMotion(),
                        ) {
                            SourcesFilterHeader(
                                language = language,
                                enabled = enabled,
                                onClickItem = onClickLanguage,
                            )
                        }
                    }
                    if (enabled) {
                        itemsIndexed(
                            items = sources,
                            key = { _, source -> "source-filter-${source.key()}" },
                            contentType = { _, _ -> "source-filter-item" },
                        ) { index, source ->
                            RowGroupItem(
                                position = RowGroupPosition.of(index + 1, rowCount),
                                modifier = itemMotion(),
                            ) {
                                val enabled = "${source.id}" !in state.disabledSources
                                SourcesFilterItem(
                                    source = source,
                                    enabled = enabled,
                                    hiddenTitles = if (enabled) 0 else state.hiddenTitles[source.id] ?: 0,
                                    onClickItem = onClickSource,
                                )
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun SourcesFilterHeader(
    language: String,
    enabled: Boolean,
    onClickItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ToggleRow(
        title = LocaleHelper.getSourceDisplayName(language, currentPlatformContext()),
        subtitle = LocaleHelper.getSourceLanguageName(language)?.nativeName,
        checked = enabled,
        onCheckedChange = { onClickItem(language) },
        modifier = modifier,
    )
}

@Composable
private fun SourcesFilterItem(
    source: Source,
    enabled: Boolean,
    hiddenTitles: Int,
    onClickItem: (Source) -> Unit,
    modifier: Modifier = Modifier,
) {
    BaseSourceItem(
        modifier = modifier,
        source = source,
        showLanguageInContent = false,
        state = hiddenTitlesText(hiddenTitles)?.let { TonedSpan(it, ContentTone.Secondary, keepWhole = true) },
        onClickItem = { onClickItem(source) },
        action = {
            Checkbox(checked = enabled, onCheckedChange = null)
        },
    )
}
