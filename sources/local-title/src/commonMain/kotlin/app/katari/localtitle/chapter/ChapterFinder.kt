package app.katari.localtitle.chapter

import app.katari.core.common.chapter.ChapterRecognition
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.file.TitleFile
import app.katari.localtitle.file.isChapterFile
import app.katari.localtitle.file.isHiddenFile
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder

private const val UNKNOWN_NUMBER = -1.0

/**
 * Finds the chapters of a title of [type]: those its `details.json` lists, and unless it says otherwise those the names
 * of its files tell. By name, each chapter file straight in the title's folder is one, and any other folder that holds
 * chapters is a group, such as a season; folders without any, such as one of fonts, are left out.
 */
class ChapterFinder(
    private val type: EntryType,
    /** The name of the group for the season with this number. */
    private val seasonName: (String) -> String,
) {
    /** Whether [file] can be a chapter: of a comic, a folder of pictures can as well. */
    fun isChapter(file: TitleFile<*>): Boolean = if (file.isFolder) {
        type == EntryType.MANGA && file.holdsPictures()
    } else {
        isChapterFile(type, file.name)
    }

    /**
     * Where the chapters of the title in [folder] lie by its [details], in reading order, also listed ones that aren't
     * there. It looks at no more of the folder than it takes to find those that are asked for.
     */
    fun <F : TitleFile<F>> chapterPaths(folder: F, details: LocalTitleDetails?): Sequence<String> =
        pathsOf(chapterFiles(folder), details)

    /**
     * The chapters of the title named [titleName] in [folder] by its [details], in reading order: what [listed] makes of
     * those they list, also ones that aren't there, and [found] of the others.
     */
    fun <F : TitleFile<F>, C> findAll(
        titleName: String,
        folder: F,
        details: LocalTitleDetails?,
        listed: (LocalTitleDetails.Chapter) -> C,
        found: (FoundChapter<F>) -> C,
    ): List<C> {
        val files by lazy { chapterFiles(folder).toList() }
        val foundByPath by lazy { named(titleName, files) }
        val listedByPath = details?.chapters.orEmpty().associateBy { it.file }
        return pathsOf(Sequence { files.iterator() }, details)
            .map { path ->
                val chapter = listedByPath[path]
                if (chapter == null) found(foundByPath.getValue(path)) else listed(chapter)
            }
            .toList()
    }

    /** The chapters in [files], which are all of a title's, by their paths. */
    private fun <F : TitleFile<F>> named(titleName: String, files: List<ChapterFile<F>>): Map<String, FoundChapter<F>> =
        files.groupBy { it.group }
            .flatMap { (group, filesOfGroup) -> numbered(titleName, group, filesOfGroup) }
            .associateBy { it.path }

    /** The paths of the chapters [details] list, with those of the [files] that are shown beside them in their places. */
    private fun pathsOf(files: Sequence<ChapterFile<*>>, details: LocalTitleDetails?): Sequence<String> {
        val found = files.map { it.path }
        if (details == null) return found
        val listed = details.chapters?.map { it.file } ?: return details.shownBeside(listed = null, found)
        val added = details.shownBeside(listed, found).toSet()
        return (if (added.isEmpty()) listed else withAdded(listed, added, found)).asSequence()
    }

    /** The [listed] paths with each [added] one after those that come before it in the order of their [names]. */
    private fun withAdded(listed: List<String>, added: Set<String>, names: Sequence<String>): List<String> {
        val paths = listed.toMutableList()
        val before = HashSet<String>()
        names.forEach { path ->
            // Before the first one that is there already, when its name comes before all of theirs
            if (path in added) paths.add(paths.indexOfLast { it in before } + 1, path)
            before += path
        }
        return paths
    }

    /** The chapters by name, those of a group where the group's name comes. */
    private fun <F : TitleFile<F>> chapterFiles(folder: F): Sequence<ChapterFile<F>> =
        Sequence { folder.sortedFiles().iterator() }.flatMap { file ->
            when {
                isChapter(file) -> sequenceOf(ChapterFile(file, group = null))
                file.isFolder -> file.sortedFiles().asSequence().filter(::isChapter).map { ChapterFile(it, file.name) }
                else -> emptySequence()
            }
        }

    private fun <F : TitleFile<F>> F.sortedFiles(): List<F> = files()
        .filterNot { isHiddenFile(it.name) }
        .sortedWith { a, b -> a.name.compareToCaseInsensitiveNaturalOrder(b.name) }

    /** The [files] of one [group] as chapters, numbered together since one name alone doesn't always tell. */
    private fun <F : TitleFile<F>> numbered(
        titleName: String,
        group: String?,
        files: List<ChapterFile<F>>,
    ): List<FoundChapter<F>> {
        val names = files.map { chapterName(it.file.name, it.file.isFolder) }
        val numberings = ChapterRecognition.parseChapterNumbers(
            titleName,
            names.asReversed().map { ChapterRecognition.SourceChapter(it, UNKNOWN_NUMBER) },
        ).asReversed()
        // Episodes are counted from 1 again in each season, so the numbers alone would take two seasons for copies
        val namesSeasons = type == EntryType.ANIME &&
            group == null &&
            numberings.mapNotNullTo(HashSet()) { it.volume }.size > 1
        return files.indices.map { index ->
            val numbering = numberings[index]
            FoundChapter(
                file = files[index].file,
                path = files[index].path,
                name = names[index],
                number = numbering.chapter,
                group = group ?: numbering.volume?.takeIf { namesSeasons }?.let(seasonName),
            )
        }
    }

    private class ChapterFile<F : TitleFile<F>>(val file: F, val group: String?) {
        val path = listOfNotNull(group, file.name).joinToString("/")
    }
}

/** What the chapter in the file or folder [fileName] is called where nothing else names it. */
fun chapterName(fileName: String, isFolder: Boolean): String =
    if (isFolder) fileName else fileName.substringBeforeLast('.')
