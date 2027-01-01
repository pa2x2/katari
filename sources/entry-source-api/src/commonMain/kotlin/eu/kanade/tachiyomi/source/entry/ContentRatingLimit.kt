package eu.kanade.tachiyomi.source.entry

import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** The highest rating the person allows. Katari provides it for [highestContentRating]; sources don't use it. */
interface ContentRatingLimit {
    val highest: EntryContentRating
}

/**
 * The highest [EntryContentRating] the active profile allows. A source whose service filters by rating passes it with
 * its popular, latest and search requests; Katari also hides what a source rates above it.
 */
fun highestContentRating(): EntryContentRating = Injekt.get<ContentRatingLimit>().highest
