package tachiyomi.source.local.io

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.extension
import tachiyomi.source.local.book.LocalBookFormat

private val VIDEO_EXTENSIONS = setOf("mkv", "mp4", "m4v", "webm", "mov", "avi", "ts", "m2ts", "flv", "wmv")

private val SUBTITLE_EXTENSIONS = setOf("srt", "ass", "ssa", "vtt")
private val AUDIO_EXTENSIONS = setOf("mka", "m4a", "aac", "ac3", "flac", "mp3", "ogg", "opus")

/** Whether a file named as [file] is can be a chapter or episode of a title of [type]. */
internal fun isChapterFile(type: EntryType, file: StorageFile): Boolean = when (type) {
    EntryType.MANGA -> Format.isSupportedFile(file)
    EntryType.ANIME -> file.extension?.lowercase() in VIDEO_EXTENSIONS
    EntryType.BOOK -> LocalBookFormat.of(file) != null
}

internal fun isVideoPath(path: String): Boolean =
    path.substringAfterLast('/').substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS

internal fun isSubtitleFile(file: StorageFile): Boolean = file.extension?.lowercase() in SUBTITLE_EXTENSIONS

internal fun isAudioFile(file: StorageFile): Boolean = file.extension?.lowercase() in AUDIO_EXTENSIONS
