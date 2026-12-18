package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.SnackbarResult
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.i18n.platform.stringResource as contextStringResource

/**
 * Presents one-off catalogue events that need the user's attention. A feed the person added is handed to [onFeedAdded]
 * where the screen shows it elsewhere; without it a message says it was added.
 */
@Composable
fun CatalogScreenEventsEffect(
    viewModel: CatalogViewModel,
    snackbarHostState: SnackbarHostState,
    onFeedAdded: ((feedId: String) -> Unit)? = null,
) {
    val keptChangesMessage = stringResource(MR.strings.browse_search_kept_filter_changes)
    val reviewLabel = stringResource(MR.strings.action_review)
    val context = currentPlatformContext()
    val feedAddedMessage = stringResource(MR.strings.browse_feed_added_message)
    val feedAdded by rememberUpdatedState(onFeedAdded)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                CatalogViewModel.Event.SearchKeptUnappliedFilters -> {
                    val result = snackbarHostState.showSnackbar(
                        message = keptChangesMessage,
                        actionLabel = reviewLabel,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.openFilterSheet()
                }
                is CatalogViewModel.Event.LockedInMerge -> snackbarHostState.showSnackbar(
                    context.contextStringResource(
                        MR.strings.merge_locked_member_removal,
                        event.memberTitle,
                        event.mergedEntryTitle,
                    ),
                )
                is CatalogViewModel.Event.FeedAdded -> {
                    val onAdded = feedAdded
                    if (onAdded != null) {
                        onAdded(event.feedId)
                    } else {
                        snackbarHostState.showSnackbar(feedAddedMessage)
                    }
                }
            }
        }
    }
}
