package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EntryContentRating.label(): String = stringResource(
    when (this) {
        EntryContentRating.EVERYONE -> MR.strings.content_rating_everyone
        EntryContentRating.TEEN -> MR.strings.content_rating_teen
        EntryContentRating.MATURE -> MR.strings.content_rating_mature
        EntryContentRating.ADULTS -> MR.strings.content_rating_adults
    },
)
