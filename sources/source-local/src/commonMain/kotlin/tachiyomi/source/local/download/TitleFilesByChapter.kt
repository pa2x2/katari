package tachiyomi.source.local.download

import app.katari.localtitle.LocalTitleKey
import app.katari.localtitle.file.isChapterFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.source.local.server.ServerTitle
import tachiyomi.source.local.server.ServerTitleFile
import tachiyomi.source.local.title.LocalTitle

/**
 * What the server has of the title [key] names, by the chapters that need it. [companions] has each chapter of the
 * title by where it lies, with the files that go with it alone.
 */
internal class TitleFilesByChapter(
    private val key: LocalTitleKey,
    private val title: LocalTitle,
    private val onServer: ServerTitle,
    private val companions: Map<String, Set<String>>,
) {
    /** What [LocalChapterFiles.missingFiles] gives for [chapter]. */
    suspend fun missingOf(chapter: String): MissingChapterFiles? = withIOContext {
        fun isMissing(file: ServerTitleFile) = title.folder.find(file.path)?.stored == null
        val itself = onServer[chapter]?.takeIf(::isMissing)
        val others = filesBeside(setOf(chapter)).filter(::isMissing)
        MissingChapterFiles(key, itself, others).takeIf { itself != null || others.isNotEmpty() }
    }

    /** What [LocalChapterFiles.missingBesideChapters] gives, [isHere] saying which files are. */
    fun missingBesideChapters(isHere: (path: String) -> Boolean): List<ServerTitleFile> {
        val here = companions.keys.filterTo(HashSet(), isHere)
        if (here.isEmpty()) return emptyList()
        return filesBeside(here).filterNot { isHere(it.path) }
    }

    /** What [LocalChapterFiles.missingOutsideChapters] gives, [isHere] saying which files are. */
    fun missingOutsideChapters(isHere: (path: String) -> Boolean): List<ServerTitleFile> {
        val ofChapters = companions.keys + companions.values.flatten()
        return onServer.files.filterNot { it.path in ofChapters || isHere(it.path) }
    }

    /** What [LocalChapterFiles.filesLeavingWith] gives for the chapters [leaving], [isHere] saying which files are. */
    fun leavingWith(leaving: Set<String>, isHere: (path: String) -> Boolean): Set<String> {
        val staying = companions - leaving
        return if (staying.keys.none(isHere)) {
            onServer.files.mapTo(HashSet()) { it.path }
        } else {
            leaving + (leaving.flatMap { companions[it].orEmpty() } - staying.values.flatten().toSet())
        }
    }

    /** Those files that go with [chapters], or with the title itself. */
    private fun filesBeside(chapters: Set<String>): List<ServerTitleFile> {
        val ofOthers = (companions - chapters).values.flatten().toSet() -
            chapters.flatMapTo(HashSet()) { companions[it].orEmpty() }
        return onServer.files.filter {
            it.path !in ofOthers && it.path !in companions && !isChapterFile(key.type, it.path)
        }
    }
}
