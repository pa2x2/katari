package eu.kanade.presentation.entry.about

import androidx.compose.runtime.Composable
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.content.Figure
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The entry's author, artist and original language, then whatever else its source says about it, as the source does. */
@Composable
internal fun entryFacts(entry: Entry): List<Figure> {
    val context = currentPlatformContext()
    val known = listOf(
        MR.strings.author to entry.author,
        MR.strings.artist to entry.artist,
        MR.strings.original_language to entry.originalLanguage?.let { LocaleHelper.getSourceDisplayName(it, context) },
    ).mapNotNull { (label, value) ->
        value?.takeIf(String::isNotBlank)?.let { Figure(value = it, label = stringResource(label)) }
    }
    return known + entry.facts.map { Figure(value = it.value, label = it.label) }
}
