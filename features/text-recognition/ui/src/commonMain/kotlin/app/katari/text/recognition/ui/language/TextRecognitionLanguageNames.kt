package app.katari.text.recognition.ui.language

import androidx.compose.runtime.Composable
import app.katari.language.api.name.displayName
import app.katari.language.api.tag.LanguageTag
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.stringResource

fun Collection<LanguageTag>.displayNames(): String = map { it.displayName() }.joinToNames()

/** Up to three language names, then how many more there are, for one-line labels. */
@Composable
fun List<LanguageTag>.shortDisplayNames(): String {
    val shown = take(NAMED_LANGUAGES).map { it.displayName() }.joinToNames()
    val more = size - NAMED_LANGUAGES
    return if (more > 0) "$shown +$more" else shown
}

private const val NAMED_LANGUAGES = 3
