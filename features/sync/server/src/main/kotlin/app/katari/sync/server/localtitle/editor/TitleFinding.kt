package app.katari.sync.server.localtitle.editor

import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.file.isAudioFile
import app.katari.localtitle.file.isChapterFile
import app.katari.localtitle.file.isHiddenFile
import app.katari.localtitle.file.isPictureFile
import app.katari.localtitle.file.isSubtitleFile
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.Serializable
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE

/** Files and folders dropped on the page, each file by where it lies in them. */
@Serializable
internal class DroppedFiles(
    val paths: List<String>,
    /** Whether the person said that they are all of one title. */
    val isOneTitle: Boolean = false,
)

/** The titles that [DroppedFiles] are, and the files none of them takes. */
@Serializable
internal class FoundTitles(val titles: List<FoundTitle>, val unused: List<String>)

@Serializable
internal class FoundTitle(
    /** What its folder or files are called; empty where they don't tell. */
    val name: String,
    /** Whether [name] is a folder's, which the person gave it rather than whoever made the file. */
    val isNamedByFolder: Boolean,
    val files: List<FoundFile>,
)

@Serializable
internal class FoundFile(
    val dropped: String,
    /** Where it lies in the title's folder. */
    val path: String,
)

/**
 * Tells the titles in [dropped] apart. A folder is a title with the seasons or volumes in it, unless it only holds
 * folders of titles. A loose file is one too, unless its name says that it belongs with others.
 */
internal fun findTitles(dropped: DroppedFiles): FoundTitles {
    val paths = dropped.paths.filterNot(::isSystemPath)
    val root = DroppedFolder("", "", paths)
    val titles = if (dropped.isOneTitle) listOfNotNull(oneTitle(root)) else titlesIn(root)
    val used = titles.flatMapTo(HashSet()) { title -> title.files.map { it.dropped } }
    return FoundTitles(titles, paths.filterNot { it in used })
}

/** A folder of what was dropped, with [paths] everything in it, also in its own folders. */
private class DroppedFolder(val name: String, val path: String, val paths: List<String>) {
    private val prefix = if (path.isEmpty()) "" else "$path/"

    val files: List<String> = paths.filter { '/' !in within(it) }

    val folders: List<DroppedFolder> = paths.filter { '/' in within(it) }
        .groupBy { within(it).substringBefore('/') }
        .map { (name, inside) -> DroppedFolder(name, prefix + name, inside) }

    fun within(path: String) = path.removePrefix(prefix)

    /** Whether it is one chapter of a comic, made of pictures. */
    val isPictureChapter: Boolean get() = folders.isEmpty() &&
        files.count(::isPictureFile) >= FEWEST_PAGES &&
        files.all { isPictureFile(it) || within(it) == COMIC_INFO_FILE }

    /** The folders something of can be read or watched. */
    val foldersToOpen: List<DroppedFolder>
        get() = folders.filter { folder -> !isHiddenFile(folder.name) && folder.depthToOpen != null }

    /** How many folders down the furthest chapter is; null without any. */
    val depthToOpen: Int?
        get() = if (isPictureChapter) {
            -1
        } else {
            listOfNotNull(0.takeIf { files.any(::canBeOpened) }, foldersToOpen.maxOfOrNull { it.depthToOpen!! + 1 })
                .maxOrNull()
        }
}

private fun titlesIn(root: DroppedFolder): List<FoundTitle> {
    val folders = root.foldersToOpen
    val ofFolders = if (areParts(folders.map { it.name })) {
        val files = folders.flatMap { it.paths }
        listOf(FoundTitle(commonName(folders.map { it.name }), isNamedByFolder = true, files.map { FoundFile(it, it) }))
    } else {
        folders.flatMap(::titlesOf)
    }
    val titles = ofFolders + root.files.filter(::canBeOpened).groupBy(::seriesOf).values.map { files ->
        val names = files.map { it.substringBeforeLast('.') }
        FoundTitle(names.singleOrNull() ?: commonName(names), isNamedByFolder = false, files.map { FoundFile(it, it) })
    }
    return withLooseFiles(titles, root.files.filterNot(::canBeOpened))
}

/** The title that [folder] is, or those in it. */
private fun titlesOf(folder: DroppedFolder): List<FoundTitle> {
    if (folder.isPictureChapter) {
        val files = folder.paths.map { FoundFile(it, "${folder.name}/${folder.within(it)}") }
        return listOf(FoundTitle(folder.name, isNamedByFolder = true, files))
    }
    val inside = folder.foldersToOpen
    val names = inside.map { it.name }
    // Chapters lie in the title's folder or in a folder of that
    val canBeTitle = folder.depthToOpen!! <= 1
    val holdsParts = inside.size == 1 ||
        inside.all { it.isPictureChapter } ||
        names.any(::isPart) ||
        areParts(names) ||
        names.all { it.startsWith(folder.name, ignoreCase = true) }
    val isTitle =
        folder.files.any { canBeOpened(it) || folder.within(it) in FILES_OF_TITLES } || (canBeTitle && holdsParts)
    if (!isTitle) return inside.flatMap(::titlesOf)
    return listOf(
        FoundTitle(folder.name, isNamedByFolder = true, folder.paths.map { FoundFile(it, folder.within(it)) }),
    )
}

private fun oneTitle(root: DroppedFolder): FoundTitle? {
    if (root.depthToOpen == null) return null
    val only = root.folders.singleOrNull()?.takeIf { root.files.isEmpty() && !it.isPictureChapter }
    // What lies around all of it is no part of it
    if (only != null) {
        return oneTitle(DroppedFolder("", only.path, only.paths))
            ?.let { FoundTitle(it.name.ifEmpty { only.name }, isNamedByFolder = true, it.files) }
    }
    return FoundTitle("", isNamedByFolder = false, root.paths.map { FoundFile(it, root.within(it)) })
}

/** [titles] with the loose [files] that belong to one of them: tracks named after an episode, and all for the only one. */
private fun withLooseFiles(titles: List<FoundTitle>, files: List<String>): List<FoundTitle> {
    if (files.isEmpty()) return titles
    val owners = files.groupBy { file ->
        titles.singleOrNull() ?: titles.takeIf { isSubtitleFile(file) || isAudioFile(file) }
            ?.flatMap { title ->
                title.files.filter { '/' !in it.path }.map { title to it.path.substringBeforeLast('.') }
            }
            ?.filter { (_, episode) -> file.startsWith(episode, ignoreCase = true) }
            ?.maxByOrNull { (_, episode) -> episode.length }
            ?.first
    }
    return titles.map { title ->
        FoundTitle(title.name, title.isNamedByFolder, title.files + owners[title].orEmpty().map { FoundFile(it, it) })
    }
}

private fun canBeOpened(path: String): Boolean =
    !isHiddenFile(path.substringAfterLast('/')) && EntryType.entries.any { isChapterFile(it, path) }

/** What files of one series have in common in their names; a name that doesn't tell of one stands for itself. */
private fun seriesOf(fileName: String): String {
    val name = withoutTags(fileName.substringBeforeLast('.'))
    val type = EntryType.entries.first { isChapterFile(it, fileName) }
    val series = NUMBERED.find(name)?.groupValues?.get(1)
        // A book can be called 1984
        ?: withoutNumbers(name).takeUnless { YEAR.matches(name) }
        ?: fileName
    return "$type/${series.trimSeparators().lowercase()}"
}

/** Whether folders called [names] are the parts of one title. */
private fun areParts(names: List<String>): Boolean = names.size > 1 &&
    (names.all(::isPart) || names.map { withoutNumbers(withoutTags(it)) }.distinct().singleOrNull() != null)

private fun isPart(name: String): Boolean = PART.matches(name.trim())

/** The start [names] of one series share, without what counts them; empty where they only count. */
private fun commonName(names: List<String>): String {
    val first = withoutTags(names.first())
    if (isPart(first)) return ""
    val series = NUMBERED.find(first)?.groupValues?.get(1) ?: first.takeWhile { !it.isDigit() }
    return series.trimSeparators()
}

/** [name] with a sign for each number; null without any. */
private fun withoutNumbers(name: String): String? =
    name.replace(NUMBER, "#").lowercase().takeIf { '#' in it }

/** [name] without what releases add in brackets. */
private fun withoutTags(name: String): String = name.replace(TAG, " ").trimSeparators().ifEmpty { name }

private fun String.trimSeparators() = trim { it.isWhitespace() || it in "-_.,#" }

private const val FEWEST_PAGES = 3
private val FILES_OF_TITLES = setOf(LocalTitleDetailsFile.NAME, COMIC_INFO_FILE)

private const val COUNTERS = "season|series|episode|ep|chapter|ch|volume|vol|part|book|disc|cd|s|e|c|v"
private val NUMBER = Regex("""\d+(?:[.,]\d+)?""")
private val TAG = Regex("""\[[^]]*]|\([^)]*\)""")
private val YEAR = Regex("""\d{4}""")

/** What comes before "S01E02", "Vol. 3" or " - 04" whatever follows, which is nothing in "04 - A Name". */
private val NUMBERED = Regex(
    """^(.*?)(?:(?:^|[\s._-])(?:s\d+[\s._-]*e\d+|(?:$COUNTERS)[\s._-]*\d+)|\s-\s\d+|^\d{1,3}(?=\s*[-.]\s))(?:v\d)?(?:\D.*)?$""",
    RegexOption.IGNORE_CASE,
)
private val PART = Regex(
    """(?:(?:$COUNTERS)[\s._-]*)?\d+(?:[.,]\d+)?(?:\s*[-:._]\s.*)?|specials?|extras?|ovas?|movies?|bonus""",
    RegexOption.IGNORE_CASE,
)
