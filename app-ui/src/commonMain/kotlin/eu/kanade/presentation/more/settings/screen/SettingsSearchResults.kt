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
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.sync.ui.choice.WhatSyncsScreen
import app.katari.ui.di.AppUiGraph
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import kotlinx.coroutines.flow.collectLatest
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen
import tachiyomi.core.common.preference.Preference as PreferenceData

/**
 * The settings that match [searchKey], in place of the settings list's groups while something is typed in the field
 * heading it: pages, settings, and the menu's switches, which can be used right here. Each says where it is; those whose
 * name matches come first. [onItemClick] opens the result's page.
 */
@Composable
internal fun SettingsSearchResults(
    searchKey: () -> String,
    contentPadding: PaddingValues,
    onItemClick: (SettingsSearchResult.OnPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    // Scrolling the results puts the keyboard away, so it doesn't cover them
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) focusManager.clearFocus()
    }
    val graph = LocalAppUiGraph.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr

    val index = getIndex(graph)
    // The query is read here rather than in composition, so typing doesn't rebuild the index on every key
    val result by produceState<List<SettingsSearchResult>?>(initialValue = null, index) {
        snapshotFlow(searchKey).collectLatest { searchKey ->
            value = if (searchKey.isEmpty()) null else search(index, searchKey, isLtr)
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
                    rowGroupItems(items = it) { item ->
                        when (item) {
                            is SettingsSearchResult.OnPage -> SettingsRow(
                                title = item.title,
                                subtitle = item.place,
                                subtitleMaxLines = 1,
                                setting = item.setting,
                                onClick = { onItemClick(item) },
                            )
                            is SettingsSearchResult.MenuSwitch -> {
                                val checked by item.preference.collectAsState()
                                SwitchPreferenceWidget(
                                    title = item.title,
                                    subtitle = item.place,
                                    checked = checked,
                                    onCheckedChanged = item.preference::set,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun search(index: SettingsIndex, searchKey: String, isLtr: Boolean): List<SettingsSearchResult> {
    val named = mutableListOf<SettingsSearchResult>()
    val others = mutableListOf<SettingsSearchResult>()

    fun String.matches() = contains(searchKey, ignoreCase = true)

    /** Adds [result] when its title, or else its everyday words or one of its [details], match. */
    fun add(result: SettingsSearchResult, details: List<String> = emptyList()) {
        if (result.title.matches()) {
            named += result
        } else if ((details + listOfNotNull(index.words[result.title])).any(String::matches)) {
            others += result
        }
    }

    for (switch in index.menuSwitches) {
        add(switch.result, listOf(switch.summary))
    }
    for (page in index.pages) {
        fun setting(preference: Preference, group: String?) = SettingsSearchResult.OnPage(
            route = page.route,
            title = preference.title,
            place = getLocalizedBreadcrumb(path = page.title, node = group, isLtr = isLtr),
            row = preference.title,
            setting = preference.storedPreference,
        )

        if (page.isListed) {
            val result = SettingsSearchResult.OnPage(page.route, page.title, place = page.summary)
            add(result, listOfNotNull(page.summary))
        }
        // Only search from visible prefs and one with valid title
        for (preference in page.contents.filter { it.visible && it.title.isNotBlank() }) {
            when (preference) {
                is Preference.PreferenceGroup -> {
                    // A matching heading leads to the group itself, not to one of its items
                    add(setting(preference, group = null))
                    // An item that fills its group has the group's name, which is found already
                    preference.preferenceItems
                        .filter { it.isSearched() && it.title != preference.title }
                        .forEach { add(setting(it, group = preference.title), it.searchedDetails()) }
                }
                is Preference.PreferenceItem<*, *> -> if (preference.isSearched()) {
                    add(setting(preference, group = null), preference.searchedDetails())
                }
            }
        }
    }
    return named + others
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
private fun getIndex(graph: AppUiGraph): SettingsIndex {
    // Remembered: new screens on every pass would make each pass's results differ from the last and restart the search
    val screens = remember(graph) { settingsScreens(graph) + WhatSyncsScreen() }
    val listed = remember(graph) { listedSettingsPages(graph) }
    val pages = screens.map { screen ->
        val page = listed.find { it.screen::class == screen::class }
        SettingsPage(
            title = stringResource(screen.getTitleRes()),
            summary = page?.summaryRes?.let { stringResource(it) },
            route = screen,
            // Rows of other pages lead to the rest, and are found by their names
            isListed = page != null,
            contents = screen.getSearchedPreferences(),
        )
    }
    val pagesWithoutSettings = listed.filter { it.screen !is SearchableSettings }.map { page ->
        SettingsPage(
            title = stringResource(page.titleRes),
            summary = page.summaryRes?.let { stringResource(it) },
            route = page.screen,
            isListed = true,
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
    /** Everyday words by the title of the page or setting they lead to. */
    val words: Map<String, String>,
)

private data class MenuSwitch(val result: SettingsSearchResult.MenuSwitch, val summary: String)

/** @param isListed whether the settings list shows the page, which the search then finds as a whole too. */
private data class SettingsPage(
    val title: String,
    val summary: String?,
    val route: VoyagerScreen,
    val isListed: Boolean,
    val contents: List<Preference>,
)

internal sealed interface SettingsSearchResult {
    val title: String

    /** Says where it is, or for a page what is on it. */
    val place: String?

    /** A settings page, or a [row] or group on one. */
    data class OnPage(
        val route: VoyagerScreen,
        override val title: String,
        override val place: String?,
        val row: String? = null,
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
