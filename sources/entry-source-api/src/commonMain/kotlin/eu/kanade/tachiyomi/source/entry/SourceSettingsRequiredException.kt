package eu.kanade.tachiyomi.source.entry

import java.io.IOException

/**
 * What a call asked for needs one of the source's own settings, such as a server's address or an API key. Any call of a
 * [ConfigurableSource] may throw it. Katari shows the user [message], as the source wrote it, lets them change the
 * settings, and repeats what failed once they have.
 *
 * It is an [IOException] so that an OkHttp interceptor can throw it for every request a setting is missing for.
 *
 * @param message what is missing, in words for the user. Keep it the same for the same problem: Katari groups titles
 * that failed alike by it.
 * @param preferenceKeys the preferences that solve it, by the keys [ConfigurableSource.setupPreferenceScreen] gives
 * them, which Katari then shows where the call failed. Without any, it opens all of the source's settings.
 */
class SourceSettingsRequiredException(
    override val message: String,
    val preferenceKeys: List<String> = emptyList(),
) : IOException(message)
