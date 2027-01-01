package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * How many library titles come from an extension or a source, such as "38 titles", naming the profiles other than the
 * open one that hold some, as in "1 title, in Family".
 */
@Composable
internal fun libraryTitlesText(
    countsByProfile: Map<Long, Long>,
    openProfileId: Long?,
    profileNames: Map<Long, String>,
): String {
    val count = countsByProfile.values.sum().toInt()
    val titles = titleCountText(count)
    val others = countsByProfile.keys
        .filter { it != openProfileId }
        .mapNotNull { profileNames[it] }
    return when {
        others.isEmpty() -> titles
        openProfileId in countsByProfile ->
            stringResource(MR.strings.missing_extensions_also_in_profiles, titles, others.joinToNames())
        else -> stringResource(MR.strings.missing_extensions_in_profiles, titles, others.joinToNames())
    }
}

@Composable
internal fun titleCountText(count: Int): String = if (count == 0) {
    stringResource(MR.strings.extension_no_titles)
} else {
    pluralStringResource(MR.plurals.missing_extensions_titles, count, count)
}
