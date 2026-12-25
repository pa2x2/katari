package app.katari.profiles.contentrating

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.MangaContentRatingLimit
import eu.kanade.tachiyomi.source.entry.ContentRatingLimit
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.toLegacyContentRating

/** The [ContentRatingLimit] as Mihon and Tachiyomi extensions read it. */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ProfileMangaContentRatingLimit(
    private val limit: ContentRatingLimit,
) : MangaContentRatingLimit {
    override val highest: SManga.ContentRating
        get() = limit.highest.toLegacyContentRating()
}
