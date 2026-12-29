package eu.kanade.tachiyomi.ui.entry.mainaction

import eu.kanade.tachiyomi.extension.missing.MissingSourceCause
import eu.kanade.tachiyomi.ui.entry.EntryViewModel
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import tachiyomi.domain.entry.model.isLockedAt
import tachiyomi.domain.source.service.SourceFix

/** What the floating main button of an entry's page does: opens its content, or fixes what keeps it from opening. */
enum class EntryMainAction {
    Start,
    Resume,

    /** Opens a finished single title from its beginning; a finished series has nothing left to continue with. */
    Again,
    SignIn,

    /** Opens the settings the source needs before it answers. */
    SourceSettings,
    Retry,
    InstallExtension,
    TrustExtension,

    /** Says why the installed extension of a missing source doesn't run. */
    ExplainNotLoaded,

    /** Opens a locked single title's page at its source, to unlock it there. */
    OpenInWebView,
    ;

    /** Whether it opens the entry's content, rather than fix what keeps it from opening. */
    val opensContent: Boolean
        get() = this == Start || this == Resume || this == Again
}

/**
 * The main button's action, null while there is nothing for it to do or that isn't known yet. A problem with the
 * source takes the button only when the chapter it would open needs the source, so a downloaded one still opens.
 *
 * @param missingSourceAction what to do about the source of [mainActionMemberId] if it's missing; null where the app can
 * do nothing, and until the cause is known.
 * @param opensWebView whether this app has a web view to open a title's page at its source in.
 */
fun EntryViewModel.State.Success.mainAction(
    missingSourceAction: EntryMainAction?,
    opensWebView: Boolean,
): EntryMainAction? {
    val sourceIsMissing = mainActionMemberId in missingSourceByMemberId
    if (chapters.isEmpty()) {
        return when {
            sourceIsMissing -> missingSourceAction
            isRefreshingData -> EntryMainAction.Start.takeIf { isSingleTitle }
            else -> refreshFailures[entry.id]?.let { failure ->
                failure.fix?.mainAction ?: EntryMainAction.Retry
            }
        }
    }
    // Shown once progress is known, so it doesn't offer to start what is already being read
    if (!childProgressLoaded || (!isSingleTitle && !hasUnreadChapters)) return null
    // Unread chapters can all be locked, which leaves none to go on with
    val target = mainActionTarget ?: return null
    if (!target.isDownloaded) {
        if (sourceIsMissing && missingSourceAction != null) return missingSourceAction
        refreshFailures[target.chapter.entryId]?.fix?.let { return it.mainAction }
    }
    if (target.chapter.isLockedAt(lockTime)) return EntryMainAction.OpenInWebView.takeIf { opensWebView }
    return when {
        // A video left near its end counts as watched yet keeps its place, which it goes on from
        onlyChapter?.chapter?.let { it.read && it.id !in childProgressLabels } == true -> EntryMainAction.Again
        hasStartedReading -> EntryMainAction.Resume
        else -> EntryMainAction.Start
    }
}

private val SourceFix.mainAction: EntryMainAction
    get() = when (this) {
        is SourceFix.SignIn -> EntryMainAction.SignIn
        is SourceFix.Settings -> EntryMainAction.SourceSettings
    }

/** What brings back a source missing for this cause, or says why it's missing. */
val MissingSourceCause.mainAction: EntryMainAction
    get() = when (this) {
        MissingSourceCause.NotInstalled -> EntryMainAction.InstallExtension
        is MissingSourceCause.NotLoaded ->
            if (isUntrusted) EntryMainAction.TrustExtension else EntryMainAction.ExplainNotLoaded
    }

/** The title the main button's action is about: the one it would open a chapter of, or whose source keeps it from it. */
val EntryViewModel.State.Success.mainActionMemberId: Long
    get() = mainActionTarget?.chapter?.entryId ?: entry.id

private val EntryViewModel.State.Success.mainActionTarget: EntryChapterList.Item?
    get() = onlyChapter ?: continueTarget
