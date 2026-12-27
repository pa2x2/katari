package app.katari.localtitle.track

import app.katari.language.api.tag.LanguageTag
import java.util.Locale

/** What the name of a subtitle or audio file says about the track. */
class TrackLabel(
    /** A BCP 47 tag. */
    val language: String?,
    val name: String?,
    val isForced: Boolean = false,
) {
    companion object {
        /**
         * What the file [fileName] says about its track, where it is named after the video [videoFileName], such as
         * `Episode 1.en.srt` for `Episode 1.mkv`: of the words between the video's name and the ending, one may be a
         * language and the others are the track's name. Null where it belongs to another video.
         */
        fun of(fileName: String, videoFileName: String): TrackLabel? {
            val name = fileName.substringBeforeLast('.')
            val videoName = videoFileName.substringBeforeLast('.')
            if (!name.startsWith(videoName, ignoreCase = true)) return null
            val rest = name.drop(videoName.length)
            // Episode 10's subtitle isn't one of Episode 1
            if (rest.isNotEmpty() && !rest.startsWith('.')) return null
            val words = rest.split('.').filter(String::isNotBlank)
            val language = words.firstOrNull(::isLanguage)
            val otherWords = if (language == null) words else words - language
            return TrackLabel(
                language = language?.let(LanguageTag::parse)?.value,
                name = otherWords.joinToString(" ").ifEmpty { null },
                isForced = otherWords.any { it.equals("forced", ignoreCase = true) },
            )
        }
    }
}

private val LANGUAGE_CODES: Set<String> by lazy {
    Locale.getISOLanguages().flatMapTo(HashSet()) { listOf(it, Locale.forLanguageTag(it).isO3Language) }
}

/** Whether [word] starts with a language's code, as `en`, `eng` and `pt-BR` do; any short word reads as a tag. */
private fun isLanguage(word: String): Boolean =
    LanguageTag.parse(word) != null && word.lowercase().substringBefore('-').substringBefore('_') in LANGUAGE_CODES
