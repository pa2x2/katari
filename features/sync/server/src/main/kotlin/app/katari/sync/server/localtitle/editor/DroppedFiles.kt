package app.katari.sync.server.localtitle.editor

import app.katari.localtitle.file.isChapterFile
import app.katari.localtitle.file.isHiddenFile
import app.katari.localtitle.file.isPictureFile
import app.katari.localtitle.file.isSystemFile
import app.katari.sync.server.localtitle.TitleContent
import eu.kanade.tachiyomi.source.entry.EntryType

/** What the type of a title with these [files] can only be; null when they don't tell. */
internal fun typeOf(files: Collection<TitleContent>): EntryType? {
    if (files.any { it.isPictureFolder }) return EntryType.MANGA
    val paths = files.map { it.path }
    // An epub is a book unless there are more of the comics it could be one of as well
    val (type, chapters) = listOf(EntryType.BOOK, EntryType.ANIME, EntryType.MANGA)
        .associateWith { type -> paths.count { isChapterFile(type, it) } }
        .maxBy { it.value }
    return type.takeIf { chapters > 0 }
        ?: EntryType.MANGA.takeIf { pictureFoldersIn(EntryType.MANGA, paths).isNotEmpty() }
}

/** The folders among files at [paths] that are chapters of a title of [type], as ones with pictures are of a comic. */
internal fun pictureFoldersIn(type: EntryType?, paths: Collection<String>): Set<String> {
    if (type != EntryType.MANGA) return emptySet()
    val folders = paths.filter { isPictureFile(it) && '/' in it && it.split('/').none(::isHiddenFile) }
        .mapTo(HashSet()) { it.substringBeforeLast('/') }
        // Chapters lie in the title's folder or in a folder of that
        .filterTo(HashSet()) { folder -> folder.count { it == '/' } <= 1 }
    // Whatever is in a folder of pictures goes with it
    return folders.filterTo(HashSet()) { it.substringBefore('/') == it || it.substringBefore('/') !in folders }
}

/** The one of [folders] that [path] is or lies in; null for a file that lies in none. */
internal fun folderHolding(path: String, folders: Set<String>): String? =
    generateSequence(path) { inside -> inside.substringBeforeLast('/', "").ifEmpty { null } }.find { it in folders }

internal fun isSystemPath(path: String): Boolean = path.split('/').any(::isSystemFile)
