package eu.kanade.tachiyomi.ui.entry.related

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.coverlayout.collectSourceLayout
import app.katari.entry.interactions.child.EntryRelatedEntryGroup
import app.katari.presentation.kit.feedback.ProblemAction
import eu.kanade.presentation.browse.components.CatalogCoverMarks
import eu.kanade.presentation.browse.components.catalogShowsTypeBadge
import eu.kanade.presentation.util.rememberSourceErrorPresentation
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.supportedEntryTypes
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.model.CoverSize

/** Why related entries didn't load, and what leads to what their source needs of the person first. */
class RelatedEntriesProblem(val message: String, val fix: ProblemAction?)

/** Related entries laid out in a page of their title, rather than in the sheet a series opens ([RelatedEntriesDialog]). */
@Immutable
class RelatedEntriesUi(
    val state: RelatedEntriesViewModel.State,
    val coverSize: CoverSize,
    val marks: CatalogCoverMarks,
    val entryState: @Composable (Entry) -> State<Entry>,
    val problem: RelatedEntriesProblem?,
    val onEntryClick: (Entry) -> Unit,
    val onRetry: () -> Unit,
) {
    val success: RelatedEntriesViewModel.State.Success?
        get() = state as? RelatedEntriesViewModel.State.Success

    /** False once the source turned out to know none. */
    val hasContent: Boolean
        get() = state !is RelatedEntriesViewModel.State.Unavailable && success?.groups?.isEmpty() != true
}

/** Loads [viewModel]'s entries as soon as the page [isReady] to, since some sources tell them from a title's details. */
@Composable
internal fun relatedEntriesUi(
    viewModel: RelatedEntriesViewModel,
    source: UnifiedSource?,
    sourceId: Long,
    isReady: Boolean,
    onEntryClick: (Entry) -> Unit,
): RelatedEntriesUi {
    LaunchedEffect(viewModel, isReady) { if (isReady) viewModel.load() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val layout by collectSourceLayout(viewModel.sourcePreferences, sourceId)
    val errors = rememberSourceErrorPresentation(sourceId, onFixed = viewModel::retry)
    val showsTypeBadge = catalogShowsTypeBadge(source?.supportedEntryTypes(), viewModel.typeBadges)
    return RelatedEntriesUi(
        state = state,
        coverSize = layout.coverSize,
        marks = remember(state, showsTypeBadge) {
            val groups = (state as? RelatedEntriesViewModel.State.Success)?.groups.orEmpty()
            CatalogCoverMarks.of(groups.flatMap(EntryRelatedEntryGroup::entries), showsTypeBadge)
        },
        entryState = { viewModel.getEntryState(it) },
        problem = (state as? RelatedEntriesViewModel.State.Error)?.let {
            RelatedEntriesProblem(errors.message(it.throwable), errors.fixAction(it.throwable))
        },
        onEntryClick = onEntryClick,
        onRetry = viewModel::retry,
    )
}
