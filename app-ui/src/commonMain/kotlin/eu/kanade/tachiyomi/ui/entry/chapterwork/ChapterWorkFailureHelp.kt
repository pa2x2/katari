package eu.kanade.tachiyomi.ui.entry.chapterwork

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.ui.presentation.engine.TranslationEngineHelp
import app.katari.translation.ui.presentation.engine.help
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** What has to happen before a failed chapter is worth working on again. */
internal sealed interface ChapterWorkFailureHelp {
    data object Retry : ChapterWorkFailureHelp

    /** The person settles what blocks the work as they do when they queue a chapter. */
    data object QueueAfresh : ChapterWorkFailureHelp

    /** The person corrects the setup of [engine], such as its API key. */
    data class SetUpEngine(val engine: TranslationEngineId) : ChapterWorkFailureHelp
}

internal val EntryChapterWorkFailure.help: ChapterWorkFailureHelp
    get() = when (this) {
        EntryChapterWorkFailure.SetupRequired -> ChapterWorkFailureHelp.QueueAfresh
        is EntryChapterWorkFailure.TranslationEngineFailed -> when (failure.problem.help) {
            TranslationEngineHelp.Install -> ChapterWorkFailureHelp.QueueAfresh
            TranslationEngineHelp.CheckKey, TranslationEngineHelp.SetUp ->
                ChapterWorkFailureHelp.SetUpEngine(failure.engine)
            TranslationEngineHelp.Retry -> ChapterWorkFailureHelp.Retry
        }
        EntryChapterWorkFailure.DownloadFailed,
        EntryChapterWorkFailure.DownloadMissing,
        is EntryChapterWorkFailure.Error,
        -> ChapterWorkFailureHelp.Retry
    }

/** Names the button that starts [help]. */
internal val EntryChapterWorkFailure.helpLabel: StringResource
    get() = when (this) {
        EntryChapterWorkFailure.SetupRequired -> MR.strings.action_fix
        is EntryChapterWorkFailure.TranslationEngineFailed -> failure.problem.help.label
        EntryChapterWorkFailure.DownloadFailed,
        EntryChapterWorkFailure.DownloadMissing,
        is EntryChapterWorkFailure.Error,
        -> MR.strings.action_retry
    }
