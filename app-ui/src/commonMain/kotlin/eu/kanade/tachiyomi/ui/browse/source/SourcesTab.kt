package eu.kanade.tachiyomi.ui.browse.source

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.presentation.kit.button.ButtonBadge
import app.katari.presentation.kit.feedback.MessageAction
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.navigation.AppBar
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.source.interactor.SourceListListing
import eu.kanade.domain.source.model.CATALOGUE_LATEST_QUERY
import eu.kanade.domain.source.model.CATALOGUE_POPULAR_QUERY
import eu.kanade.presentation.browse.SourcesFilterSheet
import eu.kanade.presentation.browse.SourcesScreen
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogScreen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun Screen.sourcesTab(showFilters: Boolean, onShowFiltersChange: (Boolean) -> Unit): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val viewModel = metroViewModel<SourcesViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Kept here: echoed back through the view model's flow, the text would arrive late and overwrite newer typing
    var searchQuery by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(searchQuery) { viewModel.search(searchQuery) }

    return TabContent(
        titleRes = MR.strings.label_sources,
        actions = listOf(
            AppBar.Action(
                title = stringResource(MR.strings.action_filter),
                icon = MaterialSymbols.Rounded.FilterList,
                badge = ButtonBadge.Count(1).takeIf { state.contentTypeFilter.isActive },
                onClick = { onShowFiltersChange(true) },
            ),
        ),
        content = { contentPadding, snackbarHostState ->
            val messages = rememberScreenMessages()
            val hasSeveralProfiles by viewModel.hasSeveralProfiles.collectAsStateWithLifecycle()
            val context = currentPlatformContext()
            val scope = rememberCoroutineScope()
            SourcesScreen(
                state = state.listState,
                hasSeveralProfiles = hasSeveralProfiles,
                contentTypeFilter = state.contentTypeFilter,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                contentPadding = contentPadding,
                onClickItem = { source, listing ->
                    navigator.push(CatalogScreen(source.id, listingQuery(listing)))
                },
                onClickPin = viewModel::togglePin,
                onClickDisable = { source ->
                    viewModel.turnOff(source)
                    scope.launch {
                        val hiddenTitles = viewModel.countTitlesHiddenBy(source)
                        messages.show(
                            listOfNotNull(
                                context.stringResource(MR.strings.source_turned_off_named, source.name),
                                context.pluralStringResource(MR.plurals.titles_hidden, hiddenTitles, hiddenTitles)
                                    .takeIf { hiddenTitles > 0 },
                            ).joinToLine(),
                            action = MessageAction(context.stringResource(MR.strings.action_undo)) {
                                viewModel.turnOn(source)
                            },
                        )
                    }
                },
                onTurnOn = viewModel::turnOn,
                onOpenFilter = { onShowFiltersChange(true) },
            )

            if (showFilters) {
                SourcesFilterSheet(
                    state = state.filter,
                    onDismissRequest = { onShowFiltersChange(false) },
                    onClickLanguage = viewModel::toggleLanguage,
                    onClickSource = viewModel::toggleSource,
                    onShowAllContentTypes = viewModel::showAllContentTypes,
                    onToggleContentType = viewModel::toggleContentType,
                    onToggleUnspecifiedContentType = viewModel::toggleUnspecifiedContentType,
                )
            }

            val internalErrString = stringResource(MR.strings.internal_error)
            LaunchedEffect(Unit) {
                viewModel.events.collectLatest { event ->
                    when (event) {
                        SourcesViewModel.Event.FailedFetchingSources -> {
                            launch { snackbarHostState.showSnackbar(internalErrString) }
                        }
                    }
                }
            }
        },
    )
}

private fun listingQuery(listing: SourceListListing): String? {
    return when (listing) {
        SourceListListing.Popular -> CATALOGUE_POPULAR_QUERY
        SourceListListing.Latest -> CATALOGUE_LATEST_QUERY
    }
}
