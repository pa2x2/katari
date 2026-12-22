package eu.kanade.tachiyomi.ui.entry.mainaction

import eu.kanade.tachiyomi.ui.entry.EntryViewModel
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList

/** What the floating main button of an entry's page does: opens its content, or fixes what keeps it from opening. */
enum class EntryMainAction {
    Start,
    Resume,

    /** Opens a finished single title from its beginning; a finished series has nothing left to continue with. */
    Again,
    SignIn,
    Retry,
    InstallExtension,
}

/**
 * The main button's action, null while there is nothing for it to do or that isn't known yet. A problem with the
 * source takes the button only when the chapter it would open needs the source, so a downloaded one still opens.
 *
 * @param installsExtensions whether this app can offer to install the extension of a missing source.
 */
fun EntryViewModel.State.Success.mainAction(installsExtensions: Boolean): EntryMainAction? {
    val sourceIsMissing = isSourceMissing && !isMultiSource
    if (chapters.isEmpty()) {
        return when {
            sourceIsMissing -> EntryMainAction.InstallExtension.takeIf { installsExtensions }
            isRefreshingData -> EntryMainAction.Start.takeIf { isSingleTitle }
            else -> refreshFailures[entry.id]?.let { failure ->
                if (failure.signIn != null) EntryMainAction.SignIn else EntryMainAction.Retry
            }
        }
    }
    // Shown once progress is known, so it doesn't offer to start what is already being read
    if (!childProgressLoaded || (!isSingleTitle && !hasUnreadChapters)) return null
    val target = mainActionTarget
    if (target != null && !target.isDownloaded) {
        if (sourceIsMissing && installsExtensions) return EntryMainAction.InstallExtension
        if (refreshFailures[target.chapter.entryId]?.signIn != null) return EntryMainAction.SignIn
    }
    return when {
        onlyChapter?.chapter?.read == true -> EntryMainAction.Again
        hasStartedReading -> EntryMainAction.Resume
        else -> EntryMainAction.Start
    }
}

/** The member whose sign-in [EntryMainAction.SignIn] opens. */
val EntryViewModel.State.Success.mainActionMemberId: Long
    get() = mainActionTarget?.chapter?.entryId ?: entry.id

private val EntryViewModel.State.Success.mainActionTarget: EntryChapterList.Item?
    get() = onlyChapter ?: continueTarget
