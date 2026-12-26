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
 * Finds the chapters of a title of [type] whose `details.json` lists none, by the names of its files: a chapter straight
 * in the title's folder, and any other folder that holds chapters is a group, such as a season; folders without any,
 * such as one of fonts, are left out.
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

    /** The first chapter in the title's [folder], looking at no more of it than it takes to find that. */
    fun <F : TitleFile<F>> findFirst(folder: F): F? = chapterFiles(folder).firstOrNull()?.file

    /** Where the chapters of the title in [folder] lie: those its [details] list, or else those found by name. */
    fun <F : TitleFile<F>> chapterPaths(folder: F, details: LocalTitleDetails?): List<String> =
        details?.chapters?.map { it.file } ?: chapterFiles(folder).map { it.path }.toList()

    /** The chapters in the [folder] of the title named [titleName], in reading order. */
    fun <F : TitleFile<F>> findAll(titleName: String, folder: F): List<FoundChapter<F>> {
        val files = chapterFiles(folder).toList()
        val chapters = files.groupBy { it.group }
            .flatMap { (group, filesOfGroup) -> numbered(titleName, group, filesOfGroup) }
            .associateBy { it.path }
        return files.map { chapters.getValue(it.path) }
    }

    /** The chapters by name, those of a group where the group's name comes. */
    private fun <F : TitleFile<F>> chapterFiles(folder: F): Sequence<ChapterFile<F>> =
        folder.sortedFiles().asSequence().flatMap { file ->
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
