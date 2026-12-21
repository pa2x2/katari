package app.katari.profiles.contentrating

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.entry.ContentRatingLimit
import eu.kanade.tachiyomi.source.entry.EntryContentRating

/** Tells sources the active profile's highest content rating, the limit its Browse, search and feeds keep to. */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ProfileContentRatingLimit(
    private val preferences: SourcePreferences,
) : ContentRatingLimit {
    override val highest: EntryContentRating
        get() = preferences.highestContentRating.get()
}
