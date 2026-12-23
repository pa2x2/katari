package eu.kanade.tachiyomi.ui.browse.migration.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.migration.EntryMigrationSubject
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.sourcemigration.dialog.MigrateEntryDialog
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.browse.MigrateSearchScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchItemResult
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchViewModel
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import kotlinx.coroutines.launch
import tachiyomi.i18n.*

class MigrateSearchScreen(
    private val subject: EntryMigrationSubject,
    /** The sources to search, in order; null for the ones chosen for moving series. */
    private val sourceIds: List<Long>? = null,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val messages = rememberScreenMessages()
        val scope = rememberCoroutineScope()
        val viewModel = assistedMetroViewModel<MigrateSearchViewModel, MigrateSearchViewModel.Factory> {
            create(subject = subject, sourceIds = sourceIds)
        }
        val state by viewModel.state.collectAsState()

        MigrateSearchScreen(
            state = state,
            fromSourceId = state.from?.source,
            navigateUp = navigator::pop,
            onChangeSearchQuery = viewModel::updateSearchQuery,
            coverSize = viewModel.coverSize,
            typeBadges = viewModel.typeBadges,
            onSearch = { viewModel.search() },
            onRetry = viewModel::retry,
            getEntryState = { viewModel.getEntryState(it) },
            onChangeSearchFilter = viewModel::setSourceFilter,
            onToggleResults = viewModel::toggleFilterResults,
            onClickSource = {
                val query = (state.items[it] as? SearchItemResult.Success)?.query ?: state.searchQuery
                navigator.push(MigrateSourceSearchScreen(state.from!!, it.id, query))
            },
            onClickItem = { target ->
                scope.launch {
                    if (!viewModel.acceptsTarget(target)) {
                        messages.show(MR.strings.internal_error)
                        return@launch
                    }
                    if (!navigator.returnMatch(current = subject.entryId, target = target.id)) {
                        viewModel.setMigrateDialog(subject.entryId, target)
                    }
                }
            },
            onLongClickItem = {
                navigator.push(EntryScreen(it.id, fromSource = true))
            },
        )

        when (val dialog = state.dialog) {
            is SearchViewModel.Dialog.Migrate -> {
                MigrateEntryDialog(
                    current = dialog.current,
                    target = dialog.target,
                    // Initiated from the context of [dialog.current] so we show [dialog.target].
                    onClickTitle = {
                        navigator.push(EntryScreen(dialog.target.id, fromSource = true))
                    },
                    onDismissRequest = { viewModel.clearDialog() },
                    onComplete = {
                        if (navigator.lastItem is EntryScreen) {
                            val lastItem = navigator.lastItem
                            navigator.popUntil { navigator.items.contains(lastItem) }
                            navigator.push(EntryScreen(dialog.target.id))
                        } else {
                            navigator.replace(EntryScreen(dialog.target.id))
                        }
                    },
                )
            }
            else -> {}
        }
    }
}
