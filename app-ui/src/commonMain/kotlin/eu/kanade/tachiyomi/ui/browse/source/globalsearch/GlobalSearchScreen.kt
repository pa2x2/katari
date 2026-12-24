package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.feedback.LoadingScreen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.core.util.ifCatalogSourcesLoaded
import eu.kanade.presentation.browse.GlobalSearchScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogScreen
import eu.kanade.tachiyomi.ui.deeplink.isWebAddress
import eu.kanade.tachiyomi.ui.deeplink.searchScreen
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpener
import kotlinx.coroutines.launch

/**
 * [entryType] is the type of the entry the search starts from; the search starts narrowed to the sources offering it.
 * With [asksEverySource] it starts in every source rather than the pinned ones.
 */
class GlobalSearchScreen(
    val searchQuery: String = "",
    private val extensionFilter: String? = null,
    private val entryType: EntryType? = null,
    private val asksEverySource: Boolean = false,
) : Screen() {

    @Composable
    override fun Content() {
        if (!ifCatalogSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val navigator = LocalNavigator.currentOrThrow
        val opener = rememberEntryOpener()
        val scope = rememberCoroutineScope()

        // What was last typed and where it was searched, to search again when the system restores the page after ending
        // the app
        var typed by rememberSaveable { mutableStateOf(searchQuery) }
        var everySource by rememberSaveable { mutableStateOf(asksEverySource) }
        val viewModel = assistedMetroViewModel<GlobalSearchViewModel, GlobalSearchViewModel.Factory> {
            create(
                initialQuery = typed,
                initialExtensionFilter = extensionFilter,
                entryType = entryType,
                asksEverySource = everySource,
            )
        }
        val state by viewModel.state.collectAsState()
        LaunchedEffect(state.searchQuery) { typed = state.searchQuery.orEmpty() }
        LaunchedEffect(state.sourceFilter) { everySource = state.sourceFilter == SourceFilter.All }
        var showSingleLoadingScreen by remember {
            mutableStateOf(searchQuery.isNotEmpty() && !extensionFilter.isNullOrEmpty() && state.total == 1)
        }

        if (showSingleLoadingScreen) {
            LoadingScreen()

            LaunchedEffect(state.items) {
                when (val result = state.items.values.singleOrNull()) {
                    GlobalSearchItemResult.Loading -> return@LaunchedEffect
                    is GlobalSearchItemResult.Success -> {
                        val item = result.result.singleOrNull()
                        if (item != null) {
                            opener.open(item.entry, fromSource = true, replacesScreen = true)
                        } else {
                            showSingleLoadingScreen = false
                        }
                    }
                    else -> showSingleLoadingScreen = false
                }
            }
        } else {
            GlobalSearchScreen(
                state = state,
                navigateUp = navigator::pop,
                onChangeSearchQuery = viewModel::updateSearchQuery,
                coverSize = viewModel.coverSize,
                typeBadges = viewModel.typeBadges,
                onSearch = { query ->
                    if (isWebAddress(query)) {
                        navigator.replace(searchScreen(query))
                    } else {
                        viewModel.search()
                    }
                },
                getItem = { viewModel.getItem(it) },
                onRetry = viewModel::retry,
                onChangeSearchFilter = viewModel::setSourceFilter,
                onToggleResults = viewModel::toggleFilterResults,
                onToggleOnlyEntryType = viewModel::toggleOnlyEntryType,
                onClickSource = {
                    navigator.push(CatalogScreen(it.id, state.searchQuery))
                },
                onClickItem = { item ->
                    opener.open(item.entry, fromSource = true)
                },
                onLongClickItem = { item ->
                    navigator.push(EntryScreen(item.id, fromSource = true))
                },
            )
        }
    }
}
