package eu.kanade.tachiyomi.ui.entry.chapterwork

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeature
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.entry.interactions.chapterwork.EntryChapterWorkWaiting
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.presentation.more.settings.Preference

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

    fun actionLabel(action: ChapterWorkAction): StringResource

    fun waitingLabel(waiting: EntryChapterWorkWaiting): StringResource

    @Composable
    fun statusText(status: EntryChapterWorkStatus): String

    /** Queueing for one screen, which settles with the user what blocks the work first. */
    fun queueing(host: ChapterWorkHost): ChapterWorkQueueing

    @Composable
    fun downloadSettings(downloadNewItems: Boolean): Preference.PreferenceGroup
}
