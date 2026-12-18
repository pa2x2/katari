package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.SnackbarResult
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Says what the feed [timelineModel] runs did by itself or found, each in a message of its own. */
@Composable
internal fun FeedTimelineMessages(timelineModel: FeedViewModel<*>, snackbarHostState: SnackbarHostState) {
    val noNewItems = stringResource(MR.strings.browse_feed_no_new_items)
    val movedElsewhere = stringResource(MR.strings.browse_feed_moved_elsewhere)
    val undo = stringResource(MR.strings.action_undo)
    val placeNotFound = stringResource(MR.strings.browse_feed_place_elsewhere_not_found)
    LaunchedEffect(timelineModel) {
        timelineModel.events.collect { event ->
            // A message waits for the one before it to go, which mustn't hold up the events after it
            launch {
                when (event) {
                    FeedViewModel.Event.NoNewItems -> snackbarHostState.showSnackbar(noNewItems)
                    is FeedViewModel.Event.MovedToPlaceElsewhere -> {
                        val previous = event.previous
                        val result = snackbarHostState.showSnackbar(
                            message = movedElsewhere,
                            actionLabel = undo.takeIf { previous != null },
                        )
                        if (result == SnackbarResult.ActionPerformed && previous != null) {
                            timelineModel.returnTo(previous)
                        }
                    }
                    FeedViewModel.Event.PlaceElsewhereNotFound -> snackbarHostState.showSnackbar(placeNotFound)
                }
            }
        }
    }
}
