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
import app.katari.sync.ui.choice.WhatSyncsScreen
import app.katari.ui.di.AppUiGraph
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.more.settings.Preference
import kotlinx.coroutines.flow.collectLatest
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen
import tachiyomi.core.common.preference.Preference as PreferenceData

/**
 * The settings that match [searchKey], in place of the settings list's groups while something is typed in the field
 * heading it: up to ten, each with the page and group it is on and its sync mark. [onItemClick] opens the result's page.
 */
@Composable
internal fun SettingsSearchResults(
    searchKey: () -> String,
    contentPadding: PaddingValues,
    onItemClick: (SettingsSearchResult) -> Unit,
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
    updateTransition(targetState = result, label = "results").Crossfade(contentKey = { it?.isEmpty() }) {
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
                        SettingsRow(
                            title = item.title,
                            subtitle = item.breadcrumbs,
                            subtitleMaxLines = 1,
                            setting = item.setting,
                            onClick = { onItemClick(item) },
                        )
                    }
                }
            }
        }
    }
}

private fun search(index: List<SettingsData>, searchKey: String, isLtr: Boolean): List<SettingsSearchResult> {
    return index.asSequence()
        .flatMap { settingsData ->
            fun result(
                title: String,
                categoryTitle: String?,
                setting: PreferenceData<*>? = null,
            ) = SettingsSearchResult(
                route = settingsData.route,
                title = title,
                breadcrumbs = getLocalizedBreadcrumb(
                    path = settingsData.title,
                    node = categoryTitle,
                    isLtr = isLtr,
                ),
                highlightKey = title,
                setting = setting,
            )

            fun Preference.PreferenceItem<*, *>.matches(): Boolean {
                // Don't show info preference
                if (this is Preference.PreferenceItem.InfoPreference) return false
                val inTitle = title.contains(searchKey, true)
                val inSummary = subtitle?.contains(searchKey, true) ?: false
                return inTitle || inSummary
            }

            settingsData.contents.asSequence()
                // Only search from visible prefs and one with valid title
                .filter { it.visible && it.title.isNotBlank() }
                .flatMap { p ->
                    when (p) {
                        is Preference.PreferenceGroup -> {
                            // A matching heading leads to the group itself, not to one of its items
                            val heading = if (p.title.contains(searchKey, true)) {
                                sequenceOf(result(p.title, null, p.storedPreference))
                            } else {
                                emptySequence()
                            }
                            val items = p.preferenceItems.asSequence()
                                .filter { it.visible && it.title.isNotBlank() && it.matches() }
                                .map { result(it.title, p.title, it.storedPreference) }
                            heading + items
                        }
                        is Preference.PreferenceItem<*, *> -> {
                            if (p.matches()) sequenceOf(result(p.title, null, p.storedPreference)) else emptySequence()
                        }
                    }
                }
        }
        .take(10) // Just take top 10 result for quicker result
        .toList()
}

@Composable
@NonRestartableComposable
private fun getIndex(graph: AppUiGraph): List<SettingsData> {
    // Remembered: new screens on every pass would make each pass's results differ from the last and restart the search
    val screens = remember(graph) { settingsScreens(graph) + WhatSyncsScreen() }
    return screens.map { screen ->
        SettingsData(
            title = stringResource(screen.getTitleRes()),
            route = screen,
            contents = screen.getSearchedPreferences(),
        )
    }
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

private data class SettingsData(
    val title: String,
    val route: VoyagerScreen,
    val contents: List<Preference>,
)

internal data class SettingsSearchResult(
    val route: VoyagerScreen,
    val title: String,
    val breadcrumbs: String,
    val highlightKey: String,
    /** The setting the result's row or group edits, whose sync mark the result shows. */
    val setting: PreferenceData<*>?,
)
