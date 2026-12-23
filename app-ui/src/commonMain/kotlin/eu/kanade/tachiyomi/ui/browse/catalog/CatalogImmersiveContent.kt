package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemContent
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import eu.kanade.presentation.browse.immersive.EntryImmersivePositionState
import eu.kanade.presentation.util.rememberSourceErrorPresentation
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveContent
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveItem
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveItemKey
import eu.kanade.tachiyomi.ui.browse.immersive.EntryImmersiveViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.model.CatalogListItem
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun CatalogImmersiveContent(
    catalogList: LazyPagingItems<StateFlow<CatalogListItem?>>,
    immersiveModel: EntryImmersiveViewModel,
    sourceId: Long,
    sourceName: String,
    snackbarHostState: SnackbarHostState,
    onExitImmersive: () -> Unit,
    onEntryClick: (Entry) -> Unit,
    onLibraryAction: (Entry) -> Unit,
    libraryMenu: @Composable (Entry) -> Unit,
    positionState: EntryImmersivePositionState,
    modifier: Modifier = Modifier,
) {
    val refreshError = catalogList.loadState.refresh as? LoadState.Error
    val appendError = catalogList.loadState.append as? LoadState.Error
    val error = refreshError ?: appendError
    val errors = rememberSourceErrorPresentation(sourceId, onSignedIn = catalogList::refresh)
    val signIn = error?.let { errors.signIn(it.error) }
    val snackbarAction = stringResource(if (signIn != null) MR.strings.action_sign_in else MR.strings.action_retry)

    LaunchedEffect(error) {
        if (catalogList.itemCount == 0 || error == null) return@LaunchedEffect
        val picked = snackbarHostState.showSnackbar(
            message = errors.message(error.error),
            actionLabel = snackbarAction,
            duration = SnackbarDuration.Indefinite,
        )
        if (picked) signIn?.invoke() ?: catalogList.retry()
    }

    if (catalogList.itemCount == 0 && catalogList.loadState.refresh is LoadState.Loading) {
        LoadingScreen(modifier)
        return
    }

    if (catalogList.itemCount == 0) {
        val retry = EmptyScreenAction(MR.strings.action_retry, MaterialSymbols.Rounded.Refresh, catalogList::refresh)
        if (error != null) {
            val actions = listOfNotNull(
                signIn?.let {
                    EmptyScreenAction(MR.strings.action_sign_in, MaterialSymbols.Rounded.AccountCircle, it)
                },
                retry,
            )
            ProblemContent(
                message = errors.message(error.error),
                actions = actions.map { ProblemAction(stringResource(it.stringRes), it.onClick, it.icon) },
                modifier = modifier,
            )
        } else {
            EmptyScreen(
                stringRes = MR.strings.no_results_found,
                modifier = modifier,
                reason = EmptyReason.NoMatch,
                actions = persistentListOf(retry),
            )
        }
        return
    }

    EntryImmersiveContent(
        itemCount = { catalogList.itemCount },
        itemIdentity = { page ->
            val entry = (catalogList.peek(page)?.value as? CatalogListItem.EntryItem)?.entry
            entry?.let { EntryImmersiveItemKey(id = it.id, type = it.type) }
        },
        itemContent = { page -> catalogEntry(catalogList, page)?.let(::EntryImmersiveItem) },
        immersiveModel = immersiveModel,
        contextLabel = sourceName,
        onContextClick = null,
        onExitImmersive = onExitImmersive,
        onEntryClick = onEntryClick,
        onLibraryAction = onLibraryAction,
        libraryMenu = libraryMenu,
        onPagingBlockedChange = {},
        positionState = positionState,
        refreshing = catalogList.loadState.refresh is LoadState.Loading,
        onRefresh = catalogList::refresh,
        modifier = modifier,
    )
}

@Composable
private fun catalogEntry(
    catalogList: LazyPagingItems<StateFlow<CatalogListItem?>>,
    index: Int,
): Entry? {
    val itemFlow = catalogList[index] ?: return null
    val item by itemFlow.collectAsState()
    return (item as? CatalogListItem.EntryItem)?.entry
}
