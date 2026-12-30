package eu.kanade.presentation.more.settings.screen

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.sync.ui.choice.WhatSyncsScreen
import app.katari.sync.ui.page.SyncScreen
import app.katari.textsearch.SearchedText
import app.katari.textsearch.WordMatch
import app.katari.textsearch.searchWords
import app.katari.ui.di.AppUiGraph
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.LocalSettingsHighlights
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.SettingsHighlight
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen
import tachiyomi.core.common.preference.Preference as PreferenceData

/**
 * The settings that match [searchKey], in place of the settings list's groups while something is typed in the field
 * heading it: pages, settings, and the menu's switches, which can be used right here. Each says where it is; those the
 * search fits best come first. [onOpenPage] opens a result's page, which then points the result out.
 *
 * Searched from a settings page, [openPage], its own settings come first, apart from those of the other pages, and lead
 * to [openPage] itself.
 */
@Composable
internal fun SettingsSearchResults(
    searchKey: () -> String,
    contentPadding: PaddingValues,
    onOpenPage: (VoyagerScreen) -> Unit,
    modifier: Modifier = Modifier,
    openPage: SearchableSettings? = null,
) {
    val focusManager = LocalFocusManager.current
    val highlights = LocalSettingsHighlights.current
    val listState = rememberLazyListState()
    // Scrolling the results puts the keyboard away, so it doesn't cover them
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) focusManager.clearFocus()
    }
    val graph = LocalAppUiGraph.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr

    val index = getIndex(graph, openPage)
    // The query is read here rather than in composition, so typing doesn't rebuild the index on every key
    val result by produceState<List<SettingsSearchGroup>?>(initialValue = null, index) {
        val candidates = withContext(Dispatchers.Default) { index.candidates(isLtr) }
        snapshotFlow(searchKey).collectLatest { searchKey ->
            value = if (searchKey.isBlank()) {
                null
            } else {
                withContext(Dispatchers.Default) { index.grouped(candidates.search(searchKey.searchWords())) }
            }
        }
    }

    // A new set of results updates the shown list in place: two lists faded across each other would share
    // listState, and lazy lists sharing a state re-measure each other without end.
    updateTransition(targetState = result, label = "results").Crossfade(
        animationSpec = KatariTheme.motion.fade(),
        contentKey = { it?.isEmpty() },
    ) {
        when {
            it == null -> {}
            it.isEmpty() -> NoResults(modifier = Modifier.padding(contentPadding))
            else -> {
                RowList(
                    modifier = modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = contentPadding,
                ) {
                    for (group in it) {
                        if (group.title != null) item { RowGroupHeader(text = group.title) }
                        rowGroupItems(items = group.results) { item ->
                            SearchResultRow(
                                result = item,
                                onOpen = { result ->
                                    focusManager.clearFocus()
                                    result.row?.let { row ->
                                        highlights.request(SettingsHighlight(result.route, row, result.group))
                                    }
                                    onOpenPage(result.route)
                                },
                            )
                        }
                        item { RowGroupGap() }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(result: SettingsSearchResult, onOpen: (SettingsSearchResult.OnPage) -> Unit) {
    when (result) {
        is SettingsSearchResult.OnPage -> SettingsRow(
            title = result.title,
            subtitle = result.place,
            subtitleMaxLines = 1,
            setting = result.setting,
            onClick = { onOpen(result) },
        )
        is SettingsSearchResult.MenuSwitch -> {
            val checked by result.preference.collectAsState()
            SwitchPreferenceWidget(
                title = result.title,
                subtitle = result.place,
                checked = checked,
                onCheckedChanged = result.preference::set,
            )
        }
    }
}

/** The results that hold every one of [words], or that hold them but for typos when none does; the best come first. */
private fun List<SearchCandidate>.search(words: List<String>): List<SettingsSearchResult> {
    if (words.isEmpty()) return emptyList()
    fun ranked(allowTypos: Boolean) = mapNotNull { candidate ->
        candidate.rank(words, allowTypos)?.let { it to candidate.result }
    }
    return ranked(allowTypos = false).ifEmpty { ranked(allowTypos = true) }
        .sortedBy { (rank, _) -> rank }
        .map { (_, result) -> result }
}

/** [results] as one group without a title, or as the open page's and the others'; none of the groups is empty. */
private fun SettingsIndex.grouped(results: List<SettingsSearchResult>): List<SettingsSearchGroup> {
    val openPage = pages.find { it.isOpen }
    val groups = if (openPage == null) {
        listOf(SettingsSearchGroup(title = null, results))
    } else {
        val (here, elsewhere) = results.partition { (it as? SettingsSearchResult.OnPage)?.route === openPage.route }
        listOf(SettingsSearchGroup(openPage.title, here), SettingsSearchGroup(otherPagesTitle, elsewhere))
    }
    return groups.filter { it.results.isNotEmpty() }
}

/** Everything a search can find, in the order of the pages. */
private fun SettingsIndex.candidates(isLtr: Boolean): List<SearchCandidate> = buildList {
    fun addResult(
        result: SettingsSearchResult,
        details: List<String> = emptyList(),
        place: List<String> = emptyList(),
    ) {
        add(
            SearchCandidate(
                result = result,
                title = SearchedText(result.title),
                details = SearchedText((details + listOfNotNull(words[result.title])).joinToString("\n")),
                place = SearchedText(place.joinToString("\n")),
            ),
        )
    }

    for (switch in menuSwitches) {
        addResult(switch.result, details = listOf(switch.summary), place = listOf(switch.result.place))
    }
    for (page in pages) {
        fun addSetting(preference: Preference, group: String?, details: List<String> = emptyList()) = addResult(
            result = SettingsSearchResult.OnPage(
                route = page.route,
                title = preference.title,
                // The open page's name heads its results already
                place = if (page.isOpen) group else getLocalizedBreadcrumb(page.title, node = group, isLtr = isLtr),
                row = preference.title,
                group = group,
                setting = preference.storedPreference,
            ),
            details = details,
            place = listOfNotNull(page.title, group),
        )

        if (page.isListed && !page.isOpen) {
            addResult(
                SettingsSearchResult.OnPage(page.route, page.title, place = page.summary),
                details = listOfNotNull(page.summary),
            )
        }
        // Only search from visible prefs and one with valid title
        for (preference in page.contents.filter { it.visible && it.title.isNotBlank() }) {
            when (preference) {
                is Preference.PreferenceGroup -> {
                    // A matching heading leads to the group itself, not to one of its items
                    addSetting(preference, group = null)
                    // An item that fills its group has the group's name, which is found already
                    preference.preferenceItems
                        .filter { it.isSearched() && it.title != preference.title }
                        .forEach { addSetting(it, group = preference.title, details = it.searchedDetails()) }
                }
                is Preference.PreferenceItem<*, *> -> if (preference.isSearched()) {
                    addSetting(preference, group = null, details = preference.searchedDetails())
                }
            }
        }
    }
}

private fun Preference.PreferenceItem<*, *>.isSearched(): Boolean =
    visible && title.isNotBlank() && this !is Preference.PreferenceItem.InfoPreference

/** What a setting says about itself besides its title: its explanation and the choices it offers. */
private fun Preference.PreferenceItem<*, *>.searchedDetails(): List<String> {
    val choices = when (this) {
        is Preference.PreferenceItem.ListPreference<*> -> entries.values
        is Preference.PreferenceItem.BasicListPreference -> entries.values
        is Preference.PreferenceItem.MultiSelectListPreference<*> -> entries.values
        else -> emptyList()
    }
    return listOfNotNull(subtitle) + choices
}

@Composable
@NonRestartableComposable
private fun getIndex(graph: AppUiGraph, openPage: SearchableSettings?): SettingsIndex {
    // Remembered: new screens on every pass would make each pass's results differ from the last and restart the search
    val screens = remember(graph, openPage) {
        (settingsScreens(graph) + SyncScreen() + WhatSyncsScreen())
            .map { if (openPage != null && it::class == openPage::class) openPage else it }
    }
    val listed = remember(graph) { listedSettingsPages(graph) }
    val pages = screens.map { screen ->
        val page = listed.find { it.screen::class == screen::class }
        SettingsPage(
            title = stringResource(screen.getTitleRes()),
            summary = page?.summaryRes?.let { stringResource(it) },
            route = screen,
            // Rows of other pages lead to the rest, and are found by their names
            isListed = page != null,
            isOpen = screen === openPage,
            contents = screen.getSearchedPreferences(),
        )
    }
    val pagesWithoutSettings = listed.filter { it.screen !is SearchableSettings }.map { page ->
        SettingsPage(
            title = stringResource(page.titleRes),
            summary = page.summaryRes?.let { stringResource(it) },
            route = page.screen,
            isListed = true,
            isOpen = false,
            contents = emptyList(),
        )
    }
    // The sidebar keeps the switches in the menu at its foot, and a narrower window on the More page
    val menu = stringResource(
        if (currentWindowLayout().usesSidebar) MR.strings.action_menu else MR.strings.label_more,
    )
    return SettingsIndex(
        menuSwitches = listOf(
            MenuSwitch(
                SettingsSearchResult.MenuSwitch(
                    title = stringResource(MR.strings.pref_incognito_mode),
                    place = menu,
                    preference = graph.incognitoPreferences.incognitoMode,
                ),
                summary = stringResource(MR.strings.pref_incognito_mode_summary),
            ),
            MenuSwitch(
                SettingsSearchResult.MenuSwitch(
                    title = stringResource(MR.strings.label_downloaded_only),
                    place = menu,
                    preference = graph.libraryPreferences.downloadedOnly,
                ),
                summary = stringResource(MR.strings.downloaded_only_summary),
            ),
        ),
        pages = pages + pagesWithoutSettings,
        otherPagesTitle = stringResource(MR.strings.settings_search_other_pages),
        words = SETTINGS_SEARCH_WORDS.entries.associate { (title, words) ->
            stringResource(title) to stringResource(words)
        },
    )
}

private fun getLocalizedBreadcrumb(path: String, node: String?, isLtr: Boolean): String {
    return if (node == null) {
        path
    } else {
        if (isLtr) {
            // This locale reads left to right.
            "$path > $node"
        } else {
            // This locale reads right to left.
            "$node < $path"
        }
    }
}

private data class SettingsIndex(
    val menuSwitches: List<MenuSwitch>,
    val pages: List<SettingsPage>,
    /** Heads the results of the other pages in a search from a settings page. */
    val otherPagesTitle: String,
    /** Everyday words by the title of the page or setting they lead to. */
    val words: Map<String, String>,
)

private data class MenuSwitch(val result: SettingsSearchResult.MenuSwitch, val summary: String)

/**
 * @param isListed whether the settings list shows the page, which the search then finds as a whole too.
 * @param isOpen whether the page is the one searched from.
 */
private data class SettingsPage(
    val title: String,
    val summary: String?,
    val route: VoyagerScreen,
    val isListed: Boolean,
    val isOpen: Boolean,
    val contents: List<Preference>,
)

/**
 * A result with the texts a search finds it by: its [title], its explanation, choices and everyday words as [details],
 * and the names of the page and group it is in as [place].
 */
private class SearchCandidate(
    val result: SettingsSearchResult,
    private val title: SearchedText,
    private val details: SearchedText,
    private val place: SearchedText,
) {
    /**
     * How well all of [words] fit, 0 being the best; null when one is missing. Words found in the title fit better than
     * those found elsewhere. [place] only narrows a search down: alone, a page's name would find all that is on it.
     */
    fun rank(words: List<String>, allowTypos: Boolean): Int? {
        var rank = 0
        var isFoundByItself = false
        for (word in words) {
            val inTitle = title.match(word, allowTypos)
            val inItself = inTitle ?: details.match(word, allowTypos)
            val match = inItself ?: place.match(word, allowTypos) ?: return null
            if (inItself != null) isFoundByItself = true
            rank += match.ordinal
            if (inTitle == null) rank += WordMatch.entries.size
        }
        return rank.takeIf { isFoundByItself }
    }
}

private data class SettingsSearchGroup(val title: String?, val results: List<SettingsSearchResult>)

private sealed interface SettingsSearchResult {
    val title: String

    /** Says where it is, or for a page what is on it. */
    val place: String?

    /** A settings page, or a [row] or group on one; [group] is the one a row is in. */
    data class OnPage(
        val route: VoyagerScreen,
        override val title: String,
        override val place: String?,
        val row: String? = null,
        val group: String? = null,
        /** The setting the row or group edits, whose sync mark the result shows. */
        val setting: PreferenceData<*>? = null,
    ) : SettingsSearchResult

    /** A switch of the app's menu, which has no page to open. */
    data class MenuSwitch(
        override val title: String,
        override val place: String,
        val preference: PreferenceData<Boolean>,
    ) : SettingsSearchResult
}
