package app.katari.entry.interactions.viewer.single

import app.katari.entry.interactions.library.membership.EntryLibraryMembershipFeature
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
) {
    fun start(scope: CoroutineScope): ViewedSingleTitle =
        ViewedSingleTitle(getEntry, isSingleTitle, libraryMembership, scope)
}
