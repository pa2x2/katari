package eu.kanade.tachiyomi.ui.entry.chapterwork

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeature
import app.katari.entry.interactions.chapterwork.EntryChapterWorkWaiting
import app.katari.entry.ui.downloads.DownloadResultWording
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.presentation.more.settings.Preference
import kotlinx.coroutines.CoroutineScope

/**
 * One kind of background work on downloaded chapters as the app shows it: its Download queue tab, its chapters' marks
 * and menu actions, its Settings › Downloads group and its notifications. Each kind contributes one into a set, and
 * screens list every kind whose [feature] applies to the entries they show.
 */
interface ChapterWorkPresentation {
    val feature: EntryChapterWorkFeature

    /** Where this kind sits among the others in tabs, menus and settings; lower comes first. */
    val order: Int

    val icon: ImageVector

    val queueTitle: StringResource

    val emptyQueue: StringResource

    /** A queued chapter's status while this kind is paused. */
    val pausedStatus: StringResource

    /** The progress notification's title while a chapter of this kind is worked on or waits. */
    val progressTitle: StringResource

    val pausedTitle: StringResource

    val doneStatus: StringResource

    val queuedStatus: StringResource

    /** A chapter's status while it is worked on, formatted with the pages done and the pages in all. */
    val workingStatus: StringResource

    /** Why a chapter failed when the failure names no reason of its own. */
    val failedReason: StringResource

    /** Says how many chapters of this kind failed, formatted with the count. */
    val failedCount: PluralsResource

    fun actionLabel(action: ChapterWorkAction): StringResource

    /** How deleting this kind's results is asked about, alone or with their downloads. */
    val resultWording: DownloadResultWording

    fun waitingLabel(waiting: EntryChapterWorkWaiting): StringResource

    /** Queueing for one screen, which settles with the user what blocks the work first. */
    fun queueing(host: ChapterWorkHost): ChapterWorkQueueing

    /**
     * What working on new chapters needs, on a screen living in [scope] where that is chosen; null for a kind that
     * says itself what it lacks.
     */
    fun newChaptersSetup(scope: CoroutineScope): NewChapterWorkSetup?

    /** Titles the entry's own choice of whether this kind works on its new chapters, such as Translate new chapters. */
    val newChaptersTitle: StringResource

    /** Says the entry's new chapters were set to download so this kind can work on them. */
    val downloadSetForNewChapters: StringResource

    /**
     * Says what turns this kind back on while a setting of the entry's own turns it off; null for a kind no entry
     * setting turns off.
     */
    val turnedOffForEntry: StringResource?

    /** [turnedOffForEntry] for several entries, every one of which has this kind turned off. */
    val turnedOffForEntries: StringResource?

    /** [ownChoices] counts the series that chose for themselves whether this kind works on their new chapters. */
    @Composable
    fun downloadSettings(ownChoices: Preference.PreferenceItem.TextPreference): Preference.PreferenceGroup
}
