package eu.kanade.tachiyomi.source

import eu.kanade.tachiyomi.source.model.SManga

/** The highest rating the person allows. The app provides it for [eu.kanade.tachiyomi.AppInfo.getMaxContentRating]. */
interface MangaContentRatingLimit {
    val highest: SManga.ContentRating
}
