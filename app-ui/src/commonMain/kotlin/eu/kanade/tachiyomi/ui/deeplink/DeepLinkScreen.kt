package eu.kanade.tachiyomi.ui.deeplink

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.deeplink.DeepLinkViewModel.State
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.entry.open.rememberEntryOpener
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Gives way to what the link [query] opens, asking which source to use when several could open it. Says so when none
 * could, or gives way to a search when [query] isn't a web address. [extensionFilter] is the package of the only extension to ask.
 */
class DeepLinkScreen(
    val query: String = "",
    private val extensionFilter: String? = null,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = assistedMetroViewModel<DeepLinkViewModel, DeepLinkViewModel.Factory> {
            create(query = query, extensionFilter = extensionFilter)
        }
        val state by viewModel.state.collectAsState()
        val search = { navigator.replace(GlobalSearchScreen(query, extensionFilter)) }
        val returnsToSources = (state as? State.NotOpened)?.hasOtherSources == true

        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = returnsToSources,
            onBackCompleted = viewModel::showSources,
        )
        Scaffold(
            topBar = {
                AppBar(
                    title = when (val shown = state) {
                        is State.Choosing -> stringResource(MR.strings.select_source)
                        is State.NotOpened -> shown.source.name
                        is State.NoSource -> shown.site ?: stringResource(MR.strings.action_search_hint)
                        else -> stringResource(MR.strings.action_search_hint)
                    },
                    subtitle = query,
                    navigateUp = { if (returnsToSources) viewModel.showSources() else navigator.pop() },
                )
            },
        ) { contentPadding ->
            when (val shown = state) {
                State.Loading -> LoadingScreen(Modifier.padding(contentPadding))
                is State.NoSource -> if (shown.site == null) {
                    LaunchedEffect(Unit) { search() }
                } else {
                    NoSourceForSite(
                        site = shown.site,
                        onSearchAllSources = {
                            navigator.replace(GlobalSearchScreen(query, asksEverySource = true))
                        },
                        modifier = Modifier.padding(contentPadding),
                    )
                }
                is State.SeveralFound -> LaunchedEffect(shown) {
                    navigator.replace(CatalogScreen(shown.source.id, query))
                }
                is State.Choosing -> LinkSourceList(shown.sources, contentPadding, onClick = viewModel::open)
                is State.NotOpened -> LinkNotOpened(
                    source = shown.source,
                    cause = shown.cause,
                    onRetry = { viewModel.open(shown.source) },
                    onSearch = search,
                    modifier = Modifier.padding(contentPadding),
                )
                is State.Result -> {
                    LoadingScreen(Modifier.padding(contentPadding))
                    OpenResult(shown, viewModel)
                }
            }
        }
    }

    @Composable
    private fun OpenResult(result: State.Result, viewModel: DeepLinkViewModel) {
        val context = currentPlatformContext()
        val navigator = LocalNavigator.currentOrThrow
        val opener = rememberEntryOpener()
        LaunchedEffect(result) {
            val entry = result.entry
            val chapterId = result.chapterId
            if (chapterId == null) {
                opener.open(entry, fromSource = true, replacesScreen = true)
            } else if (!viewModel.canOpen(entry)) {
                navigator.replace(EntryScreen(entryId = entry.id, fromSource = true))
            } else {
                val chapter = viewModel.getChapter(chapterId)
                navigator.pop()
                if (chapter != null) viewModel.open(context, entry, chapter)
            }
        }
    }
}
