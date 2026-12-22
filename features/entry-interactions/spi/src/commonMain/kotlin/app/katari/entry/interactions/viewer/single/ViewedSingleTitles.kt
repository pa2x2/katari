package app.katari.entry.interactions.viewer.single

import app.katari.entry.interactions.child.EntryRelatedEntriesFeature
import app.katari.entry.interactions.library.membership.EntryLibraryMembershipFeature
import app.katari.entry.interactions.presentation.EntryTypePresentationFeature
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.IsSingleTitle

/** Makes the [ViewedSingleTitle] of each reader or player session. */
@Inject
class ViewedSingleTitles(
    private val getEntry: GetEntry,
    private val isSingleTitle: IsSingleTitle,
    private val libraryMembership: EntryLibraryMembershipFeature,
    private val relatedEntries: EntryRelatedEntriesFeature,
    private val typePresentation: EntryTypePresentationFeature,
) {
    fun start(scope: CoroutineScope): ViewedSingleTitle =
        ViewedSingleTitle(getEntry, isSingleTitle, libraryMembership, relatedEntries, typePresentation, scope)
}
