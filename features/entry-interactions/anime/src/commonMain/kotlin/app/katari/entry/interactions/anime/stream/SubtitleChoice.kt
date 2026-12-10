package app.katari.entry.interactions.anime.stream

import app.katari.language.api.tag.LanguageTag
import app.katari.video.engine.spi.tracks.subtitleChoiceKey
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import java.util.Locale
import java.util.MissingResourceException

/**
 * How a title's subtitle is picked when nobody picks one for the episode, shared by the player and downloads so that a
 * download keeps the subtitle streaming shows. A saved key is [OFF_SUBTITLE_KEY], a [subtitlePreferenceKey], or the
 * [subtitleChoiceKey] older releases saved; with none saved, the source's default subtitle shows, else its first.
 */
internal const val OFF_SUBTITLE_KEY = "off"

/**
 * The key a subtitle is remembered by across episodes: its label and language, which its URL and key may not share. An
 * added subtitle is remembered by its own key and its language, `added:<service>:<file>|<language>`: its episode
 * starts with it again, and an episode without it with a subtitle in that language ([savedSubtitle]).
 */
internal fun subtitlePreferenceKey(subtitle: VideoSubtitle): String {
    if (subtitle.isAdded) return "${subtitle.key}$ADDED_LANGUAGE_SEPARATOR${subtitle.language.orEmpty()}"
    val stableKey = listOfNotNull(
        subtitle.label.trim().takeIf(String::isNotBlank),
        subtitle.language?.trim()?.takeIf(String::isNotBlank),
    ).joinToString("|").ifBlank {
        subtitle.key.ifBlank { subtitleChoiceKey(subtitle) }
    }
    return "$EXTERNAL_SUBTITLE_PREFERENCE_PREFIX$stableKey"
}

internal fun sourceDefaultSubtitle(subtitles: List<VideoSubtitle>): VideoSubtitle? =
    subtitles.firstOrNull(VideoSubtitle::isDefault) ?: subtitles.firstOrNull()

/**
 * The subtitle among [subtitles] that the saved [key] names, null when none does. A subtitle added to another episode
 * names one in its language instead: of several added to this one, the one added last, as a second one is added when
 * the first didn't fit; with none added, the episode's own.
 */
internal fun savedSubtitle(key: String, subtitles: List<VideoSubtitle>): VideoSubtitle? =
    subtitles.firstOrNull { subtitlePreferenceKey(it) == key || subtitleChoiceKey(it) == key }
        ?: addedLanguage(key)?.let { language ->
            subtitles.lastOrNull { it.isAdded && it.language == language }
                ?: spokenLanguage(language)?.let { spoken ->
                    subtitles.firstOrNull { !it.isAdded && spokenLanguage(it.language) == spoken }
                }
        }

/** The language an added subtitle's [key] names, null for the key of any other subtitle. */
private fun addedLanguage(key: String): String? =
    key.takeIf { it.startsWith(ADDED_SUBTITLE_PREFIX) }
        ?.substringAfterLast(ADDED_LANGUAGE_SEPARATOR, "")
        ?.takeIf(String::isNotEmpty)

/** The ISO 639-2 code of [language], which sources write as "en", "eng" or "en-US" alike. */
private fun spokenLanguage(language: String?): String? {
    val tag = language?.let(LanguageTag::parse) ?: return null
    return try {
        Locale.forLanguageTag(tag.value).isO3Language
    } catch (_: MissingResourceException) {
        null
    }
}

/** The subtitle shown for the title's saved [key], null for none; a key no subtitle matches falls back to the default. */
internal fun automaticSubtitle(key: String?, subtitles: List<VideoSubtitle>): VideoSubtitle? = when (key) {
    null -> sourceDefaultSubtitle(subtitles)
    OFF_SUBTITLE_KEY -> null
    else -> savedSubtitle(key, subtitles) ?: sourceDefaultSubtitle(subtitles)
}

/** The key of a subtitle the viewer added from [service], which names it the same on every device. */
internal fun addedSubtitleKey(service: String, serviceFileId: String): String =
    "$ADDED_SUBTITLE_PREFIX$service:$serviceFileId"

/** Whether the viewer added the subtitle, rather than the episode coming with it. */
internal val VideoSubtitle.isAdded: Boolean get() = key.startsWith(ADDED_SUBTITLE_PREFIX)

private const val EXTERNAL_SUBTITLE_PREFERENCE_PREFIX = "external:"
private const val ADDED_SUBTITLE_PREFIX = "added:"
private const val ADDED_LANGUAGE_SEPARATOR = '|'
