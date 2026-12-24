package app.katari.entry.interactions.chapterwork.queue

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkProgress
import app.katari.translation.api.engine.TranslationEngineFailure
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineProblem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository

/** Stores why a queued chapter failed in the queue's failure column, and reads it back. */
internal object EntryChapterWorkFailureCodec {
    private const val DOWNLOAD_FAILED = "download_failed"
    private const val DOWNLOAD_MISSING = "download_missing"
    private const val SETUP_REQUIRED = "setup_required"
    private const val ENGINE_PREFIX = "engine:"
    private const val ERROR_PREFIX = "error:"

    fun encode(failure: EntryChapterWorkFailure): String = when (failure) {
        EntryChapterWorkFailure.DownloadFailed -> DOWNLOAD_FAILED
        EntryChapterWorkFailure.DownloadMissing -> DOWNLOAD_MISSING
        EntryChapterWorkFailure.SetupRequired -> SETUP_REQUIRED
        is EntryChapterWorkFailure.TranslationEngineFailed -> ENGINE_PREFIX + Json.encodeToString(failure.toStored())
        is EntryChapterWorkFailure.Error -> ERROR_PREFIX + failure.message.orEmpty()
    }

    fun decode(value: String?): EntryChapterWorkFailure = when (value) {
        DOWNLOAD_FAILED -> EntryChapterWorkFailure.DownloadFailed
        DOWNLOAD_MISSING -> EntryChapterWorkFailure.DownloadMissing
        SETUP_REQUIRED -> EntryChapterWorkFailure.SetupRequired
        else -> if (value?.startsWith(ENGINE_PREFIX) == true) {
            decodeEngineFailure(value.removePrefix(ENGINE_PREFIX))
        } else {
            EntryChapterWorkFailure.Error(value?.removePrefix(ERROR_PREFIX)?.takeIf { it.isNotEmpty() })
        }
    }

    // A problem another version of the app stored may be unknown to this one, which then only knows that it failed
    private fun decodeEngineFailure(json: String): EntryChapterWorkFailure = try {
        Json.decodeFromString<StoredEngineFailure>(json).toFailure()
    } catch (_: IllegalArgumentException) {
        EntryChapterWorkFailure.Error(message = null)
    }

    @Serializable
    private class StoredEngineFailure(
        val engine: String,
        val engineName: String,
        val problem: String,
        val pagesDone: Int = 0,
        val pages: Int = 0,
    )

    private fun EntryChapterWorkFailure.TranslationEngineFailed.toStored() = StoredEngineFailure(
        engine = failure.engine.value,
        engineName = failure.engineName,
        problem = failure.problem.name,
        pagesDone = progress?.done ?: 0,
        pages = progress?.total ?: 0,
    )

    private fun StoredEngineFailure.toFailure() = EntryChapterWorkFailure.TranslationEngineFailed(
        failure = TranslationEngineFailure(
            TranslationEngineId(engine),
            engineName,
            TranslationEngineProblem.valueOf(problem),
        ),
        progress = EntryChapterWorkProgress(pagesDone, pages).takeIf { pagesDone > 0 },
    )
}

internal suspend fun EntryChapterWorkQueueRepository.fail(
    kind: EntryChapterWorkKind,
    chapterId: Long,
    failure: EntryChapterWorkFailure,
) = setState(kind.id, chapterId, QueuedChapterWork.State.Failed, EntryChapterWorkFailureCodec.encode(failure))

/** Whether the chapter's download failed or went away, so its work never got to start. */
internal val EntryChapterWorkFailure.isLackOfDownload: Boolean
    get() = this == EntryChapterWorkFailure.DownloadFailed || this == EntryChapterWorkFailure.DownloadMissing

internal val QueuedChapterWork.workKind: EntryChapterWorkKind
    get() = EntryChapterWorkKind(kind)
