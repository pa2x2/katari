package eu.kanade.tachiyomi.ui.browse.extension.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.domain.source.model.CATALOGUE_POPULAR_QUERY
import eu.kanade.presentation.browse.ExtensionDetailsScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogScreen
import eu.kanade.tachiyomi.ui.browse.extension.uninstall.ExtensionUninstallDialog
import eu.kanade.tachiyomi.ui.main.destination.searchLibrary
import kotlinx.coroutines.launch
import tachiyomi.i18n.*

data class ExtensionDetailsScreen(
    private val pkgName: String,
) : Screen() {

    @Composable
    override fun Content() {
        val viewModel = assistedMetroViewModel<ExtensionDetailsViewModel, ExtensionDetailsViewModel.Factory> {
            create(pkgName = pkgName)
        }
        val state by viewModel.state.collectAsStateWithLifecycle()

        val navigator = LocalNavigator.currentOrThrow
        val graph = LocalAppUiGraph.current
        val sourcePreferencesDestination = remember { graph.sourcePreferencesDestination }
        val messages = rememberScreenMessages()
        val scope = rememberCoroutineScope()

        when (val state = state) {
            ExtensionDetailsState.Loading -> LoadingScreen()
            ExtensionDetailsState.Uninstalled -> {
                LaunchedEffect(Unit) { navigator.pop() }
                EmptyScreen(MR.strings.empty_screen)
            }
            is ExtensionDetailsState.Success -> {
                ExtensionDetailsScreen(
                    navigateUp = navigator::pop,
                    state = state,
                    onClickSourcePreferences = { navigator.push(sourcePreferencesDestination.screen(it)) },
                    onClickEnableAll = { viewModel.toggleSources(true) },
                    onClickDisableAll = { viewModel.toggleSources(false) },
                    onClickClearCookies = viewModel::clearCookies,
                    onClickClearData = { viewModel.clearData { messages.show(MR.strings.extension_data_cleared) } },
                    onClickUninstall = viewModel::uninstallExtension,
                    onShowTitles = { query -> scope.launch { navigator.searchLibrary(query) } },
                    onOpenSource = { navigator.push(CatalogScreen(it, CATALOGUE_POPULAR_QUERY)) },
                    onToggleSource = viewModel::toggleSource,
                    onClickUseForSource = viewModel::useForSource,
                    onClickIncognito = viewModel::toggleIncognito,
                )
                val uninstallQuestion by viewModel.uninstallQuestion.collectAsStateWithLifecycle()
                uninstallQuestion?.let { question ->
                    ExtensionUninstallDialog(
                        question = question,
                        onUninstall = { viewModel.uninstallExtension(question, everywhere = it) },
                        onDismissRequest = viewModel::dismissUninstall,
                    )
                }
            }
        }
    }
}
