package app.katari.localtitle.file

import eu.kanade.tachiyomi.source.entry.EntryType

private val VIDEO_EXTENSIONS = setOf("mkv", "mp4", "m4v", "webm", "mov", "avi", "ts", "m2ts", "flv", "wmv")
val PICTURE_EXTENSIONS: Set<String> =
    setOf("jpg", "jpeg", "jfif", "png", "webp", "gif", "bmp", "avif", "heif", "heic", "jxl")
val SUBTITLE_EXTENSIONS: Set<String> = setOf("srt", "ass", "ssa", "vtt")
val AUDIO_EXTENSIONS: Set<String> = setOf("mka", "m4a", "aac", "ac3", "flac", "mp3", "ogg", "opus")

/** Whether a file named [fileName] can be a chapter or episode of a title of [type]. */
fun isChapterFile(type: EntryType, fileName: String): Boolean = when (type) {
    EntryType.MANGA -> ComicFormat.of(fileName) != null
    EntryType.ANIME -> extensionOf(fileName) in VIDEO_EXTENSIONS
    EntryType.BOOK -> BookFormat.of(fileName) != null
}

/** Whether [fileName] is a picture's by its ending. */
fun isPictureFile(fileName: String): Boolean = extensionOf(fileName) in PICTURE_EXTENSIONS

fun isSubtitleFile(fileName: String): Boolean = extensionOf(fileName) in SUBTITLE_EXTENSIONS

fun isAudioFile(fileName: String): Boolean = extensionOf(fileName) in AUDIO_EXTENSIONS

private val SYSTEM_FILES = setOf(".nomedia", ".ds_store", "thumbs.db", "desktop.ini", ".directory", "@eadir")

/** Whether [fileName] is a file systems and file managers leave in folders for themselves, which is no part of a title. */
fun isSystemFile(fileName: String): Boolean = fileName.lowercase() in SYSTEM_FILES || fileName.startsWith("._")

/** Whether Katari leaves out what is named [fileName], as systems hide such files themselves. */
fun isHiddenFile(fileName: String): Boolean = fileName.startsWith('.')

internal fun extensionOf(fileName: String): String = fileName.substringAfterLast('.', "").lowercase()
