package tachiyomi.source.local.title

import app.katari.language.api.tag.LanguageTag
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.nameWithoutExtension
import java.util.Locale

/** A subtitle or audio file that belongs to an episode's video, with what is known of it. */
internal class LocalTrackFile(
    val file: StorageFile,
    /** A BCP 47 tag. */
    val language: String?,
    val name: String?,
    val isForced: Boolean = false,
)

/**
 * The tracks in [folder] named after [video], such as `Episode 1.en.srt` for `Episode 1.mkv`: of the words between
 * the video's name and the ending, one may be a language and the others are the track's name.
 */
internal fun findTracks(
    folder: StorageFile,
    video: StorageFile,
    isTrack: (StorageFile) -> Boolean,
): List<LocalTrackFile> {
    val videoName = video.nameWithoutExtension.orEmpty()
    return folder.listFiles().orEmpty()
        .filter { !it.isDirectory && isTrack(it) }
        .mapNotNull { file ->
            val name = file.nameWithoutExtension.orEmpty()
            if (!name.startsWith(videoName, ignoreCase = true)) return@mapNotNull null
            val rest = name.drop(videoName.length)
            // Episode 10's subtitle isn't one of Episode 1
            if (rest.isNotEmpty() && !rest.startsWith('.')) return@mapNotNull null
            val words = rest.split('.').filter(String::isNotBlank)
            val language = words.firstOrNull(::isLanguage)
            val otherWords = if (language == null) words else words - language
            LocalTrackFile(
                file = file,
                language = language?.let(LanguageTag::parse)?.value,
                name = otherWords.joinToString(" ").ifEmpty { null },
                isForced = otherWords.any { it.equals("forced", ignoreCase = true) },
            )
        }
        .sortedBy { it.file.name.orEmpty().lowercase() }
}

private val LANGUAGE_CODES: Set<String> by lazy {
    Locale.getISOLanguages().flatMapTo(HashSet()) { listOf(it, Locale.forLanguageTag(it).isO3Language) }
}

/** Whether [word] starts with a language's code, as `en`, `eng` and `pt-BR` do; any short word reads as a tag. */
private fun isLanguage(word: String): Boolean =
    LanguageTag.parse(word) != null && word.lowercase().substringBefore('-').substringBefore('_') in LANGUAGE_CODES
